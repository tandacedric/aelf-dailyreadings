package co.epitre.aelf_lectures.gospel

import android.content.Context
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import co.epitre.aelf_lectures.LecturesActivity
import co.epitre.aelf_lectures.base.ComposeSectionFragment
import co.epitre.aelf_lectures.base.open
import co.epitre.aelf_lectures.home.DayLoader
import co.epitre.aelf_lectures.home.DayReading
import co.epitre.aelf_lectures.home.Meditation
import co.epitre.aelf_lectures.lectures.SectionLecturesFragment
import co.epitre.aelf_lectures.lectures.data.AelfDate
import co.epitre.aelf_lectures.lectures.data.OfficeTypes
import co.epitre.aelf_lectures.library.Readings
import co.epitre.aelf_lectures.shell.Links
import co.epitre.aelf_lectures.shell.NavTab
import co.epitre.aelf_lectures.speech.Speech
import co.epitre.aelf_lectures.ui.Aelf
import co.epitre.aelf_lectures.ui.AelfType
import co.epitre.aelf_lectures.ui.Huge
import co.epitre.aelf_lectures.ui.ListRow
import co.epitre.aelf_lectures.ui.Pill
import co.epitre.aelf_lectures.ui.PillStyle
import co.epitre.aelf_lectures.ui.RoundIconButton
import co.epitre.aelf_lectures.ui.SmallCardShape
import java.text.SimpleDateFormat
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class UnreadFragment : ComposeSectionFragment() {
    override val link = Links.UNREAD
    override val tab = NavTab.LIBRARY

    @Composable
    override fun Content(activity: LecturesActivity) = UnreadScreen(activity)
}

/** Way to the Gospels left behind, only when there are some. */
@Composable
fun UnreadRow(activity: LecturesActivity, modifier: Modifier = Modifier) {
    val days = Meditation.unreadDays
    if (days.isNotEmpty()) {
        ListRow(
            if (days.size == 1) "Un Évangile pas encore lu" else "${days.size} Évangiles pas encore lus",
            { activity.open(Links.UNREAD) },
            modifier,
            text = "Reprends-les quand tu veux",
            isLast = true,
            icon = Huge.Cross
        )
    }
}

/** The Gospels of the last days which were not read yet. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UnreadScreen(activity: LecturesActivity) {
    val colors = Aelf.colors
    val context = LocalContext.current
    val gospels = remember { mutableStateMapOf<String, DayReading>() }
    val failed = remember { mutableStateMapOf<String, Boolean>() }
    val today = AelfDate().toIsoString()
    val days = (if (today in Meditation.days) emptyList() else listOf(today)) + Meditation.unreadDays

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { Meditation.refresh(context) }

    LaunchedEffect(days) {
        for (day in days) {
            if (day !in gospels) {
                val gospel = withContext(Dispatchers.IO) { GospelDays.parse(day)?.let { DayLoader.load(context, it) }?.gospel }
                if (gospel == null) failed[day] = true else gospels[day] = gospel
            }
        }
    }

    fun markAsRead(dates: List<String>) {
        Meditation.setAll(context, dates, true)
        activity.shell.show(if (dates.size == 1) "Évangile lu" else "Tout est marqué comme lu", "Annuler") {
            Meditation.setAll(context, dates, false)
        }
    }

    Box(Modifier.fillMaxSize().background(colors.background).statusBarsPadding(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            Modifier.widthIn(max = 620.dp).fillMaxSize(),
            contentPadding = PaddingValues(bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "title") {
                Column {
                    RoundIconButton(
                        Huge.Back, "Retour",
                        { activity.onBackPressedDispatcher.onBackPressed() },
                        Modifier.padding(start = 10.dp, top = 6.dp)
                    )
                    Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 10.dp), Arrangement.spacedBy(6.dp)) {
                        Text("Évangiles pas encore lus", style = AelfType.screenTitle, color = colors.ink)
                        Text(
                            if (days.isEmpty()) "Tu es à jour. Prends le temps de laisser résonner ce que tu as lu."
                            else "Rien n’est perdu : reprends-les quand tu veux.",
                            style = AelfType.body, color = colors.inkSoft
                        )
                        if (days.size > 1) {
                            FlowRow(Modifier.padding(top = 10.dp), Arrangement.spacedBy(10.dp), Arrangement.spacedBy(10.dp)) {
                                Pill("Tout écouter", icon = Huge.PlayFilled, style = PillStyle.FILLED, onClick = {
                                    // In the order of the days
                                    val tracks = days.sorted().mapNotNull { gospels[it]?.track }
                                    if (tracks.isEmpty()) activity.shell.show("Les textes ne sont pas encore chargés") else Speech.play(context, tracks)
                                })
                                Pill("Tout est lu", { markAsRead(days) }, icon = Huge.Done)
                            }
                        }
                    }
                }
            }
            items(days, key = { it }) { day ->
                GospelCard(
                    activity, day, day == today, gospels[day], failed[day] == true,
                    onRead = { markAsRead(listOf(day)) },
                    Modifier.padding(horizontal = 24.dp).animateItem()
                )
            }
        }
    }
}

@Composable
private fun GospelCard(
    activity: LecturesActivity, day: String, isToday: Boolean, gospel: DayReading?, isFailed: Boolean, onRead: () -> Unit, modifier: Modifier
) {
    val colors = Aelf.colors
    val context = LocalContext.current
    val date = GospelDays.parse(day) ?: return
    Column(
        modifier
            .fillMaxWidth()
            .clip(SmallCardShape)
            .background(if (isToday) colors.tint else colors.surface)
            .clickable(role = Role.Button) { activity.open(gospel?.item?.uri ?: massUri(context, date)) }
            .padding(start = 18.dp, end = 8.dp, top = 16.dp, bottom = 6.dp)
    ) {
        Row(Modifier.padding(end = 10.dp)) {
            val name = SimpleDateFormat("EEEE d MMMM", Locale.FRANCE).format(date.time).replaceFirstChar { it.uppercase() }
            Text(if (isToday) "Aujourd’hui" else name, style = AelfType.small, color = if (isToday) colors.accent else colors.inkSoft, modifier = Modifier.weight(1f))
            Text(gospel?.item?.reference.orEmpty(), style = AelfType.label, color = colors.accent)
        }
        Text(
            when {
                gospel != null -> gospel.longTitle ?: gospel.shortTitle
                isFailed -> "À retrouver avec une connexion"
                else -> "…"
            },
            style = AelfType.cardTitle, color = colors.ink, modifier = Modifier.padding(top = 3.dp, end = 8.dp)
        )
        Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onRead)
                    .padding(end = 12.dp, top = 10.dp, bottom = 10.dp),
                Arrangement.spacedBy(8.dp), Alignment.CenterVertically
            ) {
                Icon(Huge.Done, null, tint = colors.accent, modifier = Modifier.size(21.dp))
                Text("J’ai lu", style = AelfType.label, color = colors.accent)
            }
            Spacer(Modifier.weight(1f))
            if (gospel != null) {
                RoundIconButton(Huge.PlayFilled, "Écouter", { Speech.play(context, listOf(gospel.track)) }, tint = colors.inkSoft, size = 44.dp)
                RoundIconButton(Huge.Share, "Partager", { GospelShare.share(activity, gospel.item) }, tint = colors.inkSoft, size = 44.dp)
            }
        }
    }
}

private fun massUri(context: Context, date: AelfDate): String =
    SectionLecturesFragment.buildUri(OfficeTypes.MESSE, date, Readings.region(context), null).toString()
