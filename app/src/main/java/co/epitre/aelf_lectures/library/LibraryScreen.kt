package co.epitre.aelf_lectures.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import co.epitre.aelf_lectures.LecturesActivity
import co.epitre.aelf_lectures.base.open
import co.epitre.aelf_lectures.highlights.HighlightsScreen
import co.epitre.aelf_lectures.highlights.rememberHighlights
import co.epitre.aelf_lectures.gospel.UnreadRow
import co.epitre.aelf_lectures.home.Meditation
import co.epitre.aelf_lectures.shell.Links
import co.epitre.aelf_lectures.speech.Speech
import co.epitre.aelf_lectures.ui.Aelf
import co.epitre.aelf_lectures.ui.AelfType
import co.epitre.aelf_lectures.ui.Huge
import co.epitre.aelf_lectures.ui.Pill
import co.epitre.aelf_lectures.ui.PillStyle
import co.epitre.aelf_lectures.ui.RoundIconButton
import co.epitre.aelf_lectures.ui.SectionTitle
import co.epitre.aelf_lectures.ui.SmallCardShape
import co.epitre.aelf_lectures.ui.Tile
import co.epitre.aelf_lectures.ui.TileRow

private const val TAB_TO_READ = 0
private const val TAB_FAVORITES = 1
private const val TAB_HIGHLIGHTS = 2

@Composable
fun LibraryScreen(activity: LecturesActivity) {
    val colors = Aelf.colors
    var tab by rememberSaveable { mutableIntStateOf(TAB_TO_READ) }

    Column(
        Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
    ) {
        Row(Modifier.padding(start = 24.dp, end = 14.dp, top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Ma liste", style = AelfType.screenTitle, color = colors.ink)
                Text("Ce que tu veux lire, et ce qui t’a touché", style = AelfType.body, color = colors.inkSoft)
            }
            RoundIconButton(Huge.Bell, "Rappels", { activity.open(Links.REMINDERS) })
        }
        Box(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.widthIn(max = 572.dp)) {
                TileRow {
                    val tile = Modifier.weight(1f).fillMaxHeight()
                    Tile(Huge.Bookmark, "À lire", { tab = TAB_TO_READ }, tile, count(Library.toRead.size), tab == TAB_TO_READ, isNarrow = true)
                    Tile(Huge.Heart, "Favoris", { tab = TAB_FAVORITES }, tile, count(Library.favorites.size), tab == TAB_FAVORITES, isNarrow = true)
                    Tile(Huge.Highlight, "Surlignés", { tab = TAB_HIGHLIGHTS }, tile, count(rememberHighlights().size, "passage"), tab == TAB_HIGHLIGHTS, isNarrow = true)
                }
            }
        }
        when (tab) {
            TAB_TO_READ -> ToRead(activity)
            TAB_FAVORITES -> Favorites(activity)
            TAB_HIGHLIGHTS -> HighlightsScreen(activity)
        }
    }
}

private fun count(count: Int, name: String = "texte") = when (count) {
    0 -> "Rien encore"
    1 -> "1 $name"
    else -> "$count ${name}s"
}

@Composable
private fun ToRead(activity: LecturesActivity) {
    val toRead = Library.toRead
    val done = Library.done
    if (toRead.isEmpty() && done.isEmpty()) {
        UnreadRow(activity, Modifier.padding(horizontal = 24.dp))
        Empty(
            activity,
            Huge.Bookmark,
            "Rien à lire pour l’instant",
            "Pas le temps maintenant ? Touche le signet sous un texte, ou sélectionne un passage : il t’attendra ici, même sans réseau."
        )
        return
    }
    Cards {
        if (Meditation.unreadDays.isNotEmpty()) {
            item(key = "unread") { UnreadRow(activity) }
        }
        if (toRead.isEmpty()) {
            item(key = "all-done") {
                Text(
                    "Tu as tout lu. Prends le temps de le laisser résonner.",
                    style = AelfType.body, color = Aelf.colors.inkSoft, modifier = Modifier.padding(4.dp)
                )
            }
        }
        items(toRead, key = { it.key }) { ItemCard(activity, it, isInToRead = true, Modifier.animateItem()) }
        if (done.isNotEmpty()) {
            item(key = "done-title") { SectionTitle("Déjà lus", Modifier.padding(top = 10.dp)) }
            items(done, key = { it.key }) { ItemCard(activity, it, isInToRead = true, Modifier.animateItem()) }
        }
    }
}

