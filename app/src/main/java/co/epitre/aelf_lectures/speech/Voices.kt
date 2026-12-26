package co.epitre.aelf_lectures.speech

import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import android.util.Log
import java.util.Locale

data class SpeechVoice(
    val id: String,
    /** A first name: easier to remember than "fr-fr-x-frd-local" */
    val name: String,
    /** Ex: "Voix féminine · France" */
    val description: String
)

/** The french voices installed on the phone, under friendly names. */
internal object Voices {
    private const val TAG = "Voices"

    private enum class Kind(val label: String?, val names: List<String>) {
        FEMALE("Voix féminine", listOf("Claire", "Marie", "Agnès", "Lucie", "Anne", "Thérèse", "Cécile", "Élisabeth")),
        MALE("Voix masculine", listOf("Paul", "Jean", "Luc", "Étienne", "Benoît", "François", "Martin", "Dominique")),
        UNKNOWN(null, emptyList())
    }

    // The engines do not tell who is speaking, but their voices have well known codes
    private val FEMALE_CODES = Regex("fr-fr-x-(fra|frc|vlf)|fr-ca-x-(caa|cac)|smtf|female", RegexOption.IGNORE_CASE)
    private val MALE_CODES = Regex("fr-fr-x-(frb|frd)|fr-ca-x-(cab|cad)|smtm|(^|[^e])male", RegexOption.IGNORE_CASE)

    fun installed(tts: TextToSpeech): List<Voice> = try {
        tts.voices.orEmpty().filter {
            it.locale.language in setOf("fr", "fra")
                && !it.features.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)
                && !it.isNetworkConnectionRequired
        }.sortedWith(compareByDescending<Voice> { it.locale.country in setOf("FR", "FRA") }.thenByDescending { it.quality }.thenBy { it.name })
    } catch (e: RuntimeException) {
        // Some engines are not able to list their voices
        Log.w(TAG, "Failed to list the voices", e)
        emptyList()
    }

    fun describe(voices: List<Voice>): List<SpeechVoice> {
        // The same person may be there twice: "fr-FR-language" is an alias of the default voice
        val people = voices.filterNot { it.name.endsWith("-language") }.ifEmpty { voices }
        val used = mutableMapOf<Kind, Int>()
        return people.map { voice ->
            val kind = when {
                FEMALE_CODES.containsMatchIn(voice.name) -> Kind.FEMALE
                MALE_CODES.containsMatchIn(voice.name) -> Kind.MALE
                else -> Kind.UNKNOWN
            }
            val index = used.getOrElse(kind) { 0 }
            used[kind] = index + 1
            SpeechVoice(
                id = voice.name,
                name = kind.names.getOrNull(index) ?: "Voix ${index + 1}",
                description = listOfNotNull(kind.label, voice.locale.getDisplayCountry(Locale.FRENCH).ifEmpty { null }).joinToString(" · ")
            )
        }
    }

    fun find(tts: TextToSpeech, id: String?): Voice? = try {
        id?.let { tts.voices?.firstOrNull { voice -> voice.name == it } }
    } catch (e: RuntimeException) {
        Log.w(TAG, "Failed to find the voice $id", e)
        null
    }
}
