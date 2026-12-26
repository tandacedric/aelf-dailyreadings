package co.epitre.aelf_lectures.notes

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import co.epitre.aelf_lectures.speech.Speech
import java.io.IOException

/** Listens to the voice notes, one at a time. */
class RecordingPlayer(private val context: Context) {
    var current by mutableStateOf<String?>(null)
        private set

    var isPlaying by mutableStateOf(false)
        private set

    /** From 0 to 1 */
    var progress by mutableFloatStateOf(0f)
        private set

    private val mainThread = Handler(Looper.getMainLooper())
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var player: MediaPlayer? = null

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        if (change < 0) {
            mainThread.post { pause() }
        }
    }

    private val tick = object : Runnable {
        override fun run() {
            val player = player ?: return
            progress = player.currentPosition / player.duration.coerceAtLeast(1).toFloat()
            mainThread.postDelayed(this, 60)
        }
    }

    /** Returns false when the recording can not be read */
    fun toggle(recording: Recording): Boolean {
        if (current == recording.fileName) {
            if (isPlaying) pause() else play()
            return true
        }
        stop()
        val newPlayer = MediaPlayer()
        try {
            newPlayer.setAudioAttributes(
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
            )
            newPlayer.setDataSource(recording.file(context).absolutePath)
            newPlayer.prepare()
        } catch (e: IOException) {
            Log.e("RecordingPlayer", "Failed to read a voice note", e)
            newPlayer.release()
            return false
        }
        newPlayer.setOnCompletionListener { stop() }
        player = newPlayer
        current = recording.fileName
        play()
        return true
    }

    private fun play() {
        val player = player ?: return
        Speech.pause()
        @Suppress("DEPRECATION")
        val focus = audioManager.requestAudioFocus(focusListener, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
        if (focus != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
            return
        }
        player.start()
        isPlaying = true
        mainThread.removeCallbacks(tick)
        mainThread.post(tick)
    }

    fun pause() {
        player?.pause()
        isPlaying = false
        mainThread.removeCallbacks(tick)
        @Suppress("DEPRECATION")
        audioManager.abandonAudioFocus(focusListener)
    }

    fun seek(position: Float) {
        val player = player ?: return
        progress = position.coerceIn(0f, 1f)
        player.seekTo((progress * player.duration).toInt())
    }

    fun stop() {
        if (player == null) {
            return
        }
        pause()
        player?.release()
        player = null
        current = null
        progress = 0f
    }
}
