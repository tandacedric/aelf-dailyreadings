package co.epitre.aelf_lectures.highlights

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import co.epitre.aelf_lectures.LecturesActivity
import co.epitre.aelf_lectures.base.open
import co.epitre.aelf_lectures.bible.BibleBookFilterSheet
import co.epitre.aelf_lectures.bible.BibleTreeRepository
import co.epitre.aelf_lectures.bible.computeFilterResult
import co.epitre.aelf_lectures.bible.data.bookmark.BibleBookmark
import co.epitre.aelf_lectures.bible.data.bookmark.BibleBookmarkColor
import co.epitre.aelf_lectures.bible.data.bookmark.BibleBookmarkRepository
import co.epitre.aelf_lectures.library.Readings
import co.epitre.aelf_lectures.shell.Links
import co.epitre.aelf_lectures.speech.Speech
import co.epitre.aelf_lectures.ui.Aelf
import co.epitre.aelf_lectures.ui.AelfType
import co.epitre.aelf_lectures.ui.Huge
import co.epitre.aelf_lectures.ui.Pill
import co.epitre.aelf_lectures.ui.PillStyle
import co.epitre.aelf_lectures.ui.RoundIconButton
import co.epitre.aelf_lectures.ui.Sheet
import co.epitre.aelf_lectures.ui.SheetRow
import co.epitre.aelf_lectures.ui.SmallCardShape
import co.epitre.aelf_lectures.ui.SoftField

private enum class Origin(val title: String) {
    ALL("Tous les textes"),
    MASS("Messe et offices"),
    BIBLE("Bible"),
    BOOKS("Certains livres")
}

/** Everything the reader highlighted, wherever it is */
@Composable
fun HighlightsScreen(activity: LecturesActivity) {
    val highlights = rememberHighlights()
    if (highlights.isEmpty()) {
        NoHighlight(activity)
        return
    }

    val tree = remember { BibleTreeRepository.getTree() }
    var colorKey by rememberSaveable { mutableStateOf<String?>(null) }
    var origin by rememberSaveable { mutableStateOf(Origin.ALL) }
    var isInBibleOrder by rememberSaveable { mutableStateOf(false) }
    var selectedParts by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selectedSections by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selectedBooks by remember { mutableStateOf<Set<String>>(emptySet()) }
    var isOriginVisible by remember { mutableStateOf(false) }
    var areBooksVisible by remember { mutableStateOf(false) }
    var areColorsVisible by remember { mutableStateOf(false) }
    var edited by remember { mutableStateOf<BibleBookmark?>(null) }

    val (booksLabel, books) = remember(tree, selectedParts, selectedSections, selectedBooks) {
        computeFilterResult(tree, selectedParts, selectedSections, selectedBooks)
    }
    val fromOrigin = highlights.filter {
        when (origin) {
            Origin.ALL -> true
            Origin.MASS -> !it.isFromBible
            Origin.BIBLE -> it.isFromBible
            Origin.BOOKS -> it.isFromBible && (books.isNullOrEmpty() || it.bookRef in books)
        }
    }
    // The last highlight of a color may have been deleted
    val color = colorKey?.takeIf { key -> fromOrigin.any { it.colorKey == key } }
    val shown = fromOrigin
        .filter { color == null || BibleBookmarkColor.fromKey(it.colorKey).key == color }
        .let { if (isInBibleOrder) it.sortedWith(BibleBookmarkRepository.BIBLE_ORDER_COMPARATOR) else it }

    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(
            Modifier.widthIn(max = 620.dp).fillMaxWidth().padding(start = 24.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.weight(1f)) {
                Pill(if (origin == Origin.BOOKS) booksLabel else origin.title, { isOriginVisible = true }, icon = Huge.Tune)
            }
            RoundIconButton(Huge.Sort, if (isInBibleOrder) "Voir les plus récents d’abord" else "Ranger dans l’ordre de la Bible", {
                isInBibleOrder = !isInBibleOrder
                activity.shell.show(if (isInBibleOrder) "Rangés dans l’ordre de la Bible" else "Les plus récents d’abord")
            }, tint = if (isInBibleOrder) Aelf.colors.accent else Aelf.colors.ink)
            RoundIconButton(Huge.Palette, "Donner un sens à mes couleurs", { areColorsVisible = true })
            RoundIconButton(Huge.Share, "Partager ces passages", {
                val title = color?.let { HighlightColors.name(activity, BibleBookmarkColor.fromKey(it)) } ?: "Mes passages surlignés"
                activity.shareText(title, highlightsToText(title, shown))
            })
        }
        ColorFilter(activity, fromOrigin, color, Modifier.padding(top = 12.dp)) { colorKey = it }
        LazyColumn(
            Modifier.widthIn(max = 620.dp).weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 14.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (shown.isEmpty()) {
                item(key = "none") {
                    Text("Rien de surligné dans ces textes.", style = AelfType.body, color = Aelf.colors.inkSoft, modifier = Modifier.padding(4.dp))
                }
            }
            items(shown, key = { it.id }) { HighlightCard(activity, it, Modifier.animateItem()) { edited = it } }
        }
    }

    if (isOriginVisible) {
        Sheet("Quels textes ?", { isOriginVisible = false }) { close ->
            val icons = mapOf(Origin.ALL to Huge.Bookshelf, Origin.MASS to Huge.Church, Origin.BIBLE to Huge.Bible, Origin.BOOKS to Huge.Tune)
            Origin.entries.forEach { choice ->
                SheetRow(choice.title, {
                    close {
                        origin = choice
                        areBooksVisible = choice == Origin.BOOKS
                    }
                }, icons[choice], isSelected = choice == origin)
            }
        }
    }
    if (areBooksVisible) {
        Sheet("Livres", { areBooksVisible = false }, isScrollable = false) {
            BibleBookFilterSheet(
                tree = tree,
                selectedParts = selectedParts,
                selectedSections = selectedSections,
                selectedBooks = selectedBooks,
                onSelectedPartsChange = { selectedParts = it },
                onSelectedSectionsChange = { selectedSections = it },
                onSelectedBooksChange = { selectedBooks = it }
            )
        }
    }
    if (areColorsVisible) {
        ColorNamesSheet(activity) { areColorsVisible = false }
    }
    edited?.let { HighlightSheet(it, isComplete = true) { edited = null } }
}

