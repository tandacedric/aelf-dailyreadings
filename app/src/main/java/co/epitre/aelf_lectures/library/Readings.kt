package co.epitre.aelf_lectures.library

import android.content.Context
import android.text.TextUtils
import androidx.preference.PreferenceManager
import co.epitre.aelf_lectures.bible.data.bible.BibleBookList
import co.epitre.aelf_lectures.bible.data.bible.BibleController
import co.epitre.aelf_lectures.lectures.SectionLecturesFragment
import co.epitre.aelf_lectures.lectures.data.AelfDate
import co.epitre.aelf_lectures.lectures.data.OfficeTypes
import co.epitre.aelf_lectures.lectures.data.office.Lecture
import co.epitre.aelf_lectures.lectures.data.office.Office
import co.epitre.aelf_lectures.settings.SettingsActivity
import co.epitre.aelf_lectures.speech.SpeechSegment
import co.epitre.aelf_lectures.speech.SpeechText
import co.epitre.aelf_lectures.speech.SpeechTrack

/**
 * Describes the texts of the application the same way wherever they come from, so that all of them
 * can be listened to, kept and shared.
 */
object Readings {
    private val QUOTES = Regex("[«»]")

    //
    // Mass and offices
    //

    @JvmStatic
    fun key(what: OfficeTypes, date: AelfDate, lecture: Lecture, variant: Int): String {
        val key = "${date.toIsoString()}/${what.urlName()}#${lecture.key}"
        return if (variant > 0) "$key|v$variant" else key
    }

    /** "Evangile" --> "Évangile" */
    @JvmStatic
    fun shortTitle(lecture: Lecture): String = lecture.shortTitle.orEmpty().trim().replace("Evangile", "Évangile")

    /** Title of the text itself, without its type. Ex: "« Heureux les pauvres de cœur »" */
    @JvmStatic
    fun longTitle(lecture: Lecture): String? {
        val title = lecture.title?.trim() ?: return null
        val short = lecture.shortTitle.orEmpty().trim()
        val long = title.removePrefix(short).trimStart(' ', '\u00A0', ':').trim()
        return long.takeIf { it.isNotEmpty() && it != lecture.reference }
    }

    @JvmStatic
    fun isGospel(lecture: Lecture): Boolean = shortTitle(lecture) == "Évangile"

    @JvmStatic
    fun source(what: OfficeTypes, date: AelfDate): String = "${what.actionBarName()} ${datePhrase(date)}"

    private fun datePhrase(date: AelfDate): String =
        "du " + java.text.SimpleDateFormat("EEEE d MMMM", java.util.Locale.FRANCE).format(date.time)

    fun region(context: Context): String = PreferenceManager.getDefaultSharedPreferences(context)
        .getString(SettingsActivity.KEY_PREF_REGION, "romain") ?: "romain"

    @JvmStatic
    fun item(context: Context, what: OfficeTypes, date: AelfDate, lecture: Lecture, variant: Int): LibraryItem {
        val long = longTitle(lecture)
        val short = shortTitle(lecture)
        return LibraryItem(
            key = key(what, date, lecture, variant),
            kind = ItemKind.READING,
            title = if (long == null) short else "$short : $long",
            source = source(what, date),
            reference = lecture.reference,
            text = SpeechText.plainText(body(what, lecture)),
            uri = SectionLecturesFragment.buildUri(what, date, region(context), lecture.key).toString()
        )
    }

    @JvmStatic
    fun track(context: Context, what: OfficeTypes, date: AelfDate, lecture: Lecture, variant: Int): SpeechTrack {
        val short = shortTitle(lecture)
        val long = longTitle(lecture)
        val text = SpeechText.parse(body(what, lecture))
        return SpeechTrack(
            key = key(what, date, lecture, variant),
            title = long ?: short,
            subtitle = listOfNotNull(short.takeIf { it != long }, what.actionBarName()).joinToString(" · "),
            uri = SectionLecturesFragment.buildUri(what, date, region(context), lecture.key).toString(),
            segments = titleSegments(what, lecture) + (if (what == OfficeTypes.MESSE) announced(text, lecture) else text),
            gospelDate = date.toIsoString().takeIf { what == OfficeTypes.MESSE && isGospel(lecture) }
        )
    }

    // The Gospel starts with its title, the other texts with their type: it helps finding one's way
    // when listening to the whole mass or office.
    private fun titleSegments(what: OfficeTypes, lecture: Lecture): List<SpeechSegment> {
        val short = shortTitle(lecture)
        val long = longTitle(lecture)?.replace(QUOTES, "")?.trim()?.trimEnd('.')
        val type = when {
            what == OfficeTypes.MESSE && isGospel(lecture) && long != null -> null
            what == OfficeTypes.MESSE && lecture.reference.orEmpty().startsWith("Ps ") ->
                "Psaume " + lecture.reference.orEmpty().removePrefix("Ps ").takeWhile { it.isDigit() }
            else -> short
        }
        val title = long?.takeIf { it != type && it != short }
        // Without any other title, the type is the title of the page
        return listOfNotNull(type?.to(if (title == null) TITLE_ID else TYPE_ID), title?.to(TITLE_ID))
            .map { (text, id) -> SpeechSegment(listOf(id), if (text.last() in "!?…") text else "$text.", true) }
    }

