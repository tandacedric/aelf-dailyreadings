package co.epitre.aelf_lectures.reminders

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.util.Calendar
import java.util.GregorianCalendar

class GospelQuestionTest {
    private fun at(day: Int, hour: Int, minute: Int) = GregorianCalendar(2026, Calendar.DECEMBER, day, hour, minute)

    private fun next(now: Calendar, isDone: Boolean) = GospelQuestion.nextTrigger(now, isDone).timeInMillis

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
}
