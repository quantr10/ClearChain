package com.clearchain.app.presentation.shared.requestdetail

import android.content.Intent
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import coil.compose.AsyncImage
import com.clearchain.app.R
import com.clearchain.app.data.remote.dto.*
import com.clearchain.app.domain.model.OrganizationType
import com.clearchain.app.domain.model.PickupRequest
import com.clearchain.app.domain.model.PickupRequestStatus
import com.clearchain.app.presentation.components.*
import com.clearchain.app.ui.theme.CardShape
import com.clearchain.app.ui.theme.ListGap
import com.clearchain.app.ui.theme.ProofPhotoHeight
import com.clearchain.app.ui.theme.ScreenHPadding
import com.clearchain.app.ui.theme.ScreenPadding
import com.clearchain.app.util.UiEvent
import kotlinx.coroutines.flow.*

// ── Screen ───────────────────────────────────────────────────────────────────

/**
 * One pickup request, as its grocery, its NGO or an admin sees it: where it stands, who it's with, what it holds,
 * and what to do next. Messages and the receipt sit in the title row; the next step stays in a bar at the bottom.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RequestDetailScreen(
    requestId: String,
    onNavigateBack: () -> Unit,
    onNavigateToPublicProfile: (String) -> Unit = {},
    viewModel: RequestDetailViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    var showChatSheet by remember { mutableStateOf(false) }
    // Hoisted, so the details come back where they were after the report form closes.
    val detailsScroll = rememberScrollState()

    val req = state.request
    val viewer = state.currentUserType
    val isMyRequest = req != null && when (viewer) {
        OrganizationType.GROCERY -> req.groceryId == state.currentUserId
        OrganizationType.NGO -> req.ngoId == state.currentUserId
        else -> false
    }
    val isChatVisible = req != null && isMyRequest && !req.status.isFinished

    var showChecklistSheet by remember { mutableStateOf(false) }
    var showPhotoPicker by remember { mutableStateOf(false) }
    var confirmingCancel by rememberSaveable { mutableStateOf(false) }
    var ratingStart by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(requestId) { viewModel.loadRequest(requestId) }
    LaunchedEffect(Unit) {
        viewModel.uiEvent.collect { event ->
            when (event) {
                is UiEvent.ShowSnackbar -> launchSnackbar(snackbarHostState, event.message)
                is UiEvent.ShareFile -> {
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = event.mimeType
                        putExtra(Intent.EXTRA_STREAM, event.uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(intent, event.title))
                }
                else -> {}
            }
        }
    }

    // The NGO rates a completed pickup from the stars on the screen; the dialog opens at the star tapped.
    if (state.showRatingSheet && req != null && viewer == OrganizationType.NGO && state.myReview == null) {
        RatingDialog(
            groceryName = req.groceryLabel(),
            initialRating = ratingStart.coerceIn(1, 5),
            isSubmitting = state.isSubmittingReview,
            onDismiss = { viewModel.closeRatingSheet() },
            onSubmit = { rating, comment -> viewModel.submitReview(requestId, rating, comment) }
        )
    }

    // Step 1 - Checklist verification sheet
    if (showChecklistSheet) {
        PickupChecklistDialog(
            onDismiss = { showChecklistSheet = false },
            onNext = {
                showChecklistSheet = false
                showPhotoPicker = true
            }
        )
    }

    // Steps 2 and 3 - photo source picker + preview
    val isConfirmingPickup = state.pendingAction == RequestAction.CONFIRM_PICKUP
    DismissWhenFinished(isConfirmingPickup) { showPhotoPicker = false }
    if (showPhotoPicker) {
        PhotoPickerDialog(
            onPhotoSelected = { uri -> viewModel.confirmPickup(requestId, uri) },
            confirmLoading = isConfirmingPickup,
            onDismiss = { showPhotoPicker = false },
            title = stringResource(R.string.label_add_photo_proof),
            message = stringResource(R.string.msg_choose_photo_source),
            previewMessage = stringResource(R.string.msg_submit_photo_proof)
        )
    }

    // Reject dialog
    if (state.showRejectDialog) {
        ConfirmDialog(
            onDismiss = { viewModel.dismissRejectDialog() },
            onConfirm = { viewModel.reject(requestId) },
            icon = Icons.Default.Cancel,
            title = stringResource(R.string.label_reject_request),
            message = stringResource(R.string.msg_reject_request_notice),
            confirmLabel = stringResource(R.string.reject),
            dismissLabel = stringResource(R.string.cancel),
            isDestructive = true,
            confirmLoading = state.pendingAction == RequestAction.REJECT
        )
    }

    // Cancel request asks first; the dialog spins until the call settles, then closes.
    DismissWhenFinished(state.pendingAction == RequestAction.CANCEL) { confirmingCancel = false }
    if (confirmingCancel) {
        ConfirmDialog(
            onDismiss = { confirmingCancel = false },
            onConfirm = { viewModel.cancel(requestId) },
            icon = Icons.Default.Cancel,
            title = stringResource(R.string.dialog_cancel_title),
            message = stringResource(R.string.dialog_cancel_message),
            confirmLabel = stringResource(R.string.cancel_request),
            isDestructive = true,
            confirmLoading = state.pendingAction == RequestAction.CANCEL
        )
    }

    // Admin: resolve the dispute on this pickup
    if (state.showResolveDialog) {
        ResolveDisputeDialog(
            outcome = state.resolveOutcome,
            groceryStatement = state.resolveGroceryStatement,
            note = state.resolveNote,
            isResolving = state.isResolving,
            onOutcomeChange = viewModel::onResolveOutcomeChange,
            onGroceryStatementChange = viewModel::onResolveGroceryStatementChange,
            onNoteChange = viewModel::onResolveNoteChange,
            onConfirm = { viewModel.resolveDispute(requestId) },
            onDismiss = { viewModel.closeResolveDialog() }
        )
    }

    if (showChatSheet) {
        ChatSheet(
            messages = state.messages,
            currentUserId = state.currentUserId ?: "",
            messageInput = state.messageInput,
            isSending = state.isSendingMessage,
            isLoading = state.isLoadingMessages,
            onInputChanged = { viewModel.onMessageInputChanged(it) },
            onSend = { viewModel.sendMessage(requestId) },
            onDismiss = { showChatSheet = false }
        )
    }

    // The NGO's report replaces the details while it's open, as Create listing swaps in its preview; the details
    // keep their scroll position for when it closes.
    if (req != null && state.showDisputeSheet && state.myDispute == null) {
        ReportIssueScreen(
            groceryName = req.groceryLabel(),
            isSubmitting = state.isSubmittingDispute,
            snackbarHostState = snackbarHostState,
            onSubmit = { reason, statement, photo -> viewModel.submitDispute(requestId, reason, statement, photo) },
            onClose = { viewModel.closeDisputeSheet() }
        )
        return
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = KeyboardOrNavigationBar,
        snackbarHost = { ClearChainSnackbarHost(snackbarHostState) },
        bottomBar = {
            if (req != null && viewer != null) {
                RequestDetailBar(
                    request = req,
                    viewer = viewer,
                    isMyRequest = isMyRequest,
                    pendingAction = state.pendingAction,
                    onApprove = { viewModel.approve(requestId) },
                    onReject = { viewModel.showRejectDialog() },
                    onMarkReady = { viewModel.markReady(requestId) },
                    onCancel = { confirmingCancel = true },
                    onConfirmPickup = { showChecklistSheet = true }
                )
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            ScreenTitleRow(
                title = stringResource(R.string.title_request_details),
                backEnabled = state.pendingAction == null && !state.isSendingMessage,
                onBack = onNavigateBack,
                modifier = Modifier.padding(horizontal = ScreenHPadding),
                actions = {
                    if (req != null && isChatVisible) {
                        val otherName = if (viewer == OrganizationType.NGO) req.groceryLabel() else req.ngoLabel()
                        ClearChainActionIconButton(
                            icon = Icons.AutoMirrored.Filled.Chat,
                            contentDescription = stringResource(R.string.cd_messages_with, otherName),
                            onClick = {
                                showChatSheet = true
                                viewModel.loadMessages(requestId)
                            }
                        )
                    } else if (req != null && isMyRequest && req.status == PickupRequestStatus.COMPLETED) {
                        ClearChainActionIconButton(
                            icon = Icons.AutoMirrored.Filled.ReceiptLong,
                            contentDescription = stringResource(R.string.cd_share_receipt),
                            onClick = { viewModel.generateReceipt() },
                            loading = state.isGeneratingReceipt
                        )
                    }
                }
            )
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    state.isLoading -> LoadingState(Modifier.fillMaxSize())
                    state.error != null -> EmptyState(
                        icon = Icons.Default.ErrorOutline,
                        title = stringResource(R.string.error_generic),
                        subtitle = state.error,
                        actionLabel = stringResource(R.string.retry),
                        onAction = { viewModel.loadRequest(requestId) }
                    )
                    // The viewer is read from storage; until it's known, which sections show isn't either.
                    req != null && viewer == null -> LoadingState(Modifier.fillMaxSize())
                    req != null && viewer != null -> RequestDetailContent(
                        req = req,
                        state = state,
                        viewer = viewer,
                        isMyRequest = isMyRequest,
                        scrollState = detailsScroll,
                        onOpenDispute = { viewModel.openDisputeSheet() },
                        onOpenResolveDialog = { viewModel.openResolveDialog() },
                        onNavigateToPublicProfile = onNavigateToPublicProfile,
                        onRate = { stars ->
                            ratingStart = stars
                            viewModel.openRatingSheet()
                        }
                    )
                }
            }
        }
    }
}

// ── Main content ─────────────────────────────────────────────────────────────

/**
 * The sections, in the order the viewer needs them. While a request is active, the grocery and the NGO see when and
 * where (Pickup) before what (Items); once it's finished, the rating comes first and the items before the pickup. The
 * admin sees both parties and the dispute right after the status.
 */
