package co.epitre.aelf_lectures.library

import co.epitre.aelf_lectures.speech.SpeechText
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Test

class ReadingsTest {

    private val item = LibraryItem(
        key = "k", kind = ItemKind.READING, title = "Évangile : « Heureux »", source = "Messe du samedi 26 décembre",
        reference = "Mt 5, 1-12", text = "Voyant les foules,\nJésus gravit la montagne.\n\nAlors <il> ouvrit la bouche & dit", uri = "https://www.aelf.org/2026-12-26/romain/messe"
    )

    @Test
    fun testStoredTextCanBeReadAloud() {
        assertEquals(item.text, SpeechText.plainText(Readings.textToHtml(item.text)))
    }

    @Test
    fun testTrackOfALibraryItem() {
        val track = Readings.track(item)
        assertEquals("Évangile :  Heureux .", track.segments.first().text)
        assertEquals("Voyant les foules, Jésus gravit la montagne.", track.segments[1].text)
        assertEquals("Messe du samedi 26 décembre · Mt 5, 1-12", track.subtitle)
    }

    @Test
    fun testShareText() {
        assertEquals("Évangile : « Heureux » (Mt 5, 1-12)\n\n" + item.text, item.toShareText())
        assertEquals("Mt 5, 1-12\n\nAmen", item.copy(title = "Mt 5, 1-12", text = "Amen").toShareText())
    }

    @Test
    fun testPassagesOfTheSamePageAreDistinct() {
        val first = Readings.passage(item, "Voyant les foules")
        val second = Readings.passage(item, "Alors")
        assertNotEquals(first.key, second.key)
        assertEquals(first.key, Readings.passage(item, "Voyant les foules").key)
        assertEquals(ItemKind.PASSAGE, first.kind)
    }

    @Test
    fun testBiblePassage() {
        val passage = Readings.passage("Mt", "5", "Heureux les doux", 5, 7)
        assertEquals("Mt 5, 5-7", passage.reference)
        assertEquals("https://www.aelf.org/bible/Mt/5?reference=5,5-7", passage.uri)
        assertEquals("Mt 5, 5", Readings.passage("Mt", "5", "Heureux", 5, 5).reference)
        assertEquals("Mt 5", Readings.passage("Mt", "5", "Heureux", 0, 0).reference)
        assertEquals("Psaume 22", Readings.passage("Ps", "22", "Le Seigneur", 1, 1).source)
    }
}
