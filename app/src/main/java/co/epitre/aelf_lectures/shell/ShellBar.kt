package co.epitre.aelf_lectures.shell

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.epitre.aelf_lectures.ui.Huge
import co.epitre.aelf_lectures.ui.OneLineText
import co.epitre.aelf_lectures.LecturesActivity
import co.epitre.aelf_lectures.base.open
import co.epitre.aelf_lectures.highlights.HighlightBar
import co.epitre.aelf_lectures.library.Library
import co.epitre.aelf_lectures.notes.NewNoteSheet
import co.epitre.aelf_lectures.notes.Notes
import co.epitre.aelf_lectures.settings.SettingsActivity
import co.epitre.aelf_lectures.speech.AudioExport
import co.epitre.aelf_lectures.speech.PlayerBar
import co.epitre.aelf_lectures.speech.Speech
import co.epitre.aelf_lectures.ui.Aelf
import co.epitre.aelf_lectures.ui.AelfTheme
import co.epitre.aelf_lectures.ui.AelfType
import co.epitre.aelf_lectures.ui.Sheet
import co.epitre.aelf_lectures.ui.SheetRow
import kotlinx.coroutines.delay

private const val MESSAGE_DURATION_MS = 3500L

/** For the java side */
fun showShellBar(view: ComposeView, activity: LecturesActivity) {
    view.setContent {
        ShellBar(activity, activity.shell, onTab = activity::openTab, onOpen = activity::open)
    }
}

@Composable
private fun ShellBar(activity: LecturesActivity, shell: Shell, onTab: (NavTab) -> Unit, onOpen: (String) -> Unit) = AelfTheme {
    val colors = Aelf.colors
    val density = LocalDensity.current
    val isTyping = WindowInsets.ime.getBottom(density) > WindowInsets.navigationBars.getBottom(density)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.background),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Message(shell)

        AnimatedVisibility(
            visible = Speech.state.isActive && !isTyping,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            PlayerBar(onOpen = onOpen, onSave = shell::saveAudio)
        }

        if (isTyping) {
            Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.ime))
        } else if (shell.mode == BarMode.NONE) {
            Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
        } else {
            HorizontalDivider(color = colors.line, thickness = 1.dp)
            val highlight = shell.highlight
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                if (highlight != null) {
                    Box(Modifier.navigationBarsPadding().widthIn(max = 560.dp)) { HighlightBar(activity, highlight) }
                } else Row(
                    modifier = Modifier
                        .navigationBarsPadding()
                        .widthIn(max = 560.dp)
                        .fillMaxWidth()
                        .height(66.dp)
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    when (shell.mode) {
                        BarMode.NAVIGATION -> NavigationItems(shell.tab, onTab)
                        BarMode.READING -> ReadingItems(activity, shell)
                        BarMode.NONE -> {}
                    }
                }
            }
        }
    }
}

@Composable
private fun RowScope.NavigationItems(selected: NavTab?, onTab: (NavTab) -> Unit) {
    NavigationItem("Aujourd’hui", Huge.Today, Huge.Today, selected == NavTab.TODAY) { onTab(NavTab.TODAY) }
    NavigationItem("Prier", Huge.Pray, Huge.Pray, selected == NavTab.PRAY) { onTab(NavTab.PRAY) }
    NavigationItem("Bible", Huge.Bible, Huge.Bible, selected == NavTab.BIBLE) { onTab(NavTab.BIBLE) }
    NavigationItem("Carnet", Huge.Notes, Huge.Notes, selected == NavTab.NOTES) { onTab(NavTab.NOTES) }
    NavigationItem("Ma liste", Huge.Bookmark, Huge.BookmarkFilled, selected == NavTab.LIBRARY) { onTab(NavTab.LIBRARY) }
}

@Composable
private fun RowScope.NavigationItem(label: String, icon: ImageVector, selectedIcon: ImageVector, isSelected: Boolean, onClick: () -> Unit) {
    val colors = Aelf.colors
    val tint by animateColorAsState(if (isSelected) colors.accent else colors.inkSoft, label = "nav tint")

    Column(
        modifier = Modifier
            .weight(1f)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Tab,
                onClick = onClick
            )
            .semantics { this.selected = isSelected },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(if (isSelected) selectedIcon else icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
        OneLineText(
            label,
            AelfType.small.copy(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium),
            if (isSelected) colors.ink else colors.inkSoft
        )
    }
}

