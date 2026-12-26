package co.epitre.aelf_lectures.reminders

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import androidx.preference.PreferenceManager
import co.epitre.aelf_lectures.home.Meditation
import co.epitre.aelf_lectures.lectures.data.AelfDate
import java.util.Calendar
import kotlin.math.abs

/**
 * "As-tu médité l’Évangile du jour ?" Asked a few times during the day, until the reader says yes.
 */
object GospelQuestion {
    private const val KEY_ENABLED = "gospel_question"
    private const val REQUEST_CODE = 200_000

    const val TITLE = "As-tu médité l’Évangile du jour ?"

    /** For the notifications: they have little room */
    const val SHORT_TITLE = "As-tu médité l’Évangile ?"

    /** Minutes since midnight: after lunch, at the end of the day, before going to bed */
    private val TIMES = listOf(12 * 60 + 30, 17 * 60, 20 * 60 + 30)
    private const val MIN_GAP_MINUTES = 90

    var isEnabled by mutableStateOf(true)
        private set

    @JvmStatic
    fun load(context: Context) {
        isEnabled = preferences(context).getBoolean(KEY_ENABLED, true)
        schedule(context)
    }

    fun enable(context: Context, enabled: Boolean) {
        isEnabled = enabled
        preferences(context).edit { putBoolean(KEY_ENABLED, enabled) }
        schedule(context)
        if (!enabled) {
            ReminderNotifier.cancelGospel(context)
        }
    }

    /** Do not ask again today, unless the reader changes their mind */
    fun onAnswered(context: Context, isDone: Boolean) {
        schedule(context)
        if (isDone) {
            ReminderNotifier.cancelGospel(context)
        }
    }

    fun schedule(context: Context) {
        val intent = alarmIntent(context)
        val next = if (preferences(context).getBoolean(KEY_ENABLED, true)) {
            nextTrigger(Calendar.getInstance(), Meditation.isDone(context, AelfDate().toIsoString()), Reminders.read(context))
        } else {
            null
        }
        if (next == null) {
            Reminders.cancelAlarm(context, intent)
        } else {
            Reminders.setAlarm(context, next.timeInMillis, intent)
        }
    }

    /** The question would only repeat what a reminder of the Gospel says around the same time */
    fun times(reminders: List<Reminder>, dayOfWeek: Int): List<Int> {
        val gospel = reminders.filter { it.isEnabled && it.kind == ReminderKind.GOSPEL && dayOfWeek in it.days }
        return TIMES.filter { time -> gospel.none { abs(it.minuteOfDay - time) <= MIN_GAP_MINUTES } }
    }

    fun label(minutes: Int): String = "${minutes / 60}\u00A0h" + if (minutes % 60 == 0) "" else "\u00A0${minutes % 60}"

    /** Next time to ask, strictly after "now". Null when the reminders already do the job. */
    fun nextTrigger(now: Calendar, isDoneToday: Boolean, reminders: List<Reminder> = emptyList()): Calendar? {
        for (offset in (if (isDoneToday) 1 else 0)..7) {
            val day = (now.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, offset)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            for (time in times(reminders, day.get(Calendar.DAY_OF_WEEK))) {
                day.set(Calendar.HOUR_OF_DAY, time / 60)
                day.set(Calendar.MINUTE, time % 60)
                if (day.after(now)) {
                    return day
                }
            }
        }
        return null
    }

    private fun alarmIntent(context: Context): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).setAction(ReminderReceiver.ACTION_ASK)
        return PendingIntent.getBroadcast(
            context.applicationContext, REQUEST_CODE, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun preferences(context: Context) = PreferenceManager.getDefaultSharedPreferences(context.applicationContext)
}
