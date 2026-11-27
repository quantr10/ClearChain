package com.clearchain.app.presentation.shared.requestdetail

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.StickyNote2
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import coil.compose.AsyncImage
import com.clearchain.app.R
import com.clearchain.app.data.remote.dto.*
import com.clearchain.app.domain.model.OrganizationType
import com.clearchain.app.domain.model.PickupRequest
import com.clearchain.app.domain.model.PickupRequestItem
import com.clearchain.app.domain.model.PickupRequestStatus
import com.clearchain.app.presentation.components.*
import com.clearchain.app.presentation.dispute.NgoDisputeReason
import com.clearchain.app.ui.theme.ScreenHPadding
import com.clearchain.app.ui.theme.ScreenPadding
import com.clearchain.app.ui.theme.ShapeMedium
import com.clearchain.app.util.DateTimeUtils
import com.clearchain.app.util.UiEvent
import com.clearchain.app.util.dialPhone
import com.clearchain.app.util.mapsQuery
import com.clearchain.app.util.openInGoogleMaps
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.*

// ── Screen ───────────────────────────────────────────────────────────────────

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

    val req = state.request
    val isGrocery = state.currentUserType == OrganizationType.GROCERY
    val isNgo = state.currentUserType == OrganizationType.NGO
    val isAdmin = state.currentUserType == OrganizationType.ADMIN
    val isMyRequest = req != null && when {
        isGrocery -> req.groceryId == state.currentUserId
        isNgo -> req.ngoId == state.currentUserId
        else -> false
    }
    val isChatVisible = isMyRequest &&
        req.status != PickupRequestStatus.COMPLETED &&
        req.status != PickupRequestStatus.CANCELLED &&
        req.status != PickupRequestStatus.REJECTED

    var showChecklistSheet by remember { mutableStateOf(false) }
    var showPhotoPicker by remember { mutableStateOf(false) }

    LaunchedEffect(requestId) { viewModel.loadRequest(requestId) }
    LaunchedEffect(Unit) {
        viewModel.uiEvent.collect { event ->
            when (event) {
                is UiEvent.ShowSnackbar -> snackbarHostState.showSnackbar(event.message, duration = SnackbarDuration.Short)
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
    if (state.showAutoRatingSheet && req != null && isNgo && state.myReview == null) {
        RatingDialog(
            isSubmitting = state.isSubmittingReview,
            onDismiss = { viewModel.dismissAutoRatingSheet() },
            onSubmit = { rating, comment -> viewModel.submitReview(requestId, rating, comment) }
        )
    }

    // Manual rating sheet from "Show" button (NGO only)
    if (state.showRatingSheet && req != null && isNgo && state.myReview == null) {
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

    // Chat bottom sheet
    if (showChatSheet) {
        ModalBottomSheet(onDismissRequest = { showChatSheet = false }) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    stringResource(R.string.label_messages_section),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                ChatSection(
                    messages = state.messages,
                    currentUserId = state.currentUserId ?: "",
                    messageInput = state.messageInput,
                    isSending = state.isSendingMessage,
                    isLoading = state.isLoadingMessages,
                    onInputChanged = { viewModel.onMessageInputChanged(it) },
                    onSend = { viewModel.sendMessage(requestId) }
                )
            }
        }
    }

    FabScaffold(
        snackbarHostState = snackbarHostState,
        floatingActionButton = {
            if (isChatVisible) {
                SmallFloatingActionButton(
                    onClick = {
                        showChatSheet = true
                        viewModel.loadMessages(requestId)
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = stringResource(R.string.label_messages_section))
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            ScreenTitleRow(
                title = stringResource(R.string.title_request_details),
                backEnabled = state.pendingAction == null && !state.isSendingMessage,
                onBack = onNavigateBack,
                modifier = Modifier.padding(horizontal = ScreenHPadding)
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
                    req != null -> RequestDetailContent(
                        req = req,
                        state = state,
                        isGrocery = isGrocery,
                        isNgo = isNgo,
                        isAdmin = isAdmin,
                        isMyRequest = isMyRequest,
                        // Only the NGO that owns a completed pickup can dispute it, and only once; after
                        // that the same button opens the submitted dispute read-only.
                        showDisputeButton = isNgo && isMyRequest &&
                            state.disputeChecked &&
                            req.status == PickupRequestStatus.COMPLETED,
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
                        onGenerateReceipt = { viewModel.generateReceipt() },
                        onShowRatingSheet = { viewModel.openRatingSheet() },
                        groceryProfile = state.groceryProfile
                    )
                }
            }
        }
    }
}

// ── Main content ─────────────────────────────────────────────────────────────

@Composable
private fun RequestDetailContent(
    req: PickupRequest,
    state: RequestDetailState,
    isGrocery: Boolean,
    isNgo: Boolean,
    isAdmin: Boolean,
    isMyRequest: Boolean,
    showDisputeButton: Boolean,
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
    onGenerateReceipt: () -> Unit,
    onShowRatingSheet: () -> Unit,
    groceryProfile: PublicProfileData? = null
) {
    val context = LocalContext.current
    // Expiry, computed as in RequestCard
    val daysUntilExpiry: Long? = remember(req.listingExpiryDate) {
        val raw = req.listingExpiryDate ?: return@remember null
        try {
            val date = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).parse(raw)!!
            val today = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.time
            TimeUnit.MILLISECONDS.toDays(date.time - today.time)
        } catch (_: Exception) {
            null
        }
    }
    val expiryColor = daysUntilExpiry?.let {
        when {
            it <= 0L -> MaterialTheme.colorScheme.error
            it <= 3L -> Color(0xFFE65100)
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        }
    } ?: MaterialTheme.colorScheme.onSurfaceVariant

    val expiryText: String? = daysUntilExpiry?.let {
        when {
            it < 0 -> stringResource(R.string.listing_expired_label)
            it == 0L -> stringResource(R.string.listing_expires_today)
            it == 1L -> stringResource(R.string.listing_expires_tomorrow)
            it in 2..3 -> stringResource(R.string.listing_expires_in_days, it.toInt())
            else -> stringResource(R.string.listing_expires_on, DateTimeUtils.formatDate(req.listingExpiryDate!!))
        }
    }

    // Pickup timestamp
    val timestampText = stringResource(
        R.string.label_pickup_on_at,
        DateTimeUtils.formatDate(req.pickupDate),
        req.pickupTime
    )

    val handlingParts = buildList {
        if (req.requiresRefrigeration) add(stringResource(R.string.note_needs_refrigeration))
        if (req.isFragile) add(stringResource(R.string.note_fragile_items))
        if (req.isHeavy) add(stringResource(R.string.note_heavy_load))
        req.notes?.takeIf { it.isNotBlank() }?.let { add(it) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // ── Avatar and party name card, with action buttons top-right ────────
        val showReceiptBtn = isMyRequest && req.status == PickupRequestStatus.COMPLETED
        val partyName = if (isGrocery) req.ngoName else req.groceryName

        // String.take, not Flow.take: Compose lint before 1.12 resolves it to the
        // flow operator because of this file's kotlinx.coroutines.flow.* import.
        @Suppress("FlowOperatorInvokedInComposition")
        val partyInitial = partyName.take(1).uppercase()
        val partyType = if (isGrocery) {
            stringResource(R.string.label_ngo_party)
        } else {
            stringResource(R.string.label_grocery_party)
        }
        val partyId = if (isGrocery) req.ngoId else req.groceryId
        val partyAvatar = if (isGrocery) {
            req.ngoProfilePictureUrl
        } else {
            req.groceryProfilePictureUrl
        }

        if (isAdmin) {
            // An admin is neither party, so show both with their contact details.
            ClearChainCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    PartyContactRow(
                        role = stringResource(R.string.label_ngo_party),
                        name = req.ngoName,
                        avatarUrl = req.ngoProfilePictureUrl,
                        email = req.ngoEmail,
                        phone = req.ngoPhone,
                        onOpenProfile = { onNavigateToPublicProfile(req.ngoId) }
                    )
                    PartyContactRow(
                        role = stringResource(R.string.label_grocery_party),
                        name = req.groceryName,
                        avatarUrl = req.groceryProfilePictureUrl,
                        email = req.groceryEmail,
                        phone = req.groceryPhone,
                        onOpenProfile = { onNavigateToPublicProfile(req.groceryId) }
                    )
                }
            }
        } else {
            Card(
                modifier = Modifier.fillMaxWidth().height(148.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(12.dp)
                ) {
                    if (showReceiptBtn) {
                        Row(
                            modifier = Modifier.align(Alignment.TopEnd),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                        ) {
                            if (showReceiptBtn) {
                                ImageActionButton(
                                    icon = Icons.Default.Receipt,
                                    label = stringResource(R.string.cd_download_receipt),
                                    loading = state.isGeneratingReceipt,
                                    onClick = onGenerateReceipt
                                )
                            }
                        }
                    }
                    Column(
                        modifier = Modifier.align(Alignment.BottomCenter),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Surface(
                            onClick = { onNavigateToPublicProfile(partyId) },
                            modifier = Modifier.size(64.dp),
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            if (!partyAvatar.isNullOrBlank()) {
                                AsyncImage(
                                    model = partyAvatar,
                                    contentDescription = partyName,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text(
                                        partyInitial,
                                        style = MaterialTheme.typography.headlineMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }
                        Text(partyName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(partyType, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        if (state.showDisputeSheet && state.myDispute == null) {
            DisputeDialog(
                isSubmitting = state.isSubmittingDispute,
                onDismiss = onCloseDispute,
                onSubmit = onSubmitDispute
            )
        }

        // ── Lifecycle timeline ───────────────────────────────────────────────
        LifecycleTimeline(request = req)

        // ── Description card ─────────────────────────────────────────────────
        if (!req.listingDescription.isNullOrBlank()) {
            SectionCard(stringResource(R.string.label_description)) {
                Text(
                    req.listingDescription.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // ── Request info card ────────────────────────────────────────────────
        if (req.items.isNotEmpty()) {
            SectionCard(
                title = stringResource(R.string.cart_requested_items),
                action = {
                    Text(
                        "${req.items.size} ${if (req.items.size == 1) "item" else "items"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            ) {
                req.items.forEachIndexed { index, item ->
                    RequestedItemRow(
                        item = item,
                        showDivider = index != req.items.lastIndex
                    )
                }
            }
        }

        SectionCard(stringResource(R.string.label_request_information)) {
            if (expiryText != null) {
                CompactDetailRow(Icons.Default.CalendarToday, expiryText, textColor = expiryColor)
            }
            CompactDetailRow(Icons.Default.AccessTime, timestampText, textColor = MaterialTheme.colorScheme.onSurfaceVariant)
            if (handlingParts.isNotEmpty()) {
                CompactDetailRow(Icons.AutoMirrored.Filled.StickyNote2, handlingParts.joinToString(" \u00B7 "), textColor = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        // Admin: the dispute on this pickup, right after the request details it refers to.
        state.adminDispute?.let { dispute ->
            AdminDisputeSection(
                dispute = dispute,
                onResolve = onOpenResolveDialog
            )
        }

        // ── About us card (NGO only) ─────────────────────────────────────────
        if (isNgo && groceryProfile != null) {
            // Street (up to the first comma, in case the stored address already includes
            // the city) + city + state + ZIP, on one line - matches Location & Hours.
            val address = listOfNotNull(
                groceryProfile.address?.substringBefore(',')?.trim()?.takeIf { it.isNotBlank() },
                groceryProfile.location?.trim()?.takeIf { it.isNotBlank() },
                groceryProfile.state?.trim()?.takeIf { it.isNotBlank() },
                groceryProfile.zipCode?.trim()?.takeIf { it.isNotBlank() }
            ).joinToString(", ").takeIf { it.isNotBlank() }

            SectionCard(stringResource(R.string.section_about_us)) {
                if (address != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClickLabel = stringResource(R.string.action_get_directions)) {
                                openInGoogleMaps(
                                    context,
                                    mapsQuery(groceryProfile.latitude, groceryProfile.longitude, address)
                                )
                            },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Default.Place,
                            null,
                            Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            address,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                groceryProfile.phone?.takeIf { it.isNotBlank() }?.let { phone ->
                    Row(
                        modifier = Modifier.clickable { dialPhone(context, phone) },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Default.Phone,
                            null,
                            Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            phone,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // ── Action buttons ───────────────────────────────────────────────────
        // Only the button whose call is in flight spins; its siblings are disabled.
        val busy = state.pendingAction != null
        if (isMyRequest) {
            if (isNgo && req.status == PickupRequestStatus.READY) {
                ClearChainButton(
                    text = stringResource(R.string.action_confirm_pickup_photo),
                    onClick = onConfirmPickup,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !busy,
                    icon = Icons.Default.PhotoCamera
                )
            }

            if (isGrocery && req.status == PickupRequestStatus.PENDING) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ClearChainOutlinedButton(
                        text = stringResource(R.string.reject),
                        onClick = onReject,
                        modifier = Modifier.weight(1f),
                        enabled = !busy,
                        icon = Icons.Default.Close,
                        contentColor = MaterialTheme.colorScheme.error
                    )
                    ClearChainButton(
                        text = stringResource(R.string.approve),
                        onClick = onApprove,
                        modifier = Modifier.weight(1f),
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
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !busy,
                    loading = state.pendingAction == RequestAction.MARK_READY,
                    icon = Icons.Default.Check
                )
            }

            if (isNgo && req.status == PickupRequestStatus.PENDING) {
                ClearChainOutlinedButton(
                    text = stringResource(R.string.cancel_request),
                    onClick = onCancel,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !busy,
                    loading = state.pendingAction == RequestAction.CANCEL,
                    icon = Icons.Default.Cancel,
                    contentColor = MaterialTheme.colorScheme.error,
                    fillMaxWidth = true
                )
            }
        }

        // ── Rating card (NGO: submit a rating; grocery and admin: view the one received) ───
        if (req.status == PickupRequestStatus.COMPLETED && isMyRequest && isNgo) {
            val myReview = state.myReview
            if (myReview != null) {
                // Already rated: the rating itself is the section, nothing to open.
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
                        Spacer(Modifier.width(12.dp))
                        ClearChainActionIconButton(
                            icon = Icons.Default.Star,
                            contentDescription = stringResource(R.string.action_show),
                            onClick = onShowRatingSheet
                        )
                    }
                }
            }
        }

        // The NGO's rating of the grocery. The grocery sees it, or that it is still missing; an admin
        // sees it only once it exists, so a pickup nobody rated shows no rating section at all.
        if (req.status == PickupRequestStatus.COMPLETED && ((isMyRequest && isGrocery) || isAdmin)) {
            val review = state.ngoReview
            if (review != null) {
                ReviewSection(
                    title = stringResource(R.string.label_ngo_rating),
                    rating = review.rating,
                    comment = review.comment,
                    createdAt = review.createdAt
                )
            } else if (isGrocery && !state.reviewLoadFailed) {
                SectionCard(stringResource(R.string.label_ngo_rating)) {
                    NoReviewYet(stringResource(R.string.hint_not_yet_rated))
                }
            }
        }

        // ── Dispute (NGO): the report already filed, or the prompt to file one ───
        if (showDisputeButton) {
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
                        Spacer(Modifier.width(12.dp))
                        ClearChainActionIconButton(
                            icon = Icons.Default.Flag,
                            contentDescription = stringResource(R.string.action_file_dispute),
                            onClick = onOpenDispute
                        )
                    }
                }
            }
        }

        // ── Proof photo card (completed) ─────────────────────────────────────
        if (req.status == PickupRequestStatus.COMPLETED && req.proofPhotoUrl != null) {
            SectionCard(stringResource(R.string.proof_photo)) {
                ZoomablePhoto(url = req.proofPhotoUrl)
            }
        }
    }
}

// ── Compact section label ────────────────────────────────────────────────────

@Composable
private fun RequestedItemRow(
    item: PickupRequestItem,
    showDivider: Boolean
) {
    val quantityText = if (item.listingUnit.isNotBlank()) {
        "${item.requestedQuantity} ${item.listingUnit}"
    } else {
        item.requestedQuantity.toString()
    }
    val expiryText = item.listingExpiryDate
        ?.let { stringResource(R.string.label_expires_date, DateTimeUtils.formatDate(it)) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ProductThumbnail(
                imageUrl = item.listingPhotoUrl,
                contentDescription = item.listingTitle,
                size = 48.dp
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = item.listingTitle,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                expiryText?.let {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Default.CalendarToday,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = it,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Text(
                    text = quantityText,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
        if (showDivider) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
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
            .height(220.dp)
            .clip(RoundedCornerShape(12.dp))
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

// ── Lifecycle timeline ───────────────────────────────────────────────────────

@Composable
private fun LifecycleTimeline(request: PickupRequest) {
    val icons = listOf(
        Icons.AutoMirrored.Filled.Send,
        Icons.Default.CheckCircle,
        Icons.Default.Inventory2,
        Icons.Default.TaskAlt
    )

    val currentIndex = when (request.status) {
        PickupRequestStatus.PENDING -> 0
        PickupRequestStatus.APPROVED -> 1
        PickupRequestStatus.READY -> 2
        PickupRequestStatus.COMPLETED -> 3
        PickupRequestStatus.CANCELLED,
        PickupRequestStatus.REJECTED -> -1
    }

    val green = MaterialTheme.colorScheme.primary
    val muted = MaterialTheme.colorScheme.outlineVariant
    val isNegativeStatus = request.status == PickupRequestStatus.CANCELLED ||
        request.status == PickupRequestStatus.REJECTED

    // Current-stage text
    val statusTitle = when (request.status) {
        PickupRequestStatus.PENDING -> stringResource(R.string.label_status_submitted)
        PickupRequestStatus.APPROVED -> stringResource(R.string.label_status_approved)
        PickupRequestStatus.READY -> stringResource(R.string.label_status_ready)
        PickupRequestStatus.COMPLETED -> stringResource(R.string.label_status_completed)
        PickupRequestStatus.CANCELLED -> stringResource(R.string.label_status_cancelled)
        PickupRequestStatus.REJECTED -> stringResource(R.string.label_status_rejected)
    }
    val statusSub = when (request.status) {
        PickupRequestStatus.PENDING -> stringResource(
            R.string.label_requested_on_at,
            DateTimeUtils.formatDate(request.createdAt),
            DateTimeUtils.formatTime(request.createdAt)
        )
        PickupRequestStatus.APPROVED -> stringResource(
            R.string.label_approved_on,
            DateTimeUtils.formatDate(request.pickupDate),
            request.pickupTime
        )
        PickupRequestStatus.READY -> stringResource(
            R.string.label_ready_pickup_by,
            DateTimeUtils.formatDate(request.pickupDate),
            request.pickupTime
        )
        PickupRequestStatus.COMPLETED -> {
            val ts = request.confirmedReceivedAt ?: request.markedPickedUpAt ?: request.createdAt
            stringResource(
                R.string.label_completed_on_at,
                DateTimeUtils.formatDate(ts),
                DateTimeUtils.formatTime(ts)
            )
        }
        PickupRequestStatus.CANCELLED -> stringResource(
            R.string.label_cancelled_on,
            DateTimeUtils.formatDateTime(request.createdAt)
        )
        PickupRequestStatus.REJECTED -> stringResource(
            R.string.label_rejected_on,
            DateTimeUtils.formatDateTime(request.createdAt)
        )
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Status sentence block
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    statusTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isNegativeStatus) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    statusSub,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isNegativeStatus) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            // Horizontal icon bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                icons.forEachIndexed { index, icon ->
                    val isReached = currentIndex >= 0 && index <= currentIndex
                    val iconTint = if (isReached) green else muted
                    val iconBg = if (isReached) green.copy(alpha = 0.15f) else muted.copy(alpha = 0.15f)

                    Surface(
                        modifier = Modifier.size(36.dp),
                        shape = CircleShape,
                        color = iconBg
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                                tint = iconTint
                            )
                        }
                    }

                    if (index < icons.lastIndex) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(2.dp)
                                .background(if (currentIndex >= 0 && index < currentIndex) green else muted)
                        )
                    }
                }
            }
        }
    }
}

// ── Chat section ─────────────────────────────────────────────────────────────

@Composable
private fun ChatSection(
    messages: List<MessageData>,
    currentUserId: String,
    messageInput: String,
    isSending: Boolean,
    isLoading: Boolean,
    onInputChanged: (String) -> Unit,
    onSend: () -> Unit
) {
    val listState = rememberLazyListState()
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
    }
    val inputInteractionSource = remember { MutableInteractionSource() }
    val inputFocused by inputInteractionSource.collectIsFocusedAsState()
    val inputBorderColor = if (inputFocused) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // First open: nothing yet (B). Reload after a send: thread stays, bar on top (C).
        UpdatingBar(visible = isLoading && messages.isNotEmpty())

        if (messages.isEmpty() && isLoading) {
            LoadingState(Modifier.fillMaxWidth().height(80.dp))
        } else if (messages.isEmpty()) {
            Box(Modifier.fillMaxWidth().height(80.dp), contentAlignment = Alignment.Center) {
                Text(
                    stringResource(R.string.msg_no_messages),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(messages) { msg ->
                    ChatBubble(message = msg, isMine = msg.senderId == currentUserId)
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BasicTextField(
                value = messageInput,
                onValueChange = onInputChanged,
                modifier = Modifier
                    .weight(1f)
                    .height(32.dp)
                    .border(1.dp, inputBorderColor, ShapeMedium)
                    .padding(horizontal = 12.dp),
                textStyle = MaterialTheme.typography.labelSmall.copy(
                    color = MaterialTheme.colorScheme.onSurface
                ),
                singleLine = true,
                interactionSource = inputInteractionSource,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send, keyboardType = KeyboardType.Text),
                keyboardActions = KeyboardActions(onSend = { onSend() }),
                enabled = !isSending,
                decorationBox = { innerTextField ->
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.weight(1f)) {
                            if (messageInput.isEmpty()) {
                                Text(
                                    stringResource(R.string.hint_type_message),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                )
                            }
                            innerTextField()
                        }
                    }
                }
            )
            Surface(
                onClick = onSend,
                enabled = messageInput.isNotBlank() && !isSending,
                modifier = Modifier.size(24.dp),
                shape = CircleShape,
                color = if (messageInput.isNotBlank()) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                }
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    if (isSending) {
                        InlineSpinner(color = Color.White)
                    } else {
                        Icon(
                            Icons.AutoMirrored.Filled.Send,
                            stringResource(R.string.cd_send),
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatBubble(message: MessageData, isMine: Boolean) {
    val bubbleColor = if (isMine) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
    val textColor = if (isMine) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface

    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = if (isMine) Alignment.End else Alignment.Start) {
        if (!isMine) {
            Text(
                message.senderName,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, bottom = 2.dp)
            )
        }
        Surface(
            shape = RoundedCornerShape(
                topStart = if (isMine) 16.dp else 4.dp,
                topEnd = if (isMine) 4.dp else 16.dp,
                bottomStart = 16.dp,
                bottomEnd = 16.dp
            ),
            color = bubbleColor,
            modifier = Modifier.widthIn(max = 280.dp)
        ) {
            Text(
                message.content,
                style = MaterialTheme.typography.bodyMedium,
                color = textColor,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }
        Text(
            DateTimeUtils.getTimeAgo(LocalContext.current, message.sentAt),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 2.dp, start = 8.dp, end = 8.dp)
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