@Composable
private fun RowScope.ReadingItems(activity: LecturesActivity, shell: Shell) {
    val colors = Aelf.colors
    val item = shell.item
    val saved = Library.find(item?.key)
    val isFavorite = saved?.isFavorite == true
    val isToRead = saved?.isToRead == true && saved.doneAt == null
    val isSpeaking = item != null && Speech.state.track?.key == item.key

    var isWriting by remember { mutableStateOf(false) }
    var isMoreVisible by remember { mutableStateOf(false) }

    // Listening is the main action
    Row(
        modifier = Modifier
            .padding(start = 6.dp, end = 4.dp)
            .clip(CircleShape)
            .background(if (isSpeaking) colors.surfaceSoft else colors.accent)
            .clickable(enabled = item != null, role = Role.Button) {
                if (isSpeaking) Speech.toggle() else shell.host?.onListen()
            }
            .height(46.dp)
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val content = if (isSpeaking) colors.ink else colors.onAccent
        val isPlaying = isSpeaking && Speech.state.isPlaying
        Icon(if (isPlaying) Huge.PauseFilled else Huge.PlayFilled, contentDescription = null, tint = content, modifier = Modifier.size(20.dp))
        Text(
            if (isPlaying) "Pause" else if (isSpeaking) "Reprendre" else "Écouter",
            style = AelfType.label,
            color = content,
            maxLines = 1
        )
    }
    Spacer(Modifier.width(6.dp))
    ReadingItem(
        if (isFavorite) "Retirer des favoris" else "Ajouter aux favoris",
        if (isFavorite) Huge.HeartFilled else Huge.Heart,
        isFavorite,
        item != null
    ) { item?.let(shell::toggleFavorite) }
    ReadingItem(
        if (isToRead) "Retirer de la liste à lire" else "Garder à lire plus tard",
        if (isToRead) Huge.BookmarkFilled else Huge.Bookmark,
        isToRead,
        item != null
    ) { item?.let(shell::toggleToRead) }
    ReadingItem("Prendre une note", Huge.Edit, item != null && Notes.about(item.uri).any { !it.isBlank }, item != null) { isWriting = true }
    ReadingItem("Copier le texte", Huge.Copy, false, item != null) { shell.host?.onCopyText() }
    ReadingItem("Autres actions", Huge.More, AudioExport.progress != null, item != null) { isMoreVisible = true }

    if (isWriting && item != null) {
        NewNoteSheet(activity, item) { isWriting = false }
    }
    if (isMoreVisible) {
        val host = shell.host
        Sheet(null, { isMoreVisible = false }) { close ->
            SheetRow("Télécharger l’audio", { close { host?.onDownloadAudio() } }, Huge.Download, "Pour l’écouter partout, même sans réseau")
            SheetRow("Partager", { close { host?.onShareText() } }, Huge.Share)
            host?.getMoreActions().orEmpty().forEach { action ->
                SheetRow(action.title, { close { action.onClick.run() } }, action.icon)
            }
            SheetRow("Réglages", { close { activity.startActivity(Intent(activity, SettingsActivity::class.java)) } }, Huge.Settings)
        }
    }
}

/** The icons speak for themselves. A long press tells more. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RowScope.ReadingItem(description: String, icon: ImageVector, isActive: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val colors = Aelf.colors
    val tint by animateColorAsState(if (isActive) colors.accent else colors.ink, label = "reading tint")
    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
        TooltipBox(
            positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
            tooltip = { PlainTooltip { Text(description, style = AelfType.small) } },
            state = rememberTooltipState()
        ) {
            Box(
                Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = description, tint = tint, modifier = Modifier.size(23.dp))
            }
        }
    }
}

@Composable
private fun Message(shell: Shell) {
    val colors = Aelf.colors
    val message = shell.message

    LaunchedEffect(shell.messageId) {
        if (shell.message != null) {
            delay(MESSAGE_DURATION_MS)
            shell.dismissMessage()
        }
    }

    AnimatedVisibility(message != null, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
        // Keep the content while the message goes away
        val shown = remember(shell.messageId) { shell.message } ?: return@AnimatedVisibility
        Row(
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(if (colors.isDark) colors.surfaceSoft else colors.ink)
                .padding(start = 20.dp, end = 8.dp)
                .height(52.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                shown.text,
                style = AelfType.label,
                color = if (colors.isDark) colors.ink else colors.background,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (shown.action != null) {
                Spacer(Modifier.width(8.dp))
                Text(
                    shown.action,
                    style = AelfType.label.copy(fontWeight = FontWeight.SemiBold),
                    color = if (colors.isDark) colors.accent else colors.tint,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(role = Role.Button) {
                            shell.dismissMessage()
                            shown.onAction()
                        }
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                )
            }
        }
    }
}
