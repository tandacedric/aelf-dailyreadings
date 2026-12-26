package co.epitre.aelf_lectures.notes

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import co.epitre.aelf_lectures.ui.Aelf
import co.epitre.aelf_lectures.ui.AelfType
import co.epitre.aelf_lectures.ui.Huge
import co.epitre.aelf_lectures.ui.RoundIconButton
import co.epitre.aelf_lectures.ui.Sheet
import co.epitre.aelf_lectures.ui.SheetRow
import co.epitre.aelf_lectures.ui.SmallCardShape

/** Replaces the formats while listening to the reader */
@Composable
fun DictationBar(dictation: Dictation) {
    val colors = Aelf.colors
    Row(
        Modifier
            .fillMaxWidth()
            .background(colors.tint)
            .padding(start = 20.dp, end = 14.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(44.dp)) {
            Box(
                Modifier
                    .size(44.dp)
                    .graphicsLayer {
                        val scale = 0.6f + 0.4f * dictation.level
                        scaleX = scale
                        scaleY = scale
                    }
                    .clip(CircleShape)
                    .background(colors.accent.copy(alpha = 0.22f))
            )
            Icon(Huge.Mic, null, tint = colors.accent, modifier = Modifier.size(22.dp))
        }
        Column(Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite }) {
            Text(
                dictation.partial.ifBlank { "Je t’écoute…" },
                style = AelfType.label, color = colors.ink, maxLines = 3, overflow = TextOverflow.StartEllipsis
            )
            Text(
                if (dictation.isOnDevice) "Transcrit sur ce téléphone" else "Transcrit par le service vocal du téléphone",
                style = AelfType.small, color = colors.inkSoft
            )
        }
        StopButton("Terminer la dictée", dictation::stop)
    }
}

@Composable
private fun StopButton(description: String, onClick: () -> Unit) {
    val colors = Aelf.colors
    RoundIconButton(Huge.Stop, description, onClick, tint = colors.onAccent, background = colors.accent, size = 48.dp)
}

@Composable
fun RecorderBar(recorder: VoiceRecorder, onCancel: () -> Unit, onDone: () -> Unit) {
    val colors = Aelf.colors
    Column(
        Modifier
            .fillMaxWidth()
            .background(colors.tint)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Waveform(recorder.levels.takeLast(56), 1f, Modifier.fillMaxWidth().padding(horizontal = 8.dp).height(40.dp), slots = 56)
        Row(verticalAlignment = Alignment.CenterVertically) {
            RoundIconButton(Huge.Delete, "Abandonner l’enregistrement", onCancel, tint = colors.inkSoft)
            Text(
                Recording.formatDuration(recorder.elapsedMs) + if (recorder.isPaused) " · en pause" else "",
                style = AelfType.section, color = colors.ink, modifier = Modifier.weight(1f).padding(start = 10.dp)
            )
            RoundIconButton(
                if (recorder.isPaused) Huge.Mic else Huge.Pause,
                if (recorder.isPaused) "Reprendre l’enregistrement" else "Mettre en pause",
                recorder::togglePause, tint = colors.ink
            )
            Box(Modifier.padding(start = 8.dp)) { StopButton("Terminer l’enregistrement", onDone) }
        }
    }
}

/** The bars before "progress" stand out */
@Composable
private fun Waveform(levels: List<Int>, progress: Float, modifier: Modifier, slots: Int = levels.size) {
    val colors = Aelf.colors
    Canvas(modifier.clearAndSetSemantics { }) {
        val step = size.width / slots.coerceAtLeast(1)
        val width = (step * 0.5f).coerceAtMost(3.dp.toPx())
        val first = slots - levels.size
        levels.forEachIndexed { index, level ->
            val height = (size.height * level / 100f).coerceAtLeast(width)
            val position = (index + 0.5f) / slots
            drawRoundRect(
                if (position <= progress) colors.accent else colors.inkSoft.copy(alpha = 0.35f),
                Offset((first + index) * step + (step - width) / 2, (size.height - height) / 2),
                Size(width, height), CornerRadius(width / 2)
            )
        }
    }
}

@Composable
fun RecordingRow(recording: Recording, player: RecordingPlayer, onProblem: () -> Unit, onShare: () -> Unit, onDelete: () -> Unit) {
    val colors = Aelf.colors
    val context = LocalContext.current
    // The recordings do not go with the backup of the phone
    val isThere = remember(recording) { recording.file(context).exists() }
    val isCurrent = player.current == recording.fileName
    val isPlaying = isCurrent && player.isPlaying
    var isMenuVisible by remember { mutableStateOf(false) }

    Row(
        Modifier
            .fillMaxWidth()
            .clip(SmallCardShape)
            .background(colors.surface)
            .padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (isThere) {
            RoundIconButton(
                if (isPlaying) Huge.PauseFilled else Huge.PlayFilled, if (isPlaying) "Pause" else "Écouter ma voix",
                { if (!player.toggle(recording)) onProblem() },
                tint = colors.onAccent, background = colors.accent, size = 44.dp
            )
            Waveform(
                recording.peaks, if (isCurrent) player.progress else 0f,
                Modifier
                    .weight(1f)
                    .height(34.dp)
                    .pointerInput(recording) {
                        detectTapGestures { offset ->
                            if (player.current == recording.fileName) {
                                player.seek(offset.x / size.width)
                            }
                        }
                    }
            )
            Text(
                Recording.formatDuration(if (isCurrent) (recording.durationMs * player.progress).toLong() else recording.durationMs),
                style = AelfType.small, color = colors.inkSoft
            )
        } else {
            Icon(Huge.Mic, null, tint = colors.inkSoft, modifier = Modifier.padding(start = 10.dp).size(20.dp))
            Text("Cet enregistrement n’est plus sur le téléphone", style = AelfType.small, color = colors.inkSoft, modifier = Modifier.weight(1f))
        }
        RoundIconButton(Huge.More, "Actions sur l’enregistrement", { isMenuVisible = true }, tint = colors.inkSoft, size = 44.dp)
    }

    if (isMenuVisible) {
        Sheet("Note audio de ${recording.durationLabel}", { isMenuVisible = false }) { close ->
            SheetRow("Partager", { close(onShare) }, Huge.Share, enabled = isThere)
            SheetRow("Supprimer l’enregistrement", { close(onDelete) }, Huge.Delete)
        }
    }
}

/** Small button with its name, before the formats */
@Composable
fun VoiceAction(icon: androidx.compose.ui.graphics.vector.ImageVector, name: String, description: String, onClick: () -> Unit) {
    val colors = Aelf.colors
    Row(
        Modifier
            .padding(end = 6.dp)
            .clip(CircleShape)
            .background(colors.tint)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description }
            .height(44.dp)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(icon, null, tint = colors.accent, modifier = Modifier.size(19.dp))
        Text(name, style = AelfType.label, color = colors.ink, maxLines = 1)
    }
}
