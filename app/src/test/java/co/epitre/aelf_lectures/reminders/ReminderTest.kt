package co.epitre.aelf_lectures.reminders

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.util.Calendar
import java.util.GregorianCalendar
import java.util.TimeZone

class ReminderTest {

    private val gospel = Reminder(id = 1, kind = ReminderKind.GOSPEL, hour = 8, minute = 0)

    // 2026-12-26 is a saturday
    private fun at(day: Int, hour: Int, minute: Int, zone: String = "Europe/Paris", month: Int = Calendar.DECEMBER): Calendar =
        GregorianCalendar(TimeZone.getTimeZone(zone)).apply { clear(); set(2026, month, day, hour, minute) }

    @Test
    fun testRingsLaterToday() {
        assertEquals(at(26, 8, 0), gospel.nextTrigger(at(26, 7, 59)))
    }

    @Test
    fun testRingsOnlyOnceADay() {
        assertEquals(at(27, 8, 0), gospel.nextTrigger(at(26, 8, 0)))
    }

    @Test
    fun testOnlyOnSelectedDays() {
        assertEquals(at(28, 8, 0), gospel.copy(days = Reminder.WEEK_DAYS).nextTrigger(at(26, 7, 0)))
        // The same day next week, when today's hour is over
        val saturday = gospel.copy(days = setOf(Calendar.SATURDAY))
        assertEquals(at(26, 8, 0), saturday.nextTrigger(at(19, 9, 0)))
        assertNull(gospel.copy(days = emptySet()).nextTrigger(at(26, 7, 0)))
    }

    @Test
    fun testKeepsTheSameHourWhenTheClocksChange() {
        // Night of the 24th to the 25th of October 2026
        val next = gospel.nextTrigger(at(24, 9, 0, month = Calendar.OCTOBER))!!
        assertEquals(at(25, 8, 0, month = Calendar.OCTOBER), next)
        assertEquals(24L * 3600 * 1000, next.timeInMillis - at(24, 9, 0, month = Calendar.OCTOBER).timeInMillis)
    }

    @Test
    fun testLabels() {
        assertEquals("8 h 00", gospel.timeLabel)
        assertEquals("Tous les jours", gospel.daysLabel)
        assertEquals("Du lundi au vendredi", gospel.copy(days = Reminder.WEEK_DAYS).daysLabel)
        assertEquals("Lundi, dimanche", gospel.copy(days = setOf(Calendar.SUNDAY, Calendar.MONDAY)).daysLabel)
    }

    @Test
    fun testJsonRoundtrip() {
        val reminders = listOf(gospel, Reminder(7, ReminderKind.COMPLINE, 21, 30, Reminder.WEEK_END, false))
        assertEquals(reminders, Reminder.listFromJson(Reminder.listToJson(reminders)))
    }

    @Test
    fun testInvalidRemindersAreIgnored() {
        val valid = Reminder.listToJson(listOf(gospel)).removePrefix("[").removeSuffix("]")
        assertEquals(listOf(gospel), Reminder.listFromJson("[{\"id\": 2}, {\"id\":3,\"kind\":\"NOPE\",\"hour\":1,\"minute\":1,\"days\":[],\"enabled\":true}, $valid]"))
        assertEquals(emptyList<Reminder>(), Reminder.listFromJson("nope"))
        assertEquals(emptyList<Reminder>(), Reminder.listFromJson(null))
    }
}
