package com.clearchain.app.presentation.components

import androidx.annotation.StringRes
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.clearchain.app.R
import com.clearchain.app.domain.model.OrganizationType
import com.clearchain.app.domain.model.PickupRequest
import com.clearchain.app.domain.model.PickupRequestStatus
import com.clearchain.app.ui.theme.StatusColors

/** The sections a request list is grouped into, by whose turn it is. Each viewer sees three of them. */
enum class RequestSection(@StringRes val label: Int, val icon: ImageVector) {
    NEEDS_ACTION(R.string.request_section_needs_action, Icons.Default.PendingActions),
    WAITING_FOR_PICKUP(R.string.request_section_waiting_for_pickup, Icons.Default.HourglassTop),
    READY_TO_PICK_UP(R.string.request_section_ready_to_pick_up, Icons.Default.Inventory2),
    WAITING_FOR_GROCERY(R.string.request_section_waiting_for_grocery, Icons.Default.HourglassTop),
    FINISHED(R.string.request_section_finished, Icons.Default.History)
}

/** The section heading's icon tint: the status colour of what's in it, or plain grey for finished requests. */
@Composable
private fun RequestSection.tint(): Color = when (this) {
    RequestSection.NEEDS_ACTION, RequestSection.WAITING_FOR_GROCERY -> StatusColors.Pending
    RequestSection.WAITING_FOR_PICKUP, RequestSection.READY_TO_PICK_UP -> StatusColors.Ready
    RequestSection.FINISHED -> MaterialTheme.colorScheme.onSurfaceVariant
}

/** Which of [viewer]'s sections [request] belongs to. An admin isn't a list viewer, so it gets the grocery's. */
private fun sectionOf(request: PickupRequest, viewer: OrganizationType): RequestSection {
    if (request.status.isFinished) return RequestSection.FINISHED
    return if (viewer == OrganizationType.NGO) {
        if (request.status == PickupRequestStatus.READY) {
            RequestSection.READY_TO_PICK_UP
        } else {
            RequestSection.WAITING_FOR_GROCERY
        }
    } else {
        if (request.status == PickupRequestStatus.READY) {
            RequestSection.WAITING_FOR_PICKUP
        } else {
            RequestSection.NEEDS_ACTION
        }
    }
}

/** [requests] grouped into [viewer]'s sections, in section order, each keeping the list's order. */
fun requestSections(
    requests: List<PickupRequest>,
    viewer: OrganizationType
): List<Pair<RequestSection, List<PickupRequest>>> {
    val order = if (viewer == OrganizationType.NGO) {
        listOf(RequestSection.READY_TO_PICK_UP, RequestSection.WAITING_FOR_GROCERY, RequestSection.FINISHED)
    } else {
        listOf(RequestSection.NEEDS_ACTION, RequestSection.WAITING_FOR_PICKUP, RequestSection.FINISHED)
    }
    val grouped = requests.groupBy { sectionOf(it, viewer) }
    return order.mapNotNull { section -> grouped[section]?.let { section to it } }
}

/** Each non-empty section as a [ListSectionHeading] item, then one [card] item per request (key: its id). */
fun LazyListScope.requestSectionItems(
    requests: List<PickupRequest>,
    viewer: OrganizationType,
    card: @Composable (PickupRequest) -> Unit
) {
    requestSections(requests, viewer).forEach { (section, sectionRequests) ->
        item(key = "section_${section.name}") {
            ListSectionHeading(
                icon = section.icon,
                iconTint = section.tint(),
                label = stringResource(section.label),
                count = sectionRequests.size,
                countLabel = R.plurals.n_requests
            )
        }
        items(sectionRequests, key = { it.id }) { request -> card(request) }
    }
}
