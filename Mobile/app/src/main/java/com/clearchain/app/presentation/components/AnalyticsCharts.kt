package com.clearchain.app.presentation.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.clearchain.app.R
import com.clearchain.app.ui.theme.Alpha
import com.clearchain.app.ui.theme.ButtonShape
import com.clearchain.app.ui.theme.CardPadding
import com.clearchain.app.ui.theme.DonutDiameter
import com.clearchain.app.ui.theme.DonutLegendGap
import com.clearchain.app.ui.theme.IconGap
import com.clearchain.app.ui.theme.ImpactDiscSize
import com.clearchain.app.ui.theme.ImpactPillPadding
import com.clearchain.app.ui.theme.LabelGap
import com.clearchain.app.ui.theme.LegendDotSize
import com.clearchain.app.ui.theme.MeterBarHeight
import com.clearchain.app.ui.theme.StatusColors
import com.clearchain.app.ui.theme.TileGap
import com.clearchain.app.ui.theme.TitleIconSize
import kotlin.math.roundToInt

// Chart vocabulary shared by the admin dashboard, the admin statistics screen and
// the NGO / grocery analytics screen, so a bar means the same thing everywhere.
//
// Every chart here pairs its color with a written label: identity never rests on
// hue alone, which is also what keeps the category palette usable for readers who
// cannot separate its red from its green.

data class BarData(val label: String, val value: Int, val color: Color)

/**
 * Vertical columns with the value on the cap and the label underneath - the form the
 * admin dashboard uses for a request-status breakdown.
 */
