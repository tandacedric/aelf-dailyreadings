package co.epitre.aelf_lectures.mood

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import co.epitre.aelf_lectures.LecturesActivity
import co.epitre.aelf_lectures.base.open
import co.epitre.aelf_lectures.library.ItemKind
import co.epitre.aelf_lectures.library.Library
import co.epitre.aelf_lectures.library.LibraryItem
import co.epitre.aelf_lectures.library.Readings
import co.epitre.aelf_lectures.speech.Speech
import co.epitre.aelf_lectures.ui.Aelf
import co.epitre.aelf_lectures.ui.AelfType
import co.epitre.aelf_lectures.ui.CardShape
import co.epitre.aelf_lectures.ui.Huge
import co.epitre.aelf_lectures.ui.Pill
import co.epitre.aelf_lectures.ui.PillStyle
import co.epitre.aelf_lectures.ui.RoundIconButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private const val BREATHS = 5
private const val INHALE_MS = 4000
private const val EXHALE_MS = 6000

@Composable
fun MoodScreen(activity: LecturesActivity, mood: Mood) {
    val colors = Aelf.colors
    val context = LocalContext.current
    var items by remember { mutableStateOf<List<LibraryItem>>(emptyList()) }

    LaunchedEffect(mood) {
        items = withContext(Dispatchers.IO) { mood.passages.map(::toItem).filter { it.text.isNotEmpty() } }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
    ) {
        RoundIconButton(
            Huge.Back, "Retour",
            { activity.onBackPressedDispatcher.onBackPressed() },
            Modifier.padding(start = 10.dp, top = 6.dp)
        )
        Column(
            Modifier
                .align(Alignment.CenterHorizontally)
                .widthIn(max = 620.dp)
                .padding(horizontal = 24.dp)
                .padding(bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(28.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(mood.title, style = AelfType.screenTitle, color = colors.ink)
                Text(mood.message, style = AelfType.body, color = colors.inkSoft)
            }

            Breathing()

            if (items.isNotEmpty()) {
                Pill("Tout écouter", { Speech.play(activity, items.map(Readings::track)) }, icon = Huge.PlayFilled, style = PillStyle.FILLED)
            }

            Column { items.forEach { PassageCard(activity, it) } }

            if (mood.suggestsHelp) {
                Help(HelpLines.forRegion(Readings.region(context)))
            }
        }
    }
}

private fun toItem(passage: Passage): LibraryItem {
    val text = Readings.verses(passage.book, passage.chapter, passage.first, passage.last)
    return LibraryItem(
        key = LibraryItem.passageKey(passage.uri, text),
        kind = ItemKind.PASSAGE,
        title = passage.reference,
        source = Readings.chapterTitle(passage.book, passage.chapter),
        reference = passage.reference,
        text = text,
        uri = passage.uri
    )
}

@Composable
private fun PassageCard(activity: LecturesActivity, item: LibraryItem) {
    val colors = Aelf.colors
    val saved = Library.find(item.key)
    val isFavorite = saved?.isFavorite == true
    val isToRead = saved?.isToRead == true && saved.doneAt == null

    Column(Modifier.padding(bottom = 32.dp)) {
        Text(item.text, style = AelfType.scripture, color = colors.ink)
        Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                item.reference.orEmpty(),
                style = AelfType.label,
                color = colors.accent,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClickLabel = "Lire dans la Bible", role = Role.Button) { activity.open(item.uri) }
                    .padding(vertical = 10.dp)
            )
            Spacer(Modifier.weight(1f))
            RoundIconButton(Huge.PlayFilled, "Écouter", { Speech.play(activity, listOf(Readings.track(item))) }, tint = colors.inkSoft, size = 44.dp)
            RoundIconButton(
                if (isFavorite) Huge.HeartFilled else Huge.Heart,
                if (isFavorite) "Retirer des favoris" else "Ajouter aux favoris",
                { activity.shell.toggleFavorite(item) },
                tint = if (isFavorite) colors.accent else colors.inkSoft,
                size = 44.dp
            )
            RoundIconButton(
                if (isToRead) Huge.BookmarkFilled else Huge.Bookmark,
                if (isToRead) "Retirer de la liste à lire" else "Garder à lire plus tard",
                { activity.shell.toggleToRead(item) },
                tint = if (isToRead) colors.accent else colors.inkSoft,
                size = 44.dp
            )
            RoundIconButton(Huge.Share, "Partager", { activity.shareText(item.title, item.toShareText()) }, tint = colors.inkSoft, size = 44.dp)
        }
    }
}

