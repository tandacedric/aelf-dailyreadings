package co.epitre.aelf_lectures.home

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.preference.PreferenceManager
import co.epitre.aelf_lectures.LecturesActivity
import co.epitre.aelf_lectures.base.open
import co.epitre.aelf_lectures.lectures.SectionLecturesFragment
import co.epitre.aelf_lectures.lectures.data.AelfDate
import co.epitre.aelf_lectures.library.ItemKind
import co.epitre.aelf_lectures.library.Library
import co.epitre.aelf_lectures.library.LibraryItem
import co.epitre.aelf_lectures.library.Readings
import co.epitre.aelf_lectures.mood.Mood
import co.epitre.aelf_lectures.notes.NoteKind
import co.epitre.aelf_lectures.notes.Notes
import co.epitre.aelf_lectures.pray.Hour
import co.epitre.aelf_lectures.pray.icon
import co.epitre.aelf_lectures.reminders.GospelQuestion
import co.epitre.aelf_lectures.reminders.Reminder
import co.epitre.aelf_lectures.gospel.GospelShare
import co.epitre.aelf_lectures.gospel.UnreadRow
import co.epitre.aelf_lectures.reminders.Reminders
import co.epitre.aelf_lectures.settings.SettingsActivity
import co.epitre.aelf_lectures.shell.Links
import co.epitre.aelf_lectures.speech.Speech
import co.epitre.aelf_lectures.speech.SpeechText
import co.epitre.aelf_lectures.ui.Aelf
import co.epitre.aelf_lectures.ui.AelfType
import co.epitre.aelf_lectures.ui.DayAccent
import co.epitre.aelf_lectures.ui.Huge
import co.epitre.aelf_lectures.ui.ListRow
import co.epitre.aelf_lectures.ui.LiturgicalColor
import co.epitre.aelf_lectures.ui.Pill
import co.epitre.aelf_lectures.ui.PillStyle
import co.epitre.aelf_lectures.ui.RoundIconButton
import co.epitre.aelf_lectures.ui.SectionTitle
import co.epitre.aelf_lectures.ui.Sheet
import co.epitre.aelf_lectures.ui.SmallCardShape
import co.epitre.aelf_lectures.ui.SoftCard
import co.epitre.aelf_lectures.ui.SoftField
import co.epitre.aelf_lectures.ui.Tile
import co.epitre.aelf_lectures.ui.TileRow
import co.epitre.aelf_lectures.ui.Waiting
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val KEY_FIRST_NAME = "first_name"
private const val KEY_NO_OFFER = "no_reminders_offer"

@Composable
fun HomeScreen(activity: LecturesActivity) {
    val context = LocalContext.current
    val colors = Aelf.colors
    var now by remember { mutableStateOf(AelfDate()) }
    var day by remember { mutableStateOf<Day?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var attempt by remember { mutableIntStateOf(0) }

    // The application may be opened again hours later, or the day after
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        now = AelfDate()
        Meditation.refresh(context)
    }

    LaunchedEffect(now.toIsoString(), attempt) {
        isLoading = true
        val loaded = withContext(Dispatchers.IO) { DayLoader.load(context, AelfDate()) }
        if (loaded != null || day?.date?.isToday != true) {
            day = loaded
        }
        loaded?.color?.let { DayAccent.update(context, it) }
        isLoading = false
    }

    val scrollState = rememberScrollState()

    Box(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.background)
                .verticalScroll(scrollState)
        ) {
            Header(activity, now, day)

            Column(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .widthIn(max = 620.dp)
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 40.dp),
                verticalArrangement = Arrangement.spacedBy(32.dp)
            ) {
                GospelCard(activity, day, isLoading, onRetry = { attempt++ })
                RemindersOffer(activity)
                Tiles(activity, now)
                Question(activity, now, day?.gospel?.item)
                MoodSection(activity)
                ToReadSection(activity)
            }
        }

        // The page goes behind the status bar: keep the clock readable
        Spacer(
            Modifier
                .fillMaxWidth()
                .windowInsetsTopHeight(WindowInsets.statusBars)
                .graphicsLayer { alpha = (scrollState.value / 120f).coerceAtMost(1f) }
                .background(colors.background.copy(alpha = 0.94f))
        )
    }
}

