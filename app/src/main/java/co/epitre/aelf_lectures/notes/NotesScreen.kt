package co.epitre.aelf_lectures.notes

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import co.epitre.aelf_lectures.LecturesActivity
import co.epitre.aelf_lectures.base.ComposeSectionFragment
import co.epitre.aelf_lectures.base.open
import co.epitre.aelf_lectures.home.DayLoader
import co.epitre.aelf_lectures.lectures.data.AelfDate
import co.epitre.aelf_lectures.library.LibraryItem
import co.epitre.aelf_lectures.shell.Links
import co.epitre.aelf_lectures.shell.NavTab
import co.epitre.aelf_lectures.ui.Aelf
import co.epitre.aelf_lectures.ui.AelfType
import co.epitre.aelf_lectures.ui.Huge
import co.epitre.aelf_lectures.ui.Segments
import co.epitre.aelf_lectures.ui.Sheet
import co.epitre.aelf_lectures.ui.SheetRow
import co.epitre.aelf_lectures.ui.SmallCardShape
import co.epitre.aelf_lectures.ui.TileRow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class NotesFragment : ComposeSectionFragment() {
    override val link = Links.NOTES
    override val tab = NavTab.NOTES

    @Composable
    override fun Content(activity: LecturesActivity) = NotesScreen(activity)
}

@Composable
private fun NotesScreen(activity: LecturesActivity) {
    val colors = Aelf.colors
    var filter by rememberSaveable { mutableIntStateOf(0) }
    var gospel by remember { mutableStateOf<LibraryItem?>(null) }
    LaunchedEffect(Unit) {
        gospel = withContext(Dispatchers.IO) { DayLoader.load(activity, AelfDate()) }?.gospel?.item
    }

    val questions = Notes.openQuestions
    val shown = if (filter == 1) questions else Notes.items.filter { !it.isBlank }

    Box(
        Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            Modifier.widthIn(max = 620.dp).fillMaxSize(),
            contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 14.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "title") {
                Column(Modifier.padding(bottom = 10.dp)) {
                    Text("Mon carnet", style = AelfType.screenTitle, color = colors.ink)
                    Text("Qu’est-ce que tu gardes de cette journée ?", style = AelfType.body, color = colors.inkSoft)
                }
            }
            item(key = "new") {
                NewNote(
                    onNew = { kind -> activity.open(Links.note(Notes.create(activity, kind, gospel).id)) },
                    onStart = { start ->
                        val id = Notes.create(activity, NoteKind.FREE).id
                        activity.open(
                            when (start) {
                                "dictate" -> Links.noteToDictate(id)
                                "record" -> Links.noteToRecord(id)
                                else -> Links.note(id)
                            }
                        )
                    }
                )
            }
            if (Notes.items.any { !it.isBlank }) {
                item(key = "filter") {
                    Segments("Mes notes", listOf("Toutes", if (questions.isEmpty()) "À éclaircir" else "À éclaircir · ${questions.size}"), filter, Modifier.padding(top = 16.dp)) { filter = it }
                }
            }
            if (shown.isEmpty()) {
                item(key = "empty") {
                    Text(
                        if (filter == 1) "Plus aucune question en attente." else "Écris, dicte ou enregistre ta voix. L’application n’envoie tes notes à personne.",
                        style = AelfType.body, color = colors.inkSoft, modifier = Modifier.padding(vertical = 16.dp)
                    )
                }
            }
            shown.groupBy { dayLabel(it.createdAt) }.forEach { (day, notes) ->
                item(key = day) {
                    Text(day, style = AelfType.label, color = colors.inkSoft, modifier = Modifier.padding(top = 10.dp).semantics { heading() })
                }
                items(notes, key = { it.id }) { NoteCard(it, Modifier.animateItem()) { activity.open(Links.note(it.id)) } }
            }
        }
    }
}