    // "Lecture du livre..." is said along with the chapter and the verses
    private fun announced(segments: List<SpeechSegment>, lecture: Lecture): List<SpeechSegment> {
        val first = segments.firstOrNull() ?: return segments
        val isAnnouncement = lecture.toHtml().substringBefore("<div class=\"content\">").substringBefore("<blockquote").contains(first.ids.firstOrNull() ?: return segments)
        if (!isAnnouncement) {
            return segments
        }
        val announcement = Liturgy.announcement(first.text, lecture.reference, isGospel(lecture))
        return listOf(first.copy(text = announcement, endsParagraph = true)) + segments.drop(1)
    }

    /** All the texts of an office, in order, with the selected variants. */
    @JvmStatic
    fun tracks(context: Context, what: OfficeTypes, date: AelfDate, office: Office, variantOf: (Int) -> Int): List<SpeechTrack> =
        office.lectures.mapIndexedNotNull { position, variants ->
            val variant = variantOf(position)
            val lecture = variants.get(variant)
            if (lecture.key == null || lecture.key == "navigation" || lecture.key == "error") {
                null
            } else {
                track(context, what, date, lecture, variant)
            }
        }

    /**
     * Page of a reading, in the order it is said: its type, its title, where it comes from and its
     * text.
     */
    @JvmStatic
    fun pageHtml(what: OfficeTypes, lecture: Lecture): String {
        val title = shortTitle(lecture)
        if (title.isEmpty() || !lecture.toHtml().startsWith("<h3")) {
            return withResponse(what, lecture, lecture.toHtml())
        }
        val long = longTitle(lecture)?.takeIf { it != title }
        val reference = lecture.reference.orEmpty()
        val isPsalm = reference.startsWith("Ps ") || title.startsWith("Psaume")
        return buildString {
            append(if (what == OfficeTypes.MESSE) "<div class=\"mass\">" else "<div>")
            if (long != null || reference.isNotEmpty()) {
                append("<p class=\"kicker\">")
                append("<span id=\"$TYPE_ID\">").append(if (long == null) "" else TextUtils.htmlEncode(title)).append("</span>")
                if (reference.isNotEmpty()) {
                    append("<small><i>— ").append(TextUtils.htmlEncode(reference)).append("</i></small>")
                }
                append("</p>")
            }
            append("<h3 role=\"paragraph\" id=\"$TITLE_ID\">").append(TextUtils.htmlEncode(long ?: title)).append("</h3>")

            var body = body(what, lecture)
            if (what == OfficeTypes.MESSE && !isPsalm) {
                // The verses of the psalms are indented on purpose, the other texts are not
                body = body.replace(LINE_INDENT, "$1")
                INTRODUCTION.find(body)?.let {
                    body = body.replaceRange(it.range, sourceHtml(it.groupValues[1], it.groupValues[2], lecture))
                }
            }
            append(body)
            append("</div>")
        }
    }

    private const val TYPE_ID = "reading-type"
    const val TITLE_ID = "reading-title"
    private val LINE_INDENT = Regex("(<span class=\"line[^>]*>)[\\s\\u00A0]+")
    private val INTRODUCTION = Regex("<p>\\s*<span class=\"line[^>]*id=\"([^\"]+)\"[^>]*>\\s*<b><i>(.*?)</i></b>\\s*</span>\\s*</p>", RegexOption.DOT_MATCHES_ALL)

    // Keeps the id of the line, to follow the voice
    private fun sourceHtml(id: String, introduction: String, lecture: Lecture): String = buildString {
        append("<p class=\"source line\" id=\"$id\" tabindex=\"0\">")
        append("<span class=\"book\">").append(Liturgy.invitation(introduction, isGospel(lecture))).append("</span> ")
        Liturgy.writtenChapters(lecture.reference).forEach { append("<span class=\"verses\">").append(it).append("</span> ") }
        append("</p>")
    }

    /** A few lines selected in a reading */
    @JvmStatic
    fun passage(reading: LibraryItem, text: String): LibraryItem = reading.copy(
        key = LibraryItem.passageKey(reading.uri, text),
        kind = ItemKind.PASSAGE,
        text = text,
        isFavorite = false,
        isToRead = false,
        doneAt = null,
        createdAt = System.currentTimeMillis()
    )

