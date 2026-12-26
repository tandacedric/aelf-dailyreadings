package co.epitre.aelf_lectures.notes

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.preference.PreferenceManager
import co.epitre.aelf_lectures.LecturesActivity
import co.epitre.aelf_lectures.base.ComposeSectionFragment
import co.epitre.aelf_lectures.base.open
import co.epitre.aelf_lectures.components.AelfWebView
import co.epitre.aelf_lectures.components.ReadingPinchToZoomListener
import co.epitre.aelf_lectures.library.ItemKind
import co.epitre.aelf_lectures.library.LibraryItem
import co.epitre.aelf_lectures.library.Readings
import co.epitre.aelf_lectures.shell.Links
import co.epitre.aelf_lectures.shell.NavTab
import co.epitre.aelf_lectures.speech.Speech
import co.epitre.aelf_lectures.speech.SpeechText
import co.epitre.aelf_lectures.speech.SpeechTrack
import co.epitre.aelf_lectures.ui.Aelf
import co.epitre.aelf_lectures.ui.AelfType
import co.epitre.aelf_lectures.ui.Appearance
import co.epitre.aelf_lectures.ui.Huge
import co.epitre.aelf_lectures.ui.RoundIconButton
import co.epitre.aelf_lectures.ui.Sheet
import co.epitre.aelf_lectures.ui.SheetRow
import co.epitre.aelf_lectures.ui.TextZoom
import org.json.JSONObject

/** Write a note. It is saved while writing. */
class NoteFragment : ComposeSectionFragment() {
    private val noteId: Long get() = arguments?.getLong(ARG_ID) ?: 0
    override val link: String get() = Links.note(noteId)
    override val tab: NavTab? = NavTab.NOTES

    private val mainThread = Handler(Looper.getMainLooper())
    private var webView: WebView? = null
    private var formats by mutableStateOf<Set<String>>(emptySet())

    private lateinit var recorder: VoiceRecorder
    private lateinit var player: RecordingPlayer
    private lateinit var dictation: Dictation

