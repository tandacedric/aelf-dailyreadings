package co.epitre.aelf_lectures.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val CardShape = RoundedCornerShape(28.dp)
val SmallCardShape = RoundedCornerShape(20.dp)

@Composable
fun SoftCard(
    modifier: Modifier = Modifier,
    shape: Shape = CardShape,
    color: Color = Aelf.colors.surface,
    padding: PaddingValues = PaddingValues(20.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(color)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(padding),
        content = content
    )
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, action: String? = null, onAction: () -> Unit = {}) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 40.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text,
            style = AelfType.section,
            color = Aelf.colors.ink,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() }
        )
        if (action != null) {
            Text(
                action,
                style = AelfType.label,
                color = Aelf.colors.accent,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onAction)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }
    }
}

/** One line of a list. A thin line is enough to tell it from the next one. */
@Composable
fun ListRow(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    text: String? = null,
    isLast: Boolean = false,
    icon: ImageVector? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    val colors = Aelf.colors
    Column(
        modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
    ) {
        Row(
            Modifier
                .defaultMinSize(minHeight = 64.dp)
                .padding(vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Icon(icon, null, tint = colors.accent, modifier = Modifier.padding(end = 16.dp).size(22.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (label != null) {
                    Text(label, style = AelfType.small, color = colors.inkSoft, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(title, style = AelfType.cardTitle, color = colors.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (text != null) {
                    Text(text, style = AelfType.small, color = colors.inkSoft, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            trailing?.invoke()
        }
        if (!isLast) {
            HorizontalDivider(color = colors.line, thickness = 1.dp)
        }
    }
}

/** A square of a grid: an icon, and where it leads */
@Composable
fun Tile(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    text: String? = null,
    isSelected: Boolean = false,
    isNarrow: Boolean = false
) {
    val colors = Aelf.colors
    Column(
        modifier
            .clip(SmallCardShape)
            .background(if (isSelected) colors.tint else colors.surface)
            .semantics { if (isSelected) selected = true }
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = if (isNarrow) 12.dp else 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Icon(icon, null, tint = colors.accent, modifier = Modifier.padding(bottom = 14.dp).size(24.dp))
        if (isNarrow) {
            OneLineText(title, AelfType.label, colors.ink)
        } else {
            Text(title, style = AelfType.label, color = colors.ink, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
        if (text != null) {
            Text(text, style = AelfType.small, color = colors.inkSoft, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Two tiles side by side, with the same height */
@Composable
fun TileRow(content: @Composable RowScope.() -> Unit) {
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(10.dp), content = content)
}

enum class PillStyle { FILLED, TINTED, OUTLINED, LIGHT }

@Composable
fun Pill(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    style: PillStyle = PillStyle.TINTED,
    enabled: Boolean = true
) {
    val colors = Aelf.colors
    val background = when (style) {
        PillStyle.FILLED -> colors.accent
        PillStyle.TINTED -> colors.surfaceSoft
        PillStyle.OUTLINED -> Color.Transparent
        PillStyle.LIGHT -> colors.surface
    }
    val content = when (style) {
        PillStyle.FILLED -> colors.onAccent
        else -> colors.ink
    }
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(if (enabled) background else colors.surfaceSoft)
            .then(if (style == PillStyle.OUTLINED) Modifier.border(BorderStroke(1.dp, colors.line), CircleShape) else Modifier)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .defaultMinSize(minHeight = 46.dp)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(20.dp))
        }
        Text(text, style = AelfType.label, color = content, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** A choice among others */
@Composable
fun ChoicePill(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    val colors = Aelf.colors
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(if (selected) colors.tint else colors.surface)
            .semantics { this.selected = selected }
            .clickable(role = Role.RadioButton, onClick = onClick)
            .defaultMinSize(minHeight = 42.dp, minWidth = 42.dp)
            .padding(horizontal = 13.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, null, tint = if (selected) colors.accent else colors.inkSoft, modifier = Modifier.size(18.dp))
        }
        Text(text, style = AelfType.label, color = if (selected) colors.ink else colors.inkSoft, maxLines = 1)
    }
}

@Composable
fun RoundIconButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = Aelf.colors.ink,
    background: Color = Color.Transparent,
    size: Dp = 46.dp
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(background)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = description, tint = tint, modifier = Modifier.size(size * 0.5f))
    }
}

/** A name which gets smaller rather than being cut, with a large text on a small phone */
@Composable
fun OneLineText(text: String, style: TextStyle, color: Color, modifier: Modifier = Modifier) {
    BasicText(
        text, modifier, style.copy(color = color), maxLines = 1, softWrap = false,
        autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = style.fontSize, stepSize = 0.5.sp)
    )
}
