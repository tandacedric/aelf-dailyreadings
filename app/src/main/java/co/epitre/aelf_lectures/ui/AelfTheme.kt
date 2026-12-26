package co.epitre.aelf_lectures.ui

import android.content.Context
import android.content.ContextWrapper
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import co.epitre.aelf_lectures.base.BaseActivity
import kotlinx.coroutines.launch

private val LocalAelfColors = staticCompositionLocalOf { Palette.LINEN.colors(false) }

object Aelf {
    val colors: AelfColors
        @Composable get() = LocalAelfColors.current
}

private tailrec fun Context.findBaseActivity(): BaseActivity? = when (this) {
    is BaseActivity -> this
    is ContextWrapper -> baseContext.findBaseActivity()
    else -> null
}

/** Follows the "night mode" setting of the application, which may differ from the system. */
@Composable
fun isAppInDarkTheme(): Boolean {
    val context = LocalContext.current
    val activity = remember(context) { context.findBaseActivity() }
    return activity?.nightMode ?: isSystemInDarkTheme()
}

@Composable
fun AelfTheme(content: @Composable () -> Unit) {
    val dark = isAppInDarkTheme()
    val target = Appearance.palette.colors(dark)
    // Going from a palette to another one is smooth
    val background by animateColorAsState(target.background, tween(350), label = "background")
    val accent by animateColorAsState(target.accent, tween(350), label = "accent")
    val colors = target.copy(background = background, accent = accent)

    val base = if (dark) darkColorScheme() else lightColorScheme()
    val scheme = base.copy(
        primary = colors.accent,
        onPrimary = colors.onAccent,
        primaryContainer = colors.tint,
        onPrimaryContainer = colors.ink,
        secondary = colors.accent,
        onSecondary = colors.onAccent,
        secondaryContainer = colors.tint,
        onSecondaryContainer = colors.ink,
        tertiary = colors.accent,
        tertiaryContainer = colors.tint,
        onTertiaryContainer = colors.ink,
        background = colors.background,
        onBackground = colors.ink,
        surface = colors.surface,
        onSurface = colors.ink,
        surfaceVariant = colors.surfaceSoft,
        onSurfaceVariant = colors.inkSoft,
        surfaceContainer = colors.surface,
        surfaceContainerLow = colors.surface,
        surfaceContainerLowest = colors.surface,
        surfaceContainerHigh = colors.surfaceSoft,
        surfaceContainerHighest = colors.surfaceSoft,
        outline = colors.inkSoft,
        outlineVariant = colors.line
    )

    CompositionLocalProvider(LocalAelfColors provides colors) {
        MaterialTheme(colorScheme = scheme, typography = typography(Appearance.family())) {
            CompositionLocalProvider(
                LocalIndication provides if (dark) DarkVeil else LightVeil,
                LocalRippleConfiguration provides null,
                content = content
            )
        }
    }
}

/** What is touched is veiled for a moment, instead of the waves of Material. */
private data class Veil(private val color: androidx.compose.ui.graphics.Color) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = VeilNode(interactionSource, color)
}

private val LightVeil = Veil(androidx.compose.ui.graphics.Color(0x0F000000))
private val DarkVeil = Veil(androidx.compose.ui.graphics.Color(0x14FFFFFF))

private class VeilNode(
    private val interactionSource: InteractionSource,
    private val color: androidx.compose.ui.graphics.Color
) : Modifier.Node(), DrawModifierNode {
    private var isPressed = false
    private var isFocused = false

    override fun onAttach() {
        coroutineScope.launch {
            interactionSource.interactions.collect {
                when (it) {
                    is PressInteraction.Press -> isPressed = true
                    is PressInteraction.Release, is PressInteraction.Cancel -> isPressed = false
                    is FocusInteraction.Focus -> isFocused = true
                    is FocusInteraction.Unfocus -> isFocused = false
                }
                invalidateDraw()
            }
        }
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        if (isPressed || isFocused) {
            drawRect(color)
        }
    }
}

/** A single family, few sizes: the hierarchy comes from the space around the texts. */
object AelfType {
    private fun style(size: Int, height: Int, weight: FontWeight = FontWeight.Normal, spacing: Float = 0f): TextStyle {
        val scale = Appearance.font.scale
        return TextStyle(
            fontFamily = Appearance.family(), fontWeight = weight,
            fontSize = (size * scale).sp, lineHeight = height.sp, letterSpacing = spacing.sp
        )
    }

    val greeting get() = style(34, 41, spacing = -0.7f)
    val screenTitle get() = style(30, 37, spacing = -0.5f)
    val reading get() = style(24, 32, FontWeight.Medium, -0.3f)
    val question get() = style(21, 28, FontWeight.Medium, -0.2f)
    val cardTitle get() = style(17, 24, FontWeight.Medium)
    val scripture get() = style(18, 29)
    val section get() = style(16, 22, FontWeight.SemiBold)
    val body get() = style(15, 23)
    val label get() = style(15, 20, FontWeight.Medium)
    val small get() = style(13, 19)
}

private fun typography(family: FontFamily) = Typography().run {
    copy(
        displayLarge = displayLarge.copy(fontFamily = family), displayMedium = displayMedium.copy(fontFamily = family),
        displaySmall = displaySmall.copy(fontFamily = family), headlineLarge = headlineLarge.copy(fontFamily = family),
        headlineMedium = headlineMedium.copy(fontFamily = family), headlineSmall = headlineSmall.copy(fontFamily = family),
        titleLarge = titleLarge.copy(fontFamily = family), titleMedium = titleMedium.copy(fontFamily = family),
        titleSmall = titleSmall.copy(fontFamily = family), bodyLarge = bodyLarge.copy(fontFamily = family),
        bodyMedium = bodyMedium.copy(fontFamily = family), bodySmall = bodySmall.copy(fontFamily = family),
        labelLarge = labelLarge.copy(fontFamily = family), labelMedium = labelMedium.copy(fontFamily = family),
        labelSmall = labelSmall.copy(fontFamily = family)
    )
}
