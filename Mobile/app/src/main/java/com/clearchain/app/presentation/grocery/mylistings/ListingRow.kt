package com.clearchain.app.presentation.grocery.mylistings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import com.clearchain.app.R
import com.clearchain.app.domain.model.Listing
import com.clearchain.app.domain.model.ListingStatus
import com.clearchain.app.presentation.components.ClearChainActionIconButton
import com.clearchain.app.presentation.components.ClearChainCard
import com.clearchain.app.presentation.components.CompactDetailRow
import com.clearchain.app.presentation.components.ProductThumbnail
import com.clearchain.app.presentation.components.SelectionCircleButton
import com.clearchain.app.presentation.components.daysUntil
import com.clearchain.app.presentation.components.expiryLabel
import com.clearchain.app.presentation.components.expiryTextColor
import com.clearchain.app.ui.theme.BorderWidth
import com.clearchain.app.ui.theme.CardPadding
import com.clearchain.app.ui.theme.LabelGap
import com.clearchain.app.ui.theme.ListingThumbnailSize

/**
 * One of the grocery's own listings in My listings: its picture, title, quantity and category, and expiry.
 *
 * A tap calls [onOpen] and a long-press [onSelect] (no long-press when it's null). [onEdit] adds the pencil. While
 * the list is selecting, [selected] is non-null and the whole row is one checkbox that calls [onToggleSelected].
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ListingRow(
    listing: Listing,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    onSelect: (() -> Unit)? = null,
    onEdit: (() -> Unit)? = null,
    selected: Boolean? = null,
    onToggleSelected: () -> Unit = {}
) {
    val selecting = selected != null
    val daysUntilExpiry = remember(listing.expiryDate) { daysUntil(listing.expiryDate) }
    val selectLabel = stringResource(R.string.action_select)
    val interaction = if (selecting) {
        Modifier.toggleable(value = selected == true, role = Role.Checkbox, onValueChange = { onToggleSelected() })
    } else {
        Modifier.combinedClickable(
            onClick = onOpen,
            onLongClick = onSelect,
            onLongClickLabel = if (onSelect != null) selectLabel else null
        )
    }
    val quantity = if (listing.status == ListingStatus.RESERVED) {
        stringResource(R.string.listing_quantity_reserved, listing.quantity, listing.unit)
    } else {
        "${listing.quantity} ${listing.unit}"
    }

    ClearChainCard(
        modifier = modifier,
        border = if (selected == true) BorderStroke(BorderWidth, MaterialTheme.colorScheme.primary) else null
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(interaction)
                .padding(CardPadding),
            horizontalArrangement = Arrangement.spacedBy(CardPadding),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (selecting) {
                SelectionCircleButton(checked = selected == true, onCheckedChange = null)
            }
            ProductThumbnail(imageUrl = listing.imageUrl, contentDescription = null, size = ListingThumbnailSize)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(LabelGap)) {
                Row(verticalAlignment = Alignment.Top) {
                    Text(
                        text = listing.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    if (onEdit != null && !selecting) {
                        ClearChainActionIconButton(
                            icon = Icons.Default.Edit,
                            contentDescription = stringResource(R.string.cd_edit_named, listing.title),
                            onClick = onEdit
                        )
                    }
                }
                Text(
                    text = "$quantity · ${stringResource(listing.category.labelResId)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (listing.expiryDate.isNotBlank()) {
                    CompactDetailRow(
                        icon = Icons.Default.CalendarToday,
                        text = expiryLabel(daysUntilExpiry, listing.expiryDate),
                        textColor = expiryTextColor(daysUntilExpiry)
                    )
                }
            }
        }
    }
}
