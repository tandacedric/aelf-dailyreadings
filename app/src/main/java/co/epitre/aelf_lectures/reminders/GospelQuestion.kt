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

/**
 * "As-tu médité l’Évangile du jour ?" Asked a few times during the day, until the reader says yes.
 */
object GospelQuestion {
    private const val KEY_ENABLED = "gospel_question"
    private const val REQUEST_CODE = 200_000

    const val TITLE = "As-tu médité l’Évangile du jour ?"

    /** Minutes since midnight: after lunch, at the end of the day, before going to bed */
    val TIMES = listOf(12 * 60 + 30, 17 * 60, 20 * 60 + 30)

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
            ReminderNotifier.cancelQuestion(context)
        }
    }

    /** Do not ask again today, unless the reader changes their mind */
    fun onAnswered(context: Context, isDone: Boolean) {
        schedule(context)
        if (isDone) {
            ReminderNotifier.cancelQuestion(context)
        }
    }

    fun schedule(context: Context) {
        val intent = alarmIntent(context)
        if (preferences(context).getBoolean(KEY_ENABLED, true)) {
            val next = nextTrigger(Calendar.getInstance(), Meditation.isDone(context, AelfDate()))
            Reminders.setAlarm(context, next.timeInMillis, intent)
        } else {
            Reminders.cancelAlarm(context, intent)
        }
    }

    /** Next time to ask, strictly after "now" */
    fun nextTrigger(now: Calendar, isDoneToday: Boolean): Calendar {
        fun at(dayOffset: Int, minutes: Int) = (now.clone() as Calendar).apply {
            add(Calendar.DAY_OF_YEAR, dayOffset)
            set(Calendar.HOUR_OF_DAY, minutes / 60)
            set(Calendar.MINUTE, minutes % 60)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val today = if (isDoneToday) null else TIMES.map { at(0, it) }.firstOrNull { it.after(now) }
        return today ?: at(1, TIMES.first())
    }

    private fun alarmIntent(context: Context): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).setAction(ReminderReceiver.ACTION_ASK)
        return PendingIntent.getBroadcast(
            context.applicationContext, REQUEST_CODE, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun preferences(context: Context) = PreferenceManager.getDefaultSharedPreferences(context.applicationContext)
}
