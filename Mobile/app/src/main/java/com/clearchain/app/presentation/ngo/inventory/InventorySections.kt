package com.clearchain.app.presentation.ngo.inventory

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Warning
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.clearchain.app.R
import com.clearchain.app.domain.model.InventoryItem
import com.clearchain.app.domain.model.InventoryStatus
import com.clearchain.app.presentation.components.EXPIRING_SOON_DAYS
import com.clearchain.app.presentation.components.daysUntil
import com.clearchain.app.ui.theme.ExpiryColors
import com.clearchain.app.ui.theme.StatusColors

/** The inventory list's groups, in the order they're shown, each with its heading's label, icon and tint. */
enum class InventorySection(@StringRes val label: Int, val icon: ImageVector, val tint: Color) {
    EXPIRING_SOON(R.string.listing_expiring_soon, Icons.Default.Schedule, ExpiryColors.Soon),
    IN_STOCK(R.string.status_in_stock, Icons.Default.Inventory2, StatusColors.Available),
    EXPIRED(R.string.status_expired, Icons.Default.Warning, StatusColors.Expired),
    DISTRIBUTED(R.string.status_distributed, Icons.Default.Done, StatusColors.Distributed)
}

/**
 * Food in stock within three days of its date, or already past it (the expiry job hasn't caught it yet), is
 * expiring soon. An unreadable date isn't.
 */
private fun InventoryItem.section(): InventorySection = when (status) {
    InventoryStatus.ACTIVE ->
        if (daysUntil(expiryDate) <= EXPIRING_SOON_DAYS) InventorySection.EXPIRING_SOON else InventorySection.IN_STOCK
    InventoryStatus.EXPIRED -> InventorySection.EXPIRED
    InventoryStatus.DISTRIBUTED -> InventorySection.DISTRIBUTED
}

/** [items] grouped by section, sections in order, each keeping the items' order; empty sections are left out. */
fun groupBySection(items: List<InventoryItem>): List<Pair<InventorySection, List<InventoryItem>>> {
    val grouped = items.groupBy { it.section() }
    return InventorySection.entries.mapNotNull { section -> grouped[section]?.let { section to it } }
}
