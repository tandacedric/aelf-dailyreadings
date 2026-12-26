package co.epitre.aelf_lectures.pray

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDatePickerState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import androidx.preference.PreferenceManager
import co.epitre.aelf_lectures.LecturesActivity
import co.epitre.aelf_lectures.R
import co.epitre.aelf_lectures.base.open
import co.epitre.aelf_lectures.components.NetworkStatusMonitor
import co.epitre.aelf_lectures.home.Day
import co.epitre.aelf_lectures.home.DayLoader
import co.epitre.aelf_lectures.home.LiturgicalDot
import co.epitre.aelf_lectures.lectures.SectionLecturesFragment
import co.epitre.aelf_lectures.lectures.data.AelfDate
import co.epitre.aelf_lectures.lectures.data.LecturesController
import co.epitre.aelf_lectures.lectures.data.OfficeTypes
import co.epitre.aelf_lectures.library.Readings
import co.epitre.aelf_lectures.settings.SettingsActivity
import co.epitre.aelf_lectures.shell.readingIcon
import co.epitre.aelf_lectures.speech.Speech
import co.epitre.aelf_lectures.speech.SpeechText
import co.epitre.aelf_lectures.sync.SyncManager
import co.epitre.aelf_lectures.ui.Aelf
import co.epitre.aelf_lectures.ui.AelfType
import co.epitre.aelf_lectures.ui.CalendarSheet
import co.epitre.aelf_lectures.ui.DayAccent
import co.epitre.aelf_lectures.ui.Huge
import co.epitre.aelf_lectures.ui.ListRow
import co.epitre.aelf_lectures.ui.Pill
import co.epitre.aelf_lectures.ui.PillStyle
import co.epitre.aelf_lectures.ui.RoundIconButton
import co.epitre.aelf_lectures.ui.Sheet
import co.epitre.aelf_lectures.ui.SheetRow
import co.epitre.aelf_lectures.ui.Waiting
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val DAYS_BEFORE = 7
private const val DAYS_AFTER = 21

@Composable
fun PrayScreen(activity: LecturesActivity) {
    val colors = Aelf.colors
    val context = LocalContext.current
    var selectedTime by rememberSaveable { mutableStateOf(AelfDate().timeInMillis) }
    val date = remember(selectedTime) { AelfDate(selectedTime) }
    var region by remember { mutableStateOf(Readings.region(context)) }
    var day by remember { mutableStateOf<Day?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var attempt by remember { mutableIntStateOf(0) }

    LaunchedEffect(date.toIsoString(), region, attempt) {
        isLoading = true
        day = null
        val loaded = withContext(Dispatchers.IO) { DayLoader.load(context, date) }
        day = loaded
        if (date.isToday) {
            loaded?.color?.let { DayAccent.update(context, it) }
        }
        isLoading = false
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
    ) {
        Title(date, onDate = { selectedTime = it })
        Days(date, onDate = { selectedTime = it })

        Column(
            Modifier
                .align(Alignment.CenterHorizontally)
                .widthIn(max = 620.dp)
                .padding(horizontal = 24.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(32.dp)
        ) {
            DayCard(day, isLoading, region, onRetry = { attempt++ }) { newRegion ->
                PreferenceManager.getDefaultSharedPreferences(context).edit { putString(SettingsActivity.KEY_PREF_REGION, newRegion) }
                // Load all the offices again for this region. Offline, the current ones are better than nothing.
                if (NetworkStatusMonitor.getInstance().isNetworkAvailable) {
                    LecturesController.getInstance(context).dropDatabase()
                    SyncManager.getInstance(context).triggerSync(5, TimeUnit.SECONDS)
                }
                region = newRegion
            }
            MassCard(activity, date, day)
            Hours(activity, date)
        }
    }
}

@Composable
private fun Title(date: AelfDate, onDate: (Long) -> Unit) {
    val colors = Aelf.colors
    var isPicking by remember { mutableStateOf(false) }

    Row(Modifier.padding(start = 24.dp, end = 14.dp, top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Prier", style = AelfType.screenTitle, color = colors.ink)
            Text(
                if (date.isToday) "Aujourd’hui, " + format(date, "d MMMM") else format(date, "EEEE d MMMM yyyy").replaceFirstChar { it.uppercase() },
                style = AelfType.body,
                color = colors.inkSoft
            )
        }
        if (!date.isToday) {
            Pill("Aujourd’hui", { onDate(AelfDate().timeInMillis) })
        }
        RoundIconButton(Huge.Calendar, "Choisir une date", { isPicking = true })
    }

    if (isPicking) {
        CalendarSheet(date, { isPicking = false }) { year, month, day -> onDate(AelfDate(year, month, day).timeInMillis) }
    }
}

private fun format(date: AelfDate, pattern: String): String = SimpleDateFormat(pattern, Locale.FRANCE).format(date.time)

@Composable
private fun Days(selected: AelfDate, onDate: (Long) -> Unit) {
    val colors = Aelf.colors
    val days = remember {
        (-DAYS_BEFORE..DAYS_AFTER).map { offset -> AelfDate().apply { add(Calendar.DAY_OF_YEAR, offset) } }
    }
    val state = rememberLazyListState(initialFirstVisibleItemIndex = DAYS_BEFORE - 1)
    LaunchedEffect(selected.toIsoString()) {
        val index = days.indexOfFirst { it.isSameDay(selected) }
        if (index >= 0) {
            state.animateScrollToItem((index - 1).coerceAtLeast(0))
        }
    }
    LazyRow(
        state = state,
        modifier = Modifier.padding(top = 14.dp),
        contentPadding = PaddingValues(horizontal = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        items(days) { day ->
            val isSelected = day.isSameDay(selected)
            val isSunday = day.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY
            val content = if (isSelected) colors.onAccent else if (isSunday) colors.accent else colors.ink
            Column(
                Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (isSelected) colors.accent else Color.Transparent)
                    .clickable(role = Role.Button) { onDate(day.timeInMillis) }
                    .semantics(mergeDescendants = true) { contentDescription = format(day, "EEEE d MMMM") }
                    .width(52.dp)
                    .padding(vertical = 11.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(format(day, "EEE").trimEnd('.'), style = AelfType.small, color = if (isSelected) content else colors.inkSoft)
                Text(day.get(Calendar.DAY_OF_MONTH).toString(), style = AelfType.cardTitle, color = content)
                Box(
                    Modifier
                        .padding(top = 4.dp)
                        .size(4.dp)
                        .clip(CircleShape)
                        .background(if (day.isToday) content else Color.Transparent)
                )
            }
        }
    }
}

@Composable
private fun DayCard(day: Day?, isLoading: Boolean, region: String, onRetry: () -> Unit, onRegion: (String) -> Unit) {
    val colors = Aelf.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier) {
        when {
            day != null -> {
                day.celebrations.forEach { celebration ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LiturgicalDot(celebration.color)
                        Column(Modifier.padding(start = 12.dp)) {
                            Text(celebration.name, style = AelfType.cardTitle, color = colors.ink)
                            celebration.degree?.let { Text(it, style = AelfType.small, color = colors.inkSoft) }
                        }
                    }
                }
                Text(
                    listOf(day.name, day.details).filter { it.isNotEmpty() }.joinToString(" · "),
                    style = AelfType.small, color = colors.inkSoft
                )
            }

            isLoading -> Row(verticalAlignment = Alignment.CenterVertically) {
                Waiting()
                Text("Chargement du jour…", style = AelfType.body, color = colors.inkSoft, modifier = Modifier.padding(start = 12.dp))
            }

            else -> {
                Text("Ce jour n’a pas pu être chargé. Vérifie ta connexion.", style = AelfType.body, color = colors.inkSoft)
                Pill("Réessayer", onRetry)
            }
        }
        RegionPicker(region, onRegion)
    }
}

@Composable
private fun RegionPicker(region: String, onRegion: (String) -> Unit) {
    val colors = Aelf.colors
    val names = stringArrayResource(R.array.pref_region_title)
    val values = stringArrayResource(R.array.pref_region_values)
    var isOpen by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier
                .clip(CircleShape)
                .clickable(role = Role.DropdownList, onClickLabel = "Changer de région") { isOpen = true }
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(Huge.Place, contentDescription = null, tint = colors.inkSoft, modifier = Modifier.size(16.dp))
            Text("Calendrier : " + (names.getOrNull(values.indexOf(region)) ?: region), style = AelfType.small, color = colors.inkSoft)
        }
    }
    if (isOpen) {
        Sheet("Ton calendrier", { isOpen = false }) { close ->
            names.forEachIndexed { index, name ->
                SheetRow(name, { close { onRegion(values[index]) } }, Huge.Region, isSelected = values[index] == region)
            }
        }
    }
}

