package com.clearchain.app.presentation.shared.requestdetail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.clearchain.app.R
import com.clearchain.app.domain.model.PickupRequest
import com.clearchain.app.presentation.components.ExpiryDetailRow
import com.clearchain.app.presentation.components.ProductThumbnail
import com.clearchain.app.presentation.components.SectionCard
import com.clearchain.app.presentation.components.isFinished
import com.clearchain.app.ui.theme.BorderWidth
import com.clearchain.app.ui.theme.ControlPadding
import com.clearchain.app.ui.theme.LabelGap
import com.clearchain.app.ui.theme.ListGap

/** One food line of a request, whether it came from a cart item or from a request made before carts. */
private data class RequestedFood(
    val title: String,
    val quantity: Int,
    val unit: String,
    val expiryDate: String?,
    val photoUrl: String?
)

/**
 * What a request asks for: each item's photo, title, expiry and quantity, with the count in the header ("2 items").
 * Expiry dates keep their warning colours only while the request is active. A request made before carts shows
 * its own listing as the one item.
 */
@Composable
fun RequestItemsCard(request: PickupRequest) {
    val foods = if (request.items.isEmpty()) {
        listOf(
            RequestedFood(
                request.listingTitle,
                request.requestedQuantity,
                request.listingUnit,
                request.listingExpiryDate,
                null
            )
        )
    } else {
        request.items.map {
            RequestedFood(it.listingTitle, it.requestedQuantity, it.listingUnit, it.listingExpiryDate, it.listingPhotoUrl)
        }
    }

    SectionCard(
        title = stringResource(R.string.cart_requested_items),
        action = {
            Text(
                text = pluralStringResource(R.plurals.n_items, foods.size, foods.size),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    ) {
        foods.forEachIndexed { index, food ->
            if (index > 0) {
                HorizontalDivider(thickness = BorderWidth, color = MaterialTheme.colorScheme.outlineVariant)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(ListGap),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ProductThumbnail(imageUrl = food.photoUrl, contentDescription = null)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(LabelGap)) {
                    Text(
                        text = food.title,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    ExpiryDetailRow(food.expiryDate, muted = request.status.isFinished)
                }
                Surface(
                    shape = MaterialTheme.shapes.extraSmall,
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = if (food.unit.isBlank()) "${food.quantity}" else "${food.quantity} ${food.unit}",
                        modifier = Modifier.padding(horizontal = ControlPadding, vertical = LabelGap),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }
    }
}
