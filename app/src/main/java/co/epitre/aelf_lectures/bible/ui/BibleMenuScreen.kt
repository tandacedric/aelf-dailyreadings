package co.epitre.aelf_lectures.bible.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.preference.PreferenceManager
import co.epitre.aelf_lectures.bible.data.bible.BibleBookEntry
import co.epitre.aelf_lectures.bible.data.bible.BibleBookEntryType
import co.epitre.aelf_lectures.bible.data.bible.BibleBookList
import co.epitre.aelf_lectures.bible.data.bible.BiblePart
import co.epitre.aelf_lectures.library.Readings
import co.epitre.aelf_lectures.settings.SettingsActivity
import co.epitre.aelf_lectures.ui.Aelf
import co.epitre.aelf_lectures.ui.AelfTheme
import co.epitre.aelf_lectures.ui.AelfType
import co.epitre.aelf_lectures.ui.Huge
import co.epitre.aelf_lectures.ui.RoundIconButton
import co.epitre.aelf_lectures.ui.SmallCardShape
import co.epitre.aelf_lectures.ui.Tile
import co.epitre.aelf_lectures.ui.TileRow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private fun partIcon(partRef: String): ImageVector = when (partRef) {
    "psaumes" -> Huge.Music
    "nouveau" -> Huge.Cross
    else -> Huge.Bible
}

/** The parts of the Bible, then the books of the selected one. What the reader highlighted is the last "part". */
@Composable
fun BibleMenuScreen(
    initialBiblePartId: Int = 0,
    onPageChanged: (Int) -> Unit = {},
    onSearch: () -> Unit = {},
    onItemClick: (String) -> Unit = {},
    highlights: @Composable () -> Unit = {}
) {
    val context = LocalContext.current
    val bibleBookList = remember { BibleBookList.getInstance() }
    val parts = bibleBookList.parts
    var page by rememberSaveable { mutableIntStateOf(initialBiblePartId.coerceIn(0, parts.size)) }
    var lastPart by rememberSaveable { mutableIntStateOf(if (page < parts.size) page else 0) }
    var lastPage by remember { mutableStateOf<LastPage?>(null) }

    LaunchedEffect(page) { onPageChanged(page) }

    LaunchedEffect(Unit) {
        lastPage = withContext(Dispatchers.IO) {
            val link = PreferenceManager.getDefaultSharedPreferences(context).getString(SettingsActivity.KEY_BIBLE_LAST_PAGE, null)
            findLastPage(bibleBookList, link)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Aelf.colors.background)
            .statusBarsPadding()
    ) {
        if (page == parts.size) {
            BackHandler { page = lastPart }
            Row(Modifier.padding(start = 10.dp, end = 24.dp, top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                RoundIconButton(Huge.Back, "Retour", { page = lastPart })
                Text("Mes passages surlignés", style = AelfType.reading, color = Aelf.colors.ink, modifier = Modifier.padding(start = 6.dp).semantics { heading() })
            }
            Spacer(Modifier.height(10.dp))
            highlights()
        } else {
            BibleBooks(parts, page, lastPage, {
                lastPart = page
                page = it
            }, onSearch, onItemClick)
        }
    }
}

private data class LastPage(val title: String, val link: String)

private fun findLastPage(bibleBookList: BibleBookList, link: String?): LastPage? {
    // Extract the book ref and chapter, if possible
    val chunks = link?.toUri()?.path?.split("/") ?: return null
    if (chunks.size != 4 || chunks[1] != "bible" || bibleBookList.findBookEntry(chunks[2]) == null) {
        return null
    }
    return LastPage(Readings.chapterTitle(chunks[2], chunks[3]), link)
}

@Composable
private fun BibleBooks(
    parts: List<BiblePart>,
    page: Int,
    lastPage: LastPage?,
    onPage: (Int) -> Unit,
    onSearch: () -> Unit,
    onItemClick: (String) -> Unit
) {
    val colors = Aelf.colors
    val entries = parts[page].bibleBookEntries
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 620.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 14.dp, bottom = 40.dp)
        ) {
            item(key = "title") {
                Text("Bible", style = AelfType.screenTitle, color = colors.ink, modifier = Modifier.semantics { heading() })
                SearchButton(onSearch)
            }
            item(key = "parts") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val tiles = parts.map { it.name to partIcon(it.partRef) } + ("Mes passages surlignés" to Huge.Highlight)
                    tiles.withIndex().chunked(2).forEach { row ->
                        TileRow {
                            row.forEach { (index, tile) ->
                                Tile(tile.second, tile.first, { onPage(index) }, Modifier.weight(1f).fillMaxHeight(), isSelected = index == page)
                            }
                        }
                    }
                }
            }
            if (lastPage != null) {
                item(key = "last-page") { LastPageRow(lastPage, onItemClick) }
            }
            items(count = entries.size, key = { "$page/$it" }) { index ->
                val entry = entries[index]
                if (entry.type == BibleBookEntryType.SECTION) {
                    Text(
                        entry.entryName,
                        style = AelfType.section,
                        color = colors.ink,
                        modifier = Modifier
                            .padding(top = 30.dp, bottom = 12.dp)
                            .semantics { heading() }
                    )
                } else {
                    BibleBook(
                        entry,
                        isFirst = index == 0 || entries[index - 1].type == BibleBookEntryType.SECTION,
                        isLast = index == entries.lastIndex || entries[index + 1].type == BibleBookEntryType.SECTION,
                        modifier = if (index == 0) Modifier.padding(top = 24.dp) else Modifier,
                        onClick = { onItemClick("https://www.aelf.org/bible/${entry.bookRef}/${entry.chapterRef}") }
                    )
                }
            }
        }
    }
}

