package com.clearchain.app.presentation.shared.requestdetail

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import com.clearchain.app.R
import com.clearchain.app.presentation.components.ClearChainButtonDefaults
import com.clearchain.app.presentation.components.ClearChainSurfaceCard
import com.clearchain.app.presentation.components.RatingStars
import com.clearchain.app.presentation.components.SectionCard
import com.clearchain.app.ui.theme.CardPadding
import com.clearchain.app.ui.theme.CardShape
import com.clearchain.app.ui.theme.ControlIconSize
import com.clearchain.app.ui.theme.ControlPadding
import com.clearchain.app.ui.theme.IconTileSize
import com.clearchain.app.ui.theme.LabelGap
import com.clearchain.app.ui.theme.ListGap
import com.clearchain.app.ui.theme.TitleIconSize
import com.clearchain.app.util.DateTimeUtils

/**
 * A rating on a pickup, shown on its own: the score in a tile, the stars beside it with a word for
 * the score and the date underneath, then what was said. It says nothing about who wrote it, since
 * the card's [title] ("Your rating", "Rating from NGO") already does. Used for the NGO's own rating
 * and for the rating a grocery or an admin looks at, so all three read the same.
 */
@Composable
internal fun ReviewSection(
    title: String,
    rating: Int,
    comment: String?,
    createdAt: String
) {
    val word = when (rating) {
        1 -> R.string.review_rating_poor
        2 -> R.string.review_rating_below_avg
        3 -> R.string.review_rating_average
        4 -> R.string.review_rating_good
        5 -> R.string.review_rating_excellent
        else -> null
    }?.let { stringResource(it) }
    val date = DateTimeUtils.formatDate(createdAt)
    val description = stringResource(R.string.cd_rated_out_of_five, rating) + ", " + date

    SectionCard(title) {
        Row(
            // One announcement for the whole row instead of a number, five unlabeled icons and a date.
            modifier = Modifier
                .fillMaxWidth()
                .clearAndSetSemantics { contentDescription = description },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(CardPadding)
        ) {
            Surface(
                shape = CardShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(IconTileSize)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        String.format(LocalConfiguration.current.locales[0], "%.1f", rating.toFloat()),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(LabelGap)) {
                RatingStars(rating = rating, starSize = TitleIconSize)
                Text(
                    listOfNotNull(word, date).joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // The same grey block the dispute card uses for free text; a rating with no comment simply
        // has no block.
        comment?.takeIf { it.isNotBlank() }?.let { text ->
            ClearChainSurfaceCard {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = ClearChainButtonDefaults.Height)
                        .padding(horizontal = CardPadding, vertical = ControlPadding),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Text(
                        text,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

/** What a grocery sees before the NGO has rated: five faint stars and a line saying so. */
@Composable
internal fun NoReviewYet(hint: String) {
    Row(
        modifier = Modifier.clearAndSetSemantics { contentDescription = hint },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ListGap)
    ) {
        RatingStars(rating = 0, starSize = ControlIconSize, emptyColor = MaterialTheme.colorScheme.outlineVariant)
        // fill = false: the line takes only the room it needs but may wrap, so a longer translation
        // never pushes past the card edge.
        Text(
            hint,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f, fill = false)
        )
    }
}
