package com.clearchain.app.presentation.shared.requestdetail

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import coil.compose.AsyncImage
import com.clearchain.app.R
import com.clearchain.app.data.remote.dto.*
import com.clearchain.app.domain.model.OrganizationType
import com.clearchain.app.domain.model.PickupRequest
import com.clearchain.app.domain.model.PickupRequestStatus
import com.clearchain.app.presentation.components.*
import com.clearchain.app.presentation.dispute.NgoDisputeReason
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

    // Auto rating sheet on first view after completion (NGO only)
    if (state.showAutoRatingSheet && req != null && viewer == OrganizationType.NGO && state.myReview == null) {
        RatingDialog(
            isSubmitting = state.isSubmittingReview,
            onDismiss = { viewModel.dismissAutoRatingSheet() },
            onSubmit = { rating, comment -> viewModel.submitReview(requestId, rating, comment) }
        )
    }

    // Manual rating sheet (NGO only)
    if (state.showRatingSheet && req != null && viewer == OrganizationType.NGO && state.myReview == null) {
        RatingDialog(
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

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = KeyboardOrNavigationBar,
        snackbarHost = { ClearChainSnackbarHost(snackbarHostState) },
        bottomBar = { }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            ScreenTitleRow(
                title = stringResource(R.string.title_request_details),
                backEnabled = state.pendingAction == null && !state.isSendingMessage,
                onBack = onNavigateBack,
                modifier = Modifier.padding(horizontal = ScreenHPadding),
                actions = {
                    if (req != null && isChatVisible) {
                        val otherName = if (viewer == OrganizationType.NGO) req.groceryName else req.ngoName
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
                        onCloseDispute = { viewModel.closeDisputeSheet() },
                        onSubmitDispute = { reason, statement, photo ->
                            viewModel.submitDispute(requestId, reason, statement, photo)
                        },
                        onOpenResolveDialog = { viewModel.openResolveDialog() },
                        onApprove = { viewModel.approve(requestId) },
                        onReject = { viewModel.showRejectDialog() },
                        onMarkReady = { viewModel.markReady(requestId) },
                        onCancel = { viewModel.cancel(requestId) },
                        onConfirmPickup = { showChecklistSheet = true },
                        onNavigateToPublicProfile = onNavigateToPublicProfile,
                        onShowRatingSheet = { viewModel.openRatingSheet() }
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
    onCloseDispute: () -> Unit,
    onSubmitDispute: (NgoDisputeReason, String, Uri?) -> Unit,
    onOpenResolveDialog: () -> Unit,
    onApprove: () -> Unit,
    onReject: () -> Unit,
    onMarkReady: () -> Unit,
    onCancel: () -> Unit,
    onConfirmPickup: () -> Unit,
    onNavigateToPublicProfile: (String) -> Unit,
    onShowRatingSheet: () -> Unit
) {
    if (state.showDisputeSheet && state.myDispute == null) {
        DisputeDialog(
            isSubmitting = state.isSubmittingDispute,
            onDismiss = onCloseDispute,
            onSubmit = onSubmitDispute
        )
    }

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
                if (isMyRequest) MyRatingSection(state, onShowRatingSheet)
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

        LegacyActions(
            req = req,
            state = state,
            viewer = viewer,
            isMyRequest = isMyRequest,
            onApprove = onApprove,
            onReject = onReject,
            onMarkReady = onMarkReady,
            onCancel = onCancel,
            onConfirmPickup = onConfirmPickup
        )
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

/** The NGO's own rating of a completed pickup, or the way to give one. */
@Composable
private fun MyRatingSection(state: RequestDetailState, onShowRatingSheet: () -> Unit) {
    val myReview = state.myReview
    if (myReview != null) {
        ReviewSection(
            title = stringResource(R.string.your_rating),
            rating = myReview.rating,
            comment = myReview.comment,
            createdAt = myReview.createdAt
        )
    } else if (!state.reviewLoadFailed) {
        SectionCard(stringResource(R.string.label_rate_experience)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onShowRatingSheet),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    stringResource(R.string.hint_pickup_experience),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                ClearChainActionIconButton(
                    icon = Icons.Default.Star,
                    contentDescription = stringResource(R.string.action_show),
                    onClick = onShowRatingSheet
                )
            }
        }
    }
}

/** The NGO's report on a completed pickup, or the way to send one. */
@Composable
private fun MyReportSection(state: RequestDetailState, onOpenDispute: () -> Unit) {
    val myDispute = state.myDispute
    if (myDispute != null) {
        MyDisputeSection(myDispute)
    } else {
        SectionCard(stringResource(R.string.open_dispute)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenDispute),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    stringResource(R.string.hint_dispute_report),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                ClearChainActionIconButton(
                    icon = Icons.Default.Flag,
                    contentDescription = stringResource(R.string.action_file_dispute),
                    onClick = onOpenDispute
                )
            }
        }
    }
}

/** Today's in-content action buttons, until the bottom bar takes them over. */
@Composable
private fun LegacyActions(
    req: PickupRequest,
    state: RequestDetailState,
    viewer: OrganizationType,
    isMyRequest: Boolean,
    onApprove: () -> Unit,
    onReject: () -> Unit,
    onMarkReady: () -> Unit,
    onCancel: () -> Unit,
    onConfirmPickup: () -> Unit
) {
    if (!isMyRequest) return
    val busy = state.pendingAction != null
    val isNgo = viewer == OrganizationType.NGO
    val isGrocery = viewer == OrganizationType.GROCERY
    if (isNgo && req.status == PickupRequestStatus.READY) {
        ClearChainButton(
            text = stringResource(R.string.action_confirm_pickup_photo),
            onClick = onConfirmPickup,
            enabled = !busy,
            icon = Icons.Default.PhotoCamera
        )
    }
    if (isGrocery && req.status == PickupRequestStatus.PENDING) {
        EqualOrStackedRow {
            ClearChainOutlinedButton(
                text = stringResource(R.string.reject),
                onClick = onReject,
                enabled = !busy,
                icon = Icons.Default.Close,
                contentColor = MaterialTheme.colorScheme.error,
                fillMaxWidth = true
            )
            ClearChainButton(
                text = stringResource(R.string.approve),
                onClick = onApprove,
                enabled = !busy,
                loading = state.pendingAction == RequestAction.APPROVE,
                icon = Icons.Default.Check
            )
        }
    }
    if (isGrocery && req.status == PickupRequestStatus.APPROVED) {
        ClearChainButton(
            text = stringResource(R.string.action_mark_ready),
            onClick = onMarkReady,
            enabled = !busy,
            loading = state.pendingAction == RequestAction.MARK_READY,
            icon = Icons.Default.Check
        )
    }
    if (isNgo && req.status == PickupRequestStatus.PENDING) {
        ClearChainOutlinedButton(
            text = stringResource(R.string.cancel_request),
            onClick = onCancel,
            enabled = !busy,
            loading = state.pendingAction == RequestAction.CANCEL,
            icon = Icons.Default.Cancel,
            contentColor = MaterialTheme.colorScheme.error,
            fillMaxWidth = true
        )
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

// ── Dispute dialog ───────────────────────────────────────────────────────────

@Composable
private fun DisputeDialog(
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (NgoDisputeReason, String, Uri?) -> Unit
) {
    var selectedReason by remember { mutableStateOf<NgoDisputeReason?>(null) }
    var statement by remember { mutableStateOf("") }
    var photoUri by remember { mutableStateOf<Uri?>(null) }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) photoUri = uri
    }

    // The description is required, matching the server's check.
    ConfirmDialog(
        onDismiss = onDismiss,
        icon = Icons.Default.Flag,
        title = stringResource(R.string.open_dispute),
        message = stringResource(R.string.msg_dispute_report),
        confirmLabel = stringResource(R.string.dispute_submit),
        dismissLabel = stringResource(R.string.cancel),
        confirmEnabled = selectedReason != null && statement.isNotBlank() && !isSubmitting,
        confirmLoading = isSubmitting,
        dismissEnabled = !isSubmitting,
        dismissible = !isSubmitting,
        onConfirm = { selectedReason?.let { onSubmit(it, statement.trim(), photoUri) } }
    ) {
        // The form is taller than a dialog on a small screen, so it scrolls inside the dialog.
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Same label style as the text field titles below it (ClearChainTextField).
            Text(
                stringResource(R.string.dispute_reason),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            // The radio's 48dp minimum touch target is switched off here so the rows can sit close together;
            // the whole row stays clickable.
            CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
                Column {
                    NgoDisputeReason.entries.forEach { reason ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !isSubmitting) { selectedReason = reason }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            RadioButton(
                                selected = selectedReason == reason,
                                onClick = { selectedReason = reason },
                                enabled = !isSubmitting
                            )
                            Text(
                                stringResource(reason.labelRes),
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.disabledIf(isSubmitting)
                            )
                        }
                    }
                }
            }

            ClearChainTextField(
                value = statement,
                onValueChange = { statement = it },
                label = stringResource(R.string.dispute_statement_label),
                placeholder = stringResource(R.string.dispute_statement_hint),
                singleLine = false,
                minLines = 3,
                maxLines = 6,
                enabled = !isSubmitting,
                modifier = Modifier.fillMaxWidth()
            )

            // Photo evidence (optional)
            val photo = photoUri
            if (photo == null) {
                ClearChainOutlinedButton(
                    text = stringResource(R.string.dispute_photo),
                    onClick = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isSubmitting,
                    icon = Icons.Default.Image
                )
            } else {
                Box(Modifier.fillMaxWidth().height(160.dp).clip(RoundedCornerShape(12.dp))) {
                    AsyncImage(
                        model = photo,
                        contentDescription = stringResource(R.string.dispute_photo_evidence),
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                    IconButton(
                        onClick = { photoUri = null },
                        modifier = Modifier.align(Alignment.TopEnd),
                        enabled = !isSubmitting
                    ) {
                        Icon(Icons.Default.Close, contentDescription = stringResource(R.string.close))
                    }
                }
            }
        }
    }
}