@Composable
private fun Favorites(activity: LecturesActivity) {
    val favorites = Library.favorites
    if (favorites.isEmpty()) {
        Empty(
            activity,
            Huge.Heart,
            "Tes favoris apparaîtront ici",
            "Une parole te touche ? Garde-la avec le cœur, pour la retrouver les jours où tu en auras besoin."
        )
        return
    }
    Cards {
        items(favorites, key = { it.key }) { ItemCard(activity, it, isInToRead = false, Modifier.animateItem()) }
    }
}

@Composable
private fun Cards(content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            Modifier.widthIn(max = 620.dp).fillMaxSize(),
            contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content
        )
    }
}

@Composable
private fun ItemCard(activity: LecturesActivity, item: LibraryItem, isInToRead: Boolean, modifier: Modifier) {
    val colors = Aelf.colors
    val context = LocalContext.current
    val isDone = isInToRead && item.doneAt != null

    Column(
        modifier
            .fillMaxWidth()
            .clip(SmallCardShape)
            .background(colors.surface)
            .clickable(role = Role.Button) { activity.open(item.uri) }
            .padding(start = 18.dp, end = 8.dp, top = 16.dp, bottom = 6.dp)
    ) {
        val isPassage = item.kind == ItemKind.PASSAGE
        Text(
            if (isPassage) listOfNotNull(item.reference, item.source).joinToString(" · ") else item.source,
            style = AelfType.small,
            color = colors.inkSoft,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            // What matters in a passage is what the reader selected
            if (isPassage) item.text else item.title,
            style = if (isPassage) AelfType.scripture else AelfType.cardTitle,
            maxLines = if (isPassage) 8 else 4,
            overflow = TextOverflow.Ellipsis,
            color = if (isDone) colors.inkSoft else colors.ink,
            textDecoration = if (isDone) TextDecoration.LineThrough else null,
            modifier = Modifier.padding(top = 3.dp, end = 8.dp)
        )
        if (!isDone && !isPassage) {
            Text(
                item.text.replace(Regex("\\s+"), " "),
                style = AelfType.body,
                color = colors.inkSoft,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 6.dp, end = 8.dp)
            )
        }
        Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            if (isInToRead) {
                Row(
                    Modifier
                        .clip(CircleShape)
                        .clickable { Library.setDone(context, item, !isDone) }
                        .padding(end = 12.dp, top = 10.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Huge.Done,
                        contentDescription = null, tint = colors.accent, modifier = Modifier.size(21.dp)
                    )
                    Text(if (isDone) "Lu" else "J’ai lu", style = AelfType.label, color = colors.accent)
                }
            }
            Spacer(Modifier.weight(1f))
            RoundIconButton(Huge.PlayFilled, "Écouter", { Speech.play(context, listOf(Readings.track(item))) }, tint = colors.inkSoft, size = 44.dp)
            RoundIconButton(Huge.Share, "Partager", { activity.shareText(item.title, item.toShareText()) }, tint = colors.inkSoft, size = 44.dp)
            RoundIconButton(Huge.Delete, "Retirer", { remove(activity, item, isInToRead) }, tint = colors.inkSoft, size = 44.dp)
        }
    }
}

private fun remove(activity: LecturesActivity, item: LibraryItem, isInToRead: Boolean) {
    if (isInToRead) {
        Library.removeFromToRead(activity, item)
    } else {
        Library.toggleFavorite(activity, item)
    }
    activity.shell.show(if (isInToRead) "Retiré de « À lire »" else "Retiré de tes favoris", "Annuler") {
        Library.restore(activity, item)
    }
}

@Composable
private fun Empty(activity: LecturesActivity, icon: ImageVector, title: String, text: String) {
    val colors = Aelf.colors
    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 36.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = colors.inkSoft, modifier = Modifier.size(32.dp))
        Text(title, style = AelfType.reading, color = colors.ink, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp))
        Text(text, style = AelfType.body, color = colors.inkSoft, textAlign = TextAlign.Center)
        Pill("Voir les textes du jour", { activity.open(Links.PRAY) }, Modifier.padding(top = 10.dp), style = PillStyle.OUTLINED)
    }
}
