package co.epitre.aelf_lectures.reminders

import android.Manifest
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.preference.PreferenceManager
import java.util.Calendar

/** The reminders, and their alarms. */
object Reminders {
    private const val TAG = "Reminders"
    private const val KEY_REMINDERS = "reminders"
    private const val SNOOZE_REQUEST_OFFSET = 100_000
    private const val TEST_REQUEST_CODE = 200_001
    private const val TEST_DELAY_MS = 5_000L

    private val GOSPEL_REMINDERS = listOf(
        ReminderKind.GOSPEL to 7, ReminderKind.SHARE to 9, ReminderKind.GOSPEL to 13, ReminderKind.UNREAD to 19
    )

    var list by mutableStateOf<List<Reminder>>(emptyList())
        private set

    /** Load the reminders and make sure they are all scheduled */
    @JvmStatic
    fun load(context: Context) {
        list = read(context)
        scheduleAll(context)
    }

    fun read(context: Context): List<Reminder> =
        Reminder.listFromJson(preferences(context).getString(KEY_REMINDERS, null))

    fun newId(): Int = (list.maxOfOrNull { it.id } ?: 0) + 1

    fun save(context: Context, reminder: Reminder) {
        val others = list.filter { it.id != reminder.id }
        write(context, others + reminder)
        schedule(context, reminder)
        GospelQuestion.schedule(context)
    }

    fun delete(context: Context, reminder: Reminder) {
        write(context, list.filter { it.id != reminder.id })
        alarms(context).cancel(alarmIntent(context, reminder.id, false))
        alarms(context).cancel(alarmIntent(context, reminder.id, true))
        GospelQuestion.schedule(context)
    }

    /** Every morning, then at lunch time if it was not read. And what helps not to miss any. */
    fun addGospel(context: Context) {
        val missing = GOSPEL_REMINDERS.filter { (kind, hour) -> list.none { it.kind == kind && it.hour == hour } }
        missing.forEach { (kind, hour) -> save(context, Reminder(newId(), kind, hour, 0)) }
    }

    val hasGospel: Boolean get() = list.any { it.kind == ReminderKind.GOSPEL && it.isEnabled }

    /** Shows the Gospel of the day in a few seconds, the time to leave the application */
    fun tryNow(context: Context) {
        val app = context.applicationContext
        val intent = Intent(app, ReminderReceiver::class.java).setAction(ReminderReceiver.ACTION_TEST)
        if (canBeExact(app)) {
            val alarm = PendingIntent.getBroadcast(app, TEST_REQUEST_CODE, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            setAlarm(app, System.currentTimeMillis() + TEST_DELAY_MS, alarm)
        } else {
            Handler(Looper.getMainLooper()).postDelayed({ app.sendBroadcast(intent) }, TEST_DELAY_MS)
        }
    }

    /** The next reminder to ring, and when */
    fun next(now: Calendar = Calendar.getInstance()): Pair<Reminder, Calendar>? = list
        .filter { it.isEnabled }
        .mapNotNull { reminder -> reminder.nextTrigger(now)?.let { reminder to it } }
        .minByOrNull { it.second.timeInMillis }

    private fun write(context: Context, reminders: List<Reminder>) {
        list = reminders.sortedBy { it.hour * 60 + it.minute }
        preferences(context).edit { putString(KEY_REMINDERS, Reminder.listToJson(list)) }
    }

    private fun preferences(context: Context) = PreferenceManager.getDefaultSharedPreferences(context.applicationContext)

    //
    // Alarms
    //

    fun scheduleAll(context: Context) {
        read(context).forEach { schedule(context, it) }
        GospelQuestion.schedule(context)
    }

    fun schedule(context: Context, reminder: Reminder) {
        val intent = alarmIntent(context, reminder.id, false)
        val trigger = if (reminder.isEnabled) reminder.nextTrigger(Calendar.getInstance()) else null
        if (trigger == null) {
            alarms(context).cancel(intent)
        } else {
            setAlarm(context, trigger.timeInMillis, intent)
        }
    }

    fun snooze(context: Context, reminderId: Int, delayMs: Long) {
        setAlarm(context, System.currentTimeMillis() + delayMs, alarmIntent(context, reminderId, true))
    }

    internal fun cancelAlarm(context: Context, intent: PendingIntent) = alarms(context).cancel(intent)

    internal fun setAlarm(context: Context, timeMs: Long, intent: PendingIntent) {
        val alarms = alarms(context)
        try {
            if (canBeExact(context)) {
                alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, timeMs, intent)
                return
            }
        } catch (e: SecurityException) {
            // The permission was removed in the meantime
            Log.w(TAG, "Exact alarms are not allowed", e)
        }
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, timeMs, intent)
    }

    private fun alarmIntent(context: Context, reminderId: Int, isSnooze: Boolean): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java)
            .setAction(ReminderReceiver.ACTION_REMIND)
            .putExtra(ReminderReceiver.EXTRA_REMINDER_ID, reminderId)
        val requestCode = if (isSnooze) reminderId + SNOOZE_REQUEST_OFFSET else reminderId
        return PendingIntent.getBroadcast(
            context.applicationContext, requestCode, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun alarms(context: Context) = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    //
    // Permissions
    //

    /** Otherwise, the system may delay the reminder to save the battery */
    fun canBeExact(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms(context).canScheduleExactAlarms()

    fun canNotify(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
            && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }
}