    // What to do once the microphone can be used
    private var onMicrophone: (() -> Unit)? = null
    private val microphonePermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
        val action = onMicrophone
        onMicrophone = null
        if (isGranted) {
            action?.invoke()
        } else {
            activity.shell.show("Sans le micro, je ne peux pas t’entendre", "Autoriser") {
                startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", activity.packageName, null)))
            }
        }
    }

    // Written but not saved yet
    private var pending: Pair<String, String>? = null
    private val savePending = Runnable { save() }

    private val appearanceListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (Appearance.isAppearanceKey(key)) {
            run("set_style(" + JSONObject.quote(Appearance.pageCss(activity.nightMode)) + ")")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val context = requireContext().applicationContext
        recorder = VoiceRecorder(context)
        player = RecordingPlayer(context)
        dictation = Dictation(
            context,
            onText = { run("insert_dictation(" + JSONObject.quote(DictatedText.clean(it)) + ")") },
            onProblem = { activity.shell.show(it) }
        )
    }

    //
    // Voice
    //

    private fun withMicrophone(action: () -> Unit) {
        // Do not write, or record, what the phone itself says
        Speech.pause()
        player.stop()
        hideKeyboard()
        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            action()
        } else {
            onMicrophone = action
            microphonePermission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    private fun dictate() = withMicrophone { dictation.start() }

    private fun record() = withMicrophone {
        if (!recorder.start()) {
            activity.shell.show("Le micro est déjà utilisé par une autre application")
        }
    }

    private fun keepRecording() {
        val recording = recorder.finish() ?: return
        save()
        val note = Notes.find(noteId) ?: return
        Notes.save(requireContext(), note.copy(recordings = note.recordings + recording, updatedAt = System.currentTimeMillis()))
    }

    private fun shareRecording(recording: Recording) {
        val uri = FileProvider.getUriForFile(activity, activity.packageName + ".fileprovider", recording.file(activity))
        val intent = Intent(Intent.ACTION_SEND).setType("audio/mp4").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        startActivity(Intent.createChooser(intent, "Partager"))
    }

    private fun deleteRecording(recording: Recording) {
        player.stop()
        save()
        val note = Notes.find(noteId) ?: return
        Notes.save(activity, note.copy(recordings = note.recordings - recording))
        activity.shell.show("Enregistrement supprimé", "Annuler") {
            Notes.find(noteId)?.let { Notes.save(activity, it.copy(recordings = (it.recordings + recording).sortedBy { it.createdAt })) }
        }
    }

    private fun run(script: String) {
        webView?.evaluateJavascript("$script;", null)
    }

    private fun save() {
        mainThread.removeCallbacks(savePending)
        val (html, text) = pending ?: return
        pending = null
        val note = Notes.find(noteId) ?: return
        if (note.html != html) {
            Notes.save(requireContext(), note.copy(html = html, text = text, updatedAt = System.currentTimeMillis()))
        }
    }

    private inner class Bridge {
        @JavascriptInterface
        fun onChange(html: String, text: String) {
            mainThread.post {
                pending = html to text
                mainThread.removeCallbacks(savePending)
                mainThread.postDelayed(savePending, 400)
            }
        }

        @JavascriptInterface
        fun onSelection(active: String) {
            mainThread.post { formats = active.split(',').filter { it.isNotEmpty() }.toSet() }
        }
    }

    override fun onStart() {
        super.onStart()
        activity.shell.showNothing()
        PreferenceManager.getDefaultSharedPreferences(requireContext().applicationContext)
            .registerOnSharedPreferenceChangeListener(appearanceListener)
    }

    override fun onStop() {
        super.onStop()
        // The microphone is not available in the background: keep what was said so far
        dictation.end()
        keepRecording()
        player.stop()
        PreferenceManager.getDefaultSharedPreferences(requireContext().applicationContext)
            .unregisterOnSharedPreferenceChangeListener(appearanceListener)
        save()
        hideKeyboard()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        webView?.destroy()
        webView = null
    }

    override fun onDestroy() {
        super.onDestroy()
        // Nothing was written: do not leave an empty page in the notebook
        val note = Notes.find(noteId)
        if (isRemoving && note != null && note.isBlank) {
            Notes.delete(requireContext(), note)
        }
    }

    private fun showKeyboard(view: View) {
        val keyboard = view.context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        view.postDelayed({ keyboard.showSoftInput(view, InputMethodManager.SHOW_IMPLICIT) }, 200)
    }

    private fun hideKeyboard() {
        val view = view ?: return
        val keyboard = view.context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        keyboard.hideSoftInputFromWindow(view.windowToken, 0)
    }

    @Composable
    override fun Content(activity: LecturesActivity) {
        val colors = Aelf.colors
        val note = Notes.find(noteId)
        if (note == null) {
            if (Notes.isLoaded) {
                // Deleted in the meantime
                LaunchedEffect(Unit) { activity.onBackPressedDispatcher.onBackPressed() }
            }
            return
        }
        Column(
            Modifier
                .fillMaxSize()
                .background(colors.background)
                .statusBarsPadding()
        ) {
            Header(activity, note)
            Recordings(note)
            Editor(note, Modifier.weight(1f))
            HorizontalDivider(color = colors.line, thickness = 1.dp)
            KeepScreenOn(dictation.isActive || recorder.isActive)
            when {
                dictation.isActive -> DictationBar(dictation)
                recorder.isActive -> RecorderBar(recorder, onCancel = { recorder.cancel() }, onDone = { keepRecording() })
                else -> Formats()
            }
        }
    }

    @Composable
    private fun KeepScreenOn(isOn: Boolean) {
        val view = LocalView.current
        DisposableEffect(isOn) {
            view.keepScreenOn = isOn
            onDispose { view.keepScreenOn = false }
        }
    }

    @Composable
    private fun Recordings(note: Note) {
        if (note.recordings.isEmpty()) {
            return
        }
        Column(
            Modifier
                .heightIn(max = 210.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            note.recordings.forEach { recording ->
                RecordingRow(
                    recording, player,
                    onProblem = { activity.shell.show("Cet enregistrement ne peut pas être lu") },
                    onShare = { shareRecording(recording) },
                    onDelete = { deleteRecording(recording) }
                )
            }
        }
    }

    @Composable
    private fun Header(activity: LecturesActivity, note: Note) {
        val colors = Aelf.colors
        var isChoosingKind by remember { mutableStateOf(false) }
        var isMoreVisible by remember { mutableStateOf(false) }

        Row(Modifier.padding(horizontal = 10.dp).height(64.dp), verticalAlignment = Alignment.CenterVertically) {
            RoundIconButton(Huge.Back, "Retour", { activity.onBackPressedDispatcher.onBackPressed() })
            Box(Modifier.weight(1f)) {
                Row(
                    Modifier
                        .padding(horizontal = 4.dp)
                        .clip(CircleShape)
                        .background(colors.surfaceSoft)
                        .clickable(role = Role.DropdownList, onClickLabel = "Changer le type de note") { isChoosingKind = true }
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(note.kind.icon, null, tint = colors.accent, modifier = Modifier.size(18.dp))
                    Text(
                        note.kind.title, style = AelfType.label, color = colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Icon(Huge.Down, null, tint = colors.inkSoft, modifier = Modifier.size(16.dp))
                }
            }
            if (note.kind.isQuestion) {
                RoundIconButton(
                    Huge.Done, if (note.isClarified) "Marquer comme à éclaircir" else "C’est éclairci",
                    {
                        change(note.copy(isClarified = !note.isClarified))
                        activity.shell.show(if (note.isClarified) "Remis dans « À éclaircir »" else "C’est éclairci, tant mieux !")
                    },
                    tint = if (note.isClarified) colors.accent else colors.inkSoft
                )
            }
            RoundIconButton(Huge.More, "Autres actions", { isMoreVisible = true })
        }

        note.source?.let { source ->
            Row(
                Modifier
                    .padding(start = 26.dp, end = 14.dp, bottom = 4.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClickLabel = "Ouvrir le texte") {
                        save()
                        note.sourceUri?.let(activity::open)
                    }
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Huge.Bible, null, tint = colors.accent, modifier = Modifier.size(17.dp))
                Text(source, style = AelfType.small, color = colors.accent, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
            }
        }

        if (isChoosingKind) {
            Sheet("Cette note parle de…", { isChoosingKind = false }) { close ->
                NoteKind.entries.forEach { kind ->
                    SheetRow(kind.title, {
                        change((Notes.find(noteId) ?: note).copy(kind = kind))
                        run("set_placeholder(" + JSONObject.quote(kind.invitation) + ")")
                        close {}
                    }, icon = kind.icon, isSelected = kind == note.kind)
                }
            }
        }
        if (isMoreVisible) {
            Sheet(null, { isMoreVisible = false }) { close ->
                SheetRow("Écouter ma note", { close { listen(activity) } }, icon = Huge.Voice, enabled = note.text.isNotBlank())
                SheetRow("Partager le texte", { close { share(activity) } }, icon = Huge.Share, enabled = note.text.isNotBlank())
                if (note.sourceUri != null) {
                    SheetRow("Retirer le lien vers le texte", {
                        change(note.copy(sourceTitle = null, sourceReference = null, sourceUri = null))
                        close {}
                    }, icon = Huge.Close)
                }
                SheetRow("Supprimer la note", { close { delete(activity) } }, icon = Huge.Delete)
            }
        }
    }

    private fun change(note: Note) {
        save()
        // The text may just have been saved
        val current = Notes.find(noteId) ?: return
        Notes.save(requireContext(), note.copy(html = current.html, text = current.text, updatedAt = System.currentTimeMillis()))
    }

    private fun listen(activity: LecturesActivity) {
        save()
        val note = Notes.find(noteId) ?: return
        Speech.play(activity, listOf(SpeechTrack("note/${note.id}", note.title, "Carnet", link, SpeechText.parse(Readings.textToHtml(note.text)))))
    }

    private fun share(activity: LecturesActivity) {
        save()
        val note = Notes.find(noteId) ?: return
        activity.shareText(note.title, listOfNotNull(note.source, note.text.trim()).joinToString("\n\n"))
    }

    private fun delete(activity: LecturesActivity) {
        save()
        val note = Notes.find(noteId) ?: return
        Notes.delete(activity, note)
        activity.shell.show("Note supprimée", "Annuler") { Notes.save(activity, note) }
    }

    //
    // Editor
    //

    @SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
    @Composable
    private fun Editor(note: Note, modifier: Modifier) {
        AndroidView(
            modifier = modifier.fillMaxWidth(),
            factory = { context ->
                // The zoom listener needs a parent
                val frame = FrameLayout(context)
                val editor = AelfWebView(context)
                frame.addView(editor, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
                editor.setBackgroundColor(android.graphics.Color.TRANSPARENT)
                editor.settings.javaScriptEnabled = true
                editor.settings.blockNetworkLoads = true
                editor.addJavascriptInterface(Bridge(), "AelfEditor")
                editor.webViewClient = object : WebViewClient() {
                    // There is nowhere to go from a note
                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) = true

                    override fun onPageFinished(view: WebView, url: String?) {
                        if (note.isBlank) {
                            view.requestFocus()
                            run("start_writing()")
                            when (arguments?.getString(ARG_START)) {
                                "dictate" -> dictate()
                                "record" -> record()
                                else -> showKeyboard(view)
                            }
                            // Only the first time
                            arguments?.remove(ARG_START)
                        }
                    }
                }
                editor.setOnTouchListener(ReadingPinchToZoomListener(context, editor))
                editor.loadDataWithBaseURL("file:///android_asset/", page(note), "text/html", "utf-8", null)
                webView = editor
                frame
            }
        )
    }

    private fun page(note: Note): String =
        "<!DOCTYPE html><html lang=\"fr\"><head><meta name=\"viewport\" content=\"width=device-width\">" +
            "<link href=\"css/editor.css\" rel=\"stylesheet\"><style id=\"page-css\">" + Appearance.pageCss(activity.nightMode) + "</style></head>" +
            "<body><div id=\"note\" contenteditable=\"true\" autocapitalize=\"sentences\" data-placeholder=\"" + note.kind.invitation + "\">" +
            note.html + "</div><script src=\"js/editor.js\" charset=\"utf-8\"></script></body></html>"

    @Composable
    private fun Formats() {
        val colors = Aelf.colors
        val context = androidx.compose.ui.platform.LocalContext.current
        Row(
            Modifier
                .fillMaxWidth()
                .background(colors.background)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            VoiceAction(Huge.Mic, "Dicter", "Dicter le texte") { dictate() }
            VoiceAction(Huge.Record, "Audio", "Enregistrer une note audio") { record() }
            FORMATS.forEach { (command, format) ->
                val isActive = command in formats
                Box(
                    Modifier
                        .padding(horizontal = 2.dp)
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(if (isActive) colors.tint else Color.Transparent)
                        .semantics { selected = isActive }
                        .clickable(role = Role.Button) { run("format('$command')") },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(format.second, format.first, tint = if (isActive) colors.accent else colors.ink, modifier = Modifier.size(21.dp))
                }
                if (command in GROUP_ENDS) {
                    Box(Modifier.padding(horizontal = 6.dp).width(1.dp).height(22.dp).background(colors.line))
                }
            }
            RoundIconButton(Huge.ZoomOut, "Texte plus petit", { TextZoom.smaller(context) }, size = 44.dp)
            RoundIconButton(Huge.ZoomIn, "Texte plus grand", { TextZoom.larger(context) }, size = 44.dp)
        }
    }

    companion object {
        private const val ARG_ID = "id"
        private const val ARG_START = "start"

        private val FORMATS = listOf(
            "bold" to ("Gras" to Huge.Bold),
            "italic" to ("Italique" to Huge.Italic),
            "underline" to ("Souligné" to Huge.Underline),
            "highlight" to ("Surligné" to Huge.Highlight),
            "h2" to ("Titre" to Huge.Heading),
            "insertUnorderedList" to ("Liste" to Huge.Bullets),
            "insertOrderedList" to ("Liste numérotée" to Huge.Numbers),
            "blockquote" to ("Citation" to Huge.Quote),
            "undo" to ("Annuler" to Huge.Undo),
            "redo" to ("Rétablir" to Huge.Redo)
        )
        private val GROUP_ENDS = setOf("highlight", "blockquote", "redo")

        @JvmStatic
        fun newInstance(id: Long, start: String?) = NoteFragment().apply {
            arguments = Bundle().apply {
                putLong(ARG_ID, id)
                putString(ARG_START, start)
            }
        }

        /** Start a note about a text. What was selected is quoted. */
        @JvmStatic
        fun open(activity: LecturesActivity, about: LibraryItem) {
            val quote = about.text.takeIf { about.kind == ItemKind.PASSAGE }
            activity.open(Links.note(Notes.create(activity, NoteKind.FREE, about, quote).id))
        }
    }
}
