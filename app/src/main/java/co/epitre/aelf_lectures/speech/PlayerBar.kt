package co.epitre.aelf_lectures.speech

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.speech.tts.TextToSpeech
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.epitre.aelf_lectures.ui.Aelf
import co.epitre.aelf_lectures.ui.AelfType
import co.epitre.aelf_lectures.ui.ChoicePill
import co.epitre.aelf_lectures.ui.Huge
import co.epitre.aelf_lectures.ui.ListRow
import co.epitre.aelf_lectures.ui.Pill
import co.epitre.aelf_lectures.ui.PillStyle
import co.epitre.aelf_lectures.ui.RoundIconButton
import co.epitre.aelf_lectures.ui.SectionTitle
import co.epitre.aelf_lectures.ui.Sheet
import co.epitre.aelf_lectures.ui.SheetRow
import co.epitre.aelf_lectures.ui.Waiting
import java.util.Locale

/** What is being read, always at hand whatever the screen. Everything else is in the sheet. */
@Composable
fun PlayerBar(onOpen: (String) -> Unit, onSave: (List<SpeechTrack>, String) -> Unit) {
    val colors = Aelf.colors
    val state = Speech.state
    val track = state.track
    var isSheetVisible by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(24.dp)

    Column(
        modifier = Modifier
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .widthIn(max = 560.dp)
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface)
    ) {
        if (state.error != null) {
            SpeechProblem(state.error)
            return@Column
        }
        Row(
            modifier = Modifier
                .clickable(role = Role.Button, onClickLabel = "Voix, vitesse et téléchargement") { isSheetVisible = true }
                .padding(start = 10.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PlayButton(state, 46.dp)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 14.dp)
            ) {
                Text(track?.title.orEmpty(), style = AelfType.label, color = colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    listOfNotNull(
                        Speech.voice?.let { "Lu par ${it.name}" },
                        "${state.trackIndex + 1} sur ${state.tracks.size}".takeIf { state.tracks.size > 1 }
                    ).joinToString(" · ").ifEmpty { track?.subtitle.orEmpty() },
                    style = AelfType.small,
                    color = colors.inkSoft,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            RoundIconButton(Huge.Tune, "Voix, vitesse et téléchargement", { isSheetVisible = true }, tint = colors.inkSoft, size = 44.dp)
            RoundIconButton(Huge.Close, "Arrêter la lecture", { Speech.stop() }, tint = colors.inkSoft, size = 44.dp)
        }
        Progress(state.progress)
    }

    if (isSheetVisible) {
        PlayerSheet(onDismiss = { isSheetVisible = false }, onOpen = onOpen, onSave = onSave)
    }
}

@Composable
private fun PlayButton(state: SpeechState, size: Dp) {
    val colors = Aelf.colors
    if (state.isPreparing) {
        Box(Modifier.size(size), contentAlignment = Alignment.Center) {
            Waiting()
        }
        return
    }
    RoundIconButton(
        if (state.isPlaying) Huge.PauseFilled else Huge.PlayFilled,
        if (state.isPlaying) "Mettre en pause" else "Reprendre la lecture",
        { Speech.toggle() },
        tint = colors.onAccent,
        background = colors.accent,
        size = size
    )
}

@Composable
private fun Progress(progress: Float) {
    val colors = Aelf.colors
    Box(
        Modifier
            .fillMaxWidth()
            .height(2.dp)
            .background(colors.line)
    ) {
        Box(
            Modifier
                .fillMaxWidth(progress.coerceIn(0f, 1f))
                .height(2.dp)
                .background(colors.accent)
        )
    }
}

/** What is being said, in large letters, with the current word highlighted. */
@Composable
private fun SpokenText(state: SpeechState, modifier: Modifier) {
    val colors = Aelf.colors
    val text = state.segment?.text ?: return
    val word = Speech.word
    Box(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(colors.surface)
            .heightIn(min = 150.dp)
            .padding(horizontal = 22.dp, vertical = 20.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(
            buildAnnotatedString {
                append(text)
                if (word != null && word.end <= text.length) {
                    addStyle(SpanStyle(color = colors.ink, background = colors.accent.copy(alpha = 0.3f)), word.start, word.end)
                    addStyle(SpanStyle(color = colors.inkSoft), word.end, text.length)
                }
            },
            style = AelfType.reading.copy(lineHeight = 36.sp),
            color = colors.ink
        )
    }
}

@Composable
private fun PlayerSheet(onDismiss: () -> Unit, onOpen: (String) -> Unit, onSave: (List<SpeechTrack>, String) -> Unit) {
    val colors = Aelf.colors
    val state = Speech.state
    val track = state.track
    if (track == null) {
        // The reading is over
        LaunchedEffect(Unit) { onDismiss() }
        return
    }

    Sheet(null, onDismiss) { close ->
        Column {
            Text(track.subtitle, style = AelfType.small, color = colors.accent)
            Text(track.title, style = AelfType.section, color = colors.ink, modifier = Modifier.padding(top = 2.dp, bottom = 18.dp))
            SpokenText(state, Modifier.padding(bottom = 22.dp))
            Progress(state.progress)
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RoundIconButton(Huge.Previous, "Revenir au début", { Speech.previousTrack() }, size = 56.dp)
                PlayButton(state, 68.dp)
                RoundIconButton(
                    Huge.Next, "Lecture suivante", { Speech.nextTrack() },
                    tint = if (state.hasNextTrack) colors.ink else colors.line, size = 56.dp
                )
            }

            VoiceChoice()

            SaveRow("Télécharger l’audio", "Pour l’écouter partout ou l’envoyer à quelqu’un") {
                onSave(listOf(track), "${track.subtitle} ${track.title}")
            }
            // Whole books of the Bible would take ages
            if (state.tracks.size in 2..12) {
                SaveRow("Tout télécharger", "Les ${state.tracks.size} textes dans un seul fichier") {
                    onSave(state.tracks, state.tracks.first().subtitle.substringAfterLast(" · ") + " " + (state.tracks.firstNotNullOfOrNull { it.gospelDate }.orEmpty()))
                }
            }
            if (track.uri != null) {
                SheetRow("Voir le texte", { close { onOpen(track.uri) } }, Huge.Bible)
            }
        }
    }
}