@Composable
fun ColumnBarChart(
    bars: List<BarData>,
    modifier: Modifier = Modifier,
    height: Int = 120
) {
    val maxValue = bars.maxOfOrNull { it.value }?.coerceAtLeast(1) ?: 1
    // A lone small count (e.g. one request out of six statuses) doesn't need the full
    // height - stretching it to `height` regardless pushes every zero-value column's
    // number/label down to stay bottom-aligned, leaving a tall empty gap under the title.
    // Scaling the cap down with maxValue keeps that gap proportional to the data.
    val effectiveHeight = (height / 4 * maxValue).coerceIn(height / 4, height)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        bars.forEach { bar ->
            // A zero column still shows a sliver so the slot reads as empty rather than missing.
            val heightFraction = (bar.value.toFloat() / maxValue).coerceAtLeast(0.02f)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    bar.value.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = bar.color
                )
                Spacer(Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .height((effectiveHeight * heightFraction).dp)
                        .fillMaxWidth(0.6f)
                        .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                        .background(bar.color)
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    bar.label,
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 9.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    // Every label reserves two lines so a wrapping one ("Ready for
                    // pickup") doesn't lift its column off the shared baseline.
                    minLines = 2,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Part-to-whole ring with a legend beside it. Only pass slices of ONE dimension - a ring whose slices come from two
 * different questions double-counts - and let the slices add up to [centerValue]. Empty slices are left out; a caller
 * with nothing to show draws its [ChartEmptyNote] instead of an empty ring.
 *
 * The ring grows with the font scale, so its hole keeps room for the centre text. The legend sits beside the ring
 * while it gets at least half the width, and drops below it otherwise. To screen readers the ring is silent, the centre
 * reads as one ("60% completed") and so does each legend row ("Completed, 3").
 */
@Composable
fun DonutChart(
    slices: List<BarData>,
    modifier: Modifier = Modifier,
    centerValue: String? = null,
    centerLabel: String? = null,
    footnote: String? = null,
    /** Put the legend before the ring when they sit side by side, so the ring sits on the trailing edge. */
    legendFirst: Boolean = false
) {
    val visible = slices.filter { it.value > 0 }
    val total = visible.sumOf { it.value }.coerceAtLeast(1)
    val diameter = DonutDiameter * LocalDensity.current.fontScale.coerceAtLeast(1f)

    Layout(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = LabelGap),
        contents = listOf(
            { DonutRing(visible, total, centerValue, centerLabel, diameter) },
            { DonutLegend(visible, footnote) }
        )
    ) { (ringMeasurables, legendMeasurables), constraints ->
        val width = constraints.maxWidth
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val ring = ringMeasurables.first().measure(loose)
        val besideWidth = width - ring.width - DonutLegendGap.roundToPx()
        val beside = besideWidth >= width / 2
        val legend = legendMeasurables.first().measure(loose.copy(maxWidth = if (beside) besideWidth else width))

        if (beside) {
            val height = maxOf(ring.height, legend.height)
            layout(width, height) {
                ring.placeRelative(if (legendFirst) width - ring.width else 0, (height - ring.height) / 2)
                legend.placeRelative(if (legendFirst) 0 else width - legend.width, (height - legend.height) / 2)
            }
        } else {
            val stackGap = TileGap.roundToPx()
            layout(width, ring.height + stackGap + legend.height) {
                ring.placeRelative((width - ring.width) / 2, 0)
                legend.placeRelative(0, ring.height + stackGap)
            }
        }
    }
}

@Composable
private fun DonutRing(
    visible: List<BarData>,
    total: Int,
    centerValue: String?,
    centerLabel: String?,
    diameter: Dp
) {
    Box(contentAlignment = Alignment.Center) {
        Canvas(
            modifier = Modifier
                .size(diameter)
                .clearAndSetSemantics {}
        ) {
            var startAngle = START_ANGLE_DEGREES
            val strokeWidth = size.minDimension * STROKE_FRACTION
            visible.forEach { slice ->
                val sweep = FULL_TURN_DEGREES * slice.value / total
                drawArc(
                    color = slice.color,
                    startAngle = startAngle,
                    // A gap in place of a stroke keeps neighbouring slices apart.
                    sweepAngle = (sweep - SLICE_GAP_DEGREES).coerceAtLeast(MIN_SWEEP_DEGREES),
                    useCenter = false,
                    style = Stroke(width = strokeWidth),
                    topLeft = Offset(strokeWidth / 2, strokeWidth / 2),
                    size = Size(size.width - strokeWidth, size.height - strokeWidth)
                )
                startAngle += sweep
            }
        }
        if (centerValue != null) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .widthIn(max = diameter * (1 - 2 * STROKE_FRACTION))
                    .semantics(mergeDescendants = true) {}
            ) {
                Text(
                    centerValue,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                centerLabel?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/** One row per slice (its dot, its name, wrapping, and its count at the end), then the footnote. */
@Composable
private fun DonutLegend(visible: List<BarData>, footnote: String?) {
    val textStyle = MaterialTheme.typography.bodySmall
    val lineHeight = with(LocalDensity.current) { textStyle.lineHeight.toDp() }
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(LabelGap)
    ) {
        visible.forEach { slice ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) {},
                horizontalArrangement = Arrangement.spacedBy(IconGap)
            ) {
                // One line tall, so the dot sits on the label's first line however far it wraps.
                Box(Modifier.height(lineHeight), contentAlignment = Alignment.Center) {
                    Box(
                        modifier = Modifier
                            .size(LegendDotSize)
                            .clip(CircleShape)
                            .background(slice.color)
                    )
                }
                Text(
                    slice.label,
                    style = textStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    slice.value.toString(),
                    style = textStyle,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        footnote?.let {
            Text(
                it,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** The ring starts at twelve o'clock. */
private const val START_ANGLE_DEGREES = -90f
private const val FULL_TURN_DEGREES = 360f

/** The ring's thickness, as a share of its diameter. */
private const val STROKE_FRACTION = 0.22f

/** The gap between neighbouring slices. */
private const val SLICE_GAP_DEGREES = 2f

/** The thinnest a slice is drawn, so a tiny share still shows. */
private const val MIN_SWEEP_DEGREES = 0.5f

/**
 * Circular icon badge, label, then the value in a tinted pill - the impact cell the dashboards and the analytics
 * screen use. The label wraps to as many lines as it needs, so a long Vietnamese label is never cut.
 */
@Composable
fun ImpactStatCell(
    icon: ImageVector,
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(LabelGap)
    ) {
        Box(
            modifier = Modifier
                .size(ImpactDiscSize)
                .clip(CircleShape)
                .background(color.copy(alpha = Alpha.ImpactDisc)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(TitleIconSize))
        }
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Surface(shape = ButtonShape, color = color.copy(alpha = Alpha.ImpactPill)) {
            Text(
                value,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = color,
                modifier = Modifier.padding(ImpactPillPadding),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** A single ratio against its limit, with the sentence that explains the number. */
@Composable
fun RateContent(
    percent: Int,
    description: String,
    modifier: Modifier = Modifier,
    goodThreshold: Int = 70,
    barColor: Color? = null,
    spacing: Dp = 8.dp
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(spacing)) {
        LinearProgressIndicator(
            progress = { percent / 100f },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp)),
            color = barColor
                ?: if (percent >= goodThreshold) {
                    com.clearchain.app.ui.theme.BrandGreen
                } else {
                    MaterialTheme.colorScheme.error
                },
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
            drawStopIndicator = {}
        )
        Text(
            description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * The six pickup-request statuses as bars, in pipeline order and always in the same
 * colours. Every screen that charts this breakdown - the admin report, and an NGO or
 * grocery looking at its own - builds its bars here, so a colour or a label means the
 * same thing wherever the reader sees it.
 */
@Composable
fun requestStatusBars(
    pending: Int,
    approved: Int,
    ready: Int,
    completed: Int,
    cancelled: Int,
    rejected: Int
): List<BarData> = listOf(
    BarData(stringResource(R.string.status_pending), pending, StatusColors.Pending),
    BarData(stringResource(R.string.status_approved), approved, StatusColors.Approved),
    BarData(stringResource(R.string.status_ready), ready, StatusColors.Ready),
    BarData(stringResource(R.string.status_completed), completed, StatusColors.Completed),
    BarData(stringResource(R.string.status_cancelled), cancelled, StatusColors.Expired),
    BarData(stringResource(R.string.status_rejected), rejected, StatusColors.Rejected)
)

// ── Requests ─────────────────────────────────────────────────────────────────

/**
 * The completion rate every screen shows: completed requests over every request, those still under way included,
 * rounded to the nearest whole percent. 0 when there are no requests.
 */
fun completionPercent(completed: Int, total: Int): Int =
    if (total > 0) (completed * PERCENT / total).roundToInt() else 0

/**
 * Where requests stand, as a ring of the six statuses with the completion rate in its centre and "3 completed of 5 total
 * requests" under the legend. Analytics and the admin's Stats both draw requests through this, so the rate and the
 * slices behind it can't disagree. With no requests it says so instead of drawing a ring.
 */
@Composable
fun RequestsRing(
    pending: Int,
    approved: Int,
    ready: Int,
    completed: Int,
    cancelled: Int,
    rejected: Int,
    modifier: Modifier = Modifier
) {
    val total = pending + approved + ready + completed + cancelled + rejected
    if (total == 0) {
        ChartEmptyNote(stringResource(R.string.chart_no_requests), modifier)
        return
    }
    DonutChart(
        slices = requestStatusBars(pending, approved, ready, completed, cancelled, rejected),
        modifier = modifier,
        centerValue = stringResource(R.string.label_percent, completionPercent(completed, total)),
        centerLabel = stringResource(R.string.analytics_ring_completed),
        footnote = pluralStringResource(R.plurals.analytics_completed_of_requests, total, completed, total)
    )
}

// ── Bars and notes ───────────────────────────────────────────────────────────

/**
 * A rounded track filled to [fraction] in [color]: a figure against its scale. Silent to accessibility services, since
 * the figure beside it is what they read out. A NaN fraction (0 / 0) draws an empty track.
 */
@Composable
fun MeterBar(fraction: Float, color: Color, modifier: Modifier = Modifier, height: Dp = MeterBarHeight) {
    val shape = RoundedCornerShape(height / 2)
    // coerceIn passes NaN through, and fillMaxWidth(NaN) throws when it rounds the width.
    val filled = if (fraction.isNaN()) 0f else fraction.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .height(height)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clearAndSetSemantics {}
    ) {
        Box(
            Modifier
                .fillMaxWidth(filled)
                .fillMaxHeight()
                .clip(shape)
                .background(color)
        )
    }
}

/** What a chart with nothing to show says in its place ("No pickup requests yet."). */
@Composable
fun ChartEmptyNote(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(vertical = CardPadding)
    )
}

private const val PERCENT = 100.0
