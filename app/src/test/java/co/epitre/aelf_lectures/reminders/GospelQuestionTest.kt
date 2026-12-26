package co.epitre.aelf_lectures.reminders

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.util.Calendar
import java.util.GregorianCalendar

class GospelQuestionTest {
    private fun at(day: Int, hour: Int, minute: Int) = GregorianCalendar(2026, Calendar.DECEMBER, day, hour, minute)

    private fun next(now: Calendar, isDone: Boolean) = GospelQuestion.nextTrigger(now, isDone)?.timeInMillis

    @Test
    fun asksSeveralTimesADay() {
        assertEquals(at(26, 12, 30).timeInMillis, next(at(26, 7, 0), false))
        assertEquals(at(26, 17, 0).timeInMillis, next(at(26, 12, 30), false))
        assertEquals(at(26, 20, 30).timeInMillis, next(at(26, 17, 1), false))
        assertEquals(at(27, 12, 30).timeInMillis, next(at(26, 20, 30), false))
    }

    @Test
    fun stopsOnceMeditated() {
        assertEquals(at(27, 12, 30).timeInMillis, next(at(26, 7, 0), true))
        assertEquals(GregorianCalendar(2027, Calendar.JANUARY, 1, 12, 30).timeInMillis, next(at(31, 18, 0), true))
    }

    private fun gospelAt(id: Int, hour: Int, days: Set<Int> = Reminder.ALL_DAYS) = Reminder(id, ReminderKind.GOSPEL, hour, 0, days)

    @Test
    fun doesNotRepeatTheReminders() {
        // 13 h: no need to ask at 12 h 30
        assertEquals(at(26, 17, 0).timeInMillis, GospelQuestion.nextTrigger(at(26, 7, 0), false, listOf(gospelAt(1, 13)))?.timeInMillis)
        val always = listOf(gospelAt(1, 13), gospelAt(2, 17), gospelAt(3, 20))
        assertEquals(null, GospelQuestion.nextTrigger(at(26, 7, 0), false, always))
    }

    @Test
    fun ignoresTheRemindersOfOtherDays() {
        // The 26th is a saturday
        val onSunday = listOf(gospelAt(1, 13, setOf(Calendar.SUNDAY)))
        assertEquals(at(26, 12, 30).timeInMillis, GospelQuestion.nextTrigger(at(26, 7, 0), false, onSunday)?.timeInMillis)
        assertEquals(at(27, 17, 0).timeInMillis, GospelQuestion.nextTrigger(at(26, 21, 0), false, onSunday)?.timeInMillis)
    }

    @Test
    fun secondCallOfTheDay() {
        val morning = gospelAt(1, 7)
        val noon = gospelAt(2, 13)
        val all = listOf(morning, noon, Reminder(3, ReminderKind.MASS, 6, 0))
        assertEquals(false, morning.comesAgain(all, Calendar.SATURDAY))
        assertEquals(true, noon.comesAgain(all, Calendar.SATURDAY))
        assertEquals(false, noon.comesAgain(listOf(morning.copy(isEnabled = false), noon), Calendar.SATURDAY))
        assertEquals(false, noon.comesAgain(listOf(morning.copy(days = setOf(Calendar.SUNDAY)), noon), Calendar.SATURDAY))
    }
}