/** Only the colors in use, with what they mean */
@Composable
private fun ColorFilter(activity: LecturesActivity, highlights: List<BibleBookmark>, selected: String?, modifier: Modifier, onSelect: (String?) -> Unit) {
    val counts = highlights.groupingBy { BibleBookmarkColor.fromKey(it.colorKey) }.eachCount()
    Row(
        modifier.widthIn(max = 620.dp).fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ColorPill("Tout", highlights.size, null, selected == null) { onSelect(null) }
        BibleBookmarkColor.ALL.filter { it in counts }.forEach { color ->
            ColorPill(HighlightColors.name(activity, color), counts.getValue(color), color, color.key == selected) {
                onSelect(if (color.key == selected) null else color.key)
            }
        }
    }
}

@Composable
private fun ColorPill(text: String, count: Int, color: BibleBookmarkColor?, isSelected: Boolean, onClick: () -> Unit) {
    val colors = Aelf.colors
    Row(
        Modifier
            .clip(CircleShape)
            .background(if (isSelected) color?.highlight(colors.isDark) ?: colors.tint else colors.surface)
            .semantics { selected = isSelected }
            .clickable(role = Role.RadioButton, onClick = onClick)
            .defaultMinSize(minHeight = 42.dp)
            .padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (color != null) {
            Box(Modifier.size(12.dp).clip(CircleShape).background(color.icon(colors.isDark)))
        }
        Text(text, style = AelfType.label, color = colors.ink, maxLines = 1)
        Text("$count", style = AelfType.label, color = if (isSelected) colors.ink else colors.inkSoft)
    }
}

