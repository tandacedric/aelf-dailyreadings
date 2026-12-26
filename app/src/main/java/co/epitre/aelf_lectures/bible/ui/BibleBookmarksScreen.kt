package co.epitre.aelf_lectures.bible.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.epitre.aelf_lectures.bible.BibleBookFilterSheet
import co.epitre.aelf_lectures.bible.BibleTreeRepository
import co.epitre.aelf_lectures.bible.computeFilterResult
import co.epitre.aelf_lectures.bible.data.bible.BibleBookList
import co.epitre.aelf_lectures.bible.data.bookmark.BibleBookmark
import co.epitre.aelf_lectures.bible.data.bookmark.BibleBookmarkColor
import co.epitre.aelf_lectures.bible.data.bookmark.BibleBookmarkRepository
import co.epitre.aelf_lectures.bible.data.bookmark.MockBibleBookmarkRepository
import co.epitre.aelf_lectures.bible.data.bookmark.SortOrder
import co.epitre.aelf_lectures.ui.Aelf
import co.epitre.aelf_lectures.ui.AelfType
import co.epitre.aelf_lectures.ui.Huge
import co.epitre.aelf_lectures.ui.Palette
import co.epitre.aelf_lectures.ui.Pill
import co.epitre.aelf_lectures.ui.PillStyle
import co.epitre.aelf_lectures.ui.RoundIconButton
import co.epitre.aelf_lectures.ui.Sheet
import co.epitre.aelf_lectures.ui.SheetRow
import co.epitre.aelf_lectures.ui.SmallCardShape
import co.epitre.aelf_lectures.ui.SoftCard
import co.epitre.aelf_lectures.ui.SoftField
import java.net.URLEncoder

@Composable
fun BibleBookmarksScreen(
    onItemClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    repository: BibleBookmarkRepository? = null
) {
    val context = LocalContext.current
    val actualRepository = repository ?: remember(context) { BibleBookmarkRepository.getInstance(context) }
    val tree = remember { BibleTreeRepository.getTree() }

    var sortOrder by remember { mutableStateOf(SortOrder.BIBLE_ORDER) }
    var selectedParts by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selectedSections by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selectedBooks by remember { mutableStateOf<Set<String>>(emptySet()) }
    var isFilterSheetVisible by remember { mutableStateOf(false) }
    var editingBookmark by remember { mutableStateOf<BibleBookmark?>(null) }

    var bookmarks by remember { mutableStateOf(actualRepository.getAllBookmarks(sortOrder)) }

    DisposableEffect(actualRepository, sortOrder) {
        val listener = object : BibleBookmarkRepository.OnBookmarkChangeListener {
            override fun onBookmarksChanged() {
                bookmarks = actualRepository.getAllBookmarks(sortOrder)
            }
        }
        actualRepository.registerListener(listener)
        bookmarks = actualRepository.getAllBookmarks(sortOrder)
        onDispose {
            actualRepository.unregisterListener(listener)
        }
    }

    val (filterLabel, calculatedFilter) = remember(tree, selectedParts, selectedSections, selectedBooks) {
        computeFilterResult(tree, selectedParts, selectedSections, selectedBooks)
    }

    val filteredBookmarks = remember(bookmarks, calculatedFilter) {
        if (calculatedFilter == null || calculatedFilter.isEmpty()) {
            bookmarks
        } else {
            bookmarks.filter { bm -> calculatedFilter.contains(bm.bookRef) }
        }
    }

    Box(modifier = modifier.fillMaxSize().background(Aelf.colors.background)) {
        if (bookmarks.isEmpty()) {
            BookmarksHint()
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                BookmarkHeader(
                    filterLabel = filterLabel,
                    sortOrder = sortOrder,
                    onOpenFilter = { isFilterSheetVisible = true },
                    onSortChanged = { sortOrder = it }
                )
                BookmarksList(
                    bookmarks = filteredBookmarks,
                    onItemClick = onItemClick,
                    onDelete = { actualRepository.deleteBookmark(it.id) },
                    onEdit = { editingBookmark = it }
                )
            }
        }

        if (isFilterSheetVisible) {
            Sheet("Livres", { isFilterSheetVisible = false }, isScrollable = false) {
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

        editingBookmark?.let { bookmark ->
            Sheet("Mon signet", {
                // Discard what was not saved
                bookmarks = actualRepository.getAllBookmarks(sortOrder)
                editingBookmark = null
            }) { close ->
                BookmarkEditSheet(
                    bookmark = bookmark,
                    onLiveChange = { updated -> bookmarks = bookmarks.map { if (it.id == updated.id) updated else it } },
                    onSave = { updated ->
                        actualRepository.saveBookmark(updated)
                        close {}
                    }
                )
            }
        }
    }
}

@Composable
private fun BookmarkHeader(
    filterLabel: String,
    sortOrder: SortOrder,
    onOpenFilter: () -> Unit,
    onSortChanged: (SortOrder) -> Unit
) {
    var isSortVisible by remember { mutableStateOf(false) }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Pill(filterLabel, onOpenFilter, Modifier.weight(1f, fill = false), icon = Huge.Tune)
        Pill(if (sortOrder == SortOrder.BIBLE_ORDER) "Ordre biblique" else "Plus récents", { isSortVisible = true }, icon = Huge.Sort)
    }
    if (isSortVisible) {
        Sheet("Ranger mes signets", { isSortVisible = false }) { close ->
            SheetRow("Ordre biblique", { close { onSortChanged(SortOrder.BIBLE_ORDER) } }, Huge.Bible, isSelected = sortOrder == SortOrder.BIBLE_ORDER)
            SheetRow("Plus récents", { close { onSortChanged(SortOrder.CREATION_DATE) } }, Huge.Clock, isSelected = sortOrder == SortOrder.CREATION_DATE)
        }
    }
}

