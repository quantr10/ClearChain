package com.clearchain.app.presentation.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import com.clearchain.app.R
import com.clearchain.app.data.remote.dto.ActivityItemData
import com.clearchain.app.ui.theme.Alpha
import com.clearchain.app.ui.theme.ListGap
import com.clearchain.app.ui.theme.SparklineHeight
import com.clearchain.app.ui.theme.TileGap
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Aggregates activity items into daily counts for the last [days] days, ending today — the same window the activity
 * endpoint filters to, so the sparkline and the list below it always cover the same span. Returns (label, count) pairs
 * from oldest to newest, each day labelled by [labelOf]. The default, the weekday's short name ("Mon", "Th 2"), suits a
 * week but repeats every seven days, so a longer trend passes `DateTimeUtils::formatShortDate` instead.
 */
fun buildDailyActivityCounts(
    activities: List<ActivityItemData>,
    days: Int = 7,
    labelOf: (LocalDate) -> String = ::weekdayLabel
): List<Pair<String, Int>> {
    val endDate = LocalDate.now()
    val startDate = endDate.minusDays((days - 1).toLong())
    val dates = (0 until days).map { startDate.plusDays(it.toLong()) }
    val counts = dates.associateWith { 0 }.toMutableMap()

    val parsedDates = activities.mapNotNull { parseActivityDate(it.timestamp) }
    parsedDates.forEach { date -> counts[date]?.let { counts[date] = it + 1 } }
    // Timestamps that never parse still count, on today, rather than leaving the chart flat.
    if (parsedDates.isEmpty() && activities.isNotEmpty()) counts[endDate] = activities.size

    return dates.map { labelOf(it) to (counts[it] ?: 0) }
}

/** A day's short weekday name in the app's language ("Mon", "Th 2"). */
private fun weekdayLabel(date: LocalDate): String =
    date.format(DateTimeFormatter.ofPattern(WEEKDAY_PATTERN, Locale.getDefault()))

private fun parseActivityDate(timestamp: String): LocalDate? {
    val offsetDate = runCatching {
        OffsetDateTime.parse(timestamp)
    }.getOrNull()?.atZoneSameInstant(ZoneId.systemDefault())?.toLocalDate()
    if (offsetDate != null) return offsetDate

    return Regex("\\d{4}-\\d{2}-\\d{2}").find(timestamp)?.value?.let { date ->
        runCatching { LocalDate.parse(date, DateTimeFormatter.ISO_LOCAL_DATE) }.getOrNull()
    }
}

/**
 * A smoothed line of daily counts with the days under it. With empty [data] there's nothing to draw; with only zeros the
 * card says there's no data yet. [labelCount] day labels show under the line when they fit (see [DayLabels]). With a
 * [summary], the whole chart reads to screen readers as that one sentence; without one, only the day labels are silent.
 */
