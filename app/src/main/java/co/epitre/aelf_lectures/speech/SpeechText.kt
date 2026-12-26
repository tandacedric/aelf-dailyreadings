package co.epitre.aelf_lectures.speech

import co.epitre.aelf_lectures.library.Liturgy

/**
 * A piece of text to say in one breath, along with the id of the lines it covers in the page. This
 * is what allows following the voice in the text.
 */
data class SpeechSegment(
    val ids: List<String>,
    val text: String,
    val endsParagraph: Boolean = false
) {
    /** Said by the assembly rather than by the reader */
    val isResponse: Boolean get() = ids.any(Liturgy::isResponse)
}

/**
 * Turns the HTML of the readings, the offices and the Bible into something that sounds natural.
 *
 * The verse numbers, the "R/" and other marks meant for the eyes are already flagged with
 * "aria-hidden" for the screen readers: they are not read here either.
 */
object SpeechText {
    private const val MAX_MERGED_LENGTH = 200
    private const val MAX_SEGMENT_LENGTH = 380

    private val TAG = Regex("<(/?)([a-zA-Z0-9]+)([^>]*)>|<!--.*?-->", RegexOption.DOT_MATCHES_ALL)
    private val ATTRIBUTE_ID = Regex("\\bid\\s*=\\s*\"([^\"]*)\"")
    private val ATTRIBUTE_CLASS = Regex("\\bclass\\s*=\\s*\"([^\"]*)\"")
    private val ATTRIBUTE_HIDDEN = Regex("aria-hidden\\s*=\\s*\"true\"")
    private val SPACES = Regex("[\\s\\u00A0\\u202F]+")
    private val MARKS = Regex("[*+†\\[\\]]")
    private val RESPONSE_MARK = Regex("(^|\\s)[RV]\\s?/\\s*")
    private val SENTENCE_END = Regex("[.!?…;:][\\s»”\")]*$")
    private val SENTENCE_BREAK = Regex("(?<=[.!?…;:»])\\s+")
    private val ENTITY = Regex("&(#x?[0-9a-fA-F]+|[a-zA-Z]+);")

    private val VOID_TAGS = setOf("br", "img", "hr", "input", "meta", "link")
    private val BLOCK_TAGS = setOf("p", "div", "blockquote", "h1", "h2", "h3", "h4", "ul", "ol", "li")
    private val HIDDEN_TAGS = setOf("script", "style", "small")

    private class Element(val name: String, val hidden: Boolean, val isLine: Boolean)

    private class Line(val id: String?, val text: String, var endsParagraph: Boolean = false)

    /** Text ready to be said, sentence by sentence. */
    @JvmStatic
    fun parse(html: String): List<SpeechSegment> {
        val segments = mutableListOf<SpeechSegment>()
        val ids = mutableListOf<String>()
        val text = StringBuilder()

        fun flush(endsParagraph: Boolean) {
            if (text.any { it.isLetterOrDigit() }) {
                // Dialogs and responses start with a dash: only for the eyes
                val chunks = split(text.toString().trimStart('–', '—', '-', ' '))
                chunks.forEachIndexed { index, chunk ->
                    segments.add(SpeechSegment(ids.toList(), chunk, endsParagraph && index == chunks.lastIndex))
                }
            }
            ids.clear()
            text.setLength(0)
        }

        for (line in lines(html)) {
            line.id?.let { ids.add(it) }
            if (text.isNotEmpty()) {
                text.append(' ')
            }
            text.append(line.text)
            if (line.endsParagraph) {
                flush(true)
            } else if (SENTENCE_END.containsMatchIn(text) || text.length > MAX_MERGED_LENGTH) {
                flush(false)
            }
        }
        flush(true)

        return segments
    }

    /** Text ready to be displayed or stored, without the verse numbers. */
    @JvmStatic
    fun plainText(html: String): String {
        val text = StringBuilder()
        for (line in lines(html)) {
            text.append(line.text)
            text.append(if (line.endsParagraph) "\n\n" else "\n")
        }
        return text.toString().trim()
    }

    /** First words of the reading itself, skipping its introduction and acclamation. */
    @JvmStatic
    fun excerpt(html: String, maxLength: Int = 280): String {
        val content = html.substringAfter("<div class=\"content\">", html)
        val text = lines(content).joinToString(" ") { it.text }
        return shorten(text, maxLength)
    }

