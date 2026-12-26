package co.epitre.aelf_lectures.speech

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import androidx.annotation.MainThread
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.preference.PreferenceManager
import co.epitre.aelf_lectures.home.Meditation
import co.epitre.aelf_lectures.lectures.data.AelfDate
import java.util.Locale
import java.util.concurrent.CopyOnWriteArraySet

/** Something to listen to: a reading, a chapter, a saved passage... */
data class SpeechTrack(
    /** Same key as the displayed page, to follow the voice in the text */
    val key: String,
    val title: String,
    val subtitle: String,
    val uri: String?,
    val segments: List<SpeechSegment>,
    /** Date of the mass, when this is its Gospel */
    val gospelDate: String? = null
)

/** A word and its place in the text of the segment */
data class SpeechWord(
    val text: String,
    val start: Int,
    val end: Int,
    /** Place in the displayed lines, which may be said in several segments */
    val linePosition: Int
)

enum class SpeechError { NO_ENGINE, NO_FRENCH_VOICE, FAILED }

data class SpeechState(
    val tracks: List<SpeechTrack> = emptyList(),
    val trackIndex: Int = 0,
    val segmentIndex: Int = 0,
    val isPlaying: Boolean = false,
    val isPreparing: Boolean = false,
    val error: SpeechError? = null
) {
    val track: SpeechTrack? get() = tracks.getOrNull(trackIndex)
    val segment: SpeechSegment? get() = track?.segments?.getOrNull(segmentIndex)
    val isActive: Boolean get() = tracks.isNotEmpty()
    val hasNextTrack: Boolean get() = trackIndex < tracks.lastIndex

    /** Progress in the current track, from 0 to 1 */
    val progress: Float
        get() {
            val segments = track?.segments ?: return 0f
            val total = segments.sumOf { it.text.length }
            return if (total == 0) 0f else segments.take(segmentIndex).sumOf { it.text.length }.toFloat() / total
        }
}

/**
 * The voice of the application. There is only one: starting something new replaces the current
 * reading. Must be used from the main thread.
 */
object Speech {
    private const val TAG = "Speech"
    private const val KEY_RATE = "speech_rate"
    private const val KEY_VOICE = "speech_voice"
    private const val PARAGRAPH_SILENCE_MS = 450L
    private const val GUESS_DELAY_MS = 300L
    private const val PREVIEW_ID = "preview"
    private const val PREVIEW = "Au commencement était le Verbe, et le Verbe était auprès de Dieu."

    val RATES = listOf(0.75f, 0.9f, 1f, 1.15f, 1.3f)

    interface Listener {
        fun onSpeechChanged(state: SpeechState)

        /** Called for each word, when the engine tells about them */
        fun onWord(word: SpeechWord) {}
    }

    /** Word being said. It is guessed on old phones and with the engines which do not tell. */
    var word by mutableStateOf<SpeechWord?>(null)
        private set

    @JvmStatic
    var state by mutableStateOf(SpeechState())
        private set

    var rate by mutableStateOf(1f)
        private set

    var voices by mutableStateOf<List<SpeechVoice>>(emptyList())
        private set

    var voiceId by mutableStateOf<String?>(null)
        private set

    private val mainThread = Handler(Looper.getMainLooper())
    private val guesses = Handler(Looper.getMainLooper())
    private val listeners = CopyOnWriteArraySet<Listener>()
    private var appContext: Context? = null
    private var engine: TextToSpeech? = null
    private var isEngineReady = false

    // Incremented each time the queue changes, to ignore the late events of the previous queue
    private var generation = 0

    // For the voices which do not tell the word they are saying
    private val timing = WordTiming()
    private var tellsWords = false
    private var segmentStartedAt = 0L

    @JvmStatic
    fun addListener(listener: Listener) {
        listeners.add(listener)
        listener.onSpeechChanged(state)
    }

    @JvmStatic
    fun removeListener(listener: Listener) {
        listeners.remove(listener)
    }

    //
    // Controls
    //