@Composable
fun ActivitySparklineCard(
    data: List<Pair<String, Int>>,
    modifier: Modifier = Modifier,
    labelCount: Int = 7,
    summary: String? = null
) {
    if (data.isEmpty()) return
    val lineColor = MaterialTheme.colorScheme.primary
    val fillColor = MaterialTheme.colorScheme.primary.copy(alpha = Alpha.SparklineFill)
    val dotColor = MaterialTheme.colorScheme.primary
    val dotFill = MaterialTheme.colorScheme.surface
    val hasData = data.any { it.second > 0 }
    val maxVal = data.maxOf { it.second }.coerceAtLeast(1).toFloat()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(if (summary != null) Modifier.clearAndSetSemantics { contentDescription = summary } else Modifier),
        verticalArrangement = Arrangement.spacedBy(TileGap)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(SparklineHeight)
        ) {
            val w = size.width
            val h = size.height
            val n = data.size
            if (n < 2) return@Canvas

            val stepX = w / (n - 1).toFloat()

            fun xAt(i: Int) = i * stepX
            fun yAt(v: Int): Float {
                val normalized = if (hasData) v / maxVal else FLAT_LINE_FRACTION
                return h - normalized * h * PLOT_HEIGHT_FRACTION - h * BOTTOM_MARGIN_FRACTION
            }

            val fillPath = Path().apply {
                moveTo(xAt(0), h)
                lineTo(xAt(0), yAt(data[0].second))
                for (i in 1 until n) {
                    val cpX = xAt(i - 1) + stepX / 2f
                    cubicTo(cpX, yAt(data[i - 1].second), cpX, yAt(data[i].second), xAt(i), yAt(data[i].second))
                }
                lineTo(xAt(n - 1), h)
                close()
            }
            drawPath(
                fillPath,
                brush = Brush.verticalGradient(
                    listOf(
                        if (hasData) fillColor else fillColor.copy(alpha = Alpha.SparklineFill * Alpha.SparklineMuted),
                        fillColor.copy(alpha = 0f)
                    )
                )
            )

            val linePath = Path().apply {
                moveTo(xAt(0), yAt(data[0].second))
                for (i in 1 until n) {
                    val cpX = xAt(i - 1) + stepX / 2f
                    cubicTo(cpX, yAt(data[i - 1].second), cpX, yAt(data[i].second), xAt(i), yAt(data[i].second))
                }
            }
            drawPath(
                linePath,
                color = if (hasData) lineColor else lineColor.copy(alpha = Alpha.SparklineMuted),
                style = Stroke(width = LINE_STROKE_PX)
            )

            data.forEachIndexed { i, (_, v) ->
                drawCircle(
                    color = if (hasData) dotColor else dotColor.copy(alpha = Alpha.SparklineMuted),
                    radius = DOT_RADIUS_PX,
                    center = Offset(xAt(i), yAt(v))
                )
                drawCircle(color = dotFill, radius = DOT_HOLE_RADIUS_PX, center = Offset(xAt(i), yAt(v)))
            }
        }

        if (!hasData) {
            Text(
                text = stringResource(R.string.no_data),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
        }

        DayLabels(labels = data.map { it.first }, labelCount = labelCount)
    }
}

/**
 * The day labels under the line: [labelCount] of them, spaced evenly and always including the first day and the last,
 * or, when those don't fit on one line at the current text size, the most that do, down to the first and last. The first
 * sits at the start edge, the last at the end edge and the rest evenly between. Silent to screen readers: they're axis
 * ticks, and the chart's summary says what the chart shows.
 */
@Composable
private fun DayLabels(labels: List<String>, labelCount: Int) {
    if (labels.isEmpty()) return
    val most = labelCount.coerceIn(1, labels.size)
    Layout(
        modifier = Modifier
            .fillMaxWidth()
            .clearAndSetSemantics {},
        content = {
            labels.forEach { label ->
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    ) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val placeables = measurables.map { it.measure(loose) }
        val gap = ListGap.roundToPx()
        val width = constraints.maxWidth

        fun widthOf(indices: List<Int>) = indices.sumOf { placeables[it].width } + gap * (indices.size - 1)

        val chosen = (most downTo 2).asSequence()
            .map { labelIndices(labels.size, it) }
            .firstOrNull { widthOf(it) <= width }
            ?: labelIndices(labels.size, minOf(most, 2))

        val height = chosen.maxOf { placeables[it].height }
        layout(width, height) {
            if (chosen.size == 1) {
                placeables[chosen.first()].placeRelative(0, 0)
                return@layout
            }
            val space = ((width - chosen.sumOf { placeables[it].width }) / (chosen.size - 1)).coerceAtLeast(0)
            var x = 0
            chosen.forEach { index ->
                placeables[index].placeRelative(x, 0)
                x += placeables[index].width + space
            }
        }
    }
}

/** [count] indices spread evenly over [size] points, always including the first and, from two on, the last. */
private fun labelIndices(size: Int, count: Int): List<Int> =
    if (count <= 1) {
        listOf(0)
    } else {
        (0 until count).map { i -> (i * (size - 1).toFloat() / (count - 1)).roundToInt() }.distinct()
    }

private const val WEEKDAY_PATTERN = "EEE"

/** Where a chart with only zeros draws its flat line, as a share of the plot's height. */
private const val FLAT_LINE_FRACTION = 0.18f

/** The share of the canvas's height the line may use. */
private const val PLOT_HEIGHT_FRACTION = 0.85f

/** The space kept under the lowest point, as a share of the canvas's height. */
private const val BOTTOM_MARGIN_FRACTION = 0.05f

private const val LINE_STROKE_PX = 3f
private const val DOT_RADIUS_PX = 5f
private const val DOT_HOLE_RADIUS_PX = 3f
