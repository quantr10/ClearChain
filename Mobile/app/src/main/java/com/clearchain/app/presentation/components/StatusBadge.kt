package com.clearchain.app.presentation.components

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.clearchain.app.R
import com.clearchain.app.domain.model.*
import com.clearchain.app.ui.theme.BadgeVPadding
import com.clearchain.app.ui.theme.ControlPadding
import com.clearchain.app.ui.theme.StatusColors

data class BadgeStyle(
    val backgroundColor: Color,
    val contentColor: Color,
    val label: String,
    val icon: ImageVector? = null
)

@Composable
fun StatusBadge(
    label: String,
    backgroundColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null
) {
    Surface(
        color = backgroundColor,
        shape = MaterialTheme.shapes.extraSmall,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            icon?.let {
                Icon(
                    it,
                    contentDescription = null,
                    modifier = Modifier.size(12.dp),
                    tint = contentColor
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = contentColor
            )
        }
    }
}

@Composable
fun PickupStatusBadge(status: PickupRequestStatus) {
    val style = when (status) {
        PickupRequestStatus.PENDING -> BadgeStyle(StatusColors.PendingBg, StatusColors.PendingOnBg, stringResource(R.string.status_pending), Icons.Default.Schedule)
        PickupRequestStatus.APPROVED -> BadgeStyle(StatusColors.ApprovedBg, StatusColors.ApprovedOnBg, stringResource(R.string.status_approved), Icons.Default.ThumbUp)
        PickupRequestStatus.READY -> BadgeStyle(StatusColors.ReadyBg, StatusColors.ReadyOnBg, stringResource(R.string.status_ready), Icons.Default.CheckCircle)
        PickupRequestStatus.COMPLETED -> BadgeStyle(StatusColors.CompletedBg, StatusColors.CompletedOnBg, stringResource(R.string.status_completed), Icons.Default.Done)
        PickupRequestStatus.CANCELLED -> BadgeStyle(StatusColors.RejectedBg, StatusColors.RejectedOnBg, stringResource(R.string.status_cancelled), Icons.Default.Cancel)
        PickupRequestStatus.REJECTED -> BadgeStyle(StatusColors.RejectedBg, StatusColors.RejectedOnBg, stringResource(R.string.status_rejected), Icons.Default.Block)
    }
    StatusBadge(style.label, style.backgroundColor, style.contentColor, icon = style.icon)
}

@Composable
fun ListingStatusBadge(status: ListingStatus) {
    val style = when (status) {
        ListingStatus.AVAILABLE -> BadgeStyle(StatusColors.AvailableBg, StatusColors.AvailableOnBg, stringResource(R.string.status_available), Icons.Default.CheckCircle)
        ListingStatus.RESERVED -> BadgeStyle(StatusColors.ReservedBg, StatusColors.ReservedOnBg, stringResource(R.string.status_reserved), Icons.Default.Lock)
        ListingStatus.COMPLETED -> BadgeStyle(StatusColors.CompletedBg, StatusColors.CompletedOnBg, stringResource(R.string.status_completed), Icons.Default.Done)
        ListingStatus.EXPIRED -> BadgeStyle(StatusColors.ExpiredBg, StatusColors.ExpiredOnBg, stringResource(R.string.status_expired), Icons.Default.Warning)
        ListingStatus.ARCHIVED -> BadgeStyle(StatusColors.ExpiredBg, StatusColors.ExpiredOnBg, stringResource(R.string.status_archived), Icons.Default.Archive)
    }
    StatusBadge(style.label, style.backgroundColor, style.contentColor, icon = style.icon)
}

@Composable
fun InventoryStatusBadge(status: InventoryStatus) {
    val style = when (status) {
        InventoryStatus.ACTIVE -> BadgeStyle(StatusColors.AvailableBg, StatusColors.AvailableOnBg, stringResource(R.string.status_active), Icons.Default.Inventory)
        InventoryStatus.DISTRIBUTED -> BadgeStyle(StatusColors.DistributedBg, StatusColors.DistributedOnBg, stringResource(R.string.status_distributed), Icons.Default.Done)
        InventoryStatus.EXPIRED -> BadgeStyle(StatusColors.ExpiredBg, StatusColors.ExpiredOnBg, stringResource(R.string.status_expired), Icons.Default.Warning)
    }
    StatusBadge(style.label, style.backgroundColor, style.contentColor, icon = style.icon)
}

// ── Category chip ───────────────────────────────────────────────────────────

/** A listing's food category, as the grey chip shared by listings and inventory. */
@Composable
fun CategoryBadge(category: FoodCategory, modifier: Modifier = Modifier) {
    CategoryChip(text = stringResource(category.labelResId), modifier = modifier)
}

/**
 * An inventory item's category, stored as text. A known category shows its translated name; any other text is
 * shown formatted.
 */
@Composable
fun InventoryCategoryBadge(
    category: String,
    modifier: Modifier = Modifier
) {
    CategoryChip(text = inventoryCategoryLabel(category), modifier = modifier)
}

/** An inventory item's category as text: a known [FoodCategory] translated, anything else formatted, blank as "". */
@Composable
fun inventoryCategoryLabel(category: String): String {
    val known = FoodCategory.entries.firstOrNull { it.name.equals(category.trim(), ignoreCase = true) }
    return if (known != null) stringResource(known.labelResId) else formatCategoryName(category)
}

/** The category chip: on-surface text on surface-variant, with no icon, the same in both themes' roles. */
@Composable
private fun CategoryChip(text: String, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = MaterialTheme.shapes.extraSmall,
        modifier = modifier
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = ControlPadding, vertical = BadgeVPadding),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

/** "PACKAGED_GOODS" → "Packaged goods": a category text the app doesn't know, made readable. */
private fun formatCategoryName(category: String): String {
    val normalized = category
        .trim()
        .replace('_', ' ')
        .lowercase()

    return normalized.replaceFirstChar { char ->
        if (char.isLowerCase()) char.titlecase() else char.toString()
    }
}