@Composable
private fun SaveRow(title: String, text: String, onSave: () -> Unit) {
    val progress = AudioExport.progress
    SheetRow(
        title,
        { if (progress == null) onSave() },
        Huge.Download,
        if (progress == null) text else "Enregistrement en cours, ${(progress * 100).toInt()} %",
        enabled = progress == null
    )
}

/** Who reads, and how fast. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VoiceChoice(modifier: Modifier = Modifier) {
    val colors = Aelf.colors
    val context = LocalContext.current
    DisposableEffect(Unit) {
        Speech.prepare(context)
        onDispose { Speech.release() }
    }

    Column(modifier) {
        SectionTitle("Vitesse")
        FlowRow(
            Modifier.padding(bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Speech.RATES.forEach { rate ->
                ChoicePill(rateLabel(rate), Speech.rate == rate, { Speech.changeRate(rate) })
            }
        }
        SectionTitle("Voix")
        val current = Speech.voice
        Speech.voices.forEach { voice ->
            ListRow(
                voice.name,
                { Speech.changeVoice(voice.id) },
                Modifier.semantics { selected = voice.id == current?.id },
                text = voice.description.ifEmpty { null },
                trailing = {
                    if (voice.id == current?.id) {
                        Icon(Huge.Check, contentDescription = null, tint = colors.accent, modifier = Modifier.size(22.dp))
                    }
                }
            )
        }
        ListRow(
            "Installer d’autres voix",
            { openVoiceInstaller(context) },
            text = "Elles se téléchargent une fois, puis marchent sans réseau",
            trailing = { Icon(Huge.Add, contentDescription = null, tint = colors.inkSoft, modifier = Modifier.size(22.dp)) }
        )
    }
}

@Composable
private fun SpeechProblem(error: SpeechError) {
    val colors = Aelf.colors
    val context = LocalContext.current
    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            when (error) {
                SpeechError.NO_FRENCH_VOICE -> "Ton téléphone n’a pas encore de voix française. Elle s’installe en une minute."
                SpeechError.NO_ENGINE -> "La lecture à voix haute n’est pas disponible. Active la synthèse vocale dans les réglages du téléphone."
                SpeechError.FAILED -> "La lecture s’est interrompue."
            },
            style = AelfType.body,
            color = colors.ink
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            when (error) {
                SpeechError.NO_FRENCH_VOICE -> {
                    Pill("Installer la voix", { openVoiceInstaller(context) }, style = PillStyle.FILLED)
                    Pill("Réessayer", { Speech.resume() })
                }
                SpeechError.NO_ENGINE -> Pill("Ouvrir les réglages", { openSpeechSettings(context) }, style = PillStyle.FILLED)
                SpeechError.FAILED -> Pill("Reprendre", { Speech.resume() }, style = PillStyle.FILLED)
            }
            Pill("Fermer", { Speech.stop() }, style = PillStyle.OUTLINED)
        }
    }
}

private fun openVoiceInstaller(context: Context) {
    try {
        context.startActivity(Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA))
    } catch (e: ActivityNotFoundException) {
        openSpeechSettings(context)
    }
}

private fun openSpeechSettings(context: Context) {
    try {
        context.startActivity(Intent("com.android.settings.TTS_SETTINGS"))
    } catch (e: ActivityNotFoundException) {
        try {
            context.startActivity(Intent(android.provider.Settings.ACTION_SETTINGS))
        } catch (ignored: ActivityNotFoundException) {
        }
    }
}

private fun rateLabel(rate: Float): String = when (rate) {
    0.75f -> "Lente"
    0.9f -> "Posée"
    1f -> "Normale"
    1.15f -> "Vive"
    1.3f -> "Rapide"
    else -> String.format(Locale.FRANCE, "%.2f×", rate)
}
