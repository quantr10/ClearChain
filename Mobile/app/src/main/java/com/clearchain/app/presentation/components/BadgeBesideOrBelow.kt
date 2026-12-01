package com.clearchain.app.presentation.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import com.clearchain.app.ui.theme.LabelGap
import com.clearchain.app.ui.theme.ListGap

/**
 * [text] with [badge] at its end, both top-aligned, while the text keeps at least half the width;
 * otherwise the badge goes below the text. So a badge grown by large text or a long Vietnamese
 * status never squeezes the text into a sliver. A [badge] that draws nothing leaves the text the
 * whole width.
 */
@Composable
fun BadgeBesideOrBelow(
    modifier: Modifier = Modifier,
    text: @Composable () -> Unit,
    badge: @Composable () -> Unit
) {
    Layout(contents = listOf(text, badge), modifier = modifier) { (textMeasurables, badgeMeasurables), constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val sideGap = ListGap.roundToPx()
        val belowGap = LabelGap.roundToPx()
        val badgePlaceable = badgeMeasurables.firstOrNull()?.measure(loose)
        val beside = badgePlaceable != null && badgePlaceable.width + sideGap <= constraints.maxWidth / 2
        val textMaxWidth = if (beside) constraints.maxWidth - badgePlaceable!!.width - sideGap else constraints.maxWidth
        val textPlaceable = textMeasurables.firstOrNull()?.measure(loose.copy(maxWidth = textMaxWidth))
        val textWidth = textPlaceable?.width ?: 0
        val textHeight = textPlaceable?.height ?: 0

        val width = when {
            constraints.hasBoundedWidth -> constraints.maxWidth
            beside -> textWidth + sideGap + badgePlaceable!!.width
            else -> maxOf(textWidth, badgePlaceable?.width ?: 0)
        }
        val height = when {
            badgePlaceable == null -> textHeight
            beside -> maxOf(textHeight, badgePlaceable.height)
            else -> textHeight + belowGap + badgePlaceable.height
        }

        layout(width, height.coerceIn(constraints.minHeight, constraints.maxHeight)) {
            textPlaceable?.placeRelative(0, 0)
            badgePlaceable?.let {
                if (beside) it.placeRelative(width - it.width, 0) else it.placeRelative(0, textHeight + belowGap)
            }
        }
    }
}
