package com.clearchain.app.presentation.shared.requestdetail

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.clearchain.app.R
import com.clearchain.app.domain.model.OrganizationType
import com.clearchain.app.domain.model.PickupRequest
import com.clearchain.app.domain.model.PickupRequestStatus
import com.clearchain.app.presentation.components.BottomActionBar
import com.clearchain.app.presentation.components.ClearChainButton
import com.clearchain.app.presentation.components.ClearChainOutlinedButton
import com.clearchain.app.presentation.components.EqualOrStackedRow
import com.clearchain.app.presentation.components.RequestAction

/**
 * The request's next step for [viewer], in a [BottomActionBar]; nothing when there's none. The grocery approves or
 * rejects a pending request and marks an approved one ready; the NGO cancels a pending request and confirms a ready
 * one. While [pendingAction] runs, its button spins and the others are off.
 */
@Composable
fun RequestDetailBar(
    request: PickupRequest,
    viewer: OrganizationType,
    isMyRequest: Boolean,
    pendingAction: RequestAction?,
    onApprove: () -> Unit,
    onReject: () -> Unit,
    onMarkReady: () -> Unit,
    onCancel: () -> Unit,
    onConfirmPickup: () -> Unit
) {
    if (!isMyRequest) return
    val idle = pendingAction == null
    val grocery = viewer == OrganizationType.GROCERY
    val ngo = viewer == OrganizationType.NGO
    when {
        grocery && request.status == PickupRequestStatus.PENDING -> BottomActionBar {
            EqualOrStackedRow(Modifier.fillMaxWidth()) {
                ClearChainOutlinedButton(
                    text = stringResource(R.string.reject),
                    onClick = onReject,
                    enabled = idle,
                    icon = Icons.Default.Close,
                    contentColor = MaterialTheme.colorScheme.error,
                    fillMaxWidth = true
                )
                ClearChainButton(
                    text = stringResource(R.string.approve),
                    onClick = onApprove,
                    enabled = idle,
                    loading = pendingAction == RequestAction.APPROVE,
                    icon = Icons.Default.Check
                )
            }
        }
        grocery && request.status == PickupRequestStatus.APPROVED -> BottomActionBar {
            ClearChainButton(
                text = stringResource(R.string.action_mark_ready),
                onClick = onMarkReady,
                enabled = idle,
                loading = pendingAction == RequestAction.MARK_READY,
                icon = Icons.Default.Check
            )
        }
        ngo && request.status == PickupRequestStatus.PENDING -> BottomActionBar {
            ClearChainOutlinedButton(
                text = stringResource(R.string.cancel_request),
                onClick = onCancel,
                enabled = idle,
                loading = pendingAction == RequestAction.CANCEL,
                icon = Icons.Default.Cancel,
                contentColor = MaterialTheme.colorScheme.error,
                fillMaxWidth = true
            )
        }
        ngo && request.status == PickupRequestStatus.READY -> BottomActionBar {
            ClearChainButton(
                text = stringResource(R.string.action_confirm_pickup_photo),
                onClick = onConfirmPickup,
                enabled = idle,
                icon = Icons.Default.PhotoCamera
            )
        }
    }
}
