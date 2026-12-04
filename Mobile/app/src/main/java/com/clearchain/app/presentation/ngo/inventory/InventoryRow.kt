package com.clearchain.app.presentation.ngo.inventory

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.VolunteerActivism
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import com.clearchain.app.R
import com.clearchain.app.domain.model.InventoryItem
import com.clearchain.app.presentation.components.ClearChainCard
import com.clearchain.app.presentation.components.ClearChainOutlinedButton
import com.clearchain.app.presentation.components.CompactDetailRow
import com.clearchain.app.presentation.components.ProductThumbnail
import com.clearchain.app.presentation.components.SelectionCircleButton
import com.clearchain.app.presentation.components.inventoryCategoryLabel
import com.clearchain.app.presentation.components.quantityText
import com.clearchain.app.ui.theme.BorderWidth
import com.clearchain.app.ui.theme.CardPadding
import com.clearchain.app.ui.theme.LabelGap
import com.clearchain.app.ui.theme.ListingThumbnailSize

/**
 * One item in the inventory list: its picture, name, quantity and category, and its dated line.
 *
 * A tap calls [onOpen] and a long-press [onSelect] (no long-press when it's null). [onDistribute] adds the labelled
 * Distribute button. While the list is selecting, [selected] is non-null and the whole row is one checkbox that calls
 * [onToggleSelected].
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun InventoryRow(
    item: InventoryItem,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    onSelect: (() -> Unit)? = null,
    onDistribute: (() -> Unit)? = null,
    selected: Boolean? = null,
    onToggleSelected: () -> Unit = {}
) {
    val selecting = selected != null
    val openLabel = stringResource(R.string.cd_open_inventory_item)
    val selectLabel = stringResource(R.string.action_select)
    val interaction = if (selecting) {
        Modifier.toggleable(value = selected == true, role = Role.Checkbox, onValueChange = { onToggleSelected() })
    } else {
        Modifier.combinedClickable(
            onClick = onOpen,
            onClickLabel = openLabel,
            onLongClick = onSelect,
            onLongClickLabel = if (onSelect != null) selectLabel else null
        )
    }
    val quantity = quantityText(item.quantity, item.unit)
    val category = inventoryCategoryLabel(item.category)
    val line = inventoryStatusLine(item)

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
            ProductThumbnail(imageUrl = item.photoUrl, contentDescription = null, size = ListingThumbnailSize)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(LabelGap)) {
                Text(
                    text = item.productName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (category.isBlank()) quantity else "$quantity · $category",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                CompactDetailRow(icon = line.icon, text = line.text, textColor = line.color)
                if (onDistribute != null && !selecting) {
                    ClearChainOutlinedButton(
                        text = stringResource(R.string.action_distribute),
                        onClick = onDistribute,
                        modifier = Modifier.align(Alignment.End),
                        icon = Icons.Default.VolunteerActivism,
                        contentDescription = stringResource(R.string.cd_distribute_named, item.productName)
                    )
                }
            }
        }
    }
}
