package co.epitre.aelf_lectures.highlights

import co.epitre.aelf_lectures.bible.data.bookmark.BibleBookmark
import co.epitre.aelf_lectures.bible.data.bookmark.BibleBookmarkColor
import co.epitre.aelf_lectures.bible.data.bookmark.BibleBookmarkRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class HighlightsTest {
    private fun inBible(book: String, chapter: String, first: Int, last: Int, text: String = "Texte", note: String = "", createdAt: Long = 0) = BibleBookmark(
        id = "$book-$chapter-$first", bookRef = book, chapterRef = chapter, startVerse = first, startOffset = 0, endVerse = last, endOffset = 5,
        exact = text, note = note, createdAt = createdAt
    )

    private fun inMass(text: String = "Texte", note: String = "", createdAt: Long = 0) = BibleBookmark(
        id = "mass-$createdAt", bookRef = "", chapterRef = "2026-12-26/messe#messe1_lecture3", startVerse = 4, startOffset = 0, endVerse = 5, endOffset = 5,
        exact = text, note = note, createdAt = createdAt,
        sourceTitle = "« Ce n’est pas vous qui parlerez »", source = "Messe du samedi 26 décembre", sourceReference = "Mt 10, 17-22",
        sourceUri = "https://www.aelf.org/2026-12-26/romain/messe#messe1_lecture3"
    )

    @Test
    fun referenceInTheBible() {
        assertEquals("Mt 5, 28", inBible("Mt", "5", 28, 28).reference)
        assertEquals("Mt 5, 3-12", inBible("Mt", "5", 3, 12).reference)
        // Verses without any number, before the first one
        assertEquals("Mt 5, 1-3", inBible("Mt", "5", 0, 3).reference)
        assertEquals("Si 0", inBible("Si", "0", 0, 0).reference)
    }

    @Test
    fun referenceInTheMass() {
        // The numbers are the ones of the lines in the page: never show them
        assertEquals("Mt 10, 17-22", inMass().reference)
        assertFalse(inMass().isFromBible)
        assertTrue(inBible("Mt", "5", 28, 28).isFromBible)
    }

    @Test
    fun shareWithTheQuestions() {
        val text = highlightsToText(
            "À demander",
            listOf(
                inMass("Vous serez détestés de tous\n à cause de mon nom", "Pourquoi tous ?"),
                inBible("Mt", "5", 28, 28, "Eh bien ! moi, je vous dis").copy(title = "La Loi")
            )
        )
        assertEquals(
            """
            À demander

            « Vous serez détestés de tous à cause de mon nom »
            Mt 10, 17-22 · Messe du samedi 26 décembre
            → Pourquoi tous ?

            La Loi
            « Eh bien ! moi, je vous dis »
            Mt 5, 28
            """.trimIndent(),
            text
        )
    }

    @Test
    fun theMassComesAfterTheBible() {
        val mass1 = inMass(createdAt = 1)
        val mass2 = inMass(createdAt = 2)
        val matthew = inBible("Mt", "5", 28, 28)
        val genesis = inBible("Gn", "1", 1, 1)
        val sorted = listOf(mass1, matthew, mass2, genesis).sortedWith(BibleBookmarkRepository.BIBLE_ORDER_COMPARATOR)
        assertEquals(listOf(genesis, matthew), sorted.take(2))
        assertEquals(setOf(mass1, mass2), sorted.drop(2).toSet())
    }

    @Test
    fun everyColorHasItsOwnMeaning() {
        assertEquals(BibleBookmarkColor.ALL.size, BibleBookmarkColor.ALL.map { it.meaning }.distinct().size)
        assertTrue(BibleBookmarkColor.ALL.none { it.meaning.isBlank() })
    }
}
