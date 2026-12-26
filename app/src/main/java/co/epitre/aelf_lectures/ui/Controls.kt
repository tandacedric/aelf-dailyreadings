package co.epitre.aelf_lectures.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlinx.coroutines.launch

val SheetShape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)

/** What opens from the bottom of the screen: choices, settings, small forms. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Sheet(
    title: String?,
    onDismiss: () -> Unit,
    isScrollable: Boolean = true,
    content: @Composable ColumnScope.(close: (() -> Unit) -> Unit) -> Unit
) {
    val colors = Aelf.colors
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    // Close with the animation, then act
    val close: (() -> Unit) -> Unit = { andThen ->
        scope.launch { state.hide() }.invokeOnCompletion {
            onDismiss()
            andThen()
        }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = state,
        shape = SheetShape,
        containerColor = colors.background,
        contentColor = colors.ink,
        tonalElevation = 0.dp,
        scrimColor = Color.Black.copy(alpha = if (colors.isDark) 0.5f else 0.22f),
        dragHandle = {
            Box(
                Modifier
                    .padding(top = 12.dp, bottom = 6.dp)
                    .size(36.dp, 4.dp)
                    .clip(CircleShape)
                    .background(colors.line)
            )
        }
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .then(if (isScrollable) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                .padding(horizontal = 24.dp)
                .padding(top = 6.dp, bottom = 20.dp)
                .navigationBarsPadding()
        ) {
            if (title != null) {
                Text(
                    title, style = AelfType.reading, color = colors.ink,
                    modifier = Modifier
                        .padding(bottom = 14.dp)
                        .semantics { heading() }
                )
            }
            content(close)
        }
    }
}

/** An action in a sheet */
@Composable
fun SheetRow(
    title: String,
    onClick: () -> Unit,
    icon: ImageVector? = null,
    text: String? = null,
    isSelected: Boolean = false,
    enabled: Boolean = true
) {
    val colors = Aelf.colors
    Row(
        Modifier
            .fillMaxWidth()
            .clip(SmallCardShape)
            .background(if (isSelected) colors.tint else Color.Transparent)
            .semantics { if (isSelected) selected = true }
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .alpha(if (enabled) 1f else 0.5f)
            .defaultMinSize(minHeight = 56.dp)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (icon != null) {
            Icon(icon, null, tint = if (isSelected) colors.accent else colors.inkSoft, modifier = Modifier.size(22.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = AelfType.cardTitle, color = colors.ink)
            if (!text.isNullOrBlank()) {
                Text(text, style = AelfType.small, color = colors.inkSoft)
            }
        }
        if (isSelected) {
            Icon(Huge.Check, null, tint = colors.accent, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
fun Toggle(isOn: Boolean, description: String, onToggle: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val colors = Aelf.colors
    val track by animateColorAsState(if (isOn) colors.accent else colors.line, tween(200), label = "track")
    val position by animateDpAsState(if (isOn) 21.dp else 3.dp, tween(200), label = "position")
    Box(
        modifier
            .toggleable(isOn, role = Role.Switch, onValueChange = onToggle)
            .semantics { contentDescription = description }
            .padding(vertical = 11.dp, horizontal = 4.dp)
            .size(44.dp, 26.dp)
            .clip(CircleShape)
            .background(track),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            Modifier
                .offset { androidx.compose.ui.unit.IntOffset(position.roundToPx(), 0) }
                .size(20.dp)
                .clip(CircleShape)
                .background(if (isOn) colors.onAccent else colors.surface)
        )
    }
}

/** Three dots which breathe */
@Composable
fun Waiting(modifier: Modifier = Modifier, color: Color = Aelf.colors.accent) {
    val transition = rememberInfiniteTransition(label = "waiting")
    Row(
        modifier.semantics { contentDescription = "Chargement" },
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(3) { index ->
            val alpha by transition.animateFloat(
                0.25f, 1f,
                infiniteRepeatable(tween(650), RepeatMode.Reverse, androidx.compose.animation.core.StartOffset(index * 180)),
                label = "dot"
            )
            Box(
                Modifier
                    .size(6.dp)
                    .alpha(alpha)
                    .clip(CircleShape)
                    .background(color)
            )
        }
    }
}

@Composable
fun SoftField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    minHeight: androidx.compose.ui.unit.Dp = 52.dp,
    icon: ImageVector? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default
) {
    val colors = Aelf.colors
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        singleLine = singleLine,
        textStyle = AelfType.cardTitle.copy(color = colors.ink, fontWeight = androidx.compose.ui.text.font.FontWeight.Normal),
        cursorBrush = SolidColor(colors.accent),
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        decorationBox = { field ->
            Row(
                Modifier
                    .clip(SmallCardShape)
                    .background(colors.surfaceSoft)
                    .defaultMinSize(minHeight = minHeight)
                    .padding(start = 16.dp, end = if (value.isEmpty() || !singleLine) 16.dp else 4.dp),
                verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (icon != null) {
                    Icon(icon, null, tint = colors.inkSoft, modifier = Modifier.size(20.dp))
                }
                Box(Modifier.weight(1f).padding(vertical = if (singleLine) 4.dp else 14.dp)) {
                    if (value.isEmpty()) {
                        Text(placeholder, style = AelfType.cardTitle.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Normal), color = colors.inkSoft, maxLines = if (singleLine) 1 else 3)
                    }
                    field()
                }
                if (singleLine && value.isNotEmpty()) {
                    RoundIconButton(Huge.Close, "Effacer", { onValueChange("") }, tint = colors.inkSoft, size = 40.dp)
                }
            }
        }
    )
}

//
// Time
//

/** Hours and minutes which scroll under the finger */
@Composable
fun TimeWheel(hour: Int, minute: Int, onChange: (hour: Int, minute: Int) -> Unit, modifier: Modifier = Modifier) {
    val colors = Aelf.colors
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(210.dp, 52.dp)
                .clip(SmallCardShape)
                .background(colors.surfaceSoft)
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Wheel(24, hour, "Heure") { onChange(it, minute) }
            Text("h", style = AelfType.reading, color = colors.inkSoft, textAlign = TextAlign.Center, modifier = Modifier.width(26.dp))
            Wheel(60, minute, "Minutes") { onChange(hour, it) }
        }
    }
}

