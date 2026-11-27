package com.clearchain.app.presentation.shared.requestdetail

import com.clearchain.app.data.remote.api.PublicProfileData
import com.clearchain.app.data.remote.dto.*
import com.clearchain.app.domain.model.OrganizationType
import com.clearchain.app.domain.model.PickupRequest
import com.clearchain.app.presentation.components.*

private const val PICKUP_CHECKLIST_SIZE = 5

// ── State ────────────────────────────────────────────────────────────────────

data class RequestDetailState(
    val request: PickupRequest? = null,
    val isLoading: Boolean = false,
    val error: String? = null,
    val currentUserId: String? = null,
    val currentUserType: OrganizationType? = null,
    val pendingAction: RequestAction? = null,
    val showRejectDialog: Boolean = false,
    val checkedItems: Set<Int> = emptySet(),
    val messages: List<MessageData> = emptyList(),
    val messageInput: String = "",
    val isSendingMessage: Boolean = false,
    val isLoadingMessages: Boolean = false,
    val myReview: ReviewData? = null,
    val ngoReview: ReviewData? = null,
    /** The review lookup failed: hide the rating prompt / "not rated yet" rather than guess. */
    val reviewLoadFailed: Boolean = false,
    val isSubmittingReview: Boolean = false,
    val showRatingSheet: Boolean = false,
    val isGeneratingReceipt: Boolean = false,
    val groceryProfile: PublicProfileData? = null,
    // NGO dispute on this pickup. The button stays hidden until disputeChecked, so a slow or failed
    // lookup can't invite a second report.
    val myDispute: MyDisputeData? = null,
    val disputeChecked: Boolean = false,
    val showDisputeSheet: Boolean = false,
    val isSubmittingDispute: Boolean = false,
    // Admin's view of the dispute on this pickup, plus the actions that move it along.
    val adminDispute: DisputeListItemData? = null,
    val showResolveDialog: Boolean = false,
    val resolveOutcome: String = "resolved_ngo",
    val resolveGroceryStatement: String = "",
    val resolveNote: String = "",
    val isResolving: Boolean = false
) {
    val allChecked: Boolean get() = checkedItems.size == PICKUP_CHECKLIST_SIZE
}
