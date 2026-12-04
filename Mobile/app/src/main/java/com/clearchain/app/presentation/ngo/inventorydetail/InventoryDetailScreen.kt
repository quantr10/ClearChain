package com.clearchain.app.presentation.ngo.inventorydetail

import android.content.Intent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import coil.compose.SubcomposeAsyncImage
import com.clearchain.app.R
import com.clearchain.app.domain.model.InventoryItem
import com.clearchain.app.domain.model.InventoryStatus
import com.clearchain.app.presentation.components.*
import com.clearchain.app.presentation.ngo.inventory.DistributeConfirmDialog
import com.clearchain.app.presentation.ngo.inventory.inventoryStatusLine
import com.clearchain.app.ui.theme.CardAvatarSize
import com.clearchain.app.ui.theme.CardPadding
import com.clearchain.app.ui.theme.DetailPhotoHeight
import com.clearchain.app.ui.theme.LabelGap
import com.clearchain.app.ui.theme.ListGap
import com.clearchain.app.ui.theme.MinTouchTarget
import com.clearchain.app.ui.theme.ScreenHPadding
import com.clearchain.app.ui.theme.ScreenPadding
import com.clearchain.app.ui.theme.SectionElevation
import com.clearchain.app.ui.theme.SimilarCardWidth
import com.clearchain.app.ui.theme.StepDiscSize
import com.clearchain.app.ui.theme.StepIconSize
import com.clearchain.app.ui.theme.StepLineWidth
import com.clearchain.app.util.DateTimeUtils
import com.clearchain.app.util.UiEvent

// ── Screen ───────────────────────────────────────────────────────────────────

/**
 * One item of the NGO's inventory: its photo and status, a timeline, where it came from and more from that store.
 * Food in stock keeps Mark as distributed in a bar at the bottom and its QR label in the title row.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InventoryDetailScreen(
    itemId: String,
    onNavigateBack: () -> Unit = {},
    onNavigateToRequestDetail: (String) -> Unit = {},
    onNavigateToPublicProfile: (String) -> Unit = {},
    onNavigateToListingDetail: (String) -> Unit = {},
    viewModel: InventoryDetailViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val resources = LocalResources.current
    val snackbarHostState = remember { SnackbarHostState() }
    var showFullPhoto by remember { mutableStateOf(false) }
    var confirmingDistribute by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(itemId) { viewModel.loadItem(itemId) }
    LaunchedEffect(Unit) {
        viewModel.uiEvent.collect { event ->
            if (event is UiEvent.ShowSnackbar) launchSnackbar(snackbarHostState, event.message)
        }
    }

    // QR label dialog
    if (state.showQrSheet) {
        state.item?.let { item ->
            QrLabelDialog(
                itemId = item.id,
                productName = item.productName,
                category = item.category,
                quantity = "${item.quantity} ${item.unit}",
                expiryDate = DateTimeUtils.formatDate(item.expiryDate),
                onShare = {
                    val text = "ClearChain Item\nID: ${item.id}\n" +
                        "Product: ${item.productName}\n" +
                        "Category: ${item.category}\n" +
                        "Qty: ${item.quantity} ${item.unit}\n" +
                        "Expires: ${DateTimeUtils.formatDate(item.expiryDate)}"
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, text)
                    }
                    context.startActivity(Intent.createChooser(intent, resources.getString(R.string.share_item_label)))
                },
                onDismiss = { viewModel.dismissQrSheet() }
            )
        }
    }
    if (showFullPhoto) {
        state.item?.photoUrl?.let { photoUrl ->
            FullPhotoDialog(photoUrl = photoUrl, onDismiss = { showFullPhoto = false })
        }
    }

    val item = state.item
    if (confirmingDistribute && item != null) {
        DismissWhenFinished(state.isDistributing) { confirmingDistribute = false }
        DistributeConfirmDialog(
            productName = item.productName,
            running = state.isDistributing,
            onConfirm = viewModel::distribute,
            onDismiss = { confirmingDistribute = false }
        )
    }

    val inStock = item?.status == InventoryStatus.ACTIVE
    Scaffold(
        contentWindowInsets = KeyboardOrNavigationBar,
        snackbarHost = { ClearChainSnackbarHost(snackbarHostState) },
        bottomBar = {
            if (inStock) {
                BottomActionBar {
                    ClearChainButton(
                        text = stringResource(R.string.action_mark_distributed),
                        onClick = { confirmingDistribute = true },
                        loading = state.isDistributing,
                        icon = Icons.Default.VolunteerActivism
                    )
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            ScreenTitleRow(
                title = stringResource(R.string.inventory_detail_title),
                onBack = onNavigateBack,
                modifier = Modifier.padding(horizontal = ScreenHPadding),
                backEnabled = !state.isDistributing
            ) {
                if (inStock) {
                    ClearChainActionIconButton(
                        icon = Icons.Default.QrCode2,
                        contentDescription = stringResource(R.string.cd_show_qr_label),
                        onClick = viewModel::showQrSheet
                    )
                }
            }
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                when {
                    state.isLoading -> LoadingState(Modifier.fillMaxSize())

                    state.error != null -> EmptyState(
                        icon = Icons.Default.ErrorOutline,
                        title = stringResource(R.string.error_generic),
                        subtitle = state.error,
                        actionLabel = stringResource(R.string.retry),
                        onAction = { viewModel.loadItem(itemId) }
                    )

                    item != null -> InventoryDetailContent(
                        item = item,
                        state = state,
                        onViewPhoto = { showFullPhoto = true },
                        onOpenProfile = onNavigateToPublicProfile,
                        onOpenRequest = onNavigateToRequestDetail,
                        onOpenListing = onNavigateToListingDetail
                    )
                }
            }
        }
    }
}

/** Everything under the title row, scrolling: photo, header, timeline, where it came from, more from the store. */
@Composable
private fun InventoryDetailContent(
    item: InventoryItem,
    state: InventoryDetailState,
    onViewPhoto: () -> Unit,
    onOpenProfile: (String) -> Unit,
    onOpenRequest: (String) -> Unit,
    onOpenListing: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(ListGap)
    ) {
        ItemPhoto(item, onViewPhoto)
        ItemHeader(item)
        TimelineCard(item)
        SourceCard(state, onOpenProfile, onOpenRequest)
        val request = state.relatedRequest
        if (request != null && state.moreFromStore.isNotEmpty()) {
            SectionCard(stringResource(R.string.more_from_named, request.groceryLabel()), contentSpacing = ListGap) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(CardPadding)) {
                    items(state.moreFromStore, key = { it.id }) { listing ->
                        ListingCard(
                            listing = listing,
                            onClick = { onOpenListing(listing.id) },
                            modifier = Modifier.width(SimilarCardWidth)
                        )
                    }
                }
            }
        }
    }
}

