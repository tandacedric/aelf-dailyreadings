package co.epitre.aelf_lectures.speech

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class WordTimingTest {
    private val text = "En ces jours-là, l’Esprit du Seigneur s'empara de David."

    @Test
    fun testWords() {
        val words = WordTiming().words(text)
        assertEquals(
            listOf("En", "ces", "jours-là", "l’Esprit", "du", "Seigneur", "s'empara", "de", "David"),
            words.map { text.substring(it.start, it.end) }
        )
        assertEquals(0, words.first().delayMs)
        assertEquals(words.map { it.delayMs }.sorted().distinct(), words.map { it.delayMs })
    }

    @Test
    fun testLearnsTheSpeedOfTheVoice() {
        val timing = WordTiming()
        val before = timing.words(text).last().delayMs
        timing.learn(text, 8000)
        val slow = timing.words(text).last().delayMs
        assertTrue(slow > before)
        assertTrue(slow in 5000..8000)

        timing.forget(1f)
        assertEquals(before, timing.words(text).last().delayMs)
        timing.forget(2f)
        assertEquals(before / 2.0, timing.words(text).last().delayMs.toDouble(), 2.0)
    }

    @Test
    fun testIgnoresWhatIsNotReliable() {
        val timing = WordTiming()
        val before = timing.words(text)
        timing.learn("Amen.", 400)
        timing.learn(text, 0)
        timing.learn(text, 90_000)
        assertEquals(before, timing.words(text))
    }
}