//
// Header
//

@Composable
private fun Header(activity: LecturesActivity, now: AelfDate, day: Day?) {
    val colors = Aelf.colors
    val context = LocalContext.current
    val hour = now.get(Calendar.HOUR_OF_DAY)
    val greeting = Greeting.at(hour)
    var name by remember { mutableStateOf(firstName(context)) }
    var isAskingName by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxWidth()) {
        Sun(hour + now.get(Calendar.MINUTE) / 60f, Modifier.matchParentSize())

        Column(
            Modifier
                .statusBarsPadding()
                .padding(start = 24.dp, end = 14.dp, top = 10.dp, bottom = 26.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    SimpleDateFormat("EEEE d MMMM", Locale.FRANCE).format(now.time).replaceFirstChar { it.uppercase() },
                    style = AelfType.body,
                    color = colors.inkSoft,
                    modifier = Modifier.weight(1f)
                )
                RoundIconButton(Huge.Palette, "Couleurs et police", { activity.open(Links.APPEARANCE) }, tint = colors.inkSoft)
                RoundIconButton(
                    Huge.Settings,
                    "Réglages",
                    { context.startActivity(Intent(context, SettingsActivity::class.java)) },
                    tint = colors.inkSoft
                )
            }
            Spacer(Modifier.height(18.dp))
            Text(
                greeting.withName(name),
                style = AelfType.greeting,
                color = colors.ink,
                modifier = Modifier
                    .clip(SmallCardShape)
                    .clickable(onClickLabel = "Choisir le prénom affiché") { isAskingName = true }
            )
            Spacer(Modifier.height(4.dp))
            Text(greeting.message, style = AelfType.body, color = colors.inkSoft, modifier = Modifier.padding(end = 40.dp))

            if (day != null) {
                Spacer(Modifier.height(20.dp))
                Celebrations(day)
            }
        }
    }

    if (isAskingName) {
        NameSheet(
            name,
            onDismiss = { isAskingName = false },
            onSave = {
                name = it.trim()
                PreferenceManager.getDefaultSharedPreferences(context).edit { putString(KEY_FIRST_NAME, it.trim()) }
                isAskingName = false
            }
        )
    }
}

private fun firstName(context: Context): String =
    PreferenceManager.getDefaultSharedPreferences(context).getString(KEY_FIRST_NAME, "").orEmpty()

/** A soft light which follows the sun, and becomes a moon at night. */
@Composable
private fun Sun(hour: Float, modifier: Modifier) {
    val colors = Aelf.colors
    val transition = rememberInfiniteTransition(label = "sun")
    val breath by transition.animateFloat(
        0.94f, 1.06f,
        infiniteRepeatable(tween(5000, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "breath"
    )
    val isDay = hour in 6f..21f
    val progress = if (isDay) (hour - 6f) / 15f else 0.82f
    // Same shade as the theme: it must stay restful
    val light = colors.tint
    val alpha = 0.9f

    Canvas(modifier.clip(androidx.compose.ui.graphics.RectangleShape)) {
        val height = if (isDay) 1f - 4f * (progress - 0.5f) * (progress - 0.5f) else 0.6f
        val center = Offset(size.width * (0.12f + 0.76f * progress), size.height * (0.85f - 0.55f * height))
        val radius = size.width * 0.42f * breath
        drawCircle(Brush.radialGradient(listOf(light.copy(alpha = alpha), light.copy(alpha = 0f)), center, radius), radius, center)
    }
}

@Composable
private fun Celebrations(day: Day) {
    val colors = Aelf.colors
    val celebrations = day.celebrations.ifEmpty { listOf(Celebration(day.name, null, null)) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        celebrations.take(3).forEach { celebration ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                LiturgicalDot(celebration.color)
                Text(
                    celebration.name + celebration.degree?.let { " · $it" }.orEmpty(),
                    style = AelfType.label,
                    color = colors.ink,
                    modifier = Modifier.padding(start = 10.dp, end = 12.dp)
                )
            }
        }
    }
}

@Composable
fun LiturgicalDot(color: LiturgicalColor?) {
    val colors = Aelf.colors
    Box(
        Modifier
            .size(8.dp)
            .clip(CircleShape)
            .background(color?.let { Color(it.accent(colors.isDark)) } ?: colors.inkSoft)
    )
}

@Composable
private fun NameSheet(name: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var value by remember { mutableStateOf(name) }
    Sheet("Comment t’appelles-tu ?", onDismiss) { close ->
        SoftField(
            value, { value = it.take(30) }, "Ton prénom",
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { close { onSave(value) } })
        )
        Text("Il reste sur ce téléphone.", style = AelfType.small, color = Aelf.colors.inkSoft, modifier = Modifier.padding(top = 10.dp, bottom = 20.dp))
        Pill("Enregistrer", { close { onSave(value) } }, Modifier.fillMaxWidth(), style = PillStyle.FILLED)
    }
}

