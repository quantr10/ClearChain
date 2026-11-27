package com.clearchain.app.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import com.clearchain.app.R
import com.clearchain.app.ui.theme.LabelGap
import com.clearchain.app.ui.theme.MinTouchTarget
import com.clearchain.app.ui.theme.RatingStar
import com.clearchain.app.ui.theme.RatingStarSize

/** The number of stars in a rating. */
private const val STAR_COUNT = 5

/**
 * Five stars showing [rating]: filled in [RatingStar] up to it, outlined in [emptyColor] after. Silent to screen
 * readers, because the caller names the rating in words.
 */
@Composable
fun RatingStars(
    rating: Int,
    starSize: Dp,
    modifier: Modifier = Modifier,
    emptyColor: Color = MaterialTheme.colorScheme.outline
) {
    Row(
        modifier = modifier.clearAndSetSemantics {},
        horizontalArrangement = Arrangement.spacedBy(LabelGap)
    ) {
        repeat(STAR_COUNT) { index ->
            val filled = index < rating
            Icon(
                imageVector = if (filled) Icons.Default.Star else Icons.Default.StarBorder,
                contentDescription = null,
                modifier = Modifier.size(starSize),
                tint = if (filled) RatingStar else emptyColor
            )
        }
    }
}

/**
 * Five star buttons to rate something, centred. Each is a full touch target named "Rate 4 stars", filled in
 * [RatingStar] up to [rating]; a tap calls [onRate] with its count.
 */
@Composable
fun RatingStarsInput(
    rating: Int,
    onRate: (stars: Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Row(
        modifier = modifier.fillMaxWidth().disabledIf(!enabled),
        horizontalArrangement = Arrangement.Center
    ) {
        repeat(STAR_COUNT) { index ->
            val stars = index + 1
            val filled = index < rating
            IconButton(
                onClick = { onRate(stars) },
                modifier = Modifier.size(MinTouchTarget),
                enabled = enabled
            ) {
                Icon(
                    imageVector = if (filled) Icons.Default.Star else Icons.Default.StarBorder,
                    contentDescription = pluralStringResource(R.plurals.cd_rate_n_stars, stars, stars),
                    modifier = Modifier.size(RatingStarSize),
                    tint = if (filled) RatingStar else MaterialTheme.colorScheme.outline
                )
            }
        }
    }
}