    @JvmStatic
    @JvmOverloads
    @MainThread
    fun play(context: Context, tracks: List<SpeechTrack>, trackIndex: Int = 0) {
        val app = context.applicationContext
        appContext = app

        val playable = tracks.filter { it.segments.isNotEmpty() }
        if (playable.isEmpty()) {
            return
        }
        val requested = tracks.getOrNull(trackIndex)
        val index = playable.indexOf(requested).coerceAtLeast(0)

        loadPreferences(app)

        changeState(SpeechState(tracks = playable, trackIndex = index, isPlaying = true, isPreparing = !isEngineReady))
        SpeechService.start(app)

        if (isEngineReady) {
            speak()
        } else if (engine == null) {
            startEngine(app)
        }
    }

    @JvmStatic
    fun isCurrent(key: String): Boolean = state.track?.key == key

    fun toggle() {
        if (state.isPlaying) pause() else resume()
    }

    fun pause() {
        if (!state.isPlaying) {
            return
        }
        generation++
        stopGuessing()
        engine?.stop()
        abandonFocus()
        changeState(state.copy(isPlaying = false))
    }

    fun resume() {
        if (!state.isActive || state.isPlaying) {
            return
        }
        changeState(state.copy(isPlaying = true, error = null))
        speak()
    }

    fun nextTrack() {
        if (state.hasNextTrack) {
            goTo(state.trackIndex + 1, 0)
        }
    }

    /** Back to the beginning of the reading first, then to the previous one */
    fun previousTrack() {
        if (state.segmentIndex > 1 || state.trackIndex == 0) {
            goTo(state.trackIndex, 0)
        } else {
            goTo(state.trackIndex - 1, 0)
        }
    }

    /** Jump to a line of the current reading */
    @JvmStatic
    fun jumpTo(lineId: String) {
        val index = state.track?.segments?.indexOfFirst { lineId in it.ids } ?: return
        if (index >= 0) {
            goTo(state.trackIndex, index)
        }
    }

    private fun goTo(trackIndex: Int, segmentIndex: Int) {
        changeState(state.copy(trackIndex = trackIndex, segmentIndex = segmentIndex, isPlaying = true, error = null))
        speak()
    }

    @JvmStatic
    fun stop() {
        generation++
        stopGuessing()
        engine?.stop()
        engine?.shutdown()
        engine = null
        tellsWords = false
        isEngineReady = false
        abandonFocus()
        changeState(SpeechState())
    }

    fun changeRate(newRate: Float) {
        rate = newRate
        timing.forget(newRate)
        savePreference { putFloat(KEY_RATE, newRate) }
        if (state.isPlaying) {
            speak()
        }
    }

    /** Voice in use, once the voices are known */
    val voice: SpeechVoice?
        get() = voices.firstOrNull { it.id == voiceId } ?: voices.firstOrNull()

    /** The reading goes on with the new voice. Otherwise, it introduces itself. */
    fun changeVoice(id: String) {
        voiceId = id
        tellsWords = false
        timing.forget(rate)
        savePreference { putString(KEY_VOICE, id) }
        if (state.isPlaying) {
            speak()
        } else if (isEngineReady) {
            preview()
        }
    }

    private fun preview() {
        val tts = engine ?: return
        generation++
        tts.stop()
        tts.setSpeechRate(rate)
        selectVoice(tts, voiceId, false)
        tts.speak(PREVIEW, TextToSpeech.QUEUE_FLUSH, Bundle.EMPTY, PREVIEW_ID)
    }

    /** Lists the voices without saying anything */
    fun prepare(context: Context) {
        appContext = context.applicationContext
        loadPreferences(context)
        if (engine == null) {
            startEngine(context.applicationContext)
        }
    }

    /** The voices are not needed anymore: do not keep the engine for nothing */
    fun release() {
        if (!state.isActive) {
            stop()
        }
    }