/** One tile for each kind of note */
@Composable
private fun NewNote(onNew: (NoteKind) -> Unit, onStart: (String?) -> Unit) {
    val colors = Aelf.colors
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        NoteKind.entries.filter { it != NoteKind.FREE }.chunked(2).forEach { row ->
            TileRow {
                row.forEach { kind ->
                    Column(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .heightIn(min = 118.dp)
                            .clip(SmallCardShape)
                            .background(colors.surface)
                            .clickable(role = Role.Button, onClickLabel = "Écrire") { onNew(kind) }
                            .padding(16.dp)
                    ) {
                        Icon(kind.icon, null, tint = colors.accent, modifier = Modifier.size(24.dp))
                        Spacer(Modifier.weight(1f).heightIn(min = 12.dp))
                        Text(kind.title, style = AelfType.label, color = colors.ink, maxLines = 3)
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Start(Huge.Quill, "Écrire", true) { onStart(null) }
            Start(Huge.Mic, "Dicter", false) { onStart("dictate") }
            Start(Huge.Record, "Audio", false) { onStart("record") }
        }
    }
}

/** Start a note about nothing in particular */
@Composable
private fun RowScope.Start(icon: ImageVector, title: String, isMain: Boolean, onClick: () -> Unit) {
    val colors = Aelf.colors
    val content = if (isMain) colors.onAccent else colors.ink
    Column(
        Modifier
            .weight(1f)
            .clip(SmallCardShape)
            .background(if (isMain) colors.accent else colors.tint)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(icon, null, tint = if (isMain) colors.onAccent else colors.accent, modifier = Modifier.size(22.dp))
        Text(title, style = AelfType.label, color = content)
    }
}

@Composable
private fun NoteCard(note: Note, modifier: Modifier, onClick: () -> Unit) {
    val colors = Aelf.colors
    Column(
        modifier
            .fillMaxWidth()
            .clip(SmallCardShape)
            .background(colors.surface)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(if (note.isClarified) Huge.Done else note.kind.icon, null, tint = colors.accent, modifier = Modifier.size(17.dp))
            Text(if (note.kind.isQuestion && note.isClarified) "Éclairci" else note.kind.title, style = AelfType.small, color = colors.accent, modifier = Modifier.weight(1f))
            Text(SimpleDateFormat("HH:mm", Locale.FRANCE).format(Date(note.createdAt)), style = AelfType.small, color = colors.inkSoft)
        }
        Text(
            note.title, style = AelfType.cardTitle, color = if (note.isClarified) colors.inkSoft else colors.ink, maxLines = 2, overflow = TextOverflow.Ellipsis,
            textDecoration = if (note.isClarified) TextDecoration.LineThrough else null
        )
        if (note.preview.isNotEmpty()) {
            Text(note.preview, style = AelfType.body, color = colors.inkSoft, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
        if (note.recordings.isNotEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Huge.Record, null, tint = colors.accent, modifier = Modifier.size(17.dp))
                Text(note.recordings.joinToString(" · ") { it.durationLabel }, style = AelfType.small, color = colors.ink)
            }
        }
        note.source?.let {
            Row(
                Modifier
                    .padding(top = 4.dp)
                    .clip(CircleShape)
                    .background(colors.surfaceSoft)
                    .padding(horizontal = 12.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Huge.Bible, null, tint = colors.inkSoft, modifier = Modifier.size(14.dp))
                Text(it, style = AelfType.small, color = colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

private fun dayLabel(time: Long): String {
    val date = AelfDate(time)
    return when {
        date.isToday -> "Aujourd’hui"
        date.isYesterday -> "Hier"
        else -> SimpleDateFormat("EEEE d MMMM yyyy", Locale.FRANCE).format(Date(time)).replaceFirstChar { it.uppercase() }
    }
}

/** Write about a text: choose what the note is about, or go back to a previous one. */
@Composable
fun NewNoteSheet(activity: LecturesActivity, about: LibraryItem, onDismiss: () -> Unit) {
    val colors = Aelf.colors
    Sheet("Ta note sur ce texte", onDismiss) { close ->
        NoteKind.entries.forEach { kind ->
            SheetRow(kind.title, { close { activity.open(Links.note(Notes.create(activity, kind, about).id)) } }, icon = kind.icon)
        }
        val previous = Notes.about(about.uri).filter { !it.isBlank }
        if (previous.isNotEmpty()) {
            Text("Déjà écrit", style = AelfType.section, color = colors.ink, modifier = Modifier.padding(top = 20.dp, bottom = 6.dp).semantics { heading() })
            previous.forEach { note ->
                SheetRow(note.title, { close { activity.open(Links.note(note.id)) } }, icon = note.kind.icon, text = dayLabel(note.createdAt))
            }
        }
    }
}
