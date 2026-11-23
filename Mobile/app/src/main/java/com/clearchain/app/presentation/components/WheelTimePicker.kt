package com.clearchain.app.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.max
import com.clearchain.app.R
import com.clearchain.app.ui.theme.Alpha
import com.clearchain.app.ui.theme.ButtonShape
import com.clearchain.app.ui.theme.ListGap
import com.clearchain.app.ui.theme.WheelMinWidth
import com.clearchain.app.ui.theme.WheelRowHeight
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlinx.coroutines.launch

private const val WHEEL_VISIBLE_ROWS = 3

/**
 * A single scrollable "slide up/down" column of values (e.g. hours or minutes) that snaps
 * the nearest item to the center once the user stops dragging, similar to a native wheel
 * picker. [values] must already be filtered to whatever range is currently selectable -
 * this composable has no concept of min/max bounds on its own. A screen reader hears one
 * adjustable control named [label].
 */
@Composable
fun NumberWheel(
    values: List<Int>,
    selected: Int,
    onSelectedChange: (Int) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    format: (Int) -> String = { it.toString().padStart(2, '0') }
) {
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = values.indexOf(selected).coerceAtLeast(0)
    )
    val coroutineScope = rememberCoroutineScope()
    val isDragged by listState.interactionSource.collectIsDraggedAsState()
    // True while the wheel moves to a selection made elsewhere, so that move isn't read as a pick.
    var movingToSelected by remember { mutableStateOf(false) }

    // Keeps the wheel on the selection, which a screen reader can change without a drag. The
    // selectable values can also shift under us (e.g. picking an hour narrows the valid
    // minutes) - if the current selection fell out of range, the first value replaces it.
    LaunchedEffect(values, selected) {
        if (values.isEmpty()) return@LaunchedEffect
        val target = values.indexOf(selected)
        if (target < 0) {
            onSelectedChange(values.first())
            return@LaunchedEffect
        }
        if (isDragged) return@LaunchedEffect
        movingToSelected = true
        try {
            listState.animateScrollToItem(target)
        } finally {
            movingToSelected = false
        }
    }

    // Once a drag/fling settles, snap whichever item is nearest the center into place.
    val isScrolling = listState.isScrollInProgress
    LaunchedEffect(isScrolling) {
        if (isScrolling || movingToSelected || values.isEmpty()) return@LaunchedEffect
        val info = listState.layoutInfo
        val viewportCenter = (info.viewportStartOffset + info.viewportEndOffset) / 2
        val centerItem = info.visibleItemsInfo.minByOrNull { abs((it.offset + it.size / 2) - viewportCenter) }
            ?: return@LaunchedEffect
        val delta = (centerItem.offset + centerItem.size / 2) - viewportCenter
        if (delta != 0) {
            coroutineScope.launch { listState.animateScrollBy(delta.toFloat()) }
        }
        val value = values.getOrNull(centerItem.index)
        if (value != null && value != selected) onSelectedChange(value)
    }

    val selectedStyle = MaterialTheme.typography.headlineSmall
    val rowHeight = max(WheelRowHeight, with(LocalDensity.current) { selectedStyle.lineHeight.toDp() })
    val endPadding = rowHeight * (WHEEL_VISIBLE_ROWS / 2)
    val selectedIndex = values.indexOf(selected).coerceAtLeast(0)
    val lastIndex = values.lastIndex.coerceAtLeast(0)

    Box(
        modifier = modifier
            .height(rowHeight * WHEEL_VISIBLE_ROWS)
            .clearAndSetSemantics {
                contentDescription = label
                stateDescription = format(selected)
                progressBarRangeInfo = ProgressBarRangeInfo(
                    current = selectedIndex.toFloat(),
                    range = 0f..lastIndex.toFloat(),
                    steps = (lastIndex - 1).coerceAtLeast(0)
                )
                setProgress { target ->
                    val rounded = target.roundToInt()
                    // Between only two values a screen reader's step is too small to round to the other one.
                    val next = if (rounded == selectedIndex) {
                        selectedIndex + (target - selectedIndex).sign.toInt()
                    } else {
                        rounded
                    }
                    val value = values.getOrNull(next)
                    if (value != null && value != selected) onSelectedChange(value)
                    value != null
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .matchParentSize()
                .padding(vertical = endPadding)
                .background(
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = Alpha.WheelHighlight),
                    ButtonShape
                )
        )
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(vertical = endPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.widthIn(min = WheelMinWidth)
        ) {
            itemsIndexed(values, key = { _, value -> value }) { _, value ->
                val isSelected = value == selected
                Box(
                    modifier = Modifier.height(rowHeight),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = format(value),
                        style = if (isSelected) selectedStyle else MaterialTheme.typography.titleMedium,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = Alpha.Placeholder)
                        },
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

/** Two [NumberWheel]s side by side for picking an hour and a minute. */
@Composable
fun WheelTimePicker(
    hours: List<Int>,
    minutesForHour: (Int) -> List<Int>,
    selectedHour: Int,
    selectedMinute: Int,
    onHourChange: (Int) -> Unit,
    onMinuteChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        NumberWheel(
            values = hours,
            selected = selectedHour,
            onSelectedChange = onHourChange,
            label = stringResource(R.string.cd_wheel_hour)
        )
        Text(
            ":",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .padding(horizontal = ListGap)
                .clearAndSetSemantics { }
        )
        NumberWheel(
            values = minutesForHour(selectedHour),
            selected = selectedMinute,
            onSelectedChange = onMinuteChange,
            label = stringResource(R.string.cd_wheel_minute)
        )
    }
}