@Composable
private fun RequestDetailContent(
    req: PickupRequest,
    state: RequestDetailState,
    viewer: OrganizationType,
    isMyRequest: Boolean,
    scrollState: ScrollState,
    onOpenDispute: () -> Unit,
    onOpenResolveDialog: () -> Unit,
    onNavigateToPublicProfile: (String) -> Unit,
    onRate: (stars: Int) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(ListGap)
    ) {
        val pickup: @Composable () -> Unit = {
            RequestPickupCard(
                request = req,
                viewer = viewer,
                groceryProfile = state.groceryProfile,
                onOpenProfile = onNavigateToPublicProfile
            )
        }
        val items: @Composable () -> Unit = {
            RequestItemsCard(request = req)
            RequestDescription(req)
        }
        val completed = req.status == PickupRequestStatus.COMPLETED

        RequestStatusCard(request = req, viewer = viewer)
        when {
            viewer == OrganizationType.ADMIN -> {
                RequestPartiesCard(request = req, onOpenProfile = onNavigateToPublicProfile)
                state.adminDispute?.let { dispute -> AdminDisputeSection(dispute = dispute, onResolve = onOpenResolveDialog) }
                if (completed) NgoRatingSection(state, showMissing = false)
                items()
                pickup()
                ProofPhotoSection(req)
            }
            !req.status.isFinished -> {
                pickup()
                items()
            }
            completed && viewer == OrganizationType.NGO -> {
                if (isMyRequest) MyRatingSection(state, onRate)
                items()
                pickup()
                if (isMyRequest && state.disputeChecked) MyReportSection(state, onOpenDispute)
                ProofPhotoSection(req)
            }
            completed -> {
                if (isMyRequest) NgoRatingSection(state, showMissing = true)
                items()
                pickup()
                ProofPhotoSection(req)
            }
            else -> {
                items()
                pickup()
            }
        }
    }
}