// ── Photo and header ─────────────────────────────────────────────────────────

/** The photo with its status badge and, until the food goes out, the expiry strip. A tap opens it in full. */
@Composable
private fun ItemPhoto(item: InventoryItem, onViewPhoto: () -> Unit) {
    val imageUrl = item.photoUrl?.takeIf { it.isNotBlank() }
    val daysUntilExpiry = remember(item.expiryDate) { daysUntil(item.expiryDate) }
    val viewPhoto = stringResource(R.string.cd_view_photo, item.productName)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(DetailPhotoHeight),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = SectionElevation
    ) {
        Box {
            if (imageUrl != null) {
                SubcomposeAsyncImage(
                    model = imageUrl,
                    contentDescription = null,
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(role = Role.Button, onClick = onViewPhoto)
                        .semantics { contentDescription = viewPhoto },
                    contentScale = ContentScale.Crop,
                    loading = { FoodImagePlaceholder(Modifier.fillMaxSize()) },
                    error = { FoodImagePlaceholder(Modifier.fillMaxSize()) }
                )
            } else {
                FoodImagePlaceholder(Modifier.fillMaxSize())
            }
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(ListGap)
            ) {
                InventoryStatusBadge(item.status)
            }
            if (item.status != InventoryStatus.DISTRIBUTED) {
                ExpiryUrgencyBanner(daysUntilExpiry, Modifier.align(Alignment.BottomCenter))
            }
        }
    }
}

/** The name with its category chip (below it when the name needs the room), then "3 kg · Expires tomorrow". */
@Composable
private fun ItemHeader(item: InventoryItem) {
    val category = inventoryCategoryLabel(item.category)
    BadgeBesideOrBelow(
        text = {
            Text(
                text = item.productName,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { heading() }
            )
        },
        badge = {
            if (category.isNotBlank()) InventoryCategoryBadge(item.category)
        }
    )
    val quantity = quantityText(item.quantity, item.unit)
    val line = inventoryStatusLine(item)
    val quantityColor = MaterialTheme.colorScheme.onSurface
    val separatorColor = MaterialTheme.colorScheme.onSurfaceVariant
    Text(
        text = buildAnnotatedString {
            withStyle(SpanStyle(color = quantityColor, fontWeight = FontWeight.SemiBold)) { append(quantity) }
            withStyle(SpanStyle(color = separatorColor)) { append(" · ") }
            withStyle(SpanStyle(color = line.color, fontWeight = FontWeight.SemiBold)) { append(line.text) }
        },
        style = MaterialTheme.typography.bodyMedium
    )
}

