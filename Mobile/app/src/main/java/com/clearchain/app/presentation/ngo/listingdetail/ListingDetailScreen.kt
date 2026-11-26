package com.clearchain.app.presentation.ngo.listingdetail

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import coil.compose.SubcomposeAsyncImage
import com.clearchain.app.R
import com.clearchain.app.data.remote.api.PublicProfileData
import com.clearchain.app.data.remote.dto.CartItemData
import com.clearchain.app.domain.model.Listing
import com.clearchain.app.domain.model.ListingStatus
import com.clearchain.app.domain.model.OrganizationType
import com.clearchain.app.presentation.components.*
import com.clearchain.app.ui.theme.CardPadding
import com.clearchain.app.ui.theme.ControlHeight
import com.clearchain.app.ui.theme.ControlIconSize
import com.clearchain.app.ui.theme.DetailIconSize
import com.clearchain.app.ui.theme.DetailPhotoHeight
import com.clearchain.app.ui.theme.IconGap
import com.clearchain.app.ui.theme.LabelGap
import com.clearchain.app.ui.theme.ListGap
import com.clearchain.app.ui.theme.OverlayAvatarSize
import com.clearchain.app.ui.theme.ScreenHPadding
import com.clearchain.app.ui.theme.ScreenPadding
import com.clearchain.app.ui.theme.SectionElevation
import com.clearchain.app.ui.theme.SimilarCardWidth
import com.clearchain.app.util.DateTimeUtils
import com.clearchain.app.util.UiEvent
import com.clearchain.app.util.dialPhone
import com.clearchain.app.util.mapsQuery
import com.clearchain.app.util.openInGoogleMaps
import com.clearchain.app.util.sendEmail

/** The statuses a grocery can edit a listing in: the server edits only available ones. */
private val EditableStatuses = setOf(ListingStatus.AVAILABLE)

/** The statuses a grocery can delete a listing in. */
private val DeletableStatuses = setOf(ListingStatus.AVAILABLE, ListingStatus.ARCHIVED, ListingStatus.EXPIRED)

/**
 * One listing, for the NGOs that can request it and for the grocery that posted it. An NGO adds it to the cart from
 * the bar at the bottom.
 */