    /** A few lines selected in the Bible. The verses are 0 when unknown. */
    @JvmStatic
    fun passage(bookRef: String, chapterRef: String, text: String, first: Int, last: Int): LibraryItem {
        val verses = if (first == last) "$first" else "$first-$last"
        val reference = if (first > 0) "$bookRef $chapterRef, $verses" else "$bookRef $chapterRef"
        val uri = chapterUri(bookRef, chapterRef) + if (first > 0) "?reference=$chapterRef,$verses" else ""
        return LibraryItem(
            key = LibraryItem.passageKey(uri, text),
            kind = ItemKind.PASSAGE,
            title = reference,
            source = chapterTitle(bookRef, chapterRef),
            reference = reference,
            text = text,
            uri = uri
        )
    }

    // The title is announced and stored separately
    private fun body(what: OfficeTypes, lecture: Lecture): String =
        withResponse(what, lecture, lecture.toHtml().replaceFirst(Regex("^<h3.*?</h3>", RegexOption.DOT_MATCHES_ALL), ""))

    private fun withResponse(what: OfficeTypes, lecture: Lecture, html: String): String =
        if (what == OfficeTypes.MESSE) Liturgy.withResponse(html, isGospel(lecture)) else html

    //
    // Bible. The texts are loaded from the database: call from a background thread.
    //

    @JvmStatic
    fun chapterKey(bookRef: String, chapterRef: String): String = "bible/$bookRef/$chapterRef"

    fun chapterUri(bookRef: String, chapterRef: String): String = "https://www.aelf.org/bible/$bookRef/$chapterRef"

    /** Ex: "Matthieu, chapitre 5", "Psaume 22" */
    fun chapterTitle(bookRef: String, chapterRef: String): String {
        if (bookRef == "Ps") {
            return "Psaume $chapterRef"
        }
        val entry = BibleBookList.getInstance().findBookEntry(bookRef)
        val name = entry?.shortBookName ?: entry?.bookName ?: bookRef
        val chapter = entry?.chapters?.firstOrNull { it.chapterRef == chapterRef }?.chapterName ?: "Chapitre $chapterRef"
        return "$name, ${chapter.replaceFirstChar { it.lowercase() }}"
    }

    @JvmStatic
    fun chapterItem(bookRef: String, chapterRef: String): LibraryItem {
        val verses = BibleController.getInstance().getBookChapterVerses(bookRef, chapterRef)
        return LibraryItem(
            key = chapterKey(bookRef, chapterRef),
            kind = ItemKind.CHAPTER,
            title = chapterTitle(bookRef, chapterRef),
            source = "Bible",
            reference = null,
            text = verses.joinToString("\n") { cleanVerse(it.text) },
            uri = chapterUri(bookRef, chapterRef)
        )
    }

    @JvmStatic
    fun chapterTrack(bookRef: String, chapterRef: String): SpeechTrack {
        val html = BibleController.getInstance().getBookChapterVerses(bookRef, chapterRef).joinToString("", "<p>", "</p>") {
            "<span class=\"line\" id=\"verse-${it.ref.ifEmpty { "0" }}\">${it.text}</span>"
        }
        val title = chapterTitle(bookRef, chapterRef)
        return SpeechTrack(
            key = chapterKey(bookRef, chapterRef),
            title = title,
            subtitle = "Bible",
            uri = chapterUri(bookRef, chapterRef),
            segments = listOf(SpeechSegment(listOf(TITLE_ID), "$title.", true)) + SpeechText.parse(html)
        )
    }

    /** Text of a few verses. */
    fun verses(bookRef: String, chapterRef: String, first: Int, last: Int): String =
        BibleController.getInstance().getBookChapterVerses(bookRef, chapterRef)
            .filter { verse -> verse.ref.takeWhile { it.isDigit() }.toIntOrNull()?.let { it in first..last } == true }
            .joinToString("\n") { cleanVerse(it.text) }

    // The verses of some poems start with the name of an hebrew letter. Ex: "Heth — Grâce à l'amour..."
    private val HEBREW_LETTER = Regex("^\\p{Lu}\\p{L}{1,6} — ")

    private fun cleanVerse(text: String): String =
        SpeechText.plainText(text).replace(Regex("\\s*\\n\\s*"), "\n").replace(HEBREW_LETTER, "")

    //
    // Library
    //

    @JvmStatic
    fun track(item: LibraryItem): SpeechTrack = SpeechTrack(
        key = item.key,
        title = item.title,
        subtitle = listOfNotNull(item.source, item.reference).joinToString(" · "),
        uri = item.uri,
        segments = listOf(SpeechSegment(emptyList(), item.title.replace(QUOTES, "") + ".", true)) + SpeechText.parse(textToHtml(item.text))
    )

    // The stored text only has line and paragraph breaks
    internal fun textToHtml(text: String): String = text.split("\n\n").joinToString("") { paragraph ->
        val lines = paragraph.split("\n").joinToString("") { line ->
            "<span class=\"line\">" + line.replace("&", "&amp;").replace("<", "&lt;") + "</span>"
        }
        "<p>$lines</p>"
    }
}
