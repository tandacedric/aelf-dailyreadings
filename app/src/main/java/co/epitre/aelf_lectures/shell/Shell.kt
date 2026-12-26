package co.epitre.aelf_lectures.shell

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import co.epitre.aelf_lectures.bible.data.bookmark.BibleBookmark
import co.epitre.aelf_lectures.library.Library
import co.epitre.aelf_lectures.library.LibraryItem
import co.epitre.aelf_lectures.speech.AudioExport
import co.epitre.aelf_lectures.speech.SpeechTrack

enum class NavTab { TODAY, PRAY, BIBLE, NOTES, LIBRARY }

enum class BarMode {
    /** Main screens: move from one to the other */
    NAVIGATION,

    /** A text is displayed: act on it */
    READING,

    /** The screen has its own actions */
    NONE
}

/** Implemented by the screens that display a text. */
interface ReadingHost {
    fun onListen()

    /** Save the displayed text as an audio file */
    fun onDownloadAudio()

    fun onCopyText()
    fun onShareText()

    /** Turn the page */
    fun showNextPage()

    /** What else can be done from there */
    fun getMoreActions(): List<ReadingAction> = emptyList()
}

data class ShellMessage(val text: String, val action: String? = null, val onAction: () -> Unit = {})

/**
 * What surrounds the sections: the bottom bars, and the short messages. Must be used from the main
 * thread.
 */
class Shell(private val context: Context) {
    var mode by mutableStateOf(BarMode.NAVIGATION)
        private set

    var tab by mutableStateOf<NavTab?>(NavTab.TODAY)
        private set

    var host by mutableStateOf<ReadingHost?>(null)
        private set

    /** Text currently displayed, once loaded */
    var item by mutableStateOf<LibraryItem?>(null)
        private set

    /** What the reader is highlighting, if any */
    var highlight by mutableStateOf<BibleBookmark?>(null)
        private set

    private var onHighlightClosed: () -> Unit = {}

    var message by mutableStateOf<ShellMessage?>(null)
        private set

    // Allows showing the same message twice in a row
    var messageId by mutableIntStateOf(0)
        private set

    fun showNavigation(selected: NavTab?) {
        mode = BarMode.NAVIGATION
        tab = selected
        host = null
        item = null
    }

    fun showNothing() {
        mode = BarMode.NONE
        host = null
        item = null
    }

    fun showReading(newHost: ReadingHost) {
        mode = BarMode.READING
        host = newHost
        item = null
    }

    fun setReadingItem(from: ReadingHost, newItem: LibraryItem?) {
        if (host === from) {
            item = newItem
        }
    }

    //
    // Highlights
    //

    fun openHighlight(newHighlight: BibleBookmark, onClosed: () -> Unit) {
        if (highlight?.id != newHighlight.id) {
            closeHighlight()
        }
        highlight = newHighlight
        onHighlightClosed = onClosed
    }

    fun updateHighlight(newHighlight: BibleBookmark?) {
        if (newHighlight != null && highlight?.id == newHighlight.id) {
            highlight = newHighlight
        }
    }

    fun closeHighlight() {
        if (highlight != null) {
            highlight = null
            onHighlightClosed()
        }
    }

    //
    // Messages
    //

    @JvmOverloads
    fun show(text: String, action: String? = null, onAction: () -> Unit = {}) {
        message = ShellMessage(text, action, onAction)
        messageId++
    }

    fun dismissMessage() {
        message = null
    }

    //
    // Audio
    //

    fun saveAudio(tracks: List<SpeechTrack>, title: String) {
        if (AudioExport.progress != null) {
            show("Un enregistrement est déjà en cours")
            return
        }
        show("Je prépare l’audio…")
        AudioExport.start(context, tracks, title) { uri ->
            if (uri == null) {
                show("L’audio n’a pas pu être enregistré")
            } else {
                show("Audio enregistré dans Musique › AELF", "Partager") { shareAudio(uri) }
            }
        }
    }

    private fun shareAudio(uri: Uri) {
        val intent = Intent(Intent.ACTION_SEND)
            .setType("audio/mp4")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        // The chooser only grants access to what is in the clip data
        intent.clipData = ClipData.newRawUri(null, uri)
        context.startActivity(Intent.createChooser(intent, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    //
    // Library
    //

    fun toggleFavorite(target: LibraryItem) {
        val isFavorite = Library.toggleFavorite(context, target)
        show(if (isFavorite) "Ajouté à tes favoris" else "Retiré de tes favoris", "Annuler") {
            Library.toggleFavorite(context, target)
        }
    }

    fun toggleToRead(target: LibraryItem) {
        val isToRead = Library.toggleToRead(context, target)
        show(if (isToRead) "Gardé pour plus tard dans « À lire »" else "Retiré de « À lire »", "Annuler") {
            Library.toggleToRead(context, target)
        }
    }
}
