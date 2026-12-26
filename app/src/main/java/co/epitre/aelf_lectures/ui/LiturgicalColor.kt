package co.epitre.aelf_lectures.ui

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import androidx.preference.PreferenceManager

/**
 * The colors of the liturgy, tuned to be readable on the soft background of the application.
 */
enum class LiturgicalColor(
    val key: String,
    private val lightAccent: Long,
    private val darkAccent: Long
) {
    GREEN("vert", 0xFF3B7257, 0xFF93CBAE),
    RED("rouge", 0xFFA9383F, 0xFFF0A0A1),
    PURPLE("violet", 0xFF674883, 0xFFC9AEE2),
    WHITE("blanc", 0xFF85651F, 0xFFE3C88A),
    PINK("rose", 0xFF9F4768, 0xFFF0AEC8),
    BLACK("noir", 0xFF4A505E, 0xFFBCC2D0);

    fun accent(dark: Boolean): Int = (if (dark) darkAccent else lightAccent).toInt()

    companion object {
        @JvmStatic
        fun fromKey(key: String?): LiturgicalColor? = entries.firstOrNull { it.key == key }
    }
}

/** The liturgical color of the day, remembered for the notifications */
object DayAccent {
    private const val KEY_DAY_COLOR = "day_liturgical_color"

    var color by mutableStateOf(LiturgicalColor.RED)
        private set

    @JvmStatic
    fun load(context: Context) {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context.applicationContext)
        LiturgicalColor.fromKey(prefs.getString(KEY_DAY_COLOR, null))?.let { color = it }
    }

    @JvmStatic
    fun update(context: Context, newColor: LiturgicalColor) {
        if (newColor == color) {
            return
        }
        color = newColor
        PreferenceManager.getDefaultSharedPreferences(context.applicationContext).edit {
            putString(KEY_DAY_COLOR, newColor.key)
        }
    }

    @JvmStatic
    fun accent(dark: Boolean): Int = color.accent(dark)
}
