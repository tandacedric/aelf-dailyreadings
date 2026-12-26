package co.epitre.aelf_lectures.speech

/**
 * Guesses when each word is said, for the voices which do not tell (and Android 7, where none does).
 *
 * The time of a word depends on its length and on the pauses of the punctuation. The speed of the
 * voice is measured on the sentences it already said.
 */
class WordTiming {
    data class Word(val start: Int, val end: Int, val delayMs: Long)

    private var msPerUnit = DEFAULT_MS_PER_UNIT
    private var isMeasured = false

    /** Learn from a sentence which was just said, at the normal rate or not */
    fun learn(text: String, durationMs: Long) {
        val measured = durationMs.toFloat() / weight(text).coerceAtLeast(1f)
        // Too short, paused or skipped
        if (text.length < MIN_LEARNING_LENGTH || measured !in MIN_MS_PER_UNIT..MAX_MS_PER_UNIT) {
            return
        }
        msPerUnit = if (isMeasured) (msPerUnit + measured) / 2 else measured
        isMeasured = true
    }

    /** The voice or its rate changed */
    fun forget(rate: Float) {
        msPerUnit = DEFAULT_MS_PER_UNIT / rate
        isMeasured = false
    }

    fun words(text: String): List<Word> = WORD.findAll(text).map {
        Word(it.range.first, it.range.last + 1, (weight(text.substring(0, it.range.first)) * msPerUnit).toLong())
    }.toList()

    private fun weight(text: String): Float = text.fold(0f) { total, char ->
        total + when {
            char.isDigit() -> 4f // "26" is much longer to say than to write
            char.isLetter() -> 1f
            char in ",;:" -> 4f
            char in ".!?…" -> 7f
            char == ' ' -> 0.5f
            else -> 0f
        }
    }

    private companion object {
        const val DEFAULT_MS_PER_UNIT = 62f
        const val MIN_MS_PER_UNIT = 20f
        const val MAX_MS_PER_UNIT = 200f
        const val MIN_LEARNING_LENGTH = 25
        val WORD = Regex("[\\p{L}\\p{N}]+(?:[’'-][\\p{L}\\p{N}]+)*")
    }
}
