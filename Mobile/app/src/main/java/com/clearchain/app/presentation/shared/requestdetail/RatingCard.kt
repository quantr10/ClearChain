package com.clearchain.app.presentation.shared.requestdetail

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.clearchain.app.R
import com.clearchain.app.presentation.components.ClearChainTextField
import com.clearchain.app.presentation.components.ConfirmDialog
import com.clearchain.app.presentation.components.RatingStarsInput
import com.clearchain.app.presentation.components.SectionCard
import com.clearchain.app.ui.theme.HeaderPadding
import com.clearchain.app.ui.theme.MinTouchTarget

/** The number of stars in a rating, which the dialog's width has to fit. */
private const val STARS = 5

/** Five stars to rate a completed pickup; tapping one calls [onRate] with its count. */
@Composable
fun RateYourPickupCard(onRate: (stars: Int) -> Unit) {
    SectionCard(stringResource(R.string.rate_pickup_title)) {
        RatingStarsInput(rating = 0, onRate = onRate)
        Text(
            text = stringResource(R.string.rate_pickup_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/**
 * Rates a pickup from [groceryName]: the stars, opening at [initialRating] (the star tapped on the card), the
 * score's word under them, and an optional comment. Send stays off without a rating and spins while sending; the
 * dialog can't be dismissed until the call settles. The rating and the comment survive a rotation.
 */
@Composable
fun RatingDialog(
    groceryName: String,
    initialRating: Int,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (rating: Int, comment: String?) -> Unit
) {
    var rating by rememberSaveable { mutableIntStateOf(initialRating) }
    var comment by rememberSaveable { mutableStateOf("") }
    val word = when (rating) {
        1 -> R.string.review_rating_poor
        2 -> R.string.review_rating_below_avg
        3 -> R.string.review_rating_average
        4 -> R.string.review_rating_good
        5 -> R.string.review_rating_excellent
        else -> null
    }

    ConfirmDialog(
        onDismiss = onDismiss,
        // Wide enough for five full-size star buttons inside the dialog's padding.
        modifier = Modifier.widthIn(min = MinTouchTarget * STARS + HeaderPadding * 2),
        icon = Icons.Default.Star,
        title = stringResource(R.string.rate_pickup_from, groceryName),
        confirmLabel = stringResource(R.string.cd_send),
        dismissLabel = stringResource(R.string.cancel),
        confirmEnabled = rating > 0 && !isSubmitting,
        confirmLoading = isSubmitting,
        dismissEnabled = !isSubmitting,
        dismissible = !isSubmitting,
        onConfirm = { onSubmit(rating, comment.ifBlank { null }) }
    ) {
        RatingStarsInput(rating = rating, onRate = { rating = it }, enabled = !isSubmitting)
        if (word != null) {
            Text(
                text = stringResource(word),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
        ClearChainTextField(
            value = comment,
            onValueChange = { comment = it },
            label = stringResource(R.string.label_comments),
            isOptional = true,
            placeholder = stringResource(R.string.hint_rating_comment),
            singleLine = false,
            minLines = 2,
            maxLines = 4,
            enabled = !isSubmitting,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