/** Five slow breaths, about a minute: sometimes this is what is needed first. */
@Composable
private fun Breathing() {
    val colors = Aelf.colors
    var isRunning by remember { mutableStateOf(false) }
    var isInhaling by remember { mutableStateOf(false) }
    var count by remember { mutableIntStateOf(0) }
    val size by animateFloatAsState(
        if (isRunning && isInhaling) 1f else 0.5f,
        tween(if (isInhaling) INHALE_MS else EXHALE_MS, easing = FastOutSlowInEasing),
        label = "breath"
    )

    LaunchedEffect(isRunning) {
        if (!isRunning) {
            return@LaunchedEffect
        }
        repeat(BREATHS) {
            count = it + 1
            isInhaling = true
            delay(INHALE_MS.toLong())
            isInhaling = false
            delay(EXHALE_MS.toLong())
        }
        isRunning = false
    }

    if (!isRunning) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button) { isRunning = true }
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Huge.Breathe, contentDescription = null, tint = colors.accent, modifier = Modifier.size(26.dp))
            Column(Modifier.padding(start = 16.dp)) {
                Text(if (count == 0) "Respirer une minute" else "Encore une minute ?", style = AelfType.section, color = colors.ink)
                Text("Avant de lire, pour se poser.", style = AelfType.small, color = colors.inkSoft)
            }
        }
        return
    }

    Column(
        Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .clickable(onClickLabel = "Arrêter") { isRunning = false }
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(Modifier.size(220.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val radius = this.size.minDimension / 2 * size
                drawCircle(colors.accent.copy(alpha = 0.10f), radius)
                drawCircle(colors.accent.copy(alpha = 0.16f), radius * 0.78f)
            }
            Text(
                if (isInhaling) "Inspire" else "Expire",
                style = AelfType.cardTitle,
                color = colors.ink,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
            )
        }
        Text("$count sur $BREATHS", style = AelfType.small, color = colors.inkSoft)
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun Help(lines: List<HelpLine>) {
    val colors = Aelf.colors
    val context = LocalContext.current
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("Tu n’as pas à porter cela sans aide", style = AelfType.cardTitle, color = colors.ink)
        Text(
            "Si c’est trop lourd, ou si tu penses au suicide, des personnes formées t’écoutent. En cas de danger immédiat, appelle les urgences.",
            style = AelfType.small, color = colors.inkSoft
        )
        lines.forEach { line ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(role = Role.Button, onClickLabel = "Appeler") {
                        try {
                            // Only opens the dialer: calling remains the choice of the reader
                            context.startActivity(Intent(Intent.ACTION_DIAL, "tel:${line.number.replace(" ", "")}".toUri()))
                        } catch (e: ActivityNotFoundException) {
                            // No phone: the number is still readable
                        }
                    }
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Huge.Call, contentDescription = null, tint = colors.accent, modifier = Modifier.size(22.dp))
                Column(Modifier.padding(start = 14.dp)) {
                    Text("${line.number} · ${line.name}", style = AelfType.label, color = colors.ink)
                    Text(if (lines.size > 1) "${line.country} · ${line.details}" else line.details, style = AelfType.small, color = colors.inkSoft)
                }
            }
        }
    }
}