// ── Timeline ─────────────────────────────────────────────────────────────────

/** One step of an item's timeline: [done] steps take the primary disc, others a plain disc in [valueColor]. */
private data class TimelineStep(
    val icon: ImageVector,
    val name: String,
    val value: String,
    val valueColor: Color,
    val done: Boolean
)

/** Received, then expiry and distribution in date order, each step read as one. */
@Composable
private fun TimelineCard(item: InventoryItem) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val days = remember(item.expiryDate) { daysUntil(item.expiryDate) }
    val expiryDate = DateTimeUtils.formatDate(item.expiryDate)
    val received = TimelineStep(
        Icons.Default.Inventory,
        stringResource(R.string.inventory_step_received),
        DateTimeUtils.formatDate(item.receivedAt),
        muted,
        done = true
    )
    val distributedName = stringResource(R.string.inventory_step_distributed)
    val steps = when (item.status) {
        InventoryStatus.ACTIVE -> listOf(
            received,
            TimelineStep(
                Icons.Default.Event,
                stringResource(R.string.inventory_step_expires),
                expiryDate,
                expiryTextColor(days),
                done = false
            ),
            TimelineStep(
                Icons.Default.VolunteerActivism,
                distributedName,
                stringResource(R.string.inventory_not_yet),
                muted,
                done = false
            )
        )
        InventoryStatus.EXPIRED -> listOf(
            received,
            TimelineStep(
                Icons.Default.Warning,
                stringResource(R.string.inventory_step_expired),
                expiryDate,
                MaterialTheme.colorScheme.error,
                done = false
            ),
            TimelineStep(
                Icons.Default.VolunteerActivism,
                distributedName,
                stringResource(R.string.inventory_not_distributed),
                muted,
                done = false
            )
        )
        InventoryStatus.DISTRIBUTED -> listOf(
            received,
            TimelineStep(
                Icons.Default.VolunteerActivism,
                distributedName,
                item.distributedAt?.let { DateTimeUtils.formatDate(it) }.orEmpty(),
                muted,
                done = true
            ),
            TimelineStep(
                Icons.Default.Event,
                stringResource(R.string.inventory_step_expiry_date),
                expiryDate,
                muted,
                done = false
            )
        )
    }
    SectionCard(stringResource(R.string.section_timeline)) {
        Column {
            steps.forEachIndexed { index, step -> TimelineStepRow(step, isLast = index == steps.lastIndex) }
        }
    }
}

/** A step's disc, joined to the next by a rail, beside its name and value. */
@Composable
private fun TimelineStepRow(step: TimelineStep, isLast: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(CardPadding)
    ) {
        Column(modifier = Modifier.fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
            Surface(
                modifier = Modifier.size(StepDiscSize),
                shape = CircleShape,
                color = if (step.done) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        step.icon,
                        contentDescription = null,
                        modifier = Modifier.size(StepIconSize),
                        tint = if (step.done) MaterialTheme.colorScheme.primary else step.valueColor
                    )
                }
            }
            if (!isLast) {
                Box(
                    Modifier
                        .width(StepLineWidth)
                        .weight(1f)
                        .background(MaterialTheme.colorScheme.outlineVariant)
                )
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .then(if (isLast) Modifier else Modifier.padding(bottom = ListGap)),
            verticalArrangement = Arrangement.spacedBy(LabelGap)
        ) {
            Text(
                text = step.name,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (step.value.isNotBlank()) {
                Text(text = step.value, style = MaterialTheme.typography.bodySmall, color = step.valueColor)
            }
        }
    }
}

// ── Where it came from ───────────────────────────────────────────────────────

