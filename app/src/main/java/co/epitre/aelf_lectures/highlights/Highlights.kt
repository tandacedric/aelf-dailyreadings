package co.epitre.aelf_lectures.highlights

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.edit
import androidx.core.net.toUri
import androidx.preference.PreferenceManager
import co.epitre.aelf_lectures.bible.data.bookmark.BibleBookmark
import co.epitre.aelf_lectures.bible.data.bookmark.BibleBookmarkColor
import co.epitre.aelf_lectures.bible.data.bookmark.BibleBookmarkRepository
import co.epitre.aelf_lectures.library.ItemKind
import co.epitre.aelf_lectures.library.LibraryItem
import co.epitre.aelf_lectures.library.Readings

/**
 * What the colors mean for the reader: a color is a question to ask, another one a prayer... The
 * names may be changed.
 */
object HighlightColors {
    private const val KEY_NAME = "highlight_name_"
    private const val KEY_LAST = "highlight_last_color"

    private var names by mutableStateOf<Map<String, String>?>(null)

    private fun preferences(context: Context) = PreferenceManager.getDefaultSharedPreferences(context.applicationContext)

    fun name(context: Context, color: BibleBookmarkColor): String {
        val known = names ?: BibleBookmarkColor.ALL
            .associate { it.key to preferences(context).getString(KEY_NAME + it.key, null).orEmpty() }
            .also { names = it }
        return known[color.key].orEmpty().ifBlank { color.meaning }
    }

    /** An empty name brings the original one back */
    fun rename(context: Context, newNames: Map<String, String>) {
        val cleaned = newNames.mapValues { it.value.trim() }
        preferences(context).edit { cleaned.forEach { (key, name) -> putString(KEY_NAME + key, name) } }
        names = cleaned
    }

    /** The next highlight has the same color as the previous one */
    fun last(context: Context): String =
        BibleBookmarkColor.fromKey(preferences(context).getString(KEY_LAST, null)).key

    fun setLast(context: Context, key: String) = preferences(context).edit { putString(KEY_LAST, key) }
}

fun BibleBookmarkColor.highlight(isDark: Boolean) = toColor(highlightHex(isDark))

fun BibleBookmarkColor.icon(isDark: Boolean) = toColor(iconHex(isDark))

private fun toColor(hex: String) = Color(0xFF000000L or hex.removePrefix("#").toLong(16))

/** Ex: "Mt 5, 3-12" */
val BibleBookmark.reference: String
    get() {
        if (!isFromBible) {
            return sourceReference
        }
        val verses = when {
            startVerse <= 0 && endVerse <= 0 -> return "$bookRef $chapterRef"
            startVerse in 1..<endVerse -> "$startVerse-$endVerse"
            startVerse <= 0 -> "1-$endVerse"
            else -> "$startVerse"
        }
        return "$bookRef $chapterRef, $verses"
    }

val BibleBookmark.cleanText: String get() = exact.replace(Regex("\\s+"), " ").trim()

/** To send them all to somebody, along with the questions they raise */
fun highlightsToText(title: String, highlights: List<BibleBookmark>): String =
    (listOf(title) + highlights.map { highlight ->
        listOf(
            highlight.title,
            "« ${highlight.cleanText} »",
            listOf(highlight.reference, highlight.source).filter { it.isNotBlank() }.joinToString(" · "),
            highlight.note.takeIf { it.isNotBlank() }?.let { "→ $it" }.orEmpty()
        ).filter { it.isNotBlank() }.joinToString("\n")
    }).filter { it.isNotBlank() }.joinToString("\n\n")

/** Where it is, to open the page there */
val BibleBookmark.link: String
    get() {
        val page: Uri = (if (isFromBible) Readings.chapterUri(bookRef, chapterRef) else sourceUri).toUri()
        return page.buildUpon().appendQueryParameter("bookmark", id).apply {
            // The key ends with the variant of the text, when there are many of them
            chapterRef.substringAfter("|v", "").takeIf { !isFromBible && it.isNotEmpty() }?.let { appendQueryParameter("variant", it) }
        }.build().toString()
    }

/** Same thing, to listen to it, share it or write about it */
fun BibleBookmark.toItem(): LibraryItem = LibraryItem(
    key = "highlight/$id",
    kind = ItemKind.PASSAGE,
    title = title.ifBlank { if (isFromBible) Readings.chapterTitle(bookRef, chapterRef) else sourceTitle },
    source = if (isFromBible) "Bible" else source,
    reference = reference.ifEmpty { null },
    text = cleanText,
    uri = link,
    createdAt = createdAt
)

/** Everything the reader highlighted, most recent first */
@Composable
fun rememberHighlights(): List<BibleBookmark> {
    val context = LocalContext.current
    val repository = remember(context) { BibleBookmarkRepository.getInstance(context) }
    var highlights by remember { mutableStateOf(repository.getAllBookmarks()) }
    DisposableEffect(repository) {
        val listener = object : BibleBookmarkRepository.OnBookmarkChangeListener {
            override fun onBookmarksChanged() {
                highlights = repository.getAllBookmarks()
            }
        }
        repository.registerListener(listener)
        onDispose { repository.unregisterListener(listener) }
    }
    return highlights
}
