package com.clearchain.app.presentation.ngo.inventory

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.VolunteerActivism
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.clearchain.app.R
import com.clearchain.app.domain.model.InventoryItem
import com.clearchain.app.domain.model.InventoryStatus
import com.clearchain.app.presentation.components.daysUntil
import com.clearchain.app.presentation.components.expiryLabel
import com.clearchain.app.presentation.components.expiryTextColor
import com.clearchain.app.util.DateTimeUtils

/** What an item's dated line says, in which colour, beside which icon. */
data class InventoryStatusLine(val text: String, val color: Color, val icon: ImageVector)

/**
 * The item's dated line, shared by the list's rows and the details header: its expiry while in stock ("Expires
 * tomorrow"), else when it expired or went out.
 */
@Composable
fun inventoryStatusLine(item: InventoryItem): InventoryStatusLine = when (item.status) {
    InventoryStatus.ACTIVE -> {
        val days = remember(item.expiryDate) { daysUntil(item.expiryDate) }
        InventoryStatusLine(expiryLabel(days, item.expiryDate), expiryTextColor(days), Icons.Default.Event)
    }
    InventoryStatus.EXPIRED -> InventoryStatusLine(
        text = stringResource(R.string.inventory_expired_on, DateTimeUtils.formatDate(item.expiryDate)),
        color = MaterialTheme.colorScheme.error,
        icon = Icons.Default.EventBusy
    )
    InventoryStatus.DISTRIBUTED -> InventoryStatusLine(
        text = item.distributedAt
            ?.let { stringResource(R.string.inventory_distributed_on, DateTimeUtils.formatDate(it)) }
            ?: stringResource(R.string.status_distributed),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        icon = Icons.Default.VolunteerActivism
    )
}
