package co.epitre.aelf_lectures.highlights

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import co.epitre.aelf_lectures.LecturesActivity
import co.epitre.aelf_lectures.bible.data.bookmark.BibleBookmark
import co.epitre.aelf_lectures.bible.data.bookmark.BibleBookmarkColor
import co.epitre.aelf_lectures.bible.data.bookmark.BibleBookmarkRepository
import co.epitre.aelf_lectures.ui.Aelf
import co.epitre.aelf_lectures.ui.AelfType
import co.epitre.aelf_lectures.ui.Huge
import co.epitre.aelf_lectures.ui.Pill
import co.epitre.aelf_lectures.ui.PillStyle
import co.epitre.aelf_lectures.ui.RoundIconButton
import co.epitre.aelf_lectures.ui.Sheet
import co.epitre.aelf_lectures.ui.SoftField
import kotlinx.coroutines.delay

/** Change the highlight the reader just made or touched. The text remains visible above. */
@Composable
fun HighlightBar(activity: LecturesActivity, highlight: BibleBookmark) {
    val colors = Aelf.colors
    val shell = activity.shell
    var isAnnotating by remember(highlight.id) { mutableStateOf(false) }

    BackHandler { shell.closeHighlight() }

    Column(Modifier.fillMaxWidth().padding(start = 18.dp, end = 10.dp, top = 8.dp, bottom = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                HighlightColors.name(activity, BibleBookmarkColor.fromKey(highlight.colorKey)),
                style = AelfType.cardTitle, color = colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(end = 8.dp)
            )
            Pill(if (highlight.note.isBlank()) "Annoter" else "Ma note", { isAnnotating = true }, icon = Huge.Quill)
            RoundIconButton(Huge.Delete, "Ne plus surligner", { deleteHighlight(activity, highlight) }, Modifier.padding(start = 4.dp))
            RoundIconButton(Huge.Check, "Terminé", { shell.closeHighlight() }, tint = colors.accent)
        }
        ColorChoice(highlight.colorKey, Modifier.padding(top = 8.dp, end = 8.dp)) { key ->
            HighlightColors.setLast(activity, key)
            shell.updateHighlight(updateHighlight(activity, highlight.id) { it.copy(colorKey = key) })
        }
    }

    if (isAnnotating) {
        HighlightSheet(highlight, isComplete = false) { isAnnotating = false }
    }
}

fun deleteHighlight(activity: LecturesActivity, highlight: BibleBookmark) {
    val repository = BibleBookmarkRepository.getInstance(activity)
    // The bar closes on its own: there is nothing left to change
    repository.deleteBookmark(highlight.id)
    if (activity.shell.highlight?.id == highlight.id) {
        activity.shell.closeHighlight()
    }
    activity.shell.show("Passage retiré de tes surlignés", "Annuler") { repository.saveBookmark(highlight) }
}

/** Always start from what is stored: the page may have made the highlight longer in the meantime */
private fun updateHighlight(context: android.content.Context, id: String, change: (BibleBookmark) -> BibleBookmark): BibleBookmark? {
    val repository = BibleBookmarkRepository.getInstance(context)
    val updated = repository.getBookmark(id)?.let(change)?.copy(updatedAt = System.currentTimeMillis()) ?: return null
    repository.saveBookmark(updated)
    return updated
}

@Composable
fun ColorChoice(selectedKey: String, modifier: Modifier = Modifier, onSelect: (String) -> Unit) {
    val colors = Aelf.colors
    val context = LocalContext.current
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        BibleBookmarkColor.ALL.forEach { color ->
            val isSelected = color.key == selectedKey
            Box(
                Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(color.highlight(colors.isDark))
                    .border(2.dp, if (isSelected) color.icon(colors.isDark) else color.highlight(colors.isDark), CircleShape)
                    .semantics {
                        contentDescription = "${color.label}, ${HighlightColors.name(context, color)}"
                        selected = isSelected
                    }
                    .clickable(role = Role.RadioButton) { onSelect(color.key) },
                contentAlignment = Alignment.Center
            ) {
                if (isSelected) {
                    Icon(Huge.Check, null, tint = colors.ink, modifier = Modifier.size(22.dp))
                }
            }
        }
    }
}

/** The text, as it looks in the page */
@Composable
fun HighlightedText(highlight: BibleBookmark, modifier: Modifier = Modifier, maxLines: Int = Int.MAX_VALUE) {
    val background = BibleBookmarkColor.fromKey(highlight.colorKey).highlight(Aelf.colors.isDark)
    Text(
        buildAnnotatedString { withStyle(SpanStyle(background = background)) { append(highlight.cleanText) } },
        style = AelfType.scripture, color = Aelf.colors.ink, maxLines = maxLines, overflow = TextOverflow.Ellipsis, modifier = modifier
    )
}

/**
 * Write about a highlight. Everything is saved while typing. The bar already shows the colors: they
 * are only there when the sheet is complete.
 */
@Composable
fun HighlightSheet(highlight: BibleBookmark, isComplete: Boolean, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var colorKey by remember { mutableStateOf(highlight.colorKey) }
    var title by remember { mutableStateOf(highlight.title) }
    var note by remember { mutableStateOf(highlight.note) }
    var saved by remember { mutableStateOf(Triple(colorKey, title, note)) }

    val save by rememberUpdatedState {
        val current = Triple(colorKey, title, note)
        if (current != saved) {
            saved = current
            val updated = updateHighlight(context, highlight.id) { it.copy(colorKey = colorKey, title = title.trim(), note = note.trim()) }
            (context.findLecturesActivity())?.shell?.updateHighlight(updated)
        }
    }
    LaunchedEffect(colorKey, title, note) {
        delay(400)
        save()
    }
    DisposableEffect(Unit) { onDispose { save() } }

    Sheet(if (isComplete) "Ce passage" else "Ma note", onDismiss) { close ->
        HighlightedText(highlight.copy(colorKey = colorKey), maxLines = 4)
        if (isComplete) {
            ColorChoice(colorKey, Modifier.padding(top = 20.dp)) { colorKey = it }
            Text(
                HighlightColors.name(context, BibleBookmarkColor.fromKey(colorKey)),
                style = AelfType.label, color = Aelf.colors.inkSoft, modifier = Modifier.padding(top = 10.dp)
            )
        }
        SoftField(
            note, { note = it }, "Une question, une idée, ce que ce passage te dit…", Modifier.padding(top = 18.dp),
            singleLine = false, minHeight = 120.dp,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
        )
        if (isComplete) {
            SoftField(
                title, { title = it }, "Un titre, si tu veux", Modifier.padding(top = 10.dp),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
            )
        }
        Pill("Enregistrer", { close {} }, Modifier.padding(top = 20.dp).fillMaxWidth(), style = PillStyle.FILLED)
    }
}

private tailrec fun android.content.Context.findLecturesActivity(): LecturesActivity? = when (this) {
    is LecturesActivity -> this
    is android.content.ContextWrapper -> baseContext.findLecturesActivity()
    else -> null
}
