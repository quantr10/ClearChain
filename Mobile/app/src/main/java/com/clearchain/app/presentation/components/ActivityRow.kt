package com.clearchain.app.presentation.components

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.clearchain.app.R
import com.clearchain.app.data.remote.dto.ActivityItemData
import com.clearchain.app.domain.model.OrganizationType
import com.clearchain.app.domain.model.PickupRequestStatus
import com.clearchain.app.presentation.navigation.Screen
import com.clearchain.app.ui.theme.ActivityDiscSize
import com.clearchain.app.ui.theme.Alpha
import com.clearchain.app.ui.theme.BorderWidth
import com.clearchain.app.ui.theme.ControlIconSize
import com.clearchain.app.ui.theme.LabelGap
import com.clearchain.app.ui.theme.ListGap
import com.clearchain.app.ui.theme.MinTouchTarget
import com.clearchain.app.ui.theme.ThumbnailShape
import com.clearchain.app.ui.theme.TileGap
import com.clearchain.app.util.DateTimeUtils

/** What an activity row is about, from the API's `kind`: its icon and what tapping it opens. */
private enum class ActivityKind(val key: String, val icon: ImageVector, @StringRes val clickLabel: Int) {
    REQUEST("request", Icons.Default.LocalShipping, R.string.cd_open_request_details),
    LISTING("listing", Icons.Default.AddCircle, R.string.cd_open_listing_details),
    INVENTORY("inventory", Icons.Default.Inventory, R.string.cd_open_inventory_item);

    companion object {
        /** The kind for [key], or null for one this version of the app doesn't know. */
        fun of(key: String): ActivityKind? = entries.find { it.key == key }
    }
}

/** A request status from the API's lowercase key; null for one the app doesn't know. */
fun pickupRequestStatusOf(key: String?): PickupRequestStatus? =
    PickupRequestStatus.entries.find { it.name.equals(key, ignoreCase = true) }

/** Where a row leads: request details, listing details or the inventory item; null when it can't be opened. */
fun ActivityItemData.route(): String? {
    val id = relatedId?.takeIf { it.isNotBlank() } ?: return null
    return when (ActivityKind.of(kind)) {
        ActivityKind.REQUEST -> Screen.RequestDetail.createRoute(id)
        ActivityKind.LISTING -> Screen.ListingDetail.createRoute(id)
        ActivityKind.INVENTORY -> Screen.InventoryDetail.createRoute(id)
        null -> null
    }
}

/**
 * One activity row, written by the app in the chosen language: the food on one line, then what
 * happened and how long ago. A request row also shows its status now, beside the time it was
 * requested. The row is read as one item and opens [ActivityItemData.route] through [onOpen].
 */
@Composable
fun ActivityRow(
    item: ActivityItemData,
    viewer: OrganizationType,
    onOpen: (route: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val kind = ActivityKind.of(item.kind)
    val status = if (kind == ActivityKind.REQUEST) pickupRequestStatusOf(item.status) else null
    val route = item.route()
    val names = item.itemNames.filter { it.isNotBlank() }.joinToString(", ")
    val detail = activityDetail(item, kind, viewer)
    val clickLabel = stringResource(kind?.clickLabel ?: R.string.cd_open_request_details)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(ThumbnailShape)
            .then(
                if (route != null) {
                    Modifier.clickable(role = Role.Button, onClickLabel = clickLabel) { onOpen(route) }
                } else {
                    Modifier.semantics(mergeDescendants = true) {}
                }
            )
            .heightIn(min = MinTouchTarget)
            .padding(vertical = ListGap),
        horizontalArrangement = Arrangement.spacedBy(TileGap),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .size(ActivityDiscSize)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = Alpha.TileTint)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = kind?.icon ?: Icons.Default.History,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(ControlIconSize)
            )
        }
        BadgeBesideOrBelow(
            modifier = Modifier.weight(1f),
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(LabelGap)) {
                    if (names.isNotEmpty()) {
                        Text(
                            text = names,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            badge = { status?.let { PickupStatusBadge(it) } }
        )
    }
}

/** [items] as [ActivityRow]s with a divider between each two, for a column that doesn't scroll itself. */
@Composable
fun ActivityRows(items: List<ActivityItemData>, viewer: OrganizationType, onOpen: (String) -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        items.forEachIndexed { index, item ->
            if (index > 0) {
                HorizontalDivider(thickness = BorderWidth, color = MaterialTheme.colorScheme.outlineVariant)
            }
            ActivityRow(item = item, viewer = viewer, onOpen = onOpen)
        }
    }
}

/**
 * The row's second line: what happened and how long ago. A request names the other party (the
 * grocery reads "Requested by", the NGO "Requested from"); a listing or inventory row gives its
 * amount. Without the facts it needs, the line is the time alone.
 */
@Composable
private fun activityDetail(item: ActivityItemData, kind: ActivityKind?, viewer: OrganizationType): String {
    val time = DateTimeUtils.getTimeAgo(LocalContext.current, item.timestamp)
    return when (kind) {
        ActivityKind.REQUEST -> {
            val party = item.partyName?.takeIf { it.isNotBlank() }
                ?: stringResource(if (viewer == OrganizationType.NGO) R.string.label_grocery_party else R.string.label_ngo_party)
            val line = if (viewer == OrganizationType.NGO) R.string.activity_requested_from else R.string.activity_requested_by
            stringResource(line, party, time)
        }
        ActivityKind.LISTING, ActivityKind.INVENTORY -> {
            val amount = item.amountText() ?: return time
            val line = if (kind == ActivityKind.LISTING) R.string.activity_listed else R.string.activity_added_to_inventory
            stringResource(line, amount, time)
        }
        null -> time
    }
}

/** "12 pieces" or "2.5 kg": the quantity, with no decimals when whole, then the unit as stored. */
private fun ActivityItemData.amountText(): String? {
    val number = quantity?.let { if (it % 1.0 == 0.0) it.toLong().toString() else it.toString() }
    return listOfNotNull(number, unit?.takeIf { it.isNotBlank() }).joinToString(" ").ifBlank { null }
}