/** The store that gave the food and the pickup it came in, each opening where it leads; nothing without a request. */
@Composable
private fun SourceCard(
    state: InventoryDetailState,
    onOpenProfile: (String) -> Unit,
    onOpenRequest: (String) -> Unit
) {
    val request = state.relatedRequest
    when {
        request != null -> SectionCard(stringResource(R.string.section_where_from)) {
            val store = request.groceryLabel()
            SourceRow(
                caption = stringResource(R.string.donated_by),
                value = store,
                onClickLabel = stringResource(R.string.cd_open_profile_of, store),
                onClick = { onOpenProfile(request.groceryId) }
            ) {
                AvatarImage(
                    imageUrl = request.groceryProfilePictureUrl,
                    name = store,
                    size = CardAvatarSize,
                    modifier = Modifier.clearAndSetSemantics {}
                )
            }
            // A request from before carts has no items; its own title stands for its one item.
            val itemCount = request.items.size.takeIf { it > 0 } ?: 1
            val names = request.items.map { it.listingTitle }
                .ifEmpty { listOf(request.listingTitle) }
                .filter { it.isNotBlank() }
                .joinToString(", ")
            SourceRow(
                caption = pluralStringResource(R.plurals.inventory_pickup_of_n_items, itemCount, itemCount),
                value = names.takeIf { it.isNotBlank() },
                onClickLabel = stringResource(R.string.cd_open_request_details),
                onClick = { onOpenRequest(request.id) }
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.ReceiptLong,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        state.isLoadingRequest -> SectionCard(stringResource(R.string.section_where_from)) {
            LoadingState(
                modifier = Modifier.fillMaxWidth(),
                message = stringResource(R.string.loading_source_info)
            )
        }
    }
}

/** One row of the source card: [leading], [caption] over [value], and a chevron; the whole row opens. */
@Composable
private fun SourceRow(
    caption: String,
    value: String?,
    onClickLabel: String,
    onClick: () -> Unit,
    leading: @Composable () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MinTouchTarget)
            .clickable(onClickLabel = onClickLabel, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(CardPadding)
    ) {
        Box(Modifier.size(CardAvatarSize), contentAlignment = Alignment.Center) { leading() }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(LabelGap)) {
            Text(
                text = caption,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            value?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

// ── QR label dialog ──────────────────────────────────────────────────────────

@Composable
private fun QrLabelDialog(
    itemId: String,
    productName: String,
    category: String,
    quantity: String,
    expiryDate: String,
    onShare: () -> Unit,
    onDismiss: () -> Unit
) {
    // Derive a simple QR-like matrix from the item ID bytes (visual only, not scannable)
    val qrMatrix = remember(itemId) { generateQrMatrix(itemId, 21) }
    val qrColor = MaterialTheme.colorScheme.onSurface

    ConfirmDialog(
        onDismiss = onDismiss,
        icon = Icons.Default.QrCode,
        title = stringResource(R.string.qr_item_label_title),
        message = stringResource(R.string.msg_qr_label),
        confirmLabel = stringResource(R.string.btn_share_label),
        confirmIcon = Icons.Default.Share,
        dismissLabel = stringResource(R.string.dialog_close),
        onConfirm = onShare
    ) {
        // QR code canvas (visual pattern derived from item ID)
        Canvas(modifier = Modifier.size(180.dp).align(Alignment.CenterHorizontally)) {
            val cellSize = size.width / qrMatrix.size
            qrMatrix.forEachIndexed { row, cols ->
                cols.forEachIndexed { col, filled ->
                    if (filled) {
                        drawRect(
                            color = qrColor,
                            topLeft = Offset(col * cellSize, row * cellSize),
                            size = androidx.compose.ui.geometry.Size(cellSize - 1f, cellSize - 1f)
                        )
                    }
                }
            }
        }

        // Label details card
        ClearChainSurfaceCard {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                LabelRow(stringResource(R.string.label_product), productName)
                LabelRow(stringResource(R.string.label_category_short), category)
                LabelRow(stringResource(R.string.label_quantity_short), quantity)
                LabelRow(stringResource(R.string.label_expires_short), expiryDate)
                LabelRow(stringResource(R.string.label_id), itemId.take(8).uppercase())
            }
        }
    }
}

@Composable
private fun LabelRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold
        )
    }
}

/** A deterministic grid pattern derived from the item id, drawn as a QR-like visual (not scannable). */
private fun generateQrMatrix(seed: String, size: Int): Array<BooleanArray> {
    val matrix = Array(size) { BooleanArray(size) }
    val bytes = seed.toByteArray()
    // Finder patterns (corners)
    for (r in 0..6) for (c in 0..6) {
        val inOuter = r == 0 || r == 6 || c == 0 || c == 6
        val inInner = r in 2..4 && c in 2..4
        matrix[r][c] = inOuter || inInner
        matrix[r][size - 1 - c] = inOuter || inInner
        matrix[size - 1 - r][c] = inOuter || inInner
    }
    // Data modules (deterministic from seed)
    for (r in 8 until size) {
        for (c in 8 until size) {
            val idx = (r * size + c) % bytes.size
            matrix[r][c] = bytes[idx].toInt() and ((r + c) % 8) != 0
        }
    }
    return matrix
}