@Composable
private fun BookmarksList(
    bookmarks: List<BibleBookmark>,
    onItemClick: (String) -> Unit,
    onDelete: (BibleBookmark) -> Unit,
    onEdit: (BibleBookmark) -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState()
) {
    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = 8.dp,
            bottom = 28.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(
            items = bookmarks,
            key = { it.id }
        ) { bookmark ->
            Column(
                modifier = Modifier.animateItem()
            ) {
                BookmarkItem(
                    bookmark = bookmark,
                    onEdit = { onEdit(bookmark) },
                    onClick = {
                        val link = "https://www.aelf.org/bible/${bookmark.bookRef}/${bookmark.chapterRef}?bookmark=${URLEncoder.encode(bookmark.id, "UTF-8")}"
                        onItemClick(link)
                    },
                    onDelete = { onDelete(bookmark) }
                )
            }
        }
    }
}

@Composable
private fun BookmarksHint(
    modifier: Modifier = Modifier,
) {
    val textColor = Aelf.colors.ink

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .layout { measurable, constraints ->
                    val placeable = measurable.measure(constraints)
                    val targetCenterY = constraints.maxHeight / 3f
                    val y = (targetCenterY - placeable.height / 2f)
                        .toInt()
                        .coerceAtLeast(0)
                    layout(placeable.width, placeable.height) {
                        placeable.placeRelative(0, y)
                    }
                }
        ) {
            Text(
                text = "Pas encore de signet",
                color = textColor,
                style = AelfType.reading
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "Pour créer le premier :\n\n" +
                        "1. Ouvre la Bible\n" +
                        "2. Sélectionne un passage\n" +
                        "3. Touche « Ajouter un signet »",
                color = Aelf.colors.inkSoft,
                style = AelfType.body
            )
        }
    }
}

