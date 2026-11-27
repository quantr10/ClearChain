package com.clearchain.app.presentation.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.clearchain.app.R
import com.clearchain.app.domain.model.OrganizationType
import com.clearchain.app.domain.model.PickupRequest
import com.clearchain.app.domain.model.PickupRequestStatus
import com.clearchain.app.util.DateTimeUtils

/** A request's headline and the line under it, as one viewer should read them. */
data class RequestStatusText(val headline: String, val line: String)

/**
 * Where [request] stands, worded for [viewer]. While someone still has to act, the headline says who it waits on
 * ("Waiting for Walmart to approve it", or "you" when it's the viewer's turn). Once it's finished, it names the
 * outcome, and the other party when they caused it; a cancellation names no one, since a job or a closed account can
 * cancel too. The line under it shows the one date the app has for that status.
 */
@Composable
fun requestStatusText(request: PickupRequest, viewer: OrganizationType): RequestStatusText {
    val grocery = request.groceryLabel()
    val ngo = request.ngoLabel()
    val headline = when (request.status) {
        PickupRequestStatus.PENDING -> if (viewer == OrganizationType.GROCERY) {
            stringResource(R.string.request_headline_you_approve)
        } else {
            stringResource(R.string.request_headline_wait_approve, grocery)
        }
        PickupRequestStatus.APPROVED -> if (viewer == OrganizationType.GROCERY) {
            stringResource(R.string.request_headline_you_prepare)
        } else {
            stringResource(R.string.request_headline_wait_prepare, grocery)
        }
        PickupRequestStatus.READY -> if (viewer == OrganizationType.NGO) {
            stringResource(R.string.request_headline_you_pickup)
        } else {
            stringResource(R.string.request_headline_wait_pickup, ngo)
        }
        PickupRequestStatus.COMPLETED -> if (viewer == OrganizationType.NGO) {
            stringResource(R.string.request_headline_picked_up)
        } else {
            stringResource(R.string.request_headline_picked_up_by, ngo)
        }
        PickupRequestStatus.CANCELLED -> stringResource(R.string.request_headline_cancelled)
        PickupRequestStatus.REJECTED -> if (viewer == OrganizationType.GROCERY) {
            stringResource(R.string.request_headline_rejected)
        } else {
            stringResource(R.string.request_headline_rejected_by, grocery)
        }
    }
    return RequestStatusText(headline = headline, line = requestStatusLine(request))
}

/** The grocery's name as the screens show it, or "Grocery store" when it's blank. */
@Composable
fun PickupRequest.groceryLabel(): String = groceryName.ifBlank { stringResource(R.string.label_grocery_party) }

/** The NGO's name as the screens show it, or "NGO" when it's blank. */
@Composable
fun PickupRequest.ngoLabel(): String = ngoName.ifBlank { stringResource(R.string.label_ngo_party) }

/** The one date the app has for the request's status. */
@Composable
private fun requestStatusLine(request: PickupRequest): String {
    val pickupLine = stringResource(
        R.string.label_pickup_on_at,
        DateTimeUtils.formatDate(request.pickupDate),
        request.pickupTime
    )
    return when (request.status) {
        PickupRequestStatus.PENDING -> stringResource(
            R.string.request_line_requested_at,
            DateTimeUtils.formatDate(request.createdAt),
            DateTimeUtils.formatTime(request.createdAt)
        )
        PickupRequestStatus.APPROVED, PickupRequestStatus.READY -> pickupLine
        PickupRequestStatus.COMPLETED -> {
            val pickedUp = (request.confirmedReceivedAt ?: request.markedPickedUpAt)?.takeIf { it.isNotBlank() }
            if (pickedUp == null) {
                pickupLine
            } else {
                stringResource(
                    R.string.request_line_picked_up_at,
                    DateTimeUtils.formatDate(pickedUp),
                    DateTimeUtils.formatTime(pickedUp)
                )
            }
        }
        PickupRequestStatus.CANCELLED, PickupRequestStatus.REJECTED -> stringResource(
            R.string.request_line_requested,
            DateTimeUtils.formatDate(request.createdAt)
        )
    }
}

/** Completed, Cancelled or Rejected. */
val PickupRequestStatus.isFinished: Boolean
    get() = this == PickupRequestStatus.COMPLETED ||
        this == PickupRequestStatus.CANCELLED ||
        this == PickupRequestStatus.REJECTED

/** Waits on the side that isn't [viewer]: the grocery's Ready, the NGO's Pending and Approved; never for ADMIN. */
fun PickupRequest.waitsOnOtherSide(viewer: OrganizationType): Boolean = when (viewer) {
    OrganizationType.GROCERY -> status == PickupRequestStatus.READY
    OrganizationType.NGO -> status == PickupRequestStatus.PENDING || status == PickupRequestStatus.APPROVED
    OrganizationType.ADMIN -> false
}
