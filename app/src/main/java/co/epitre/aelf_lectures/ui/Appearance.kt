package co.epitre.aelf_lectures.ui

import android.content.Context
import android.content.res.AssetManager
import android.graphics.Typeface
import androidx.annotation.StyleRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.core.content.edit
import androidx.preference.PreferenceManager
import java.util.Locale

/**
 * Fonts the reader may choose, in "assets/fonts" with their licenses.
 *
 * "scale" compensates for the fonts which look larger than the other ones at the same size.
 */
enum class ReadingFont(
    val id: String,
    val title: String,
    val description: String,
    val scale: Float,
    private val files: Map<Int, String>
) {
    HANKEN("hanken", "Hanken Grotesk", "Sobre et moderne", 1f, mapOf(400 to "hanken-400", 500 to "hanken-500", 600 to "hanken-600")),
    NUNITO("nunito", "Nunito", "Ronde et douce", 1.02f, mapOf(0 to "nunito")),
    MONTSERRAT("montserrat", "Montserrat", "Large et claire", 0.92f, mapOf(400 to "montserrat-400", 500 to "montserrat-500", 600 to "montserrat-600")),
    LORA("lora", "Lora", "Comme dans un livre", 0.98f, mapOf(400 to "lora-400", 500 to "lora-500", 600 to "lora-600")),
    ATKINSON("atkinson", "Atkinson Hyperlegible", "Pour les yeux fatigués", 1f, mapOf(400 to "atkinson-400", 700 to "atkinson-700"));

    @OptIn(ExperimentalTextApi::class)
    fun family(assets: AssetManager): FontFamily = FontFamily(
        files.flatMap { (weight, file) ->
            if (weight != 0) {
                listOf(Font(path(file), assets, FontWeight(weight)))
            } else {
                // A single file has all the weights
                listOf(400, 500, 600).map {
                    Font(path(file), assets, FontWeight(it), variationSettings = FontVariation.Settings(FontVariation.weight(it)))
                }
            }
        }
    )

    fun typeface(assets: AssetManager): Typeface = Typeface.createFromAsset(assets, path(files.values.first()))

    /** The pages are loaded from the "assets" folder */
    val css: String
        get() = files.entries.joinToString("") { (weight, file) ->
            val weights = when (weight) {
                0 -> "200 1000"
                600 -> "600 700"
                else -> weight.toString()
            }
            "@font-face{font-family:\"$title\";font-weight:$weights;src:url(\"${path(file)}\");}"
        }

    private fun path(file: String) = "fonts/$file.ttf"
}

enum class LineSpacing(val id: String, val title: String, val height: Float) {
    TIGHT("serre", "Serré", 1.42f),
    NORMAL("normal", "Normal", 1.62f),
    WIDE("aere", "Aéré", 1.9f)
}

/** What the reader chose for the whole application: colors, font and space between the lines. */
object Appearance {
    const val KEY_PALETTE = "appearance_palette"
    const val KEY_FONT = "appearance_font"
    const val KEY_SPACING = "appearance_spacing"

    var palette by mutableStateOf(Palette.LINEN)
        private set
    var font by mutableStateOf(ReadingFont.HANKEN)
        private set
    var spacing by mutableStateOf(LineSpacing.NORMAL)
        private set

    private val families = mutableMapOf<ReadingFont, FontFamily>()
    private var assets: AssetManager? = null

    @JvmStatic
    fun load(context: Context) {
        assets = context.applicationContext.assets
        val prefs = PreferenceManager.getDefaultSharedPreferences(context.applicationContext)
        val paletteId = prefs.getString(KEY_PALETTE, null)
        val fontId = prefs.getString(KEY_FONT, null)
        val spacingId = prefs.getString(KEY_SPACING, null)
        palette = Palette.entries.firstOrNull { it.id == paletteId } ?: Palette.LINEN
        font = ReadingFont.entries.firstOrNull { it.id == fontId } ?: ReadingFont.HANKEN
        spacing = LineSpacing.entries.firstOrNull { it.id == spacingId } ?: LineSpacing.NORMAL
    }

    // Everything is up to date before the listeners of the preferences are called

    fun choose(context: Context, newPalette: Palette) {
        palette = newPalette
        save(context, KEY_PALETTE, newPalette.id)
    }

    fun choose(context: Context, newFont: ReadingFont) {
        font = newFont
        save(context, KEY_FONT, newFont.id)
    }

    fun choose(context: Context, newSpacing: LineSpacing) {
        spacing = newSpacing
        save(context, KEY_SPACING, newSpacing.id)
    }

    private fun save(context: Context, key: String, value: String) =
        PreferenceManager.getDefaultSharedPreferences(context.applicationContext).edit { putString(key, value) }

    @JvmStatic
    fun isAppearanceKey(key: String?): Boolean = key == KEY_PALETTE || key == KEY_FONT || key == KEY_SPACING

    fun family(font: ReadingFont = this.font): FontFamily {
        // Previews only
        val assets = assets ?: return FontFamily.Default
        return families.getOrPut(font) { font.family(assets) }
    }

    @JvmStatic
    fun typeface(context: Context): Typeface = font.typeface(context.assets)

    @JvmStatic
    @StyleRes
    fun paletteStyle(isDark: Boolean): Int = palette.style(isDark)

    @JvmStatic
    fun backgroundColor(isDark: Boolean): Int = palette.colors(isDark).background.toArgb()

    /** Colors and font of the pages displayed in a web view. The names are used in "common.css". */
    @JvmStatic
    fun pageCss(isDark: Boolean): String {
        val colors = palette.colors(isDark)
        return font.css + ":root{" +
            "--background:${css(colors.background)};" +
            "--surface:${css(colors.surface)};" +
            "--surface-soft:${css(colors.surfaceSoft)};" +
            "--ink:${css(colors.ink)};" +
            "--ink-soft:${css(colors.inkSoft)};" +
            "--accent:${css(colors.accent)};" +
            "--tint:${css(colors.tint)};" +
            "--line:${css(colors.line)};" +
            "--selection:${css(colors.accent)}47;" +
            "--font:\"${font.title}\",sans-serif;" +
            "--font-scale:${font.scale};" +
            "--line-height:${spacing.height};" +
            "}"
    }

    private fun css(color: Color) = String.format(Locale.ROOT, "#%06x", color.toArgb() and 0xffffff)
}