@Composable
fun ListingDetailScreen(
    listingId: String,
    onNavigateBack: () -> Unit,
    onNavigateToListingDetail: (String) -> Unit = {},
    onNavigateToStoreProfile: (String) -> Unit = {},
    onNavigateToEdit: (String) -> Unit = {},
    onOpenCart: () -> Unit = {},
    onViewRequests: () -> Unit = {},
    viewModel: ListingDetailViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var fullscreenImageUrl by remember { mutableStateOf<String?>(null) }
    // Held here rather than in the bar, so it outlives the item leaving the cart.
    var confirmingRemoval by remember { mutableStateOf(false) }

    LaunchedEffect(listingId) { viewModel.onEvent(ListingDetailEvent.LoadListing(listingId)) }

    LaunchedEffect(Unit) {
        // A delete closes the screen right after its snackbar, so that message goes to the screen below.
        var lastMessage: String? = null
        viewModel.uiEvent.collect { event ->
            when (event) {
                is UiEvent.ShowSnackbar -> {
                    lastMessage = event.message
                    launchSnackbar(snackbarHostState, event.message)
                }
                is UiEvent.NavigateUp -> {
                    onNavigateBack()
                    lastMessage?.let { LandingMessages.post(it) }
                }
                else -> Unit
            }
        }
    }

    // ── Dialogs ──────────────────────────────────────────────────────────────
    if (state.showDeleteConfirm) {
        ConfirmDialog(
            icon = Icons.Default.DeleteForever,
            title = stringResource(R.string.delete),
            message = stringResource(R.string.msg_delete_listing_confirm, state.listing?.title ?: ""),
            confirmLabel = stringResource(R.string.delete),
            isDestructive = true,
            confirmLoading = state.isDeleting,
            onConfirm = { viewModel.onEvent(ListingDetailEvent.DeleteListing) },
            onDismiss = { viewModel.onEvent(ListingDetailEvent.DismissDeleteConfirm) }
        )
    }

    if (state.showArchiveConfirm) {
        ConfirmDialog(
            icon = Icons.Default.Archive,
            title = stringResource(R.string.action_archive),
            message = stringResource(R.string.msg_archive_listing_confirm, state.listing?.title ?: ""),
            confirmLabel = stringResource(R.string.action_archive),
            confirmLoading = state.isArchiving,
            onConfirm = { viewModel.onEvent(ListingDetailEvent.ArchiveListing) },
            onDismiss = { viewModel.onEvent(ListingDetailEvent.DismissArchiveConfirm) }
        )
    }

    if (state.showRestoreConfirm) {
        ConfirmDialog(
            icon = Icons.Default.Unarchive,
            title = stringResource(R.string.action_restore),
            message = stringResource(R.string.msg_restore_listing_confirm, state.listing?.title ?: ""),
            confirmLabel = stringResource(R.string.action_restore),
            confirmLoading = state.isRestoring,
            onConfirm = { viewModel.onEvent(ListingDetailEvent.RestoreListing) },
            onDismiss = { viewModel.onEvent(ListingDetailEvent.DismissRestoreConfirm) }
        )
    }

    if (confirmingRemoval) {
        RemoveFromCartDialog(
            itemName = state.listing?.title.orEmpty(),
            loading = state.updatingCartListingId == listingId,
            onConfirm = { viewModel.onEvent(ListingDetailEvent.RemoveCartItem(listingId)) },
            onDismiss = { confirmingRemoval = false }
        )
    }

    fullscreenImageUrl?.let { url ->
        FullPhotoDialog(
            photoUrl = url,
            onDismiss = { fullscreenImageUrl = null }
        )
    }

    val shownListing = state.listing?.takeIf { state.error == null }
    val isNgo = state.currentUserType == OrganizationType.NGO
    val isGrocery = state.currentUserType == OrganizationType.GROCERY
    val profile = state.groceryProfile
    val displayQty = state.availabilityOverride ?: shownListing?.quantity ?: 0
    val hours = profile?.hours?.takeIf { it.isNotBlank() } ?: shownListing?.let { listingHours(it) }

    Scaffold(
        contentWindowInsets = KeyboardOrNavigationBar,
        snackbarHost = { ClearChainSnackbarHost(snackbarHostState) },
        bottomBar = {
            if (shownListing != null && isGrocery) {
                GroceryActionBar(
                    status = shownListing.status,
                    busy = state.isDeleting || state.isArchiving || state.isRestoring,
                    onArchive = { viewModel.onEvent(ListingDetailEvent.ShowArchiveConfirm) },
                    onRestore = { viewModel.onEvent(ListingDetailEvent.ShowRestoreConfirm) },
                    onDelete = { viewModel.onEvent(ListingDetailEvent.ShowDeleteConfirm) },
                    onViewRequests = onViewRequests
                )
            } else if (shownListing != null && isNgo && shownListing.status == ListingStatus.AVAILABLE) {
                CartBar(
                    listing = shownListing,
                    cartItem = state.cartItemsByListingId[shownListing.id],
                    availableQuantity = displayQty,
                    isUpdatingCart = state.isUpdatingCart,
                    loading = state.updatingCartListingId == shownListing.id,
                    onAdd = { viewModel.onEvent(ListingDetailEvent.AddToCart(shownListing.id)) },
                    onIncrement = { viewModel.onEvent(ListingDetailEvent.IncrementCartItem(shownListing.id)) },
                    onDecrement = { viewModel.onEvent(ListingDetailEvent.DecrementCartItem(shownListing.id)) },
                    onRemove = { confirmingRemoval = true },
                    onOpenCart = onOpenCart
                )
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            ScreenTitleRow(
                title = stringResource(R.string.title_listing_details),
                backEnabled = !(state.isDeleting || state.isArchiving || state.isRestoring || state.isUpdatingCart),
                onBack = onNavigateBack,
                modifier = Modifier.padding(horizontal = ScreenHPadding)
            ) {
                if (shownListing != null) {
                    if (isGrocery && shownListing.status in EditableStatuses) {
                        ClearChainActionIconButton(
                            icon = Icons.Default.Edit,
                            contentDescription = stringResource(R.string.edit_listing),
                            onClick = { onNavigateToEdit(shownListing.id) }
                        )
                    } else if (isNgo) {
                        val shareText = listingShareText(shownListing, displayQty, hours)
                        val shareTitle = stringResource(R.string.cd_share)
                        Row(horizontalArrangement = Arrangement.spacedBy(ListGap)) {
                            ClearChainActionIconButton(
                                icon = if (state.isSaved) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                contentDescription = stringResource(
                                    if (state.isSaved) R.string.cd_remove_from_saved else R.string.cd_save_listing
                                ),
                                onClick = { viewModel.onEvent(ListingDetailEvent.ToggleSave) },
                                tint = if (state.isSaved) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                loading = state.isTogglingFave
                            )
                            ClearChainActionIconButton(
                                icon = Icons.Default.Share,
                                contentDescription = shareTitle,
                                onClick = {
                                    context.startActivity(
                                        Intent.createChooser(
                                            Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(Intent.EXTRA_TEXT, shareText)
                                                putExtra(Intent.EXTRA_SUBJECT, shownListing.title)
                                            },
                                            shareTitle
                                        )
                                    )
                                }
                            )
                        }
                    }
                }
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                when {
                    state.error != null -> EmptyState(
                        icon = Icons.Default.ErrorOutline,
                        title = stringResource(R.string.error_generic),
                        subtitle = state.error,
                        actionLabel = stringResource(R.string.retry),
                        onAction = { viewModel.onEvent(ListingDetailEvent.LoadListing(listingId)) }
                    )

                    // A reload keeps the listing on screen.
                    shownListing != null -> Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(ScreenPadding),
                        verticalArrangement = Arrangement.spacedBy(ListGap)
                    ) {
                        ListingPhoto(listing = shownListing, onViewPhoto = { fullscreenImageUrl = it })

                        Column(verticalArrangement = Arrangement.spacedBy(LabelGap)) {
                            Text(
                                shownListing.title,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.semantics { heading() }
                            )
                            CategoryBadge(shownListing.category)
                        }

                        FactsCard(listing = shownListing, quantity = displayQty, hours = hours)

                        // Only once the user is known: a grocery's own listing never flashes this card.
                        if (state.currentUserType != null && !isGrocery) {
                            PickUpFromCard(
                                listing = shownListing,
                                profile = profile,
                                onOpenProfile = { onNavigateToStoreProfile(shownListing.groceryId) }
                            )
                        }

                        if (shownListing.description.isNotBlank()) {
                            TextCard(stringResource(R.string.label_description), shownListing.description)
                        }

                        if (shownListing.notes.isNotBlank()) {
                            TextCard(stringResource(R.string.label_notes), shownListing.notes)
                        }

                        // ── Similar listings card (NGO only) ─────────────────
                        if (!isGrocery && state.similarListings.isNotEmpty()) {
                            SectionCard(stringResource(R.string.section_similar_listings)) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(CardPadding)) {
                                    items(state.similarListings, key = { it.id }) { similar ->
                                        ListingCard(
                                            listing = similar,
                                            onClick = { onNavigateToListingDetail(similar.id) },
                                            modifier = Modifier.width(SimilarCardWidth)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    else -> LoadingState(Modifier.fillMaxSize())
                }
            }
        }
    }
}

// ── Cards ────────────────────────────────────────────────────────────────────

/** The listing's photo, with its status and how near it is to expiry. A tap opens it full screen. */
@Composable
private fun ListingPhoto(listing: Listing, onViewPhoto: (String) -> Unit) {
    val imageUrl = listing.imageUrl?.takeIf { it.isNotBlank() }
    val daysUntilExpiry = remember(listing.expiryDate) { daysUntil(listing.expiryDate) }
    val viewPhoto = stringResource(R.string.cd_view_photo, listing.title)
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
                        .clickable(role = Role.Button) { onViewPhoto(imageUrl) }
                        .semantics { contentDescription = viewPhoto },
                    contentScale = ContentScale.Crop,
                    loading = { FoodImagePlaceholder(Modifier.fillMaxSize()) },
                    error = { FoodImagePlaceholder(Modifier.fillMaxSize()) }
                )
            } else {
                FoodImagePlaceholder(Modifier.fillMaxSize())
            }
            Box(Modifier.align(Alignment.TopEnd).padding(ListGap)) {
                ListingStatusBadge(listing.status)
            }
            ExpiryUrgencyBanner(daysUntilExpiry, Modifier.align(Alignment.BottomCenter))
        }
    }
}

