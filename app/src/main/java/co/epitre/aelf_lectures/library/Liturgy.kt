package co.epitre.aelf_lectures.library

/**
 * What is said around the readings during the mass, but is not always in the texts: the full
 * announcement, and the response of the assembly.
 */
object Liturgy {
    /** Suffix of the id of the lines said by the assembly */
    private const val RESPONSE_SUFFIX = "-reponse"
    private const val GOSPEL_RESPONSE = "Louange à toi, Seigneur Jésus !"
    private const val READING_RESPONSE = "Nous rendons grâce à Dieu."

    private val CLOSING_LINE = Regex(
        "<span class=\"line[^\"]*\" id=\"([^\"]+)\"[^>]*>\\s*[–—-]?\\s*(Acclamons la Parole de Dieu|Parole du Seigneur)\\s*\\.?\\s*</span>",
        RegexOption.IGNORE_CASE
    )

    private val GOSPEL = Regex("^(?:Évangile|Passion|Commencement|Conclusion|Début|Fin)\\b.*", RegexOption.IGNORE_CASE)

    fun isResponse(lineId: String): Boolean = lineId.endsWith(RESPONSE_SUFFIX)

    /** Adds the response of the assembly to a reading of the mass. */
    fun withResponse(html: String, isGospel: Boolean): String {
        val closing = CLOSING_LINE.findAll(html).lastOrNull()
        if (closing != null) {
            val isAcclamation = closing.groupValues[2].startsWith("Acclamons", ignoreCase = true)
            val response = if (isAcclamation) GOSPEL_RESPONSE else READING_RESPONSE
            return html.replaceRange(closing.range, closing.value + responseLine(closing.groupValues[1], response))
        }
        if (!isGospel) {
            return html
        }
        val end = "<span class=\"line line-wrap\" id=\"evangile-fin\" tabindex=\"0\">– Acclamons la Parole de Dieu.</span>"
        return html + "<p>" + end + responseLine("evangile-fin", GOSPEL_RESPONSE) + "</p>"
    }

    private fun responseLine(id: String, text: String) =
        "<span class=\"line line-wrap response\" id=\"$id$RESPONSE_SUFFIX\" tabindex=\"0\">$text</span>"

    /**
     * Announcement of a reading, as said by the reader.
     *
     * Ex: "Évangile de Jésus Christ selon saint Marc" and "Mc 8, 1-10" -->
     *     "Écoutons l’Évangile de Jésus Christ selon saint Marc, au chapitre 8, versets 1 à 10."
     */
    fun announcement(introduction: String, reference: String?, isGospel: Boolean): String =
        listOfNotNull(invitation(introduction, isGospel), spokenReference(reference)).joinToString(", ") + "."

    /** Ex: "Évangile de Jésus Christ selon saint Marc" --> "Écoutons l’Évangile de Jésus Christ selon saint Marc" */
    fun invitation(introduction: String, isGospel: Boolean): String {
        val clean = introduction.trim().trimEnd('.', ' ')
        return if (isGospel && GOSPEL.matches(clean)) {
            val article = when (clean.first().uppercaseChar()) {
                'É' -> "l’"
                'P', 'C', 'F' -> if (clean.startsWith("Commencement", ignoreCase = true)) "le " else "la "
                else -> "le "
            }
            // Only the Gospel and the Passion are proper names
            val name = if (article == "l’" || clean.startsWith("Passion")) clean else clean.replaceFirstChar { it.lowercase() }
            "Écoutons $article$name"
        } else {
            clean
        }
    }

    private val SPACES = Regex("[\\s\\u00A0\\u202F]+")
    private val BOOK = Regex("^(?:cf\\.?\\s*)?(?:\\d\\s?)?\\p{L}+\\.?\\s+", RegexOption.IGNORE_CASE)
    private val ACROSS_CHAPTERS = Regex("^(\\d+)\\s*,\\s*(?:(.+)\\.)?\\s*(\\d+)\\p{L}*\\s*[–—-]\\s*(\\d+)\\s*,\\s*(\\d+)\\p{L}*(?:\\s*\\.(.+))?$")
    private val CHAPTER = Regex("^(\\d+)\\p{L}?\\s*,\\s*(.+)$")
    private val RANGE = Regex("^(\\d+)\\p{L}*(?:\\s*[–—-]\\s*(\\d+)\\p{L}*)?$")

    /**
     * Reference as said aloud, without the name of the book. Null when it is not understood: saying
     * nothing is better than something wrong.
     */
    fun spokenReference(reference: String?): String? = spokenChapters(reference)?.joinToString(", puis ")

    /** Same as above, chapter by chapter, to display it. Ex: "Chapitre 12, versets 26 à 32" */
    fun writtenChapters(reference: String?): List<String> =
        spokenChapters(reference).orEmpty().map { it.removePrefix("au ").replaceFirstChar(Char::uppercase) }

    private fun spokenChapters(reference: String?): List<String>? {
        // Most of the spaces are non breaking ones
        val text = reference?.replace(SPACES, " ")?.trim().orEmpty()
        val numbers = text.replaceFirst(BOOK, "")
        if (numbers.isEmpty() || numbers == text) {
            return null
        }
        return numbers.split(';')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { spokenChapter(it) ?: return null }
    }

    private fun spokenChapter(text: String): String? {
        ACROSS_CHAPTERS.matchEntire(text)?.destructured?.let { (firstChapter, before, firstVerse, lastChapter, lastVerse, after) ->
            val across = "du chapitre $firstChapter, verset $firstVerse, au chapitre $lastChapter, verset $lastVerse"
            return listOfNotNull(
                if (before.isEmpty()) null else "au chapitre $firstChapter, " + (spokenVerses(before) ?: return null),
                across,
                if (after.isEmpty()) null else spokenVerses(after) ?: return null
            ).joinToString(", puis ")
        }
        CHAPTER.matchEntire(text)?.destructured?.let { (chapter, verses) ->
            return spokenVerses(verses)?.let { "au chapitre $chapter, $it" }
        }
        // Some books only have one chapter: "Phm 7-20". A lone number is a chapter: "Ps 22".
        return if (text.all { it.isDigit() }) "au chapitre $text" else spokenVerses(text)
    }

    private fun spokenVerses(text: String): String? {
        // The letters are parts of a verse: "6.8a.9b" --> 6, 8 and 9
        val ranges = text.split('.')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { RANGE.matchEntire(it)?.destructured ?: return null }
            .map { (first, last) -> if (last.isEmpty() || last == first) first else "$first à $last" }
            .distinct()
        return when {
            ranges.isEmpty() -> null
            ranges.size == 1 && ranges[0].all { it.isDigit() } -> "verset ${ranges[0]}"
            ranges.size == 1 -> "versets ${ranges[0]}"
            else -> "versets " + ranges.dropLast(1).joinToString(", ") + " et " + ranges.last()
        }
    }
}
