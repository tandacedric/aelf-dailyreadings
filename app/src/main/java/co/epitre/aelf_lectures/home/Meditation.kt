package co.epitre.aelf_lectures.home

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import androidx.preference.PreferenceManager
import co.epitre.aelf_lectures.gospel.GospelDays
import co.epitre.aelf_lectures.lectures.data.AelfDate
import co.epitre.aelf_lectures.reminders.GospelQuestion
import co.epitre.aelf_lectures.reminders.ReminderNotifier
import java.util.Calendar

/** The days when the reader read, or listened to, the Gospel. And those when they shared it. */
object Meditation {
    private const val KEY_DAYS = "meditated_days"
    private const val KEY_SHARED_DAYS = "shared_days"
    private const val KEY_SINCE = "gospel_since"
    private const val MAX_DAYS = 90

    /** ISO dates */
    var days by mutableStateOf<Set<String>>(emptySet())
        private set

    var sharedDays by mutableStateOf<Set<String>>(emptySet())
        private set

    /** Past days whose Gospel was not read, the most recent one first */
    var unreadDays by mutableStateOf<List<String>>(emptyList())
        private set

    @JvmStatic
    fun load(context: Context) {
        val preferences = preferences(context)
        if (!preferences.contains(KEY_SINCE)) {
            // Nothing is late when the application is opened for the first time
            preferences.edit { putString(KEY_SINCE, AelfDate().toIsoString()) }
        }
        refresh(context)
    }

    /** Must also be called when the day changes */
    fun refresh(context: Context) {
        days = read(context, KEY_DAYS)
        sharedDays = read(context, KEY_SHARED_DAYS)
        unreadDays = unread(context)
    }

    @JvmStatic
    fun isDone(context: Context, date: String): Boolean = date in read(context, KEY_DAYS)

    fun set(context: Context, date: String, isDone: Boolean) = setAll(context, listOf(date), isDone)

    fun setAll(context: Context, dates: List<String>, isDone: Boolean) {
        val current = read(context, KEY_DAYS)
        val updated = if (isDone) current + dates else current - dates.toSet()
        if (updated == current) {
            return
        }
        write(context, KEY_DAYS, updated)
        refresh(context)
        val today = AelfDate().toIsoString()
        if (today in dates) {
            GospelQuestion.onAnswered(context, isDone)
        }
        if (unread(context).isEmpty()) {
            ReminderNotifier.cancelUnread(context)
        }
    }

    /**
     * The reader went through a whole Gospel. The Gospel of a day to come does not count: it will be
     * read again this day.
     *
     * @return true when this was not known yet
     */
    @JvmStatic
    fun onRead(context: Context, date: String): Boolean {
        if (date > AelfDate().toIsoString() || isDone(context, date)) {
            return false
        }
        set(context, date, true)
        return true
    }

    //
    // Sharing
    //

    fun isShared(context: Context, date: String): Boolean = date in read(context, KEY_SHARED_DAYS)

    fun setShared(context: Context, date: String, isShared: Boolean) {
        val current = read(context, KEY_SHARED_DAYS)
        write(context, KEY_SHARED_DAYS, if (isShared) current + date else current - date)
        refresh(context)
        if (isShared && date == AelfDate().toIsoString()) {
            ReminderNotifier.cancelShare(context)
        }
    }

    //
    // Late Gospels
    //

    fun unread(context: Context): List<String> =
        GospelDays.unread(AelfDate().toIsoString(), since(context), read(context, KEY_DAYS))

    fun streak(context: Context): Int =
        GospelDays.streak(AelfDate().toIsoString(), since(context), read(context, KEY_DAYS))

    private fun since(context: Context): String =
        preferences(context).getString(KEY_SINCE, null) ?: AelfDate().toIsoString()

    /** From monday to sunday */
    fun week(today: AelfDate): List<AelfDate> {
        val offset = (today.get(Calendar.DAY_OF_WEEK) - Calendar.MONDAY + 7) % 7
        return (0..6).map { AelfDate(today.timeInMillis).apply { add(Calendar.DAY_OF_YEAR, it - offset) } }
    }

    private fun read(context: Context, key: String): Set<String> = preferences(context).getStringSet(key, null).orEmpty().toSet()

    private fun write(context: Context, key: String, dates: Set<String>) =
        preferences(context).edit { putStringSet(key, dates.sorted().takeLast(MAX_DAYS).toSet()) }

    private fun preferences(context: Context) = PreferenceManager.getDefaultSharedPreferences(context.applicationContext)
}