@Composable
private fun MassCard(activity: LecturesActivity, date: AelfDate, day: Day?) {
    val colors = Aelf.colors
    val context = LocalContext.current
    val open = { activity.open(SectionLecturesFragment.buildUri(OfficeTypes.MESSE, date, Readings.region(context), null).toString()) }
    Column {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 6.dp)) {
            Text(
                "La messe", style = AelfType.reading, color = colors.ink,
                modifier = Modifier
                    .weight(1f)
                    .clickable(role = Role.Button, onClick = open)
            )
            val readings = day?.readings.orEmpty()
            if (readings.isNotEmpty()) {
                Pill("Tout écouter", { Speech.play(activity, readings.distinctBy { it.shortTitle }.map { it.track }) }, icon = Huge.PlayFilled, style = PillStyle.FILLED)
            }
        }
        val readings = day?.readings.orEmpty()
        readings.forEach { reading ->
            ListRow(
                reading.longTitle?.takeIf { it != reading.shortTitle } ?: SpeechText.shorten(reading.excerpt, 70),
                { activity.open(reading.item.uri) },
                label = listOfNotNull(reading.shortTitle, reading.item.reference).joinToString(" · "),
                isLast = reading == readings.last(),
                icon = readingIcon(reading.shortTitle)
            )
        }
    }
}

/** The offices along the day: the current one stands out. */
@Composable
private fun Hours(activity: LecturesActivity, date: AelfDate) {
    val colors = Aelf.colors
    val context = LocalContext.current
    val current = if (date.isToday) Hour.at(AelfDate().get(Calendar.HOUR_OF_DAY)) else null
    Column {
        Text("Au fil des heures", style = AelfType.reading, color = colors.ink, modifier = Modifier.padding(bottom = 6.dp))
        Hour.entries.forEach { hour ->
            val isCurrent = hour == current
            ListRow(
                hour.title,
                { activity.open(SectionLecturesFragment.buildUri(hour.what, date, Readings.region(context), null).toString()) },
                text = if (isCurrent) hour.invitation else hour.moment,
                isLast = hour == Hour.entries.last(),
                icon = hour.icon,
                trailing = {
                    if (isCurrent) {
                        Text("Maintenant", style = AelfType.small, color = colors.accent)
                    }
                }
            )
        }
    }
}