//
// Gospel
//

@Composable
private fun GospelCard(activity: LecturesActivity, day: Day?, isLoading: Boolean, onRetry: () -> Unit) {
    val colors = Aelf.colors
    val gospel = day?.gospel

    if (day == null || gospel == null) {
        SoftCard(padding = PaddingValues(24.dp)) {
            if (isLoading) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Waiting()
                    Text("L’Évangile du jour arrive…", style = AelfType.body, color = colors.inkSoft)
                }
            } else {
                Text("L’Évangile du jour n’a pas pu être chargé", style = AelfType.cardTitle, color = colors.ink)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Vérifie ta connexion. En attendant, la Bible reste disponible sans réseau.",
                    style = AelfType.body, color = colors.inkSoft
                )
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Pill("Réessayer", onRetry, style = PillStyle.FILLED)
                    Pill("Ouvrir la Bible", { activity.open(Links.BIBLE) })
                }
            }
        }
        return
    }

    val saved = Library.find(gospel.item.key)
    val isToRead = saved?.isToRead == true && saved.doneAt == null
    val isPlaying = Speech.state.isPlaying && Speech.isCurrent(gospel.track.key)
    SoftCard(color = colors.tint, padding = PaddingValues(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 20.dp), onClick = { activity.open(gospel.item.uri) }) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Huge.Cross, null, tint = colors.accent, modifier = Modifier.size(18.dp))
            Text("Évangile du jour", style = AelfType.label, color = colors.accent, modifier = Modifier.weight(1f))
            Text(gospel.item.reference.orEmpty(), style = AelfType.label, color = colors.ink)
        }
        Spacer(Modifier.height(16.dp))
        Text(gospel.longTitle ?: gospel.shortTitle, style = AelfType.reading, color = colors.ink)
        Spacer(Modifier.height(24.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Pill(
                if (isPlaying) "Pause" else "Écouter",
                { if (Speech.isCurrent(gospel.track.key)) Speech.toggle() else Speech.play(activity, listOf(gospel.track)) },
                icon = if (isPlaying) Huge.PauseFilled else Huge.PlayFilled,
                style = PillStyle.FILLED
            )
            Pill("Lire", { activity.open(gospel.item.uri) }, icon = Huge.Bible, style = PillStyle.LIGHT)
            Spacer(Modifier.weight(1f))
            RoundIconButton(
                if (isToRead) Huge.BookmarkFilled else Huge.Bookmark,
                if (isToRead) "Retirer de la liste à lire" else "Garder à lire plus tard",
                { activity.shell.toggleToRead(gospel.item) },
                tint = if (isToRead) colors.accent else colors.inkSoft
            )
        }
    }
}

