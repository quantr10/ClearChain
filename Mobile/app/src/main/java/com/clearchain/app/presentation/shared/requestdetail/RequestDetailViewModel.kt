package com.clearchain.app.presentation.shared.requestdetail

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.core.content.edit
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.clearchain.app.R
import com.clearchain.app.data.remote.api.*
import com.clearchain.app.data.remote.dto.*
import com.clearchain.app.data.remote.signalr.SignalRService
import com.clearchain.app.di.ApplicationScope
import com.clearchain.app.domain.model.OrganizationType
import com.clearchain.app.domain.model.PickupRequestStatus
import com.clearchain.app.domain.usecase.auth.GetCurrentUserUseCase
import com.clearchain.app.domain.usecase.pickuprequest.ConfirmPickupUseCase
import com.clearchain.app.presentation.components.*
import com.clearchain.app.presentation.dispute.NgoDisputeReason
import com.clearchain.app.util.ImageUtils
import com.clearchain.app.util.PickupReceiptPdf
import com.clearchain.app.util.UiEvent
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody

// ── ViewModel ────────────────────────────────────────────────────────────────

@HiltViewModel
class RequestDetailViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val pickupRequestApi: PickupRequestApi,
    private val messageApi: MessageApi,
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val confirmPickupUseCase: ConfirmPickupUseCase,
    private val reviewApi: ReviewApi,
    private val organizationApi: OrganizationApi,
    private val disputeApi: DisputeApi,
    private val signalRService: SignalRService,
    @ApplicationScope private val applicationScope: CoroutineScope
) : ViewModel() {

    private val _state = MutableStateFlow(RequestDetailState())
    val state: StateFlow<RequestDetailState> = _state.asStateFlow()

    private val _uiEvent = Channel<UiEvent>()
    val uiEvent = _uiEvent.receiveAsFlow()

    /**
     * In-session guard: keeps the auto-sheet from firing more than once, even if loadMyReview
     * runs again (e.g. after submitReview).
     */
    private var autoSheetShownFor: String? = null

    /** Room this screen joined, so it can be left when the screen goes away. */
    private var joinedRequestId: String? = null

    init {
        viewModelScope.launch {
            getCurrentUserUseCase().first()?.let { user ->
                _state.update { it.copy(currentUserId = user.id, currentUserType = user.type) }
            }
        }
    }

    override fun onCleared() {
        joinedRequestId?.let { requestId ->
            applicationScope.launch {
                signalRService.leavePickupRequestRoom(requestId)
            }
        }
    }

    /**
     * Keeps this screen in step with the other party. Both sides of a pickup are usually looking
     * at this screen at the same time — the grocery marking it ready while the NGO waits — so a
     * status change has to land here without a manual refresh.
     */
    private fun observeSignalR(requestId: String) {
        if (joinedRequestId == requestId) return

        // The server broadcasts detail updates to `pickup_{id}`, a group with no members until
        // a client joins it.
        viewModelScope.launch { signalRService.joinPickupRequestRoom(requestId) }
        joinedRequestId = requestId

        viewModelScope.launch {
            signalRService.pickupRequestUpdated.collect { data ->
                if (data.id == requestId) refreshRequest(requestId)
            }
        }
        viewModelScope.launch {
            signalRService.pickupRequestStatusChanged.collect { notification ->
                if (notification.request.id == requestId) refreshRequest(requestId)
            }
        }
        viewModelScope.launch {
            signalRService.pickupRequestCancelled.collect { data ->
                if (data.id == requestId) refreshRequest(requestId)
            }
        }
    }

    /** Reloads quietly — no spinner, since the screen already has content on it. */
    private fun refreshRequest(requestId: String) {
        viewModelScope.launch {
            runCatching { pickupRequestApi.getPickupRequestById(requestId) }
                .onSuccess { response ->
                    _state.update { it.copy(request = response.data.toDomain()) }
                }
        }
    }

    fun loadRequest(requestId: String) {
        observeSignalR(requestId)
        partialFailureReported = false
        viewModelScope.launch {
            // A reload (after an action, or a live update) keeps the current request on screen.
            _state.update { it.copy(isLoading = it.request == null, error = null) }
            try {
                val response = pickupRequestApi.getPickupRequestById(requestId)
                val req = response.data.toDomain()
                _state.update { it.copy(request = req, isLoading = false) }
                // Only the request's two parties can read its messages; the server refuses anyone else, and an
                // admin's every visit would end in "Some details couldn't be loaded."
                val myId = _state.value.currentUserId
                    ?: getCurrentUserUseCase().first()?.id?.also { id -> _state.update { it.copy(currentUserId = id) } }
                if (myId == req.ngoId || myId == req.groceryId) loadMessages(requestId)
                // The user is read from storage in init, so on a fast response it may not be in the
                // state yet; wait for it rather than skipping the role-specific loads.
                val userType = _state.value.currentUserType
                    ?: getCurrentUserUseCase().first()?.type?.also { type ->
                        _state.update { it.copy(currentUserType = type) }
                    }
                if (userType == OrganizationType.NGO) {
                    loadGroceryProfile(req.groceryId)
                    loadMyDispute(requestId)
                }
                if (userType == OrganizationType.ADMIN) {
                    loadAdminDispute(requestId)
                }
                if (req.status == PickupRequestStatus.COMPLETED) {
                    if (userType == OrganizationType.NGO) {
                        loadMyReview(requestId)
                    } else if (userType == OrganizationType.GROCERY || userType == OrganizationType.ADMIN) {
                        loadNgoReview(requestId, req.ngoId)
                    }
                }
            } catch (e: Exception) {
                val msg = e.message ?: context.getString(R.string.error_failed_load_request)
                if (_state.value.request == null) {
                    _state.update { it.copy(error = msg, isLoading = false) }
                } else {
                    _state.update { it.copy(isLoading = false) }
                    _uiEvent.send(UiEvent.ShowSnackbar(msg))
                }
            }
        }
    }

    fun loadMyReview(requestId: String) {
        viewModelScope.launch {
            try {
                // Read in init, so on a fast response it may not be in the state yet.
                val me = _state.value.currentUserId ?: getCurrentUserUseCase().first()?.id
                val mine = reviewApi.getReviewsForPickup(requestId).data.find { it.reviewerId == me }
                _state.update { it.copy(myReview = mine, reviewLoadFailed = false) }

                // Only evaluate the auto-sheet once per ViewModel instance.
                // autoSheetShownFor acts as an in-session guard so coroutine races
                // can never trigger the sheet twice even if loadMyReview is called again.
                if (autoSheetShownFor != requestId) {
                    autoSheetShownFor = requestId
                    val prefs = context.getSharedPreferences("request_detail_prefs", Context.MODE_PRIVATE)
                    val seenKey = "seen_complete_$requestId"
                    if (!prefs.getBoolean(seenKey, false)) {
                        // commit() writes synchronously so the flag survives rapid ViewModel recreation.
                        prefs.edit(commit = true) { putBoolean(seenKey, true) }
                        _state.update { it.copy(showAutoRatingSheet = true) }
                    }
                }
            } catch (_: Exception) {
                _state.update { it.copy(reviewLoadFailed = true) }
                reportPartialFailure()
            }
        }
    }

    /** The rating the NGO gave this pickup, for the grocery that received it and for an admin. */
    private fun loadNgoReview(requestId: String, ngoId: String) {
        viewModelScope.launch {
            try {
                val response = reviewApi.getReviewsForPickup(requestId)
                // A pickup can carry a review from each side; this is the one the NGO wrote.
                val review = response.data.find { it.reviewerId == ngoId }
                _state.update { it.copy(ngoReview = review, reviewLoadFailed = false) }
            } catch (_: Exception) {
                _state.update { it.copy(reviewLoadFailed = true) }
                reportPartialFailure()
            }
        }
    }

    fun submitReview(requestId: String, rating: Int, comment: String?) {
        viewModelScope.launch {
            _state.update { it.copy(isSubmittingReview = true) }
            try {
                reviewApi.submitReview(SubmitReviewRequest(requestId, rating, comment?.ifBlank { null }))
                loadMyReview(requestId)
                _state.update { it.copy(isSubmittingReview = false, showAutoRatingSheet = false, showRatingSheet = false) }
                _uiEvent.send(UiEvent.ShowSnackbar(context.getString(R.string.snack_review_submitted)))
            } catch (e: Exception) {
                _state.update { it.copy(isSubmittingReview = false) }
                _uiEvent.send(UiEvent.ShowSnackbar(e.message ?: context.getString(R.string.error_submit_review_failed)))
            }
        }
    }

    fun dismissAutoRatingSheet() = _state.update { it.copy(showAutoRatingSheet = false) }
    fun openRatingSheet() = _state.update { it.copy(showRatingSheet = true) }
    fun closeRatingSheet() = _state.update { it.copy(showRatingSheet = false) }

    fun generateReceipt() {
        val req = _state.value.request ?: return
        viewModelScope.launch {
            _state.update { it.copy(isGeneratingReceipt = true) }
            try {
                val uri = withContext(Dispatchers.IO) { PickupReceiptPdf.build(context, req) }
                _uiEvent.send(UiEvent.ShareFile(uri, title = context.getString(R.string.snack_receipt_title, req.listingTitle)))
            } catch (e: Exception) {
                // Logged: the snackbar alone doesn't say why this failed.
                Log.e("RequestDetail", "Could not generate the pickup receipt", e)
                _uiEvent.send(UiEvent.ShowSnackbar(context.getString(R.string.snack_receipt_failed)))
            } finally {
                _state.update { it.copy(isGeneratingReceipt = false) }
            }
        }
    }

    private fun loadMyDispute(requestId: String) {
        viewModelScope.launch {
            runCatching { disputeApi.getMyDisputes() }
                .onSuccess { response ->
                    val mine = response.data.find { it.pickupRequestId == requestId }
                    _state.update { it.copy(myDispute = mine, disputeChecked = true) }
                }
                .onFailure { reportPartialFailure() }
        }
    }

    private fun loadAdminDispute(requestId: String) {
        viewModelScope.launch {
            runCatching { disputeApi.getDisputes(pickupRequestId = requestId) }
                .onSuccess { response ->
                    _state.update { it.copy(adminDispute = response.data.firstOrNull()) }
                }
                .onFailure { reportPartialFailure() }
        }
    }

    fun openResolveDialog() = _state.update {
        it.copy(showResolveDialog = true, resolveOutcome = "resolved_ngo", resolveGroceryStatement = "", resolveNote = "")
    }
    fun closeResolveDialog() = _state.update { it.copy(showResolveDialog = false) }
    fun onResolveOutcomeChange(value: String) = _state.update { it.copy(resolveOutcome = value) }
    fun onResolveGroceryStatementChange(value: String) = _state.update { it.copy(resolveGroceryStatement = value) }
    fun onResolveNoteChange(value: String) = _state.update { it.copy(resolveNote = value) }

    fun resolveDispute(requestId: String) {
        val dispute = _state.value.adminDispute ?: return
        val note = _state.value.resolveNote.trim()
        if (note.isBlank()) {
            viewModelScope.launch {
                _uiEvent.send(UiEvent.ShowSnackbar(context.getString(R.string.error_resolution_note_required)))
            }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(isResolving = true) }
            try {
                disputeApi.resolveDispute(
                    dispute.id,
                    ResolveDisputeRequest(
                        status = _state.value.resolveOutcome,
                        groceryStatement = _state.value.resolveGroceryStatement.trim().ifBlank { null },
                        adminResolution = note
                    )
                )
                _state.update { it.copy(showResolveDialog = false, isResolving = false) }
                loadAdminDispute(requestId)
                _uiEvent.send(UiEvent.ShowSnackbar(context.getString(R.string.snack_dispute_resolved)))
            } catch (e: Exception) {
                _state.update { it.copy(isResolving = false) }
                _uiEvent.send(UiEvent.ShowSnackbar(e.message ?: context.getString(R.string.error_resolve_dispute_failed)))
            }
        }
    }

    fun openDisputeSheet() = _state.update { it.copy(showDisputeSheet = true) }
    fun closeDisputeSheet() = _state.update { it.copy(showDisputeSheet = false) }

    /**
     * Files the NGO's dispute. On failure the sheet stays open so the typed statement and photo
     * are not lost; on success the sheet closes and the pickup shows the new dispute.
     */
    fun submitDispute(requestId: String, reason: NgoDisputeReason, statement: String, photoUri: Uri?) {
        if (_state.value.isSubmittingDispute) return
        viewModelScope.launch {
            _state.update { it.copy(isSubmittingDispute = true) }
            var photoFile: File? = null
            try {
                photoFile = photoUri?.let { withContext(Dispatchers.IO) { ImageUtils.compressImage(context, it) } }
                val photoPart = photoFile?.let {
                    MultipartBody.Part.createFormData("photo", it.name, it.asRequestBody("image/jpeg".toMediaTypeOrNull()))
                }
                disputeApi.openDispute(
                    pickupRequestId = requestId.toRequestBody(),
                    reason = reason.key.toRequestBody(),
                    statement = statement.toRequestBody(),
                    photo = photoPart
                )
                _state.update { it.copy(isSubmittingDispute = false, showDisputeSheet = false) }
                loadMyDispute(requestId)
                _uiEvent.send(UiEvent.ShowSnackbar(context.getString(R.string.snack_dispute_submitted)))
            } catch (_: Exception) {
                _state.update { it.copy(isSubmittingDispute = false) }
                _uiEvent.send(UiEvent.ShowSnackbar(context.getString(R.string.error_submit_dispute_failed)))
            } finally {
                // The compressed copy is only a temporary upload file.
                photoFile?.delete()
            }
        }
    }

    private fun loadGroceryProfile(groceryId: String) {
        viewModelScope.launch {
            runCatching { organizationApi.getPublicProfile(groceryId).data }
                .onSuccess { profile -> _state.update { it.copy(groceryProfile = profile) } }
                .onFailure { reportPartialFailure() }
        }
    }

    fun approve(requestId: String) = runAction(requestId, RequestAction.APPROVE) {
        pickupRequestApi.approvePickupRequest(requestId)
        _uiEvent.send(UiEvent.ShowSnackbar(context.getString(R.string.snack_request_approved)))
    }

    fun markReady(requestId: String) = runAction(requestId, RequestAction.MARK_READY) {
        pickupRequestApi.markReadyForPickup(requestId)
        _uiEvent.send(UiEvent.ShowSnackbar(context.getString(R.string.snack_marked_ready)))
    }

    fun reject(requestId: String) = runAction(requestId, RequestAction.REJECT) {
        // Same endpoint as cancel() — the backend tells reject and cancel apart by
        // whether the caller is the request's grocery or its NGO.
        pickupRequestApi.cancelPickupRequest(requestId)
        _uiEvent.send(UiEvent.ShowSnackbar(context.getString(R.string.snack_request_rejected)))
    }

    fun cancel(requestId: String) = runAction(requestId, RequestAction.CANCEL) {
        pickupRequestApi.cancelPickupRequest(requestId)
        _uiEvent.send(UiEvent.ShowSnackbar(context.getString(R.string.snack_request_cancelled)))
    }

    fun confirmPickup(requestId: String, photoUri: Uri) = runAction(requestId, RequestAction.CONFIRM_PICKUP) {
        confirmPickupUseCase(requestId, photoUri).getOrThrow()
        _uiEvent.send(UiEvent.ShowSnackbar(context.getString(R.string.snack_pickup_confirmed)))
    }

    fun showRejectDialog() = _state.update { it.copy(showRejectDialog = true) }
    fun dismissRejectDialog() = _state.update { it.copy(showRejectDialog = false) }

    fun loadMessages(requestId: String) {
        viewModelScope.launch {
            _state.update { it.copy(isLoadingMessages = true) }
            try {
                val response = messageApi.getMessages(requestId)
                _state.update { it.copy(messages = response.data, isLoadingMessages = false) }
            } catch (_: Exception) {
                _state.update { it.copy(isLoadingMessages = false) }
                reportPartialFailure()
            }
        }
    }

    fun onMessageInputChanged(text: String) = _state.update { it.copy(messageInput = text) }

    fun sendMessage(requestId: String) {
        val content = _state.value.messageInput.trim()
        if (content.isBlank()) return
        viewModelScope.launch {
            _state.update { it.copy(isSendingMessage = true, messageInput = "") }
            try {
                messageApi.sendMessage(requestId, SendMessageRequest(content))
                loadMessages(requestId)
            } catch (e: Exception) {
                // Put the text back so the user can retry without retyping it.
                _state.update { it.copy(messageInput = it.messageInput.ifBlank { content }) }
                _uiEvent.send(UiEvent.ShowSnackbar(context.getString(R.string.error_send_message_failed)))
            }
            _state.update { it.copy(isSendingMessage = false) }
        }
    }

    /** Set per loadRequest, so several failed sections still produce a single snackbar. */
    private var partialFailureReported = false

    /**
     * A secondary section (reviews, dispute, grocery contact, chat) failed to load. Its UI
     * stays hidden rather than showing a wrong state ("not rated yet", "no dispute"), and
     * the user is told once that something is missing.
     */
    private suspend fun reportPartialFailure() {
        if (partialFailureReported) return
        partialFailureReported = true
        _uiEvent.send(UiEvent.ShowSnackbar(context.getString(R.string.error_details_partial)))
    }

    private fun runAction(requestId: String, action: RequestAction, block: suspend () -> Unit) {
        if (_state.value.pendingAction != null) return
        viewModelScope.launch {
            _state.update { it.copy(pendingAction = action) }
            try {
                block()
                loadRequest(requestId)
            } catch (e: Exception) {
                _uiEvent.send(UiEvent.ShowSnackbar(e.message ?: context.getString(R.string.error_action_failed)))
            } finally {
                // The reject dialog stays open (spinning) until the call settles.
                _state.update { it.copy(pendingAction = null, showRejectDialog = false) }
            }
        }
    }
}
