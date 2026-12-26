package co.epitre.aelf_lectures.home

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import androidx.preference.PreferenceManager
import co.epitre.aelf_lectures.lectures.data.AelfDate
import co.epitre.aelf_lectures.reminders.GospelQuestion
import java.util.Calendar

/**
 * The days when the reader took the time to meditate the Gospel. This is a private and gentle mark:
 * nothing is counted, nothing is lost when a day is missing.
 */
object Meditation {
    private const val KEY_DAYS = "meditated_days"
    private const val MAX_DAYS = 90

    /** ISO dates */
    var days by mutableStateOf<Set<String>>(emptySet())
        private set

    @JvmStatic
    fun load(context: Context) {
        days = read(context)
    }

    fun isDone(context: Context, date: AelfDate): Boolean = date.toIsoString() in read(context)

    fun set(context: Context, date: String, isDone: Boolean) {
        val current = read(context)
        val updated = if (isDone) current + date else current - date
        if (updated == current) {
            return
        }
        preferences(context).edit { putStringSet(KEY_DAYS, updated.sorted().takeLast(MAX_DAYS).toSet()) }
        days = updated
        GospelQuestion.onAnswered(context, isDone)
    }

    /** From monday to sunday */
    fun week(today: AelfDate): List<AelfDate> {
        val offset = (today.get(Calendar.DAY_OF_WEEK) - Calendar.MONDAY + 7) % 7
        return (0..6).map { AelfDate(today.timeInMillis).apply { add(Calendar.DAY_OF_YEAR, it - offset) } }
    }

    private fun read(context: Context): Set<String> = preferences(context).getStringSet(KEY_DAYS, null).orEmpty().toSet()

    private fun preferences(context: Context) = PreferenceManager.getDefaultSharedPreferences(context.applicationContext)
}