// ── Rating dialog ────────────────────────────────────────────────────────────

@Composable
private fun RatingDialog(
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (Int, String?) -> Unit
) {
    var selectedRating by remember { mutableIntStateOf(0) }
    var comment by remember { mutableStateOf("") }

    ConfirmDialog(
        onDismiss = onDismiss,
        icon = Icons.Default.StarRate,
        title = stringResource(R.string.label_rate_experience),
        message = stringResource(R.string.msg_rate_experience),
        confirmLabel = stringResource(R.string.save),
        dismissLabel = stringResource(R.string.cancel),
        confirmEnabled = selectedRating > 0 && !isSubmitting,
        confirmLoading = isSubmitting,
        dismissEnabled = !isSubmitting,
        dismissible = !isSubmitting,
        onConfirm = { onSubmit(selectedRating, comment.ifBlank { null }) }
    ) {
        Text(
            stringResource(R.string.rate_and_review),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Row(
            modifier = Modifier.fillMaxWidth().disabledIf(isSubmitting),
            horizontalArrangement = Arrangement.Center
        ) {
            repeat(5) { i ->
                IconButton(
                    onClick = { selectedRating = i + 1 },
                    modifier = Modifier.size(40.dp),
                    enabled = !isSubmitting
                ) {
                    Icon(
                        imageVector = if (i < selectedRating) Icons.Default.Star else Icons.Default.StarBorder,
                        contentDescription = pluralStringResource(R.plurals.cd_star_n, i + 1, i + 1),
                        modifier = Modifier.size(32.dp),
                        tint = if (i < selectedRating) Color(0xFFFFC107) else MaterialTheme.colorScheme.outline
                    )
                }
            }
        }
        ClearChainTextField(
            value = comment,
            onValueChange = { comment = it },
            label = stringResource(R.string.label_comments),
            isOptional = true,
            placeholder = stringResource(R.string.hint_pickup_experience),
            singleLine = false,
            minLines = 2,
            maxLines = 4,
            enabled = !isSubmitting,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
