package co.epitre.aelf_lectures.speech

import android.content.ContentValues
import android.content.Context
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale

/**
 * Saves a reading as an audio file, said by the voice of the reader: to listen to it anywhere, or to
 * send it to someone.
 */
object AudioExport {
    private const val TAG = "AudioExport"
    private const val FOLDER = "AELF"
    private const val MIME_TYPE = "audio/mp4"
    private const val PAUSE_MS = 450

    /** From 0 to 1, null when there is nothing to do */
    var progress by mutableStateOf<Float?>(null)
        private set

    private val scope: CoroutineScope = MainScope()
    private var job: Job? = null

    /** Calls back on the main thread, with null on failure. Only one export at a time. */
    fun start(context: Context, tracks: List<SpeechTrack>, title: String, onDone: (Uri?) -> Unit) {
        if (job?.isActive == true || tracks.isEmpty()) {
            return
        }
        val app = context.applicationContext
        progress = 0f
        job = scope.launch {
            val uri = try {
                withContext(Dispatchers.IO) { export(app, tracks, title) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to save the audio", e)
                null
            } finally {
                progress = null
            }
            onDone(uri)
        }
    }

    private suspend fun export(context: Context, tracks: List<SpeechTrack>, title: String): Uri {
        val folder = File(context.cacheDir, "audio-export").apply { deleteRecursively(); mkdirs() }
        try {
            val segments = tracks.flatMap { it.segments }
            val sounds = synthesize(context, segments, folder)
            val result = File(folder, "result.m4a")
            encode(sounds, segments, result)
            return store(context, result, title)
        } finally {
            folder.deleteRecursively()
        }
    }

    //
    // 1. Say everything into files
    //

    private suspend fun synthesize(context: Context, segments: List<SpeechSegment>, folder: File): List<File> {
        val started = CompletableDeferred<Int>()
        val tts = TextToSpeech(context) { started.complete(it) }
        try {
            if (started.await() != TextToSpeech.SUCCESS || tts.setLanguage(Locale.FRANCE) < TextToSpeech.LANG_AVAILABLE) {
                throw IOException("There is no french voice")
            }
            val done = CompletableDeferred<Unit>()
            tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) = Unit

                override fun onDone(utteranceId: String?) {
                    val index = utteranceId?.toIntOrNull() ?: return
                    scope.launch { progress = 0.95f * (index + 1) / segments.size }
                    if (index == segments.lastIndex) {
                        done.complete(Unit)
                    }
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    done.completeExceptionally(IOException("Failed to say $utteranceId"))
                }
            })

