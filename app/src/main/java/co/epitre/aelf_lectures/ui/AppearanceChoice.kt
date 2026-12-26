package co.epitre.aelf_lectures.ui

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import androidx.preference.PreferenceManager
import co.epitre.aelf_lectures.LecturesActivity
import co.epitre.aelf_lectures.base.ComposeSectionFragment
import co.epitre.aelf_lectures.settings.SettingsActivity
import co.epitre.aelf_lectures.shell.Links
import co.epitre.aelf_lectures.shell.NavTab

private val ZOOMS = listOf(100, 110, 120, 135, 150, 175, 200, 250, 300, 400, 500, 700)
/** Size of the text of the pages, shared with the "two fingers" gesture */
object TextZoom {
    private const val KEY = SettingsActivity.KEY_PREF_DISP_FONT_SIZE

    private fun prefs(context: Context) = PreferenceManager.getDefaultSharedPreferences(context.applicationContext)

    fun smaller(context: Context) = change(context) { current -> ZOOMS.lastOrNull { it < current } }

    fun larger(context: Context) = change(context) { current -> ZOOMS.firstOrNull { it > current } }

    private fun change(context: Context, next: (Int) -> Int?) {
        val prefs = prefs(context)
        next(prefs.getInt(KEY, 100))?.let { prefs.edit { putInt(KEY, it) } }
    }
}

private val MODES = listOf("auto" to "Auto", "day" to "Clair", "night" to "Sombre")

/** Colors, light, font, size: everything which changes how the texts look. Applied at once. */
@Composable
fun AppearanceChoice(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val colors = Aelf.colors
    val prefs = remember { PreferenceManager.getDefaultSharedPreferences(context.applicationContext) }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(26.dp)) {
        ZoomChoice(prefs)

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Couleurs", style = AelfType.section, color = colors.ink)
            Palette.entries.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { palette ->
                        PaletteSample(palette, colors.isDark, palette == Appearance.palette, Modifier.weight(1f)) {
                            Appearance.choose(context, palette)
                        }
                    }
                }
            }
        }

        Segments(
            "Lumière", MODES.map { it.second },
            MODES.indexOfFirst { it.first == prefs.getString(SettingsActivity.KEY_PREF_DISP_NIGHT_MODE_V2, "auto") }.coerceAtLeast(0)
        ) { prefs.edit { putString(SettingsActivity.KEY_PREF_DISP_NIGHT_MODE_V2, MODES[it].first) } }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Police", style = AelfType.section, color = colors.ink, modifier = Modifier.padding(bottom = 6.dp))
            ReadingFont.entries.forEach { font ->
                FontSample(font, font == Appearance.font) { Appearance.choose(context, font) }
            }
        }

        Segments("Espace entre les lignes", LineSpacing.entries.map { it.title }, Appearance.spacing.ordinal) {
            Appearance.choose(context, LineSpacing.entries[it])
        }
    }
}

@Composable
private fun ZoomChoice(prefs: SharedPreferences) {
    val context = LocalContext.current
    val colors = Aelf.colors
    var zoom by remember { mutableIntStateOf(prefs.getInt(SettingsActivity.KEY_PREF_DISP_FONT_SIZE, 100)) }
    DisposableEffect(prefs) {
        // Also changes with two fingers
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { preferences, key ->
            if (key == SettingsActivity.KEY_PREF_DISP_FONT_SIZE) {
                zoom = preferences.getInt(key, 100)
            }
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Taille du texte", style = AelfType.section, color = colors.ink)
            Text("Ou avec deux doigts sur la page", style = AelfType.small, color = colors.inkSoft)
        }
        Row(
            Modifier
                .clip(CircleShape)
                .background(colors.surfaceSoft),
            verticalAlignment = Alignment.CenterVertically
        ) {
            StepButton("A", 14, "Plus petit", zoom > ZOOMS.first()) { TextZoom.smaller(context) }
            Text(
                "$zoom %", style = AelfType.label, color = colors.ink, textAlign = TextAlign.Center,
                modifier = Modifier
                    .widthIn(min = 54.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite }
            )
            StepButton("A", 22, "Plus grand", zoom < ZOOMS.last()) { TextZoom.larger(context) }
        }
    }
}

