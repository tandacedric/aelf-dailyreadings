package co.epitre.aelf_lectures.notes

/**
 * What was dictated, ready to be written. The voice service already writes most of the punctuation:
 * only what it may leave as words is replaced. "Point" alone is left untouched, it is also a word.
 */
object DictatedText {
    private const val THIN_SPACE = "\u202F"

    private val COMMANDS = listOf(
        command("[\\s,.]*", "point,? à la ligne", "[.,]?\\s*") to ".\n",
        command("[\\s,]*", "à la ligne|nouvelle ligne|nouveau paragraphe", "[.,]?\\s*") to "\n",
        command("\\s*", "point d['’]interrogation", "[.?]?") to "$THIN_SPACE?",
        command("\\s*", "point d['’]exclamation", "[.!]?") to "$THIN_SPACE!",
        command("\\s*", "point[- ]virgule", "") to "$THIN_SPACE;",
        command("", "ouvrez les guillemets", "\\s*") to "«$THIN_SPACE",
        command("\\s*", "fermez les guillemets", "") to "$THIN_SPACE»",
        // But not in "3 virgule 5"
        command("(?<!\\d)\\s+", "virgule", "(?!\\s*\\d)") to ","
    )
    private val SENTENCE_START = Regex("(\\n|[.!?]\\s+)(\\p{Ll})")

    // "\b" does not know about the accents on every version
    private fun command(before: String, words: String, after: String) =
        Regex("$before(?<![\\p{L}\\p{N}])(?:$words)(?![\\p{L}\\p{N}])$after", RegexOption.IGNORE_CASE)

    fun clean(dictated: String): String {
        val text = COMMANDS.fold(dictated.trim(' ')) { text, (command, replacement) -> command.replace(text, Regex.escapeReplacement(replacement)) }
        return SENTENCE_START.replace(text) { it.groupValues[1] + it.groupValues[2].uppercase() }
    }
}