@Composable
private fun BookmarkItem(
    bookmark: BibleBookmark,
    onEdit: () -> Unit,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val textColor = Aelf.colors.ink
    val mutedTextColor = Aelf.colors.inkSoft

    val bookEntry = BibleBookList.getInstance().findBookEntry(bookmark.bookRef)
    val bookName = bookEntry?.bookName ?: bookmark.bookRef
    val chapterObj = try {
        bookEntry?.chapters?.find { it.chapterRef.equals(bookmark.chapterRef, ignoreCase = true) }
    } catch (_: Exception) {
        null
    }
    val chapterName = chapterObj?.chapterName ?: "Chapitre ${bookmark.chapterRef}"

    // Custom title (when set) replaces the computed "bookName, chapterName"
    val title = bookmark.title.ifBlank { "$bookName, $chapterName" }

    val reference = buildString {
        append("${bookmark.bookRef} ${bookmark.chapterRef}")
        if (bookmark.startVerse > 0) {
            val end = if (bookmark.endVerse > bookmark.startVerse) bookmark.endVerse else bookmark.startVerse
            if (bookmark.startVerse == end) {
                append(", ${bookmark.startVerse}")
            } else {
                append(", ${bookmark.startVerse}-$end")
            }
        } else if (bookmark.endVerse > 0) {
            append(", 1-${bookmark.endVerse}")
        }
    }

    val isDark = Aelf.colors.isDark
    val sanitizedText = sanitizeText(bookmark.exact)
    val bookmarkTint = remember(bookmark.colorKey, isDark) {
        hexToComposeColor(BibleBookmarkColor.fromKey(bookmark.colorKey).iconHex(isDark))
    }

    var isMenuVisible by remember { mutableStateOf(false) }

    SoftCard(shape = SmallCardShape, padding = PaddingValues(start = 18.dp, end = 6.dp, top = 8.dp, bottom = 18.dp), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Huge.BookmarkFilled, null, tint = bookmarkTint, modifier = Modifier.size(18.dp))
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(title, style = AelfType.label, color = textColor)
                Text(reference, style = AelfType.small, color = mutedTextColor)
            }
            RoundIconButton(Huge.More, "Actions", { isMenuVisible = true }, tint = mutedTextColor, size = 44.dp)
        }
        if (sanitizedText.isNotEmpty()) {
            Text(sanitizedText, style = AelfType.body, color = textColor, modifier = Modifier.padding(top = 6.dp, end = 12.dp))
        }
        if (bookmark.note.isNotBlank()) {
            Row(Modifier.padding(top = 12.dp, end = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Huge.Quill, null, tint = mutedTextColor, modifier = Modifier.padding(top = 3.dp).size(16.dp))
                Text(bookmark.note, style = AelfType.body, color = mutedTextColor)
            }
        }
    }

    if (isMenuVisible) {
        Sheet(title, { isMenuVisible = false }) { close ->
            SheetRow("Lire le passage", { close(onClick) }, Huge.Bible)
            SheetRow("Couleur, titre et note", { close(onEdit) }, Huge.Edit)
            SheetRow("Supprimer le signet", { close(onDelete) }, Huge.Delete)
        }
    }
}

/**
 * Edit the color, the title and the note of a bookmark. The list behind the sheet follows the
 * changes, "onSave" makes them permanent.
 */
@Composable
private fun BookmarkEditSheet(
    bookmark: BibleBookmark,
    onLiveChange: (BibleBookmark) -> Unit,
    onSave: (BibleBookmark) -> Unit
) {
    val colors = Aelf.colors
    var selectedColorKey by remember { mutableStateOf(bookmark.colorKey) }
    var titleText by remember { mutableStateOf(bookmark.title) }
    var noteText by remember { mutableStateOf(bookmark.note) }

    fun buildUpdated(): BibleBookmark = bookmark.copy(
        colorKey = selectedColorKey,
        title = titleText.trim(),
        note = noteText.trim(),
        updatedAt = System.currentTimeMillis()
    )

    LaunchedEffect(selectedColorKey, titleText, noteText) { onLiveChange(buildUpdated()) }

    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            BibleBookmarkColor.ALL.forEach { color ->
                val isSelected = color.key == selectedColorKey
                Box(
                    Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(hexToComposeColor(color.highlightHex(colors.isDark)))
                        .semantics {
                            contentDescription = color.label
                            selected = isSelected
                        }
                        .clickable(role = Role.RadioButton) { selectedColorKey = color.key },
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        Icon(Huge.Check, null, tint = colors.ink, modifier = Modifier.size(22.dp))
                    }
                }
            }
        }
        SoftField(
            titleText, { titleText = it }, "Titre", Modifier.padding(top = 22.dp),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
        )
        SoftField(
            noteText, { noteText = it }, "Ce que ce passage te dit…", Modifier.padding(top = 10.dp),
            singleLine = false, minHeight = 110.dp,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
        )
        Pill("Enregistrer", { onSave(buildUpdated()) }, Modifier.padding(top = 20.dp).fillMaxWidth(), style = PillStyle.FILLED)
    }
}

