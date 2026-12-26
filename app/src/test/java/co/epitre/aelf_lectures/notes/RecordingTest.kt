package co.epitre.aelf_lectures.notes

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class RecordingTest {
    private val recording = Recording("1.m4a", 65_400, listOf(0, 50, 100), 1)

    @Test
    fun testJson() {
        val recordings = listOf(recording, recording.copy(fileName = "2.m4a", peaks = emptyList()))
        assertEquals(recordings, Recording.fromJson(Recording.toJson(recordings)))
        assertNull(Recording.toJson(emptyList()))
        assertEquals(emptyList<Recording>(), Recording.fromJson(null))
        assertEquals(emptyList<Recording>(), Recording.fromJson("not json"))
    }

    @Test
    fun testDuration() {
        assertEquals("1:05", recording.durationLabel)
        assertEquals("0:00", Recording.formatDuration(0))
        assertEquals("12:00", Recording.formatDuration(719_600))
    }

    @Test
    fun testPeaks() {
        assertEquals(emptyList<Int>(), Recording.toPeaks(emptyList()))
        for (size in listOf(1, 10, Recording.PEAKS, 1000)) {
            val peaks = Recording.toPeaks(List(size) { it % 40 })
            assertEquals(Recording.PEAKS, peaks.size)
            assertTrue(peaks.all { it in 0..100 })
        }
        // Silence is not amplified
        assertEquals(0, Recording.toPeaks(List(100) { 0 }).max())
        assertTrue(Recording.toPeaks(List(100) { 1 }).max() < 10)
    }

    @Test
    fun testVoiceNoteIsNotBlank() {
        val note = Note(1, NoteKind.FREE, "", "")
        assertTrue(note.isBlank)
        assertFalse(note.copy(recordings = listOf(recording)).isBlank)
        assertEquals("Note audio", note.copy(recordings = listOf(recording)).title)
    }
}
