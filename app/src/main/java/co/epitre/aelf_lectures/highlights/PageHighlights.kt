package co.epitre.aelf_lectures.highlights

import android.annotation.SuppressLint
import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.WebView
import co.epitre.aelf_lectures.LecturesActivity
import co.epitre.aelf_lectures.bible.data.bookmark.BibleBookmark
import co.epitre.aelf_lectures.bible.data.bookmark.BibleBookmarkRepository
import co.epitre.aelf_lectures.library.LibraryItem
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** Identifies a page. The details are only needed outside of the Bible, when something is highlighted. */
class HighlightPage(val bookRef: String, val chapterRef: String, val details: Details? = null) {
    fun interface Details {
        fun get(): LibraryItem?
    }
}

/**
 * Highlights of a displayed page: draws them, creates the new ones and opens the bar to change them.
 * The page itself is handled by "highlights.js". Must be used from the main thread.
 */
class PageHighlights(
    private val activity: LecturesActivity,
    private val webView: WebView,
    private val pageOf: PageSource
) : BibleBookmarkRepository.OnBookmarkChangeListener {
    fun interface PageSource {
        fun get(): HighlightPage?
    }

    private val repository = BibleBookmarkRepository.getInstance(activity)
    private val mainThread = Handler(Looper.getMainLooper())
    private var isAttached = false
    private var opened: String? = null

    private inner class Bridge {
        /** The id is empty when the reader touched something else */
        @JavascriptInterface
        fun onHighlightOpened(id: String) {
            mainThread.post { if (isAttached) open(id) }
        }

        /** The description is empty when nothing may be highlighted there */
        @JavascriptInterface
        fun onHighlightCreated(json: String) {
            mainThread.post { if (isAttached) create(json) }
        }
    }

    @SuppressLint("JavascriptInterface")
    fun attach() {
        isAttached = true
        webView.addJavascriptInterface(Bridge(), BRIDGE)
        repository.registerListener(this)
    }

    fun detach() {
        close()
        isAttached = false
        mainThread.removeCallbacksAndMessages(null)
        repository.unregisterListener(this)
        webView.removeJavascriptInterface(BRIDGE)
    }

    /** To add at the end of the page */
    fun html(target: String?): String {
        val page = pageOf.get() ?: return ""
        val highlights = JSONArray()
        repository.getBookmarksForChapter(page.bookRef, page.chapterRef).forEach { highlights.put(it.toJsonObject()) }
        return "<script>var current_highlights=$highlights;var target_highlight=${JSONObject.quote(target.orEmpty())};</script>" +
            "<script src=\"js/highlights.js\" charset=\"utf-8\"></script>\n"
    }

    fun has(id: String?): Boolean {
        val page = pageOf.get() ?: return false
        return !id.isNullOrEmpty() && repository.getBookmark(id)?.let { isIn(page, it) } == true
    }

    /** Another page is now displayed */
    fun close() {
        opened?.let { if (activity.shell.highlight?.id == it) activity.shell.closeHighlight() }
        opened = null
    }

    fun addSelection(onDone: Runnable) = webView.evaluateJavascript("AelfHighlights.add_selection();") { onDone.run() }

    //
    // From the page
    //

    private fun create(json: String) {
        val page = pageOf.get() ?: return
        val described = try {
            BibleBookmark.fromJsonObject(JSONObject(json))
        } catch (_: JSONException) {
            activity.shell.show("Sélectionne d’abord quelques mots du texte")
            return
        }
        val details = page.details?.get()
        val highlight = described.copy(
            bookRef = page.bookRef,
            chapterRef = page.chapterRef,
            colorKey = HighlightColors.last(activity),
            sourceTitle = details?.title.orEmpty(),
            source = details?.source.orEmpty(),
            sourceReference = details?.reference.orEmpty(),
            sourceUri = details?.uri.orEmpty()
        )
        if (repository.saveBookmark(highlight)) {
            open(highlight.id)
        }
    }

    private fun open(id: String) {
        val highlight = repository.getBookmark(id)
        if (highlight == null) {
            activity.shell.closeHighlight()
            return
        }
        opened = id
        activity.shell.openHighlight(highlight) { settle(id) }
        webView.evaluateJavascript("AelfHighlights.open(${JSONObject.quote(id)});", null)
    }

    // The color is now chosen: what it touches with the same color becomes a single highlight
    private fun settle(id: String) {
        webView.evaluateJavascript("AelfHighlights.open('');AelfHighlights.merge(${JSONObject.quote(id)});") { json ->
            val merged = try {
                JSONObject(json.orEmpty())
            } catch (_: JSONException) {
                return@evaluateJavascript
            }
            val highlight = repository.getBookmark(id) ?: return@evaluateJavascript
            val others = merged.getJSONArray("merged").let { ids -> List(ids.length()) { repository.getBookmark(ids.getString(it)) } }.filterNotNull()
            val described = BibleBookmark.fromJsonObject(merged)
            // Never lose what the reader wrote
            val all = (others + highlight).sortedBy { it.createdAt }
            others.forEach { repository.deleteBookmark(it.id) }
            repository.saveBookmark(
                described.copy(
                    id = id, bookRef = highlight.bookRef, chapterRef = highlight.chapterRef, colorKey = highlight.colorKey,
                    title = all.firstOrNull { it.title.isNotBlank() }?.title.orEmpty(),
                    note = all.map { it.note }.filter { it.isNotBlank() }.distinct().joinToString("\n"),
                    createdAt = all.first().createdAt, sourceTitle = highlight.sourceTitle, source = highlight.source,
                    sourceReference = highlight.sourceReference, sourceUri = highlight.sourceUri
                )
            )
        }
    }

    //
    // To the page, whoever changed the highlights
    //

    private fun isIn(page: HighlightPage, highlight: BibleBookmark) =
        highlight.bookRef == page.bookRef && highlight.chapterRef == page.chapterRef

    override fun onBookmarkAdded(bookmark: BibleBookmark) = onBookmarkUpdated(bookmark)

    override fun onBookmarkUpdated(bookmark: BibleBookmark) {
        val page = pageOf.get() ?: return
        if (isIn(page, bookmark)) {
            webView.evaluateJavascript("AelfHighlights.set(${bookmark.toJsonObject()});", null)
        }
    }

    override fun onBookmarkDeleted(id: String) {
        webView.evaluateJavascript("AelfHighlights.remove(${JSONObject.quote(id)});", null)
    }

    private companion object {
        const val BRIDGE = "AelfPage"
    }
}