//
// Question of the day
//

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Question(activity: LecturesActivity, now: AelfDate, gospel: LibraryItem?) {
    val colors = Aelf.colors
    val context = LocalContext.current
    val today = now.toIsoString()
    val isDone = today in Meditation.days
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
        activity.shell.show(if (isGranted) "D’accord, je te le redemande plus tard" else "D’accord. La question reste ici.")
    }

    SoftCard(padding = PaddingValues(22.dp)) {
        Text(if (isDone) "Tu as médité l’Évangile aujourd’hui" else GospelQuestion.TITLE, style = AelfType.question, color = colors.ink)
        Spacer(Modifier.height(16.dp))
        if (isDone) {
            Text("Garde une parole avec toi, elle t’accompagnera jusqu’à ce soir.", style = AelfType.body, color = colors.inkSoft)
            Spacer(Modifier.height(16.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (gospel != null) {
                    val isShared = today in Meditation.sharedDays
                    Pill(if (isShared) "Partagé" else "Partager l’Évangile", { GospelShare.share(activity, gospel) }, icon = Huge.Share,
                        style = if (isShared) PillStyle.TINTED else PillStyle.FILLED)
                }
                Pill("Noter ce que j’en garde", { activity.open(Links.note(Notes.create(context, NoteKind.UNDERSTOOD, gospel).id)) }, icon = Huge.Edit)
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Pill("Oui", icon = Huge.Done, style = PillStyle.FILLED, onClick = {
                    Meditation.set(context, today, true)
                    activity.shell.show("Merci d’avoir pris ce temps", "Annuler") { Meditation.set(context, today, false) }
                })
                Pill("Pas encore", icon = Huge.Clock, onClick = {
                    GospelQuestion.enable(context, true)
                    if (!Reminders.canNotify(context) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        activity.shell.show("D’accord, je te le redemande plus tard")
                    }
                })
            }
        }
        Spacer(Modifier.height(24.dp))
        Week(now)
        UnreadRow(activity, Modifier.padding(top = 14.dp))
    }
}

/** Nobody is reminded of anything without having asked for it: offer it once. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RemindersOffer(activity: LecturesActivity) {
    val colors = Aelf.colors
    val context = LocalContext.current
    val preferences = remember { PreferenceManager.getDefaultSharedPreferences(context) }
    var isRefused by remember { mutableStateOf(preferences.getBoolean(KEY_NO_OFFER, false)) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
        activity.shell.show(if (isGranted) "C’est noté : à 7 h, et à 13 h si besoin" else "Active les notifications pour recevoir tes rappels")
    }
    if (isRefused || Reminders.hasGospel) {
        return
    }
    SoftCard(padding = PaddingValues(start = 22.dp, end = 10.dp, top = 12.dp, bottom = 22.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Je te rappelle l’Évangile ?", style = AelfType.question, color = colors.ink, modifier = Modifier.weight(1f))
            RoundIconButton(Huge.Close, "Non merci", {
                preferences.edit { putBoolean(KEY_NO_OFFER, true) }
                isRefused = true
            }, tint = colors.inkSoft)
        }
        Text(
            "Chaque matin à 7 h, puis à 13 h si tu ne l’as pas encore lu. Je te dirai aussi ceux que tu as manqués, et je te rappellerai de le partager.",
            style = AelfType.body, color = colors.inkSoft, modifier = Modifier.padding(end = 12.dp)
        )
        Spacer(Modifier.height(16.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Pill("Oui, rappelle-moi", icon = Huge.Bell, style = PillStyle.FILLED, onClick = {
                Reminders.addGospel(context)
                if (!Reminders.canNotify(context) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    activity.shell.show("C’est noté : à 7 h, et à 13 h si besoin", "Régler") { activity.open(Links.REMINDERS) }
                }
            })
            Pill("Choisir les heures", { activity.open(Links.REMINDERS) })
        }
    }
}

/** The days of the week, without any judgment: only the light ones stand out. */
@Composable
private fun Week(now: AelfDate) {
    val colors = Aelf.colors
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Meditation.week(now).forEach { day ->
            val isDone = day.toIsoString() in Meditation.days
            val name = Reminder.DAY_NAMES.getValue(day.get(Calendar.DAY_OF_WEEK))
            Column(
                Modifier.clearAndSetSemantics { contentDescription = name + if (isDone) ", médité" else "" },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(name.take(1).uppercase(), style = AelfType.small, color = if (day.isToday) colors.ink else colors.inkSoft)
                Box(
                    Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(if (isDone) colors.accent else colors.line)
                )
            }
        }
    }
}

//
// Prayer of the moment, Bible, notebook and reminders
//

