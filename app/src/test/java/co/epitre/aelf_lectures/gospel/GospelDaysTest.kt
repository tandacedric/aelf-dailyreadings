package co.epitre.aelf_lectures.gospel

import co.epitre.aelf_lectures.library.ItemKind
import co.epitre.aelf_lectures.library.LibraryItem
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class GospelDaysTest {
    @Test
    fun listsTheMissedDaysMostRecentFirst() {
        val read = setOf("2026-12-24", "2026-12-26")
        assertEquals(listOf("2026-12-25", "2026-12-23"), GospelDays.unread("2026-12-26", "2026-12-23", read))
    }

    @Test
    fun nothingIsLateOnTheFirstDay() {
        assertEquals(emptyList<String>(), GospelDays.unread("2026-12-26", "2026-12-26", emptySet()))
        assertEquals(0, GospelDays.streak("2026-12-26", "2026-12-26", emptySet()))
    }

    @Test
    fun goesThroughTheNewYear() {
        assertEquals(listOf("2027-01-01", "2026-12-31"), GospelDays.unread("2027-01-02", "2026-12-31", emptySet()))
    }

    @Test
    fun streakStopsAtTheLastGospel() {
        assertEquals(2, GospelDays.streak("2026-12-26", "2026-12-01", setOf("2026-12-23", "2026-12-21")))
        assertEquals(0, GospelDays.streak("2026-12-26", "2026-12-01", setOf("2026-12-25")))
        // Today is not over
        assertEquals(1, GospelDays.streak("2026-12-26", "2026-12-25", emptySet()))
    }

    @Test
    fun longAbsencesAreLimited() {
        assertEquals(GospelDays.MAX_UNREAD, GospelDays.unread("2026-12-26", "2020-01-01", emptySet()).size)
    }

    private val gospel = LibraryItem(
        "2026-12-26/messe#messe1_lecture3", ItemKind.READING, "Évangile : « Ce n’est pas vous qui parlerez »",
        "Messe du samedi 26 décembre", "Mt 10, 17-22", "En ce temps-là…\n", "https://www.aelf.org/2026-12-26/romain/messe"
    )

    @Test
    fun sharesTheWholeText() {
        assertEquals(
            "Évangile du samedi 26 décembre\n« Ce n’est pas vous qui parlerez » (Mt 10, 17-22)\n\nEn ce temps-là…\n\nTexte : AELF, https://www.aelf.org",
            GospelShare.text(gospel, GospelDays.parse("2026-12-26")!!)
        )
    }

    @Test
    fun recognisesTheGospelOfTheMass() {
        assertEquals("2026-12-26", GospelShare.dateOf(gospel))
        assertNull(GospelShare.dateOf(gospel.copy(title = "Première lecture")))
        assertNull(GospelShare.dateOf(gospel.copy(kind = ItemKind.PASSAGE)))
        assertNull(GospelShare.dateOf(null))
    }

    @Test
    fun takesTimeToRead() {
        assertEquals(8_000L, GospelPage.neededMs("Quelques mots"))
        assertEquals(50_000L, GospelPage.neededMs("mot ".repeat(300)))
        assertEquals(60_000L, GospelPage.neededMs("mot ".repeat(3000)))
    }
}