private fun sanitizeText(text: String): String {
    return text.replace(Regex("""[\r\n]+"""), " ")
        .replace(Regex("""\s+"""), " ")
        .trim()
}

private fun hexToComposeColor(hex: String): Color {
    val rgb = hex.removePrefix("#").toLong(16)
    return if (rgb in 0L..0xFFFFFFL) Color(0xFF000000L or rgb) else Color.Yellow
}

@Preview(showBackground = true, device = "id:pixel_8")
@Composable
private fun BibleBookmarksScreenPreview() {
    BibleBookmarksScreen(
        onItemClick = {},
        repository = MockBibleBookmarkRepository()
    )
}

@Preview(showBackground = true, name = "Light: icons + highlights", device = "id:pixel_8")
@Composable
private fun BookmarkContrastLightPreview() {
    BookmarkContrastPreview(false)
}

@Preview(showBackground = true, name = "Dark: icons + highlights", device = "id:pixel_8")
@Composable
private fun BookmarkContrastDarkPreview() {
    BookmarkContrastPreview(true)
}

/**
 * Diagnostic preview: renders every bookmark color as an icon and a highlight
 * swatch, in the requested theme, so the tint and highlight contrast can be
 * judged visually.
 */
@Composable
private fun BookmarkContrastPreview(isDark: Boolean) {
    val bg = Palette.LINEN.colors(isDark).background
    val text = Palette.LINEN.colors(isDark).ink
    Surface(color = bg, modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(if (isDark) "DARK" else "LIGHT", color = text, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            BibleBookmarkColor.ALL.forEach { c ->
                val iconColor = hexToComposeColor(c.iconHex(isDark))
                val hlColor = hexToComposeColor(c.highlightHex(isDark))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Huge.BookmarkFilled,
                        contentDescription = null,
                        tint = iconColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(c.label, color = text, fontSize = 13.sp, modifier = Modifier.width(72.dp))
                    Spacer(modifier = Modifier.weight(1f))
                    Box(
                        modifier = Modifier
                            .background(hlColor, RectangleShape)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text("Au commencement était la Parole…", color = text, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

private fun sampleBookmark(): BibleBookmark = BibleBookmark(
    id = "preview-edit",
    bookRef = "Gn",
    chapterRef = "1",
    startVerse = 1,
    startOffset = 0,
    endVerse = 1,
    endOffset = 120,
    exact = "Au commencement, Dieu créa le ciel et la terre.",
    colorKey = "yellow",
    title = "Création du monde",
    note = "Passage fondateur du récit biblique.",
    createdAt = System.currentTimeMillis(),
    updatedAt = System.currentTimeMillis()
)

@Preview(showBackground = true, name = "Edit Sheet (Light)", device = "id:pixel_8")
@Composable
private fun BookmarkEditSheetLightPreview() {
    BookmarkEditSheetPreview(false)
}

@Preview(showBackground = true, name = "Edit Sheet (Dark)", device = "id:pixel_8")
@Composable
private fun BookmarkEditSheetDarkPreview() {
    BookmarkEditSheetPreview(true)
}

@Composable
private fun BookmarkEditSheetPreview(isDark: Boolean) {
    Surface(modifier = Modifier.fillMaxSize()) {
        BookmarkEditSheet(sampleBookmark(), {}, {})
    }
}