            Speech.applyRate(tts, context)
            val files = segments.mapIndexed { index, segment ->
                Speech.applyVoice(tts, context, segment)
                File(folder, "$index.wav").also {
                    if (tts.synthesizeToFile(segment.text, Bundle(), it, "$index") != TextToSpeech.SUCCESS) {
                        throw IOException("Failed to say the segment $index")
                    }
                }
            }
            done.await()
            return files
        } finally {
            tts.shutdown()
        }
    }

    //
    // 2. Put them one after the other
    //

    private class Sound(val sampleRate: Int, val samples: ShortArray)

    private fun encode(sounds: List<File>, segments: List<SpeechSegment>, output: File) {
        var encoder: Encoder? = null
        try {
            sounds.forEachIndexed { index, file ->
                val sound = readWav(file)
                val current = encoder ?: Encoder(output, sound.sampleRate).also { encoder = it }
                current.write(resample(sound, current.sampleRate))
                if (segments[index].endsParagraph) {
                    current.write(ShortArray(current.sampleRate * PAUSE_MS / 1000))
                }
                file.delete()
            }
            encoder?.finish() ?: throw IOException("There is nothing to save")
        } finally {
            encoder?.release()
        }
    }

    private fun readWav(file: File): Sound {
        val buffer = ByteBuffer.wrap(file.readBytes()).order(ByteOrder.LITTLE_ENDIAN)
        if (buffer.remaining() < 12) {
            throw IOException("Empty sound")
        }
        var sampleRate = 0
        var channels = 1
        buffer.position(12) // RIFF....WAVE
        while (buffer.remaining() >= 8) {
            val chunk = buffer.int
            val size = buffer.int
            if (chunk == 0x20746D66) { // "fmt "
                val start = buffer.position()
                channels = buffer.getShort(start + 2).toInt().coerceAtLeast(1)
                sampleRate = buffer.getInt(start + 4)
                if (buffer.getShort(start + 14).toInt() != 16) {
                    throw IOException("Unsupported sound format")
                }
            } else if (chunk == 0x61746164) { // "data"
                val length = if (size in 1..buffer.remaining()) size else buffer.remaining()
                val samples = ShortArray(length / 2 / channels)
                for (i in samples.indices) {
                    samples[i] = buffer.getShort(buffer.position() + i * 2 * channels)
                }
                if (sampleRate <= 0) {
                    throw IOException("Unknown sample rate")
                }
                return Sound(sampleRate, samples)
            }
            buffer.position((buffer.position().toLong() + size + (size and 1)).coerceIn(0, buffer.limit().toLong()).toInt())
        }
        throw IOException("There is no sound in the file")
    }

    // Two voices may not have the same quality
    private fun resample(sound: Sound, sampleRate: Int): ShortArray {
        if (sound.sampleRate == sampleRate || sound.samples.isEmpty()) {
            return sound.samples
        }
        val ratio = sound.sampleRate.toDouble() / sampleRate
        return ShortArray((sound.samples.size / ratio).toInt()) { i ->
            val position = i * ratio
            val index = position.toInt()
            val next = sound.samples[(index + 1).coerceAtMost(sound.samples.lastIndex)]
            (sound.samples[index] + (next - sound.samples[index]) * (position - index)).toInt().toShort()
        }
    }

    /** PCM to AAC */
    private class Encoder(output: File, val sampleRate: Int) {
        private val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
        private val muxer = MediaMuxer(output.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        private val info = MediaCodec.BufferInfo()
        private var track = -1
        private var written = 0L

        init {
            val format = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, sampleRate, 1)
            format.setInteger(MediaFormat.KEY_BIT_RATE, 64_000)
            format.setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            codec.start()
        }

        fun write(samples: ShortArray) {
            var offset = 0
            while (offset < samples.size) {
                offset += queue(samples, offset, 0)
                drain(false)
            }
        }

        fun finish() {
            while (queue(ShortArray(0), 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM) < 0) {
                drain(false)
            }
            drain(true)
            muxer.stop()
        }

        fun release() {
            codec.release()
            muxer.release()
        }

        /** Returns the number of samples which were taken, or -1 when the end can not be queued yet */
        private fun queue(samples: ShortArray, offset: Int, flags: Int): Int {
            val isEnd = flags != 0
            val index = codec.dequeueInputBuffer(TIMEOUT_US)
            if (index < 0) {
                return if (isEnd) -1 else 0
            }
            val buffer = codec.getInputBuffer(index) ?: throw IOException("No encoding buffer")
            buffer.clear()
            val count = (samples.size - offset).coerceAtMost(buffer.remaining() / 2)
            buffer.order(ByteOrder.nativeOrder()).asShortBuffer().put(samples, offset, count)
            codec.queueInputBuffer(index, 0, count * 2, written * 1_000_000 / sampleRate, flags)
            written += count
            return count
        }

        private fun drain(untilEnd: Boolean) {
            while (true) {
                val index = codec.dequeueOutputBuffer(info, if (untilEnd) TIMEOUT_US else 0)
                if (index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    track = muxer.addTrack(codec.outputFormat)
                    muxer.start()
                } else if (index >= 0) {
                    val isConfig = info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0
                    if (info.size > 0 && !isConfig && track >= 0) {
                        muxer.writeSampleData(track, codec.getOutputBuffer(index)!!, info)
                    }
                    codec.releaseOutputBuffer(index, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) {
                        return
                    }
                } else if (!untilEnd) {
                    return
                }
            }
        }

        private companion object {
            const val TIMEOUT_US = 10_000L
        }
    }

    //
    // 3. Make it available to the other applications
    //

    private fun store(context: Context, file: File, title: String): Uri {
        val name = title.replace(Regex("[\\\\/:*?\"<>|\\n«»]+"), " ").replace(Regex("\\s+"), " ").trim().take(80) + ".m4a"
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            // The shared folder would require one more permission
            val target = File(File(context.getExternalFilesDir(Environment.DIRECTORY_MUSIC), FOLDER).apply { mkdirs() }, name)
            file.copyTo(target, overwrite = true)
            return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", target)
        }

        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Audio.Media.DISPLAY_NAME, name)
            put(MediaStore.Audio.Media.MIME_TYPE, MIME_TYPE)
            put(MediaStore.Audio.Media.TITLE, title)
            put(MediaStore.Audio.Media.ARTIST, FOLDER)
            put(MediaStore.Audio.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MUSIC}/$FOLDER")
            put(MediaStore.Audio.Media.IS_PENDING, 1)
        }
        val collection = MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val uri = resolver.insert(collection, values) ?: throw IOException("Failed to create the audio file")
        try {
            (resolver.openOutputStream(uri) ?: throw IOException("Failed to write the audio file")).use { output ->
                file.inputStream().use { it.copyTo(output) }
            }
            resolver.update(uri, ContentValues().apply { put(MediaStore.Audio.Media.IS_PENDING, 0) }, null, null)
        } catch (e: Exception) {
            resolver.delete(uri, null, null)
            throw e
        }
        return uri
    }
}