/** Looks like a field: the search itself has its own screen */
@Composable
private fun SearchButton(onSearch: () -> Unit) {
    val colors = Aelf.colors
    Row(
        Modifier
            .padding(top = 16.dp, bottom = 16.dp)
            .fillMaxWidth()
            .clip(SmallCardShape)
            .background(colors.surfaceSoft)
            .clickable(role = Role.Button, onClick = onSearch)
            .defaultMinSize(minHeight = 52.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(Huge.Search, null, tint = colors.inkSoft, modifier = Modifier.size(20.dp))
        Text("Un mot, ou une référence : Jn 3, 16", style = AelfType.body, color = colors.inkSoft)
    }
}

@Composable
private fun LastPageRow(lastPage: LastPage, onItemClick: (String) -> Unit) {
    val colors = Aelf.colors
    Row(
        Modifier
            .padding(top = 10.dp)
            .fillMaxWidth()
            .clip(SmallCardShape)
            .background(colors.surface)
            .clickable(role = Role.Button) { onItemClick(lastPage.link) }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(Huge.Refresh, null, tint = colors.accent, modifier = Modifier.size(22.dp))
        Column(Modifier.weight(1f)) {
            Text("Reprendre là où tu t’es arrêté", style = AelfType.small, color = colors.inkSoft)
            Text(lastPage.title, style = AelfType.label, color = colors.ink)
        }
        Icon(Huge.Right, null, tint = colors.inkSoft, modifier = Modifier.size(18.dp))
    }
}

/** The books of a section are in the same card */
@Composable
private fun BibleBook(entry: BibleBookEntry, isFirst: Boolean, isLast: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colors = Aelf.colors
    val top = if (isFirst) 20.dp else 0.dp
    val bottom = if (isLast) 20.dp else 0.dp
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(top, top, bottom, bottom))
            .background(colors.surface)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 18.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 54.dp)
                .padding(vertical = 12.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Text(entry.entryName, style = AelfType.cardTitle.copy(fontWeight = FontWeight.Normal), color = colors.ink)
        }
        if (!isLast) {
            HorizontalDivider(color = colors.line, thickness = 1.dp)
        }
    }
}

@Preview(showBackground = true, device = "id:pixel_8")
@Composable
private fun BibleMenuScreenPreview() {
    AelfTheme { BibleMenuScreen() }
}
