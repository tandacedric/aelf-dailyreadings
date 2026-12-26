package co.epitre.aelf_lectures.library

import co.epitre.aelf_lectures.speech.SpeechText
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class LiturgyTest {

    @Test
    fun testWrittenChapters() {
        assertEquals(
            listOf("Chapitre 12, versets 26 à 32", "Chapitre 13, versets 33 à 34"),
            Liturgy.writtenChapters("1 R 12, 26-32 ; 13, 33-34")
        )
        assertEquals(listOf("Chapitre 8, versets 1 à 10"), Liturgy.writtenChapters("Mc 8,\u00A01-10"))
        assertEquals(listOf("Du chapitre 26, verset 14, au chapitre 27, verset 66"), Liturgy.writtenChapters("Mt 26, 14 – 27, 66"))
        assertEquals(emptyList<String>(), Liturgy.writtenChapters(null))
        assertEquals("Lecture du premier livre des Rois", Liturgy.invitation("Lecture du premier livre des Rois", false))
    }

    @Test
    fun testGospelAnnouncement() {
        assertEquals(
            "Écoutons l’Évangile de Jésus Christ selon saint Marc, au chapitre 8, versets 1 à 10.",
            Liturgy.announcement("Évangile de Jésus Christ selon saint Marc", "Mc 8,\u00A01-10", true)
        )
        assertEquals(
            "Écoutons la Passion de notre Seigneur Jésus Christ selon saint Matthieu, du chapitre 26, verset 14, au chapitre 27, verset 66.",
            Liturgy.announcement("Passion de notre Seigneur Jésus Christ selon saint Matthieu", "Mt 26, 14 – 27, 66", true)
        )
        assertEquals(
            "Écoutons le commencement de l’Évangile de Jésus Christ selon saint Jean, au chapitre 1, versets 1 à 18.",
            Liturgy.announcement("Commencement de l’Évangile de Jésus Christ selon saint Jean", "Jn 1, 1-18", true)
        )
    }

    @Test
    fun testReadingAnnouncement() {
        assertEquals(
            "Lecture du livre des Actes des Apôtres, au chapitre 6, versets 8 à 10, puis au chapitre 7, versets 54 à 60.",
            Liturgy.announcement("Lecture du livre des Actes des Apôtres", "Ac 6, 8-10; 7, 54-60", false)
        )
        // Better say less than something wrong
        assertEquals("Lecture du livre de Job.", Liturgy.announcement("Lecture du livre de Job.", null, false))
    }

    // All of these come from real masses
    @Test
    fun testSpokenReferences() {
        val references = mapOf(
            "Jn 3, 16" to "au chapitre 3, verset 16",
            "Lc 14,\u00A01.7-11" to "au chapitre 14, versets 1 et 7 à 11",
            "1 Co 15,\u00A020-26.28" to "au chapitre 15, versets 20 à 26 et 28",
            "Ap 1,\u00A01-4\u00A0; 2,\u00A01-5a" to "au chapitre 1, versets 1 à 4, puis au chapitre 2, versets 1 à 5",
            "Ap 14,\u00A01-3.4b-5" to "au chapitre 14, versets 1 à 3 et 4 à 5",
            "Ap 20,\u00A01-4.11 – 21,\u00A02" to "au chapitre 20, versets 1 à 4, puis du chapitre 20, verset 11, au chapitre 21, verset 2",
            "Mt 9,\u00A035 – 10,\u00A01.5a.6-8" to "du chapitre 9, verset 35, au chapitre 10, verset 1, puis versets 5 et 6 à 8",
            "Ep 4,\u00A032 – 5,\u00A08" to "du chapitre 4, verset 32, au chapitre 5, verset 8",
            "Is 63, 16b-17.19b ; 64, 2b-7" to "au chapitre 63, versets 16 à 17 et 19, puis au chapitre 64, versets 2 à 7",
            "2 Jn 1a.\u00A04-9" to "versets 1 et 4 à 9",
            "3 Jn 5-8" to "versets 5 à 8",
            "Ps 30, 3bc.4b, 6.8a.9b, 17.20cd" to null,
            "Ps 22" to "au chapitre 22",
            "Mt 5" to "au chapitre 5",
            "n’importe quoi" to null,
            "" to null
        )
        references.forEach { (reference, expected) -> assertEquals(expected, Liturgy.spokenReference(reference), reference) }
        assertNull(Liturgy.spokenReference(null))
    }

    @Test
    fun testTheAssemblyAnswers() {
        val html = "<div class=\"content\"><p><span class=\"line line-wrap\" id=\"evangile-28\" tabindex=\"0\">– Acclamons la Parole de Dieu.</span></p></div>"
        val segments = SpeechText.parse(Liturgy.withResponse(html, true))
        assertEquals(listOf("Acclamons la Parole de Dieu.", "Louange à toi, Seigneur Jésus !"), segments.map { it.text })
        assertEquals(listOf(false, true), segments.map { it.isResponse })
        assertEquals(listOf("evangile-28-reponse"), segments.last().ids)
    }

    @Test
    fun testTheAssemblyAnswersToTheOtherReadings() {
        val html = "<p><span class=\"line line-wrap\" id=\"lecture_1-35\" tabindex=\"0\">— Parole du Seigneur.</span></p>"
        assertEquals(listOf("Parole du Seigneur.", "Nous rendons grâce à Dieu."), SpeechText.parse(Liturgy.withResponse(html, false)).map { it.text })
    }

    @Test
    fun testTheGospelAlwaysEndsWithAnAcclamation() {
        val html = "<p><span class=\"line\" id=\"evangile-1\">Jésus pleura.</span></p>"
        val expected = listOf("Jésus pleura.", "Acclamons la Parole de Dieu.", "Louange à toi, Seigneur Jésus !")
        assertEquals(expected, SpeechText.parse(Liturgy.withResponse(html, true)).map { it.text })
        // But a psalm does not
        assertEquals(html, Liturgy.withResponse(html, false))
    }
}