@Composable
private fun StepButton(text: String, size: Int, description: String, enabled: Boolean, onClick: () -> Unit) {
    val colors = Aelf.colors
    Box(
        Modifier
            .size(50.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClickLabel = description, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text, style = AelfType.label.copy(fontSize = size.sp), color = if (enabled) colors.ink else colors.inkSoft.copy(alpha = 0.5f))
    }
}

/** The palette, as it will look: its background, its text and its accent. */
@Composable
private fun PaletteSample(palette: Palette, isDark: Boolean, isSelected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colors = Aelf.colors
    val sample = palette.colors(isDark)
    Column(
        modifier
            .clip(SmallCardShape)
            .background(sample.background)
            .border(if (isSelected) 2.dp else 1.dp, if (isSelected) sample.accent else colors.line, SmallCardShape)
            .semantics { selected = isSelected }
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(sample.accent, sample.tint, sample.surfaceSoft).forEach {
                Box(Modifier.size(18.dp).clip(CircleShape).background(it))
            }
        }
        Text(palette.title, style = AelfType.label, color = sample.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun FontSample(font: ReadingFont, isSelected: Boolean, onClick: () -> Unit) {
    val colors = Aelf.colors
    val family = Appearance.family(font)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(SmallCardShape)
            .background(if (isSelected) colors.tint else Color.Transparent)
            .semantics { selected = isSelected }
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Aa", style = AelfType.reading.copy(fontFamily = family), color = colors.accent)
        Column(Modifier.weight(1f)) {
            Text(font.title, style = AelfType.cardTitle.copy(fontFamily = family, fontSize = (17 * font.scale).sp), color = colors.ink)
            Text(font.description, style = AelfType.small.copy(fontFamily = family, fontSize = (13 * font.scale).sp), color = colors.inkSoft)
        }
        if (isSelected) {
            Icon(Huge.Check, null, tint = colors.accent, modifier = Modifier.size(20.dp))
        }
    }
}

/** A few exclusive choices, side by side */
@Composable
fun Segments(title: String, choices: List<String>, selectedIndex: Int, modifier: Modifier = Modifier, onSelect: (Int) -> Unit) {
    val colors = Aelf.colors
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(title, style = AelfType.section, color = colors.ink)
        Row(
            Modifier
                .fillMaxWidth()
                .clip(CircleShape)
                .background(colors.surfaceSoft)
                .padding(4.dp)
        ) {
            choices.forEachIndexed { index, name ->
                val isSelected = index == selectedIndex
                Box(
                    Modifier
                        .weight(1f)
                        .height(42.dp)
                        .clip(CircleShape)
                        .background(if (!isSelected) Color.Transparent else if (colors.isDark) colors.tint else colors.surface)
                        .semantics { selected = isSelected }
                        .clickable(role = Role.RadioButton) { onSelect(index) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(name, style = AelfType.label, color = if (isSelected) colors.ink else colors.inkSoft)
                }
            }
        }
    }
}

/** The same choices, on their own screen */
class AppearanceFragment : ComposeSectionFragment() {
    override val link = Links.APPEARANCE
    override val tab: NavTab? = null

    @Composable
    override fun Content(activity: LecturesActivity) {
        val colors = Aelf.colors
        Column(
            Modifier
                .fillMaxSize()
                .background(colors.background)
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
        ) {
            RoundIconButton(Huge.Back, "Retour", { activity.onBackPressedDispatcher.onBackPressed() }, Modifier.padding(start = 10.dp, top = 9.dp))
            Column(
                Modifier
                    .align(Alignment.CenterHorizontally)
                    .widthIn(max = 620.dp)
                    .padding(horizontal = 24.dp)
                    .padding(top = 8.dp, bottom = 40.dp)
            ) {
                Text("Apparence", style = AelfType.screenTitle, color = colors.ink)
                Text(
                    "En ces jours-là, comme il y avait de nouveau une grande foule…",
                    style = AelfType.scripture.copy(lineHeight = (18 * Appearance.spacing.height).sp), color = colors.inkSoft,
                    modifier = Modifier.padding(top = 8.dp, bottom = 28.dp)
                )
                AppearanceChoice()
            }
        }
    }
}