@Composable
private fun Wheel(count: Int, value: Int, name: String, onChange: (Int) -> Unit) {
    val colors = Aelf.colors
    val rowHeight = 52.dp
    // Go around as much as needed
    val start = count * 200
    val state = rememberLazyListState(start + value)
    val scope = rememberCoroutineScope()
    val current by remember { derivedStateOf {
        val isNext = state.firstVisibleItemScrollOffset > (state.layoutInfo.visibleItemsInfo.firstOrNull()?.size ?: 1) / 2
        (state.firstVisibleItemIndex + if (isNext) 1 else 0) % count
    } }
    val lastOnChange by rememberUpdatedState(onChange)
    val lastValue by rememberUpdatedState(value)

    LaunchedEffect(current) {
        if (current != lastValue) {
            lastOnChange(current)
        }
    }
    LaunchedEffect(value) {
        if (value != current && !state.isScrollInProgress) {
            state.scrollToItem(start + value)
        }
    }

    LazyColumn(
        state = state,
        flingBehavior = rememberSnapFlingBehavior(state),
        contentPadding = PaddingValues(vertical = rowHeight),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .size(80.dp, rowHeight * 3)
            .semantics {
                contentDescription = name
                stateDescription = current.toString()
            }
    ) {
        items(count * 400) { index ->
            val isCurrent = index % count == current
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(rowHeight)
                    .clip(SmallCardShape)
                    .clickable { scope.launch { state.animateScrollToItem(index) } },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    String.format(Locale.FRANCE, "%02d", index % count),
                    style = AelfType.screenTitle,
                    color = if (isCurrent) colors.ink else colors.inkSoft.copy(alpha = 0.45f)
                )
            }
        }
    }
}

//
// Date
//

/** Choose a day. The weeks start on Sunday, like the liturgical ones. */
@Composable
fun CalendarSheet(selected: Calendar, onDismiss: () -> Unit, onPick: (year: Int, month: Int, day: Int) -> Unit) {
    val colors = Aelf.colors
    val today = remember { Calendar.getInstance() }
    var year by remember { mutableStateOf(selected.get(Calendar.YEAR)) }
    var month by remember { mutableStateOf(selected.get(Calendar.MONTH)) }

    fun move(months: Int) {
        val moved = Calendar.getInstance().apply { set(year, month + months, 1) }
        year = moved.get(Calendar.YEAR)
        month = moved.get(Calendar.MONTH)
    }

    Sheet(null, onDismiss) { close ->
        val first = Calendar.getInstance().apply { set(year, month, 1) }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                SimpleDateFormat("MMMM yyyy", Locale.FRANCE).format(first.time).replaceFirstChar { it.uppercase() },
                style = AelfType.reading, color = colors.ink,
                modifier = Modifier
                    .weight(1f)
                    .semantics { heading() }
            )
            RoundIconButton(Huge.Left, "Mois précédent", { move(-1) })
            RoundIconButton(Huge.Right, "Mois suivant", { move(1) })
        }
        Row(Modifier.fillMaxWidth().padding(top = 10.dp)) {
            listOf("D", "L", "M", "M", "J", "V", "S").forEach {
                Text(it, style = AelfType.small, color = colors.inkSoft, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            }
        }
        val offset = first.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY
        val days = first.getActualMaximum(Calendar.DAY_OF_MONTH)
        // Always as high as the longest month: the buttons stay under the finger
        repeat(6) { week ->
            Row(Modifier.fillMaxWidth()) {
                repeat(7) { weekday ->
                    val day = week * 7 + weekday - offset + 1
                    if (day !in 1..days) {
                        Box(Modifier.weight(1f).aspectRatio(1.1f))
                    } else {
                        val isSelected = isDay(selected, year, month, day)
                        val isToday = isDay(today, year, month, day)
                        Box(
                            Modifier
                                .weight(1f)
                                .aspectRatio(1.1f)
                                .padding(2.dp)
                                .clip(SmallCardShape)
                                .background(if (isSelected) colors.accent else if (isToday) colors.tint else Color.Transparent)
                                .semantics { this.selected = isSelected }
                                .clickable(role = Role.Button, onClickLabel = "Choisir ce jour") {
                                    val (y, m) = year to month
                                    close { onPick(y, m, day) }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                day.toString(), style = AelfType.label,
                                color = if (isSelected) colors.onAccent else if (weekday == 0 || isToday) colors.accent else colors.ink
                            )
                        }
                    }
                }
            }
        }
        Pill(
            "Aujourd’hui",
            { close { onPick(today.get(Calendar.YEAR), today.get(Calendar.MONTH), today.get(Calendar.DAY_OF_MONTH)) } },
            Modifier.fillMaxWidth().padding(top = 10.dp)
        )
    }
}

private fun isDay(calendar: Calendar, year: Int, month: Int, day: Int) =
    calendar.get(Calendar.YEAR) == year && calendar.get(Calendar.MONTH) == month && calendar.get(Calendar.DAY_OF_MONTH) == day