/** How much is left, until when, when it can be picked up and how far it is. What isn't known is left out. */
@Composable
private fun FactsCard(listing: Listing, quantity: Int, hours: String?) {
    val daysUntilExpiry = remember(listing.expiryDate) { daysUntil(listing.expiryDate) }
    val reserved = listing.status == ListingStatus.RESERVED
    SectionCard(title = "") {
        CompactDetailRow(
            icon = Icons.Default.Scale,
            text = if (reserved) {
                stringResource(R.string.listing_quantity_reserved, quantity, listing.unit)
            } else {
                stringResource(R.string.listing_quantity_available, quantity, listing.unit)
            },
            iconTint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (listing.expiryDate.isNotBlank()) {
            CompactDetailRow(
                icon = Icons.Default.CalendarToday,
                text = expiryLabel(daysUntilExpiry, listing.expiryDate),
                textColor = expiryTextColor(daysUntilExpiry)
            )
        }
        hours?.let {
            CompactDetailRow(
                icon = Icons.Default.Schedule,
                text = stringResource(R.string.listing_pickup_hours, it),
                iconTint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        listing.distanceKm?.let {
            CompactDetailRow(
                icon = Icons.Default.NearMe,
                text = stringResource(R.string.distance_km_away, it),
                iconTint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (reserved) {
            Row(horizontalArrangement = Arrangement.spacedBy(IconGap)) {
                Icon(
                    Icons.Default.Info,
                    contentDescription = null,
                    modifier = Modifier.size(DetailIconSize),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    stringResource(R.string.listing_reserved_info),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** Who the food is picked up from, and how to reach them. */
@Composable
private fun PickUpFromCard(listing: Listing, profile: PublicProfileData?, onOpenProfile: () -> Unit) {
    val context = LocalContext.current
    SectionCard(stringResource(R.string.section_pick_up_from)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = ControlHeight)
                .clickable(
                    onClickLabel = stringResource(R.string.cd_open_profile_of, listing.groceryName),
                    role = Role.Button,
                    onClick = onOpenProfile
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ListGap)
        ) {
            AvatarImage(
                imageUrl = listing.groceryProfilePictureUrl,
                name = listing.groceryName,
                size = OverlayAvatarSize,
                modifier = Modifier.clearAndSetSemantics { }
            )
            Text(
                listing.groceryName,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            Icon(
                Icons.Default.ChevronRight,
                contentDescription = null,
                modifier = Modifier.size(ControlIconSize),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        val address = pickupAddress(listing, profile)
        if (address.isNotBlank()) {
            ContactRow(
                icon = Icons.Default.Place,
                text = address,
                actionLabel = stringResource(R.string.action_get_directions),
                onClick = {
                    openInGoogleMaps(context, mapsQuery(profile?.latitude, profile?.longitude, address))
                }
            )
        }
        profile?.email?.takeIf { it.isNotBlank() }?.let { email ->
            ContactRow(
                icon = Icons.Default.Email,
                text = email,
                actionLabel = stringResource(R.string.action_send_email),
                onClick = { sendEmail(context, email) }
            )
        }
        profile?.phone?.takeIf { it.isNotBlank() }?.let { phone ->
            ContactRow(
                icon = Icons.Default.Phone,
                text = phone,
                actionLabel = stringResource(R.string.action_call),
                onClick = { dialPhone(context, phone) }
            )
        }
    }
}

/**
 * The grocery's full address, or the listing's city until its profile loads. Street, city, state and zip are stored
 * separately, so the street alone reads as a partial address. The account details screen assembles it the same way.
 */
private fun pickupAddress(listing: Listing, profile: PublicProfileData?): String =
    listOfNotNull(
        profile?.address?.substringBefore(',')?.trim()?.takeIf { it.isNotBlank() },
        profile?.location?.trim()?.takeIf { it.isNotBlank() },
        profile?.state?.trim()?.takeIf { it.isNotBlank() },
        profile?.zipCode?.trim()?.takeIf { it.isNotBlank() }
    ).joinToString(", ").ifBlank { listing.location }

/** One way to reach the grocery: its [text], and a tap that does what [actionLabel] says. */
@Composable
private fun ContactRow(icon: ImageVector, text: String, actionLabel: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = ControlHeight)
            .clickable(onClickLabel = actionLabel, role = Role.Button, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(IconGap)
    ) {
        Icon(
            icon,
            contentDescription = null,
            modifier = Modifier.size(DetailIconSize),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f)
        )
    }
}

/** A titled card holding [text] in full. */
@Composable
private fun TextCard(title: String, text: String) {
    SectionCard(title) {
        Text(
            text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

// ── Grocery bar ──────────────────────────────────────────────────────────────

/**
 * The grocery's actions on its own listing, following [status]: archive or restore beside delete, delete alone,
 * the way to Requests for a reserved listing, or nothing once it's completed. Each opens its dialog.
 */
@Composable
private fun GroceryActionBar(
    status: ListingStatus,
    busy: Boolean,
    onArchive: () -> Unit,
    onRestore: () -> Unit,
    onDelete: () -> Unit,
    onViewRequests: () -> Unit
) {
    if (status == ListingStatus.COMPLETED) return
    BottomActionBar {
        EqualOrStackedRow(modifier = Modifier.fillMaxWidth()) {
            when (status) {
                ListingStatus.AVAILABLE -> ClearChainOutlinedButton(
                    text = stringResource(R.string.action_archive),
                    onClick = onArchive,
                    enabled = !busy,
                    icon = Icons.Default.Archive,
                    fillMaxWidth = true
                )
                ListingStatus.ARCHIVED -> ClearChainOutlinedButton(
                    text = stringResource(R.string.action_restore),
                    onClick = onRestore,
                    enabled = !busy,
                    icon = Icons.Default.Unarchive,
                    fillMaxWidth = true
                )
                ListingStatus.RESERVED -> ClearChainOutlinedButton(
                    text = stringResource(R.string.action_view_requests),
                    onClick = onViewRequests,
                    icon = Icons.Default.LocalShipping,
                    fillMaxWidth = true
                )
                else -> Unit
            }
            if (status in DeletableStatuses) {
                ClearChainOutlinedButton(
                    text = stringResource(R.string.delete),
                    onClick = onDelete,
                    enabled = !busy,
                    icon = Icons.Default.Delete,
                    contentColor = MaterialTheme.colorScheme.error,
                    fillMaxWidth = true
                )
            }
        }
    }
}

// ── Cart bar ─────────────────────────────────────────────────────────────────

/** Add to cart, or once the listing is in the cart, its quantity and the way to the cart. */
@Composable
private fun CartBar(
    listing: Listing,
    cartItem: CartItemData?,
    availableQuantity: Int,
    isUpdatingCart: Boolean,
    loading: Boolean,
    onAdd: () -> Unit,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    onRemove: () -> Unit,
    onOpenCart: () -> Unit
) {
    BottomActionBar {
        if (cartItem == null || cartItem.requestedQuantity <= 0) {
            ClearChainButton(
                text = stringResource(R.string.cart_add_to_cart),
                onClick = onAdd,
                enabled = availableQuantity > 0 && !isUpdatingCart,
                loading = loading,
                icon = Icons.Default.AddShoppingCart
            )
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(IconGap)
            ) {
                ClearChainQuantityStepper(
                    quantity = cartItem.requestedQuantity,
                    unit = listing.unit,
                    itemName = listing.title,
                    canIncrement = cartItem.requestedQuantity < availableQuantity,
                    enabled = !isUpdatingCart,
                    onDecrement = onDecrement,
                    onIncrement = onIncrement,
                    modifier = Modifier.weight(1f, fill = false),
                    loading = loading
                )
                ClearChainActionIconButton(
                    icon = Icons.Default.Delete,
                    contentDescription = stringResource(R.string.cd_cart_remove, listing.title),
                    onClick = onRemove,
                    tint = MaterialTheme.colorScheme.error,
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    enabled = !isUpdatingCart
                )
            }
            ClearChainOutlinedButton(
                text = stringResource(R.string.action_view_cart),
                onClick = onOpenCart,
                modifier = Modifier.weight(1f),
                enabled = !isUpdatingCart,
                icon = Icons.Default.ShoppingCart
            )
        }
    }
}

// ── Sharing ──────────────────────────────────────────────────────────────────

/** What sharing [listing] sends, a line for each thing that's known. */
@Composable
private fun listingShareText(listing: Listing, quantity: Int, hours: String?): String = listOfNotNull(
    listing.title,
    stringResource(R.string.listing_quantity_available, quantity, listing.unit),
    listing.expiryDate.takeIf { it.isNotBlank() }
        ?.let { stringResource(R.string.listing_expires_on, DateTimeUtils.formatDate(it)) },
    hours?.let { stringResource(R.string.share_listing_hours, it) },
    if (listing.location.isBlank()) {
        listing.groceryName
    } else {
        stringResource(R.string.share_listing_at, listing.groceryName, listing.location)
    }
).joinToString("\n")
