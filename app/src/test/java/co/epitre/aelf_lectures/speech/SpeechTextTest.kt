package co.epitre.aelf_lectures.speech

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SpeechTextTest {

    private fun line(id: String, content: String) = "<span class=\"line\" id=\"$id\" tabindex=\"0\">$content</span>"

    @Test
    fun testVerseNumbersAreNotRead() {
        val segments = SpeechText.parse("<p>" + line("a-1", "<span aria-hidden=\"true\" class=\"verse\">17</span>Méfiez-vous des hommes.") + "</p>")
        assertEquals(listOf(SpeechSegment(listOf("a-1"), "Méfiez-vous des hommes.", true)), segments)
    }

    @Test
    fun testLinesOfASentenceAreReadTogether() {
        val segments = SpeechText.parse("<p>" + line("a-1", "Le Seigneur est mon berger,") + line("a-2", "je ne manque de rien.") + line("a-3", "Il me mène vers les eaux.") + "</p>")
        assertEquals(2, segments.size)
        assertEquals(listOf("a-1", "a-2"), segments[0].ids)
        assertEquals("Le Seigneur est mon berger, je ne manque de rien.", segments[0].text)
        assertEquals(false, segments[0].endsParagraph)
        assertEquals(listOf("a-3"), segments[1].ids)
        assertEquals(true, segments[1].endsParagraph)
    }

    @Test
    fun testParagraphsAreNotMerged() {
        val segments = SpeechText.parse("<p>" + line("a-1", "Alléluia") + "</p><p>" + line("a-2", "Amen") + "</p>")
        assertEquals(listOf("Alléluia", "Amen"), segments.map { it.text })
    }

    @Test
    fun testEntitiesAndMarks() {
        assertEquals("L'amour & la paix", SpeechText.plainText("<p>L&#39;amour &amp; la&nbsp;paix *</p>"))
        assertEquals("Rendez grâce au Seigneur", SpeechText.plainText("<p>R/ Rendez grâce au Seigneur</p>"))
    }

    @Test
    fun testLongTextsAreSplit() {
        val text = (1..40).joinToString(" ") { "Voici une phrase assez longue numéro $it." }
        val segments = SpeechText.parse("<p>" + line("a-1", text) + "</p>")
        assertTrue(segments.size > 1)
        assertTrue(segments.all { it.text.length <= 380 && it.ids == listOf("a-1") })
        assertEquals(text, segments.joinToString(" ") { it.text })
        assertEquals(1, segments.count { it.endsParagraph })
    }

    @Test
    fun testNothingToRead() {
        assertTrue(SpeechText.parse("").isEmpty())
        assertTrue(SpeechText.parse("<p> — </p><!-- <p>caché</p> -->").isEmpty())
    }

    @Test
    fun testShorten() {
        assertEquals("Heureux", SpeechText.shorten(" Heureux ", 20))
        assertEquals("Heureux les…", SpeechText.shorten("Heureux les, pauvres de cœur", 14))
        assertEquals("Heur…", SpeechText.shorten("Heureux", 4))
    }

    @Test
    fun testTheVoiceIsNotDisturbedByBrokenHtml() {
        assertEquals(listOf("Amen"), SpeechText.parse("</p></span><p><b>Amen").map { it.text })
    }
}