    @JvmStatic
    fun shorten(text: String, maxLength: Int): String {
        val clean = text.replace(SPACES, " ").trim()
        if (clean.length <= maxLength) {
            return clean
        }
        val cut = clean.lastIndexOf(' ', maxLength).takeIf { it > 0 } ?: maxLength
        return clean.substring(0, cut).trimEnd(' ', ',', ';', ':', '.') + "…"
    }

    private fun lines(html: String): List<Line> {
        val lines = mutableListOf<Line>()
        val stack = ArrayDeque<Element>()
        val buffer = StringBuilder()
        var currentId: String? = null
        var position = 0

        fun flushLine() {
            val text = clean(decodeEntities(buffer.toString()))
            buffer.setLength(0)
            if (text.any { it.isLetterOrDigit() }) {
                lines.add(Line(currentId, text))
            }
            currentId = null
        }

        fun endParagraph() {
            flushLine()
            lines.lastOrNull()?.endsParagraph = true
        }

        fun append(text: String) {
            if (stack.none { it.hidden }) {
                buffer.append(text)
            }
        }

        for (match in TAG.findAll(html)) {
            append(html.substring(position, match.range.first))
            position = match.range.last + 1

            val name = match.groupValues[2].lowercase()
            val attributes = match.groupValues[3]
            val isClosing = match.groupValues[1] == "/"

            if (name.isEmpty()) {
                continue // comment
            } else if (name in VOID_TAGS) {
                append(" ")
            } else if (isClosing) {
                val index = stack.indexOfLast { it.name == name }
                if (index >= 0) {
                    val closesLine = stack[index].isLine
                    while (stack.size > index) {
                        stack.removeLast()
                    }
                    if (closesLine) {
                        flushLine()
                    }
                }
                if (name in BLOCK_TAGS) {
                    endParagraph()
                }
            } else {
                if (name in BLOCK_TAGS) {
                    endParagraph()
                }
                val classes = ATTRIBUTE_CLASS.find(attributes)?.groupValues?.get(1)?.split(' ').orEmpty()
                val isLine = "line" in classes
                if (isLine) {
                    flushLine()
                    currentId = ATTRIBUTE_ID.find(attributes)?.groupValues?.get(1)
                }
                if (!attributes.trimEnd().endsWith("/")) {
                    val hidden = name in HIDDEN_TAGS || "verse" in classes || ATTRIBUTE_HIDDEN.containsMatchIn(attributes)
                    stack.addLast(Element(name, hidden, isLine))
                }
            }
        }
        append(html.substring(position))
        endParagraph()

        return lines
    }

    private fun clean(text: String): String = text
        .replace(MARKS, "")
        .replace(RESPONSE_MARK, " ")
        .replace(SPACES, " ")
        .trim()

    private fun split(text: String): List<String> {
        if (text.length <= MAX_SEGMENT_LENGTH) {
            return listOf(text)
        }
        val chunks = mutableListOf<String>()
        val current = StringBuilder()
        for (sentence in text.split(SENTENCE_BREAK)) {
            if (current.isNotEmpty() && current.length + sentence.length > MAX_SEGMENT_LENGTH) {
                chunks.add(current.toString())
                current.setLength(0)
            }
            if (current.isNotEmpty()) {
                current.append(' ')
            }
            current.append(sentence)
        }
        chunks.add(current.toString())
        return chunks
    }

    private fun decodeEntities(text: String): String {
        if ('&' !in text) {
            return text
        }
        return ENTITY.replace(text) { match ->
            val entity = match.groupValues[1]
            when {
                entity.startsWith("#x") || entity.startsWith("#X") -> codePoint(entity.substring(2), 16)
                entity.startsWith("#") -> codePoint(entity.substring(1), 10)
                else -> when (entity) {
                    "nbsp" -> " "
                    "amp" -> "&"
                    "lt" -> "<"
                    "gt" -> ">"
                    "quot" -> "\""
                    "apos", "rsquo", "lsquo" -> "’"
                    "laquo" -> "«"
                    "raquo" -> "»"
                    "hellip" -> "…"
                    "mdash", "ndash" -> "—"
                    else -> null
                }
            } ?: match.value
        }
    }

    private fun codePoint(digits: String, radix: Int): String? {
        val code = digits.toIntOrNull(radix) ?: return null
        return if (Character.isValidCodePoint(code)) String(Character.toChars(code)) else null
    }
}
