package co.epitre.aelf_lectures.notes

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Writes what is said, until the reader stops. The services stop listening at the first silence:
 * they are started again as long as the reader is speaking. The microphone permission must have been
 * granted.
 */
class Dictation(private val context: Context, private val onText: (String) -> Unit, private val onProblem: (String) -> Unit) {
    var isActive by mutableStateOf(false)
        private set

    /** What is being understood, which may still change */
    var partial by mutableStateOf("")
        private set

    /** From 0 to 1 */
    var level by mutableFloatStateOf(0f)
        private set

    /** The voice never leaves the phone */
    var isOnDevice by mutableStateOf(false)
        private set

    private val mainThread = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var isStopping = false
    private var canUseDevice = true
    private var silentRounds = 0
    private var busyRounds = 0

    private val listenAgain = Runnable { listen() }
    private val giveUpWaiting = Runnable { end() }

    fun start() {
        if (isActive) {
            return
        }
        isActive = true
        isStopping = false
        silentRounds = 0
        busyRounds = 0
        partial = ""
        openRecognizer()
    }

    /** The last words may still be on their way */
    fun stop() {
        if (!isActive || isStopping) {
            return
        }
        isStopping = true
        mainThread.removeCallbacks(listenAgain)
        recognizer?.stopListening()
        mainThread.postDelayed(giveUpWaiting, 1800)
    }

    /** Stop at once, and keep what was understood so far */
    fun end() {
        if (!isActive) {
            return
        }
        keepPartial()
        mainThread.removeCallbacks(listenAgain)
        mainThread.removeCallbacks(giveUpWaiting)
        recognizer?.destroy()
        recognizer = null
        level = 0f
        isActive = false
    }

    private fun openRecognizer() {
        recognizer?.destroy()
        isOnDevice = canUseDevice && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
        val newRecognizer = when {
            isOnDevice && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            SpeechRecognizer.isRecognitionAvailable(context) -> SpeechRecognizer.createSpeechRecognizer(context)
            else -> null
        }
        recognizer = newRecognizer
        if (newRecognizer == null) {
            fail("La dictée n’est pas disponible sur ce téléphone. Tu peux enregistrer ta voix à la place.")
            return
        }
        newRecognizer.setRecognitionListener(listener)
        listen()
    }

    private fun listen() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fr-FR")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                putExtra(RecognizerIntent.EXTRA_ENABLE_FORMATTING, RecognizerIntent.FORMATTING_OPTIMIZE_QUALITY)
            }
        }
        recognizer?.startListening(intent)
    }

    private fun keepPartial() {
        val text = partial
        partial = ""
        if (text.isNotBlank()) {
            onText(text)
        }
    }

    private fun next(delay: Long = 60) {
        if (isStopping) {
            end()
        } else {
            mainThread.postDelayed(listenAgain, delay)
        }
    }

    private fun fail(message: String) {
        end()
        onProblem(message)
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) = Unit
        override fun onBeginningOfSpeech() = Unit
        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEndOfSpeech() = Unit
        override fun onEvent(eventType: Int, params: Bundle?) = Unit

        override fun onRmsChanged(rmsdB: Float) {
            level = ((rmsdB + 2) / 12).coerceIn(0f, 1f)
        }

        override fun onPartialResults(results: Bundle?) {
            results.text()?.let { partial = it }
        }

        override fun onResults(results: Bundle?) {
            if (!isActive) {
                return
            }
            // Some services forget the last words
            partial = results.text() ?: partial
            silentRounds = if (partial.isBlank()) silentRounds + 1 else 0
            busyRounds = 0
            keepPartial()
            next()
        }

        override fun onError(error: Int) {
            if (!isActive) {
                return
            }
            Log.d(TAG, "Recognition error $error, on device: $isOnDevice")
            if (isStopping) {
                end()
                return
            }
            when (error) {
                SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                    silentRounds = if (partial.isBlank()) silentRounds + 1 else 0
                    keepPartial()
                    if (silentRounds >= MAX_SILENT_ROUNDS) {
                        fail("Je n’entends plus rien, j’ai arrêté d’écouter")
                    } else {
                        next()
                    }
                }
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY, SpeechRecognizer.ERROR_CLIENT -> {
                    busyRounds++
                    if (busyRounds > MAX_BUSY_ROUNDS) fail("Le micro est déjà utilisé par une autre application") else next(500)
                }
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> fail("L’accès au micro est refusé")
                SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                    fail("La dictée a besoin d’Internet sur ce téléphone. Tu peux enregistrer ta voix à la place.")
                else -> if (isOnDevice) {
                    // French is not installed: use the service of the phone
                    canUseDevice = false
                    openRecognizer()
                } else {
                    fail("La dictée en français n’est pas disponible. Tu peux enregistrer ta voix à la place.")
                }
            }
        }

        private fun Bundle?.text(): String? =
            this?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.takeIf { it.isNotBlank() }
    }

    private companion object {
        const val TAG = "Dictation"
        const val MAX_SILENT_ROUNDS = 3
        const val MAX_BUSY_ROUNDS = 4
    }
}