@Composable
private fun HighlightCard(activity: LecturesActivity, highlight: BibleBookmark, modifier: Modifier, onEdit: () -> Unit) {
    val colors = Aelf.colors
    val color = BibleBookmarkColor.fromKey(highlight.colorKey)
    val item = highlight.toItem()
    Column(
        modifier
            .fillMaxWidth()
            .clip(SmallCardShape)
            .background(colors.surface)
            .clickable(role = Role.Button) { activity.open(highlight.link) }
            .padding(start = 18.dp, end = 8.dp, top = 16.dp, bottom = 6.dp)
    ) {
        Row(Modifier.padding(end = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.size(12.dp).clip(CircleShape).background(color.icon(colors.isDark)))
            Text(
                HighlightColors.name(activity, color), style = AelfType.small, color = colors.inkSoft,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
            )
            if (item.reference != null) {
                Text(item.reference, style = AelfType.label, color = colors.accent, maxLines = 1)
            }
        }
        if (highlight.title.isNotBlank()) {
            Text(highlight.title, style = AelfType.cardTitle, color = colors.ink, modifier = Modifier.padding(top = 8.dp, end = 10.dp))
        }
        HighlightedText(highlight, Modifier.padding(top = 8.dp, end = 10.dp), maxLines = 8)
        if (highlight.note.isNotBlank()) {
            Row(Modifier.padding(top = 12.dp, end = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Huge.Quill, "Ma note", tint = colors.accent, modifier = Modifier.padding(top = 3.dp).size(17.dp))
                Text(highlight.note, style = AelfType.body, color = colors.ink)
            }
        }
        Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(item.source, style = AelfType.small, color = colors.inkSoft, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            RoundIconButton(Huge.Edit, "Annoter, changer la couleur", onEdit, tint = colors.inkSoft, size = 44.dp)
            RoundIconButton(Huge.PlayFilled, "Écouter", { Speech.play(activity, listOf(Readings.track(item))) }, tint = colors.inkSoft, size = 44.dp)
            RoundIconButton(Huge.Share, "Partager", { activity.shareText(item.title, highlightsToText("", listOf(highlight))) }, tint = colors.inkSoft, size = 44.dp)
            RoundIconButton(Huge.Delete, "Ne plus surligner", { deleteHighlight(activity, highlight) }, tint = colors.inkSoft, size = 44.dp)
        }
    }
}

/** A color is easier to remember with a name: "À demander", "Pour prier"... */
@Composable
private fun ColorNamesSheet(activity: LecturesActivity, onDismiss: () -> Unit) {
    val names = remember {
        mutableStateMapOf<String, String>().apply { BibleBookmarkColor.ALL.forEach { put(it.key, HighlightColors.name(activity, it)) } }
    }
    DisposableEffect(Unit) { onDispose { HighlightColors.rename(activity, names.toMap()) } }

    Sheet("Mes couleurs", onDismiss) { close ->
        Text("Donne à chaque couleur le sens que tu veux.", style = AelfType.body, color = Aelf.colors.inkSoft)
        BibleBookmarkColor.ALL.forEach { color ->
            Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(34.dp).clip(CircleShape).background(color.highlight(Aelf.colors.isDark)))
                SoftField(
                    names[color.key].orEmpty(), { names[color.key] = it.take(24) }, color.meaning, Modifier.weight(1f),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
                )
            }
        }
        Pill("Enregistrer", { close {} }, Modifier.padding(top = 20.dp).fillMaxWidth(), style = PillStyle.FILLED)
    }
}

@Composable
private fun NoHighlight(activity: LecturesActivity) {
    val colors = Aelf.colors
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 36.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(Huge.Highlight, contentDescription = null, tint = colors.inkSoft, modifier = Modifier.size(32.dp))
        Text("Rien de surligné pour l’instant", style = AelfType.reading, color = colors.ink, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp))
        Text(
            "À la messe, dans les offices ou dans la Bible, sélectionne quelques mots et touche « Surligner ». Choisis une couleur, écris ta question : tout se retrouve ici.",
            style = AelfType.body, color = colors.inkSoft, textAlign = TextAlign.Center
        )
        Spacer(Modifier.size(2.dp))
        Pill("Voir les textes du jour", { activity.open(Links.PRAY) }, style = PillStyle.OUTLINED)
    }
}
