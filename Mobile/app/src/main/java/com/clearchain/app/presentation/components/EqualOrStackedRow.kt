package com.clearchain.app.presentation.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import com.clearchain.app.ui.theme.ListGap

/**
 * Children share the width when each fits its share on one line; otherwise each takes a full row. With
 * [equalHeights], children sharing a row are all as tall as the tallest, so tiles with backgrounds line up.
 */
@Composable
fun EqualOrStackedRow(modifier: Modifier = Modifier, equalHeights: Boolean = false, content: @Composable () -> Unit) {
    Layout(content = content, modifier = modifier) { measurables, constraints ->
        if (measurables.isEmpty()) return@Layout layout(constraints.minWidth, constraints.minHeight) {}
        val gap = ListGap.roundToPx()
        val width = constraints.maxWidth
        val count = measurables.size
        val share = ((width - gap * (count - 1)) / count).coerceAtLeast(0)
        val stacked = count > 1 && measurables.any { it.maxIntrinsicWidth(Constraints.Infinity) > share }

        val childWidth = if (stacked) width else share
        val rowHeight = if (equalHeights && !stacked) measurables.maxOf { it.maxIntrinsicHeight(share) } else 0
        val placeables = measurables.map {
            it.measure(Constraints(minWidth = childWidth, maxWidth = childWidth, minHeight = rowHeight))
        }
        val tallest = placeables.maxOf { it.height }
        val height = if (stacked) placeables.sumOf { it.height } + gap * (count - 1) else tallest

        layout(width, height.coerceIn(constraints.minHeight, constraints.maxHeight)) {
            var offset = 0
            placeables.forEach { placeable ->
                if (stacked) {
                    placeable.placeRelative(0, offset)
                    offset += placeable.height + gap
                } else {
                    placeable.placeRelative(offset, (tallest - placeable.height) / 2)
                    offset += childWidth + gap
                }
            }
        }
    }
}
