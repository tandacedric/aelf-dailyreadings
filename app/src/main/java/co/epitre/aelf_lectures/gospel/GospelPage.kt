package co.epitre.aelf_lectures.gospel

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.webkit.WebView
import co.epitre.aelf_lectures.LecturesActivity
import co.epitre.aelf_lectures.home.Meditation
import co.epitre.aelf_lectures.lectures.data.AelfDate
import co.epitre.aelf_lectures.library.LibraryItem

/**
 * Follows the reading of a Gospel. It is read once the reader spent some time on the page and came
 * down to its end: they do not have to say it. They can also say it, or say otherwise.
 */
class GospelPage(private val activity: LecturesActivity, private val webView: WebView, private val gospel: LibraryItem, private val date: String) {
    private val handler = Handler(Looper.getMainLooper())
    private val neededMs = neededMs(gospel.text)
    private var spentMs = 0L
    private var lastTick = 0L

    // Do not insist when the reader says otherwise
    private var isAnswered = Meditation.isDone(activity, date)

    /** Must be called when the page is shown to the reader */
    fun start() {
        stop()
        webView.evaluateJavascript("set_gospel_read(${Meditation.isDone(activity, date)});", null)
        lastTick = SystemClock.elapsedRealtime()
        if (!isAnswered) {
            handler.postDelayed(::tick, TICK_MS)
        }
    }

    fun stop() = handler.removeCallbacksAndMessages(null)

    private fun tick() {
        val now = SystemClock.elapsedRealtime()
        spentMs += now - lastTick
        lastTick = now
        if (spentMs < neededMs) {
            handler.postDelayed(::tick, TICK_MS)
            return
        }
        webView.evaluateJavascript("is_gospel_end_visible();") { isVisible ->
            if (isAnswered) {
                return@evaluateJavascript
            }
            if (isVisible == "true") {
                setRead(true)
            } else {
                handler.postDelayed(::tick, TICK_MS)
            }
        }
    }

    fun onAction(action: String) {
        when (action) {
            ACTION_READ -> setRead(!Meditation.isDone(activity, date))
            ACTION_SHARE -> GospelShare.share(activity, gospel)
        }
    }

    private fun setRead(isRead: Boolean) {
        isAnswered = true
        stop()
        Meditation.set(activity, date, isRead)
        webView.evaluateJavascript("set_gospel_read($isRead);", null)
        if (isRead) {
            activity.shell.show("Évangile lu", "Annuler") { setRead(false) }
        }
    }

    companion object {
        private const val TICK_MS = 1_000L
        const val ACTION_READ = "gospel-read"
        const val ACTION_SHARE = "gospel-share"

        /** A quick reader needs about a second for 6 words. A few lines are not read in a blink either. */
        fun neededMs(text: String): Long {
            val words = text.split(Regex("\\s+")).count { it.isNotEmpty() }
            return (words * 1_000L / 6).coerceIn(8_000L, 60_000L)
        }

        /** Null when this is not a Gospel, or not yet its day */
        @JvmStatic
        fun of(activity: LecturesActivity, webView: WebView, item: LibraryItem?): GospelPage? {
            val date = GospelShare.dateOf(item) ?: return null
            return if (item == null || date > AelfDate().toIsoString()) null else GospelPage(activity, webView, item, date)
        }

        /** What comes after the text. The links go through the client of the web view. */
        @JvmStatic
        fun html(linkPrefix: String): String =
            "<div class=\"gospel-end\" id=\"gospel-end\">" +
                "<a id=\"gospel-read\" href=\"$linkPrefix$ACTION_READ\">J’ai lu</a>" +
                "<a href=\"$linkPrefix$ACTION_SHARE\">Partager</a></div>" +
                "<script src=\"js/gospel.js\" charset=\"utf-8\"></script>\n"
    }
}