    private fun loadPreferences(context: Context) {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context.applicationContext)
        rate = prefs.getFloat(KEY_RATE, 1f)
        timing.forget(rate)
        voiceId = prefs.getString(KEY_VOICE, null)
    }

    //
    // Voices. Also used to save the audio.
    //

    internal fun applyRate(tts: TextToSpeech, context: Context) {
        tts.setSpeechRate(PreferenceManager.getDefaultSharedPreferences(context).getFloat(KEY_RATE, 1f))
    }

    internal fun applyVoice(tts: TextToSpeech, context: Context, segment: SpeechSegment) {
        selectVoice(tts, PreferenceManager.getDefaultSharedPreferences(context).getString(KEY_VOICE, null), segment.isResponse)
    }

    // The assembly does not have the voice of the reader
    private fun selectVoice(tts: TextToSpeech, readerId: String?, isResponse: Boolean) {
        val known = Voices.describe(Voices.installed(tts))
        val reader = known.firstOrNull { it.id == readerId } ?: known.firstOrNull() ?: return
        val speaker = if (isResponse) {
            known.firstOrNull { it.id != reader.id && it.description != reader.description } ?: known.firstOrNull { it.id != reader.id } ?: reader
        } else {
            reader
        }
        Voices.find(tts, speaker.id)?.let { tts.voice = it }
    }

    private fun savePreference(block: android.content.SharedPreferences.Editor.() -> Unit) {
        val context = appContext ?: return
        PreferenceManager.getDefaultSharedPreferences(context).edit { block() }
    }

    //
    // Engine
    //

    private fun startEngine(context: Context) {
        engine = TextToSpeech(context) { status ->
            mainThread.post { onEngineStarted(status) }
        }
    }

    private fun onEngineStarted(status: Int) {
        val tts = engine ?: return // stopped in the meantime
        if (status != TextToSpeech.SUCCESS) {
            Log.e(TAG, "Failed to start the text to speech engine: $status")
            engine = null
            fail(SpeechError.NO_ENGINE)
            return
        }

        val availability = tts.setLanguage(Locale.FRANCE)
        if (availability == TextToSpeech.LANG_MISSING_DATA || availability == TextToSpeech.LANG_NOT_SUPPORTED) {
            tts.shutdown()
            engine = null
            fail(SpeechError.NO_FRENCH_VOICE)
            return
        }

        tts.setAudioAttributes(audioAttributes)
        tts.setOnUtteranceProgressListener(progressListener)
        voices = Voices.describe(Voices.installed(tts))
        isEngineReady = true
        changeState(state.copy(isPreparing = false))
        if (state.isPlaying) {
            speak()
        }
    }

    private fun fail(error: SpeechError) {
        generation++
        stopGuessing()
        abandonFocus()
        changeState(state.copy(isPlaying = false, isPreparing = false, error = error))
    }

    private fun speak() {
        val tts = engine
        if (tts == null) {
            // Failed to start or stopped earlier: try again
            appContext?.let {
                changeState(state.copy(isPreparing = true, error = null))
                startEngine(it)
            }
            return
        }
        if (!isEngineReady) {
            return // Will start as soon as the engine is ready
        }
        val track = state.track ?: return

        generation++
        tts.stop()
        if (!requestFocus()) {
            changeState(state.copy(isPlaying = false))
            return
        }

        tts.setSpeechRate(rate)
        selectVoice(tts, voiceId, false)
        stopGuessing()

        for (index in state.segmentIndex..track.segments.lastIndex) {
            val segment = track.segments[index]
            if (segment.isResponse) {
                selectVoice(tts, voiceId, true)
            }
            tts.speak(segment.text, TextToSpeech.QUEUE_ADD, Bundle.EMPTY, "$generation:$index")
            if (segment.isResponse) {
                selectVoice(tts, voiceId, false)
            }
            if (segment.endsParagraph && index < track.segments.lastIndex) {
                tts.playSilentUtterance(PARAGRAPH_SILENCE_MS, TextToSpeech.QUEUE_ADD, "silence")
            }
        }
    }

    private fun offsetInLines(segmentIndex: Int): Int {
        val segments = state.track?.segments ?: return 0
        val ids = segments[segmentIndex].ids
        return segments.subList(0, segmentIndex).takeLastWhile { ids.isNotEmpty() && it.ids == ids }.sumOf { it.text.length + 1 }
    }

    private fun say(segmentIndex: Int, start: Int, end: Int) {
        val text = state.track?.segments?.getOrNull(segmentIndex)?.text.orEmpty()
        if (start in 0..<end && end <= text.length) {
            val said = SpeechWord(text.substring(start, end), start, end, offsetInLines(segmentIndex) + start)
            word = said
            listeners.forEach { it.onWord(said) }
        }
    }

    /** Leave some time to the voice to tell its first word, then follow it as closely as possible */
    private fun guessWords(segmentIndex: Int) {
        val words = timing.words(state.track?.segments?.getOrNull(segmentIndex)?.text.orEmpty())
        for (next in words) {
            guesses.postDelayed({ say(segmentIndex, next.start, next.end) }, next.delayMs.coerceAtLeast(GUESS_DELAY_MS))
        }
    }

    private fun stopGuessing() = guesses.removeCallbacksAndMessages(null)

    private val progressListener = object : UtteranceProgressListener() {
        private fun onEvent(utteranceId: String?, action: (segmentIndex: Int) -> Unit) {
            val (eventGeneration, index) = utteranceId?.split(':')?.mapNotNull { it.toIntOrNull() }
                ?.takeIf { it.size == 2 } ?: return
            mainThread.post {
                if (eventGeneration == generation) {
                    action(index)
                }
            }
        }

        override fun onStart(utteranceId: String?) = onEvent(utteranceId) { index ->
            changeState(state.copy(segmentIndex = index))
            segmentStartedAt = SystemClock.elapsedRealtime()
            stopGuessing()
            if (!tellsWords) {
                guessWords(index)
            }
        }

        override fun onRangeStart(utteranceId: String?, start: Int, end: Int, frame: Int) = onEvent(utteranceId) { index ->
            if (!tellsWords) {
                tellsWords = true
                stopGuessing()
            }
            say(index, start, end)
        }

        override fun onDone(utteranceId: String?) = onEvent(utteranceId) { index ->
            stopGuessing()
            if (!tellsWords && state.segmentIndex == index) {
                timing.learn(state.segment?.text.orEmpty(), SystemClock.elapsedRealtime() - segmentStartedAt)
            }
            if (index >= (state.track?.segments?.lastIndex ?: 0)) {
                // Listening to the whole Gospel is a way to meditate it
                val date = state.track?.gospelDate
                appContext?.let { if (date != null && date == AelfDate().toIsoString()) Meditation.set(it, date, true) }
                if (state.hasNextTrack) nextTrack() else stop()
            }
        }

        @Deprecated("Deprecated in Java")
        override fun onError(utteranceId: String?) = onEvent(utteranceId) { fail(SpeechError.FAILED) }

        override fun onError(utteranceId: String?, errorCode: Int) {
            Log.e(TAG, "Failed to say $utteranceId: $errorCode")
            onEvent(utteranceId) { fail(SpeechError.FAILED) }
        }
    }

    private fun changeState(newState: SpeechState) {
        if (newState == state) {
            return
        }
        if (newState.segment !== state.segment) {
            word = null
        }
        state = newState
        listeners.forEach { it.onSpeechChanged(newState) }
    }

    //
    // Be a good neighbour: pause on calls, when the headphones are unplugged, ...
    //

    private val audioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()

    private var focusRequest: AudioFocusRequest? = null
    private var hasFocus = false

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
            mainThread.post { pause() }
        }
    }

    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = pause()
    }

    private fun requestFocus(): Boolean {
        if (hasFocus) {
            return true
        }
        val context = appContext ?: return false
        val manager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val result = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(audioAttributes)
                .setWillPauseWhenDucked(true)
                .setOnAudioFocusChangeListener(focusListener, mainThread)
                .build()
            focusRequest = request
            manager.requestAudioFocus(request)
        } else {
            @Suppress("DEPRECATION")
            manager.requestAudioFocus(focusListener, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN)
        }
        hasFocus = result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        if (hasFocus) {
            ContextCompat.registerReceiver(
                context,
                noisyReceiver,
                IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
        }
        return hasFocus
    }

    private fun abandonFocus() {
        if (!hasFocus) {
            return
        }
        hasFocus = false
        val context = appContext ?: return
        context.unregisterReceiver(noisyReceiver)
        val manager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest?.let { manager.abandonAudioFocusRequest(it) }
        } else {
            @Suppress("DEPRECATION")
            manager.abandonAudioFocus(focusListener)
        }
    }
}
