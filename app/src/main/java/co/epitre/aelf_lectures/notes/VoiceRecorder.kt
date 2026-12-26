package co.epitre.aelf_lectures.notes

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File
import java.io.IOException
import kotlin.math.sqrt

/** Records a voice note. The microphone permission must have been granted. */
class VoiceRecorder(private val context: Context) {
    var isActive by mutableStateOf(false)
        private set

    var isPaused by mutableStateOf(false)
        private set

    var elapsedMs by mutableLongStateOf(0)
        private set

    /** Loudness since the beginning, from 0 to 100 */
    val levels = mutableStateListOf<Int>()

    private val mainThread = Handler(Looper.getMainLooper())
    private var recorder: MediaRecorder? = null
    private var file: File? = null
    private var createdAt = 0L
    private var lastTick = 0L

    private val tick = object : Runnable {
        override fun run() {
            val now = SystemClock.elapsedRealtime()
            if (!isPaused) {
                elapsedMs += now - lastTick
                val amplitude = recorder?.maxAmplitude ?: 0
                levels.add((sqrt(amplitude / 32767f) * 100).toInt().coerceIn(0, 100))
            }
            lastTick = now
            mainThread.postDelayed(this, TICK_MS)
        }
    }

    /** Returns false when the microphone can not be used, because of a phone call for instance */
    fun start(): Boolean {
        createdAt = System.currentTimeMillis()
        val target = File(Recording.folder(context), "$createdAt.m4a")
        @Suppress("DEPRECATION")
        val newRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(context) else MediaRecorder()
        try {
            newRecorder.setAudioSource(MediaRecorder.AudioSource.MIC)
            newRecorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            newRecorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            newRecorder.setAudioChannels(1)
            newRecorder.setAudioSamplingRate(44100)
            newRecorder.setAudioEncodingBitRate(64000)
            newRecorder.setOutputFile(target.absolutePath)
            newRecorder.prepare()
            newRecorder.start()
        } catch (e: IOException) {
            return fail(newRecorder, target, e)
        } catch (e: RuntimeException) {
            return fail(newRecorder, target, e)
        }
        recorder = newRecorder
        file = target
        levels.clear()
        elapsedMs = 0
        isPaused = false
        isActive = true
        lastTick = SystemClock.elapsedRealtime()
        mainThread.postDelayed(tick, TICK_MS)
        return true
    }

    private fun fail(recorder: MediaRecorder, file: File, e: Exception): Boolean {
        Log.e(TAG, "Failed to record", e)
        recorder.release()
        file.delete()
        return false
    }

    fun togglePause() {
        val current = recorder ?: return
        if (isPaused) current.resume() else current.pause()
        isPaused = !isPaused
    }

    /** Returns null when there is nothing to keep */
    fun finish(): Recording? {
        val current = recorder ?: return null
        val recorded = file ?: return null
        val duration = elapsedMs
        val isValid = try {
            current.stop()
            duration >= MIN_DURATION_MS
        } catch (e: RuntimeException) {
            // Stopped too early: the file is not valid
            false
        }
        release()
        if (!isValid) {
            recorded.delete()
            return null
        }
        return Recording(recorded.name, duration, Recording.toPeaks(levels), createdAt)
    }

    fun cancel() {
        val recorded = file
        try {
            recorder?.stop()
        } catch (e: RuntimeException) {
            Log.d(TAG, "Nothing was recorded", e)
        }
        release()
        recorded?.delete()
    }

    private fun release() {
        mainThread.removeCallbacks(tick)
        recorder?.release()
        recorder = null
        file = null
        isActive = false
    }

    private companion object {
        const val TAG = "VoiceRecorder"
        const val TICK_MS = 80L
        const val MIN_DURATION_MS = 600L
    }
}
