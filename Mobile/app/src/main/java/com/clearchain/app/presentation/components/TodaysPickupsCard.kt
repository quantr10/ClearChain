package com.clearchain.app.presentation.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.clearchain.app.R
import com.clearchain.app.data.remote.dto.UpcomingPickupData
import com.clearchain.app.domain.model.OrganizationType
import com.clearchain.app.ui.theme.BorderWidth
import com.clearchain.app.ui.theme.LabelGap
import com.clearchain.app.ui.theme.ListGap
import com.clearchain.app.ui.theme.MinTouchTarget
import com.clearchain.app.ui.theme.ThumbnailShape
import com.clearchain.app.ui.theme.TileGap

/** How many of today's pickups the card lists before "View all". */
private const val PICKUPS_ON_CARD = 3

/**
 * "Today's pickups": the approved and ready pickups due today, three at a time, then "View all N
 * pickups". Each row opens its request through [onOpenRequest].
 */
@Composable
fun TodaysPickupsCard(
    pickups: List<UpcomingPickupData>,
    viewer: OrganizationType,
    onOpenRequest: (requestId: String) -> Unit,
    onViewAll: () -> Unit
) {
    DashboardSection(title = stringResource(R.string.section_todays_pickups)) {
        pickups.take(PICKUPS_ON_CARD).forEachIndexed { index, pickup ->
            if (index > 0) {
                HorizontalDivider(thickness = BorderWidth, color = MaterialTheme.colorScheme.outlineVariant)
            }
            PickupRow(pickup = pickup, viewer = viewer, onClick = { onOpenRequest(pickup.id) })
        }
        if (pickups.size > PICKUPS_ON_CARD) {
            Spacer(Modifier.height(ListGap))
            ClearChainOutlinedButton(
                text = pluralStringResource(R.plurals.view_all_pickups, pickups.size, pickups.size),
                onClick = onViewAll,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/** One pickup: its time, the food, the other party and its status, read as one item. */
@Composable
private fun PickupRow(pickup: UpcomingPickupData, viewer: OrganizationType, onClick: () -> Unit) {
    val names = pickup.itemNames.filter { it.isNotBlank() }.joinToString(", ")
    val party = if (viewer == OrganizationType.NGO) {
        pickup.groceryName.ifBlank { stringResource(R.string.label_grocery_party) }
    } else {
        pickup.ngoName.ifBlank { stringResource(R.string.label_ngo_party) }
    }
    val status = pickupRequestStatusOf(pickup.status)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ThumbnailShape)
            .clickable(
                role = Role.Button,
                onClickLabel = stringResource(R.string.cd_open_request_details),
                onClick = onClick
            )
            .heightIn(min = MinTouchTarget)
            .padding(vertical = ListGap),
        horizontalArrangement = Arrangement.spacedBy(TileGap),
        verticalAlignment = Alignment.Top
    ) {
        pickup.pickupTime?.takeIf { it.isNotBlank() }?.let { time ->
            Text(
                text = time,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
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
                        text = party,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            badge = { status?.let { PickupStatusBadge(it) } }
        )
    }
}
