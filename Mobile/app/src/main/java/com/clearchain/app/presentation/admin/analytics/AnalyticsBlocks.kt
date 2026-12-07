package com.clearchain.app.presentation.admin.analytics

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.clearchain.app.R
import com.clearchain.app.presentation.components.AvatarImage
import com.clearchain.app.presentation.components.DashboardSection
import com.clearchain.app.presentation.components.MeterBar
import com.clearchain.app.ui.theme.ActionCardShape
import com.clearchain.app.ui.theme.ButtonShape
import com.clearchain.app.ui.theme.DetailIconSize
import com.clearchain.app.ui.theme.HighlightBorderWidth
import com.clearchain.app.ui.theme.LabelGap
import com.clearchain.app.ui.theme.LeaderAvatarSize
import com.clearchain.app.ui.theme.RankBadgeSize
import com.clearchain.app.ui.theme.RatingStar
import com.clearchain.app.ui.theme.TileGap
import java.util.Locale
import kotlin.math.roundToInt

// The pieces the Stats & Analytics cards are built from. Each one pairs a figure with the
// words that say what it counts, so no number on the screen stands without its label.

/** A section card that can be marked when the admin home linked straight to it. */
@Composable
internal fun AnalyticsCard(
    section: AnalyticsSection,
    title: String,
    highlighted: AnalyticsSection?,
    content: @Composable ColumnScope.() -> Unit
) {
    val isHighlighted = highlighted == section
    val borderColor by animateColorAsState(
        targetValue = if (isHighlighted) MaterialTheme.colorScheme.primary else Color.Transparent,
        label = "sectionHighlight"
    )
    DashboardSection(
        title = title,
        modifier = Modifier.border(HighlightBorderWidth, borderColor, ActionCardShape),
        content = {
            Column(verticalArrangement = Arrangement.spacedBy(TileGap), content = content)
        }
    )
}

// ── Figures ──────────────────────────────────────────────────────────────────

/** A part of a card, under the card's own title: smaller and quieter than it, and still a heading. */
@Composable
internal fun SubHeading(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .padding(top = LabelGap)
            .semantics { heading() }
    )
}

// ── Leaderboard ──────────────────────────────────────────────────────────────

/**
 * One place on a leaderboard: rank, who, the [score] (with a star when [isRating]), and a bar showing it as [fraction]
 * of the scale. [caption], when there is one, sits under the name. Screen readers hear the row as the one sentence
 * [description]; tapping calls [onClick], announced as opening the organization's profile, and without one the row
 * isn't clickable.
 */
@Composable
internal fun LeaderRow(
    rank: Int,
    name: String,
    pictureUrl: String?,
    score: String,
    isRating: Boolean,
    fraction: Float,
    caption: String?,
    description: String,
    onClick: (() -> Unit)?
) {
    val openLabel = stringResource(R.string.cd_open_profile_of, name)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ButtonShape)
            .then(if (onClick != null) Modifier.clickable(onClickLabel = openLabel, onClick = onClick) else Modifier)
            // Clearing drops the clickable's own action, so the row sets it again with its label.
            .clearAndSetSemantics {
                contentDescription = description
                if (onClick != null) {
                    // `this.`: the semantics action, not the row's own onClick parameter.
                    this.onClick(label = openLabel) {
                        onClick()
                        true
                    }
                }
            }
            .padding(vertical = LabelGap),
        verticalArrangement = Arrangement.spacedBy(LabelGap)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(TileGap)
        ) {
            RankBadge(rank)
            AvatarImage(imageUrl = pictureUrl, name = name, size = LeaderAvatarSize)
            Column(Modifier.weight(1f)) {
                Text(
                    name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (caption != null) {
                    Text(
                        caption,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    score,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (isRating) {
                    Icon(
                        Icons.Default.Star,
                        contentDescription = null,
                        tint = RatingStar,
                        modifier = Modifier.size(DetailIconSize)
                    )
                }
            }
        }
        // Starts under the name, so the bars of every row share one baseline.
        MeterBar(
            fraction = fraction,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .padding(start = RankBadgeSize + TileGap + LeaderAvatarSize + TileGap)
                .fillMaxWidth()
        )
    }
}

/** The podium gets the brand colour; everyone below it a quiet badge. */
@Composable
private fun RankBadge(rank: Int) {
    val podium = rank <= PODIUM_PLACES
    Surface(
        shape = CircleShape,
        color = if (podium) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.size(RankBadgeSize)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                rank.toString(),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = if (podium) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private const val PODIUM_PLACES = 3

// ── Formatting ───────────────────────────────────────────────────────────────

internal fun percentOf(rate: Double): Int = (rate * 100).roundToInt()

internal fun formatRating(value: Double): String = String.format(Locale.getDefault(), "%.1f", value)

/** The PDF's short form of a duration ("45m", "5h", "2d"). The screen writes it in words through `durationText`. */
internal fun formatDuration(hours: Double?): String = when {
    hours == null -> "–"
    hours < 1 -> "${(hours * 60).roundToInt()}m"
    hours < 48 -> "${hours.roundToInt()}h"
    else -> "${(hours / 24).roundToInt()}d"
}