@Composable
private fun Tiles(activity: LecturesActivity, now: AelfDate) {
    val context = LocalContext.current
    val hour = Hour.at(now.get(Calendar.HOUR_OF_DAY))
    var lastPage by remember { mutableStateOf<Pair<String, String>?>(null) }
    LaunchedEffect(Unit) {
        lastPage = withContext(Dispatchers.IO) {
            val link = PreferenceManager.getDefaultSharedPreferences(context).getString(SettingsActivity.KEY_BIBLE_LAST_PAGE, null)
            val chunks = link?.toUri()?.path?.split("/").orEmpty()
            if (link == null || chunks.size != 4) null else Readings.chapterTitle(chunks[2], chunks[3]) to link
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        TileRow {
            Tile(hour.icon, hour.title, {
                activity.open(SectionLecturesFragment.buildUri(hour.what, Hour.currentDate(now), Readings.region(context), null).toString())
            }, Modifier.weight(1f).fillMaxHeight(), hour.moment)
            Tile(Huge.Bible, lastPage?.first ?: "La Bible", { activity.open(lastPage?.second ?: Links.BIBLE) },
                Modifier.weight(1f).fillMaxHeight(), if (lastPage == null) "Même sans réseau" else "Reprendre la Bible")
        }
        TileRow {
            val questions = Notes.openQuestions.size
            Tile(Huge.Notes, "Mon carnet", { activity.open(Links.NOTES) }, Modifier.weight(1f).fillMaxHeight(), when (questions) {
                0 -> "Ce que tu as compris, ou pas"
                1 -> "Une question à éclaircir"
                else -> "$questions questions à éclaircir"
            })
            val next = Reminders.next()
            Tile(Huge.Bell, next?.first?.kind?.title ?: "Mes rappels", { activity.open(Links.REMINDERS) }, Modifier.weight(1f).fillMaxHeight(),
                next?.let { nextLabel(it.first, it.second) } ?: "Reçois l’Évangile chaque jour")
        }
    }
}

fun nextLabel(reminder: Reminder, next: Calendar, now: Calendar = Calendar.getInstance()): String {
    fun isSameDay(a: Calendar, b: Calendar) =
        a.get(Calendar.YEAR) == b.get(Calendar.YEAR) && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)

    val tomorrow = (now.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 1) }
    val dayName = when {
        isSameDay(next, now) -> "Aujourd’hui"
        isSameDay(next, tomorrow) -> "Demain"
        else -> Reminder.DAY_NAMES.getValue(next.get(Calendar.DAY_OF_WEEK)).replaceFirstChar { it.uppercase() }
    }
    return "$dayName à ${reminder.timeLabel}"
}

//
// Mood
//

private const val SHOWN_MOODS = 5

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MoodSection(activity: LecturesActivity) {
    val colors = Aelf.colors
    var isExpanded by rememberSaveable { mutableStateOf(false) }
    Column {
        Text("Comment vas-tu ?", style = AelfType.question, color = colors.ink)
        Text("Des paroles pour ce que tu vis en ce moment.", style = AelfType.body, color = colors.inkSoft, modifier = Modifier.padding(top = 4.dp, bottom = 18.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Mood.entries.take(if (isExpanded) Mood.entries.size else SHOWN_MOODS).forEach { mood ->
                Pill(mood.label, { activity.open(Links.mood(mood.id)) }, style = PillStyle.OUTLINED)
            }
            if (!isExpanded) {
                Pill("Autre chose…", { isExpanded = true })
            }
        }
    }
}

//
// To read
//

@Composable
private fun ToReadSection(activity: LecturesActivity) {
    val items = Library.toRead
    if (items.isEmpty()) {
        return
    }
    Column {
        SectionTitle("À lire", action = "Tout voir", onAction = { activity.open(Links.LIBRARY) })
        val shown = items.take(3)
        shown.forEach { item ->
            ListRow(
                if (item.kind == ItemKind.PASSAGE) SpeechText.shorten(item.text, 90) else item.title,
                { activity.open(item.uri) },
                text = listOfNotNull(item.source, item.reference?.takeIf { it !in item.title }).joinToString(" · "),
                isLast = item == shown.last(),
                icon = if (item.kind == ItemKind.PASSAGE) Huge.Quote else Huge.Bookmark
            )
        }
    }
}
