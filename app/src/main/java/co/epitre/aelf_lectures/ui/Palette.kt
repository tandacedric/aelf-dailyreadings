package co.epitre.aelf_lectures.ui

import androidx.annotation.StyleRes
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import co.epitre.aelf_lectures.R

@Immutable
data class AelfColors(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceSoft: Color,
    val ink: Color,
    val inkSoft: Color,
    val line: Color,
    val accent: Color,
    val tint: Color,
    val onAccent: Color
)

/**
 * Colors the reader may choose. They are all muted on purpose: no pure white, no pure black, no
 * saturated color, and a contrast of at least 7 for the texts and 4.5 for everything else.
 *
 * Keep in sync with "values/palettes.xml", for the native screens.
 */
enum class Palette(
    val id: String,
    val title: String,
    @param:StyleRes private val lightStyle: Int,
    @param:StyleRes private val darkStyle: Int,
    private val light: AelfColors,
    private val dark: AelfColors
) {
    LINEN(
        "lin", "Lin", R.style.AelfPalette_Linen_Light, R.style.AelfPalette_Linen_Dark,
        AelfColors(
            isDark = false,
            background = Color(0xFFF4F2EC),
            surface = Color(0xFFFBFAF6),
            surfaceSoft = Color(0xFFEAE7DE),
            ink = Color(0xFF33383A),
            inkSoft = Color(0xFF626763),
            line = Color(0xFFE1DDD2),
            accent = Color(0xFF4A6B5F),
            tint = Color(0xFFDDE6DF),
            onAccent = Color(0xFFFAFAF5)
        ),
        AelfColors(
            isDark = true,
            background = Color(0xFF1B1E1D),
            surface = Color(0xFF242827),
            surfaceSoft = Color(0xFF2D3230),
            ink = Color(0xFFD9DAD3),
            inkSoft = Color(0xFF9EA39E),
            line = Color(0xFF343937),
            accent = Color(0xFFA5C0B3),
            tint = Color(0xFF33403A),
            onAccent = Color(0xFF1B2421)
        )
    ),
    SKY(
        "ciel", "Ciel", R.style.AelfPalette_Sky_Light, R.style.AelfPalette_Sky_Dark,
        AelfColors(
            isDark = false,
            background = Color(0xFFF1F4F6),
            surface = Color(0xFFFAFBFC),
            surfaceSoft = Color(0xFFE5EAEE),
            ink = Color(0xFF2F383E),
            inkSoft = Color(0xFF5D656B),
            line = Color(0xFFDBE1E6),
            accent = Color(0xFF48667D),
            tint = Color(0xFFDAE5EC),
            onAccent = Color(0xFFF8FAFB)
        ),
        AelfColors(
            isDark = true,
            background = Color(0xFF181C1F),
            surface = Color(0xFF20262A),
            surfaceSoft = Color(0xFF293035),
            ink = Color(0xFFD6DBDE),
            inkSoft = Color(0xFF9AA3A9),
            line = Color(0xFF303840),
            accent = Color(0xFFA3BFD3),
            tint = Color(0xFF2C3A45),
            onAccent = Color(0xFF17212A)
        )
    ),
    CLAY(
        "terre", "Terre", R.style.AelfPalette_Clay_Light, R.style.AelfPalette_Clay_Dark,
        AelfColors(
            isDark = false,
            background = Color(0xFFF5F0EA),
            surface = Color(0xFFFCF9F5),
            surfaceSoft = Color(0xFFECE4DB),
            ink = Color(0xFF3A332E),
            inkSoft = Color(0xFF6A615A),
            line = Color(0xFFE4DAD0),
            accent = Color(0xFF87573F),
            tint = Color(0xFFEFDED3),
            onAccent = Color(0xFFFCF8F4)
        ),
        AelfColors(
            isDark = true,
            background = Color(0xFF1E1A18),
            surface = Color(0xFF282321),
            surfaceSoft = Color(0xFF322C29),
            ink = Color(0xFFDED7D1),
            inkSoft = Color(0xFFA59C95),
            line = Color(0xFF3A3330),
            accent = Color(0xFFD6AD97),
            tint = Color(0xFF43342C),
            onAccent = Color(0xFF2A1D16)
        )
    ),
    LAVENDER(
        "lavande", "Lavande", R.style.AelfPalette_Lavender_Light, R.style.AelfPalette_Lavender_Dark,
        AelfColors(
            isDark = false,
            background = Color(0xFFF3F1F6),
            surface = Color(0xFFFBFAFC),
            surfaceSoft = Color(0xFFE8E5EE),
            ink = Color(0xFF36333D),
            inkSoft = Color(0xFF64606B),
            line = Color(0xFFDFDBE6),
            accent = Color(0xFF685C86),
            tint = Color(0xFFE3DEED),
            onAccent = Color(0xFFFAF9FC)
        ),
        AelfColors(
            isDark = true,
            background = Color(0xFF1B1A1F),
            surface = Color(0xFF242329),
            surfaceSoft = Color(0xFF2E2C34),
            ink = Color(0xFFDAD8E0),
            inkSoft = Color(0xFFA09DA9),
            line = Color(0xFF35333D),
            accent = Color(0xFFBDB2D9),
            tint = Color(0xFF383347),
            onAccent = Color(0xFF221E2E)
        )
    ),
    PAPER(
        "papier", "Papier", R.style.AelfPalette_Paper_Light, R.style.AelfPalette_Paper_Dark,
        AelfColors(
            isDark = false,
            background = Color(0xFFF3EAD8),
            surface = Color(0xFFFAF4E7),
            surfaceSoft = Color(0xFFE9DEC8),
            ink = Color(0xFF3F3628),
            inkSoft = Color(0xFF655A44),
            line = Color(0xFFE0D4BC),
            accent = Color(0xFF75592A),
            tint = Color(0xFFE9D9B6),
            onAccent = Color(0xFFFBF6EA)
        ),
        AelfColors(
            isDark = true,
            background = Color(0xFF1D1A14),
            surface = Color(0xFF27231B),
            surfaceSoft = Color(0xFF312C22),
            ink = Color(0xFFDDD5C4),
            inkSoft = Color(0xFFA49B88),
            line = Color(0xFF393327),
            accent = Color(0xFFD0B57E),
            tint = Color(0xFF403721),
            onAccent = Color(0xFF281F0C)
        )
    ),
    STONE(
        "pierre", "Pierre", R.style.AelfPalette_Stone_Light, R.style.AelfPalette_Stone_Dark,
        AelfColors(
            isDark = false,
            background = Color(0xFFF4F4F3),
            surface = Color(0xFFFCFCFB),
            surfaceSoft = Color(0xFFE9E9E7),
            ink = Color(0xFF2E3031),
            inkSoft = Color(0xFF616364),
            line = Color(0xFFDFDFDD),
            accent = Color(0xFF4B5457),
            tint = Color(0xFFE0E4E5),
            onAccent = Color(0xFFFAFBFB)
        ),
        AelfColors(
            isDark = true,
            background = Color(0xFF191A1A),
            surface = Color(0xFF222424),
            surfaceSoft = Color(0xFF2C2E2E),
            ink = Color(0xFFD8D9D8),
            inkSoft = Color(0xFF9D9F9F),
            line = Color(0xFF333535),
            accent = Color(0xFFB7C0C2),
            tint = Color(0xFF353A3B),
            onAccent = Color(0xFF1C2021)
        )
    );

    fun colors(isDark: Boolean): AelfColors = if (isDark) dark else light

    @StyleRes
    fun style(isDark: Boolean): Int = if (isDark) darkStyle else lightStyle
}
