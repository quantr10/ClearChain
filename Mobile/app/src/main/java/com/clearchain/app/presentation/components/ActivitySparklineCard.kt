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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.clearchain.app.R
import com.clearchain.app.data.remote.dto.ActivityItemData
import com.clearchain.app.ui.theme.Alpha
import com.clearchain.app.ui.theme.SparklineHeight
import com.clearchain.app.ui.theme.TileGap
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Aggregates activity items into daily counts for the last [days] days, ending today — the same
 * window the activity endpoint filters to, so the sparkline and the list below it always cover
 * the same span. Returns a list of (dayLabel, count) from oldest to newest. [labelPattern]
 * controls how each day is labeled — the default "EEE" (Mon, Tue, …) reads fine over a week but
 * repeats every 7 days, so a longer trend should pass a date pattern like "MMM d" instead.
 */
fun buildDailyActivityCounts(
    activities: List<ActivityItemData>,
    days: Int = 7,
    labelPattern: String = "EEE"
): List<Pair<String, Int>> {
    val dateFormatter = DateTimeFormatter.ISO_LOCAL_DATE
    val labelFormatter = DateTimeFormatter.ofPattern(labelPattern, Locale.getDefault())
    val parsedDates = activities.mapNotNull { parseActivityDate(it.timestamp) }
    val endDate = LocalDate.now()
    val startDate = endDate.minusDays((days - 1).toLong())

    val counts = mutableMapOf<String, Int>()
    val keys = mutableListOf<String>()
    for (i in 0 until days) {
        val date = startDate.plusDays(i.toLong())
        val key = date.format(dateFormatter)
        counts[key] = 0
        keys.add(key)
    }

    parsedDates.forEach { date ->
        val key = date.format(dateFormatter)
        if (counts.containsKey(key)) counts[key] = (counts[key] ?: 0) + 1
    }

    if (parsedDates.isEmpty() && activities.isNotEmpty()) {
        counts[keys.last()] = activities.size
    }

    return keys.map { key ->
        val label = runCatching {
            LocalDate.parse(key, dateFormatter).format(labelFormatter)
        }.getOrDefault(key.takeLast(2))
        label to (counts[key] ?: 0)
    }
}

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
 * A smoothed line of daily counts with the days under it. [title] and [periodLabel] form an
 * optional header row; a dashboard leaves both out and titles its section instead. With empty
 * [data] there's nothing to draw; with only zeros the card says there's no data yet.
 */
@Composable
fun ActivitySparklineCard(
    data: List<Pair<String, Int>>,
    modifier: Modifier = Modifier,
    title: String? = null,
    periodLabel: String? = null,
    maxLabels: Int = 7
) {
    if (data.isEmpty()) return
    val lineColor = MaterialTheme.colorScheme.primary
    val fillColor = MaterialTheme.colorScheme.primary.copy(alpha = Alpha.SparklineFill)
    val dotColor = MaterialTheme.colorScheme.primary
    val dotFill = MaterialTheme.colorScheme.surface
    val hasData = data.any { it.second > 0 }
    val maxVal = data.maxOf { it.second }.coerceAtLeast(1).toFloat()

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(TileGap)
    ) {
        if (title != null || periodLabel != null) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                title?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                periodLabel?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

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
                val normalized = if (hasData) v / maxVal else 0.18f
                return h - normalized * h * 0.85f - h * 0.05f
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
                style = Stroke(width = 3f)
            )

            data.forEachIndexed { i, (_, v) ->
                drawCircle(
                    color = if (hasData) dotColor else dotColor.copy(alpha = Alpha.SparklineMuted),
                    radius = 5f,
                    center = Offset(xAt(i), yAt(v))
                )
                drawCircle(color = dotFill, radius = 3f, center = Offset(xAt(i), yAt(v)))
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

        // Day labels — sampled down to at most maxLabels so a long trend (e.g. 30 days)
        // doesn't cram one label per point. Laid out as just the sampled labels spread
        // across the full width (not one box per raw data point) so a longer label like
        // "Aug 11" always has room to sit on a single line instead of wrapping into a
        // slot as narrow as 1/30th of the card.
        val n = data.size
        val stride = (n / maxLabels.coerceAtLeast(1)).coerceAtLeast(1)
        val visibleLabels = data.filterIndexed { i, _ -> i % stride == 0 || i == n - 1 }.map { it.first }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            visibleLabels.forEach { label ->
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}