/** The listing's own description, which only requests made before carts carry. */
@Composable
private fun RequestDescription(req: PickupRequest) {
    val description = req.listingDescription?.takeIf { it.isNotBlank() } ?: return
    SectionCard(stringResource(R.string.label_description)) {
        Text(
            description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** The proof-of-pickup photo on a completed request, when there is one. */
@Composable
private fun ProofPhotoSection(req: PickupRequest) {
    if (req.status != PickupRequestStatus.COMPLETED) return
    val url = req.proofPhotoUrl ?: return
    SectionCard(stringResource(R.string.proof_photo)) {
        ZoomablePhoto(url = url)
    }
}

/**
 * The rating the NGO gave this pickup, for the grocery that received it ([showMissing]: or a line saying it isn't
 * rated yet) and for an admin (only once it exists).
 */
@Composable
private fun NgoRatingSection(state: RequestDetailState, showMissing: Boolean) {
    val review = state.ngoReview
    if (review != null) {
        ReviewSection(
            title = stringResource(R.string.label_ngo_rating),
            rating = review.rating,
            comment = review.comment,
            createdAt = review.createdAt
        )
    } else if (showMissing && !state.reviewLoadFailed) {
        SectionCard(stringResource(R.string.label_ngo_rating)) {
            NoReviewYet(stringResource(R.string.hint_not_yet_rated))
        }
    }
}

/** The NGO's own rating of a completed pickup, or the stars to give one; nothing when the lookup failed. */
@Composable
private fun MyRatingSection(state: RequestDetailState, onRate: (stars: Int) -> Unit) {
    val myReview = state.myReview
    if (myReview != null) {
        ReviewSection(
            title = stringResource(R.string.your_rating),
            rating = myReview.rating,
            comment = myReview.comment,
            createdAt = myReview.createdAt
        )
    } else if (!state.reviewLoadFailed) {
        RateYourPickupCard(onRate = onRate)
    }
}

/** The NGO's report on a completed pickup, or the way to send one. */
@Composable
private fun MyReportSection(state: RequestDetailState, onOpenDispute: () -> Unit) {
    val myDispute = state.myDispute
    if (myDispute != null) {
        MyDisputeSection(myDispute)
    } else {
        SectionCard(title = "") {
            Text(
                stringResource(R.string.hint_dispute_report),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            ClearChainOutlinedButton(
                text = stringResource(R.string.open_dispute),
                onClick = onOpenDispute,
                icon = Icons.Default.Flag,
                fillMaxWidth = true
            )
        }
    }
}

// ── Zoomable proof photo ─────────────────────────────────────────────────────

@Composable
private fun ZoomablePhoto(url: String) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    val transformState = rememberTransformableState { _, zoomChange, panChange, _ ->
        scale = (scale * zoomChange).coerceIn(1f, 4f)
        offset = if (scale > 1f) offset + panChange else Offset.Zero
    }
    LaunchedEffect(scale) { if (scale <= 1f) offset = Offset.Zero }

    // Clipped Box, not a Card: the only caller puts this inside a SectionCard, so a
    // Card here would be a second elevated surface inside that one.
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(ProofPhotoHeight)
            .clip(CardShape)
            .transformable(transformState)
    ) {
        AsyncImage(
            model = url,
            contentDescription = stringResource(R.string.cd_proof_of_pickup),
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(
                    scaleX = scale,
                    scaleY = scale,
                    translationX = offset.x,
                    translationY = offset.y
                ),
            contentScale = ContentScale.Crop
        )
    }
}
