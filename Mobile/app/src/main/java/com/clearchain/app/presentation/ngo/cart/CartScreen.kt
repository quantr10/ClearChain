package com.clearchain.app.presentation.ngo.cart

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.clearchain.app.R
import com.clearchain.app.data.remote.dto.CartGroupData
import com.clearchain.app.data.remote.dto.CartItemData
import com.clearchain.app.presentation.components.*
import com.clearchain.app.presentation.navigation.Screen
import com.clearchain.app.ui.theme.CardPadding
import com.clearchain.app.ui.theme.ControlIconSize
import com.clearchain.app.ui.theme.IconGap
import com.clearchain.app.ui.theme.LabelGap
import com.clearchain.app.ui.theme.ListGap
import com.clearchain.app.ui.theme.OverlayAvatarSize
import com.clearchain.app.ui.theme.ScreenHPadding
import com.clearchain.app.ui.theme.ScreenPadding
import com.clearchain.app.ui.theme.TileGap
import com.clearchain.app.util.UiEvent

/** How much of a time is shown: "HH:mm". */
private const val SHORT_TIME_LENGTH = 5

/** The NGO's cart, one card for each grocery, since a pickup request goes to one grocery. */
@Composable
fun CartScreen(
    onNavigate: (String) -> Unit = {},
    onNavigateBack: () -> Unit = {},
    viewModel: CartViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    BlockBackWhile(state.updatingItemId != null || state.removingItemId != null)
    val snackbarHostState = remember { SnackbarHostState() }
    // Held here rather than in its row, so it outlives the item leaving the cart.
    var itemToRemove by remember { mutableStateOf<CartItemData?>(null) }
    val visibleGroups = remember(state.groups, state.searchQuery, state.selectedSort) {
        state.groups
            .filterCartGroups(state.searchQuery)
            .sortCartGroups(state.selectedSort.value)
    }
    val visibleItemCount = visibleGroups.sumOf { it.items.size }

    LaunchedEffect(Unit) {
        viewModel.uiEvent.collect { event ->
            when (event) {
                is UiEvent.ShowSnackbar -> launchSnackbar(snackbarHostState, event.message)
                is UiEvent.Navigate -> onNavigate(event.route)
                else -> Unit
            }
        }
    }

    // Back from a listing or a submitted request, the cart may have changed. The first resume of a
    // new screen is skipped: the view model has only just loaded it.
    var skipNextResume by rememberSaveable { mutableStateOf(true) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (skipNextResume) {
            skipNextResume = false
        } else {
            viewModel.onEvent(CartEvent.LoadCart)
        }
    }

    itemToRemove?.let { item ->
        RemoveFromCartDialog(
            itemName = item.title,
            loading = state.removingItemId == item.id,
            onConfirm = { viewModel.onEvent(CartEvent.RemoveItem(item.id)) },
            onDismiss = { itemToRemove = null }
        )
    }

    Scaffold(
        snackbarHost = { ClearChainSnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            ScreenTitleRow(
                title = stringResource(R.string.nav_cart),
                onBack = onNavigateBack,
                modifier = Modifier.padding(horizontal = ScreenHPadding),
                backEnabled = state.updatingItemId == null && state.removingItemId == null
            )

            val hasItems = state.groups.any { it.items.isNotEmpty() }
            val listAreaState = when {
                state.error != null && !hasItems -> ListAreaState.Error(
                    title = stringResource(R.string.error_generic),
                    message = state.error,
                    onRetry = { viewModel.onEvent(CartEvent.LoadCart) }
                )
                state.isLoading && !hasItems -> ListAreaState.Loading
                hasItems && visibleGroups.isEmpty() -> ListAreaState.Empty(
                    icon = Icons.Default.SearchOff,
                    title = stringResource(R.string.empty_cart_no_match_title),
                    subtitle = stringResource(R.string.empty_cart_no_match_subtitle)
                )
                !hasItems -> ListAreaState.Empty(
                    icon = Icons.Default.ShoppingCart,
                    title = stringResource(R.string.cart_empty_title),
                    subtitle = stringResource(R.string.cart_empty_subtitle)
                )
                else -> ListAreaState.Content
            }

            ListScreenHeader {
                ListHeaderSearchRow(
                    query = state.searchQuery,
                    onQueryChange = { viewModel.onEvent(CartEvent.SearchQueryChanged(it)) },
                    placeholder = stringResource(R.string.hint_search_cart)
                )

                if (listAreaState is ListAreaState.Content) {
                    ResultsCountAndSort(
                        count = visibleItemCount,
                        countLabel = R.plurals.n_items,
                        selectedSort = state.selectedSort,
                        onSortSelected = { viewModel.onEvent(CartEvent.SortOptionChanged(it)) },
                        sortOptions = state.availableSortOptions
                    )
                }
            }

            ListArea(
                state = listAreaState,
                isRefreshing = false,
                onRefresh = null,
                modifier = Modifier.fillMaxWidth().weight(1f)
            ) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = ScreenPadding,
                    verticalArrangement = Arrangement.spacedBy(ListGap)
                ) {
                    items(visibleGroups, key = { it.groceryId }) { group ->
                        CartGroupCard(
                            group = group,
                            loadedGroup = state.groups.firstOrNull { it.groceryId == group.groceryId } ?: group,
                            state = state,
                            onEvent = viewModel::onEvent,
                            onRemoveItem = { itemToRemove = it },
                            onListingClick = { listingId -> onNavigate(Screen.ListingDetail.createRoute(listingId)) },
                            onGroceryClick = { groceryId -> onNavigate(Screen.PublicProfile.createRoute(groceryId)) },
                            onRequestPickup = { onNavigate(Screen.CartPickup.createRoute(group.groceryId)) }
                        )
                    }
                    item { Spacer(Modifier.height(ScreenHPadding)) }
                }
            }
        }
    }
}

/**
 * One grocery's items, and the button that requests them. [group] has only the items the search matches;
 * [loadedGroup] has them all, for the line that says what stops the request.
 */
@Composable
private fun CartGroupCard(
    group: CartGroupData,
    loadedGroup: CartGroupData,
    state: CartState,
    onEvent: (CartEvent) -> Unit,
    onRemoveItem: (CartItemData) -> Unit,
    onListingClick: (String) -> Unit,
    onGroceryClick: (String) -> Unit,
    onRequestPickup: () -> Unit
) {
    ClearChainCard {
        Column(Modifier.padding(CardPadding), verticalArrangement = Arrangement.spacedBy(IconGap)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        onClickLabel = stringResource(R.string.cd_open_profile_of, group.groceryName),
                        role = Role.Button
                    ) { onGroceryClick(group.groceryId) },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(ListGap)
            ) {
                AvatarImage(
                    imageUrl = group.groceryProfilePictureUrl,
                    name = group.groceryName,
                    size = OverlayAvatarSize,
                    modifier = Modifier.clearAndSetSemantics { }
                )
                Column(Modifier.weight(1f)) {
                    Text(
                        group.groceryName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        listOfNotNull(
                            pluralStringResource(R.plurals.n_items, group.items.size, group.items.size),
                            group.hours()?.let { stringResource(R.string.listing_pickup_hours, it) }
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    Icons.Default.ChevronRight,
                    contentDescription = null,
                    modifier = Modifier.size(ControlIconSize),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            group.items.forEachIndexed { index, item ->
                CartItemRow(
                    item = item,
                    showDivider = index != group.items.lastIndex,
                    updatingItemId = state.updatingItemId,
                    removingItemId = state.removingItemId,
                    onEvent = onEvent,
                    onRemove = { onRemoveItem(item) },
                    onListingClick = { onListingClick(item.listingId) }
                )
            }
            if (!group.canCheckout) FixMarkedItemsLine(loadedGroup)
            ClearChainButton(
                text = stringResource(R.string.request_pickup),
                onClick = onRequestPickup,
                enabled = group.canCheckout && !state.isSubmitting,
                icon = Icons.Default.LocalShipping
            )
        }
    }
}

/** When this grocery's food can be picked up, or null when it has no hours. */
private fun CartGroupData.hours(): String? {
    val start = pickupTimeStart?.take(SHORT_TIME_LENGTH)?.takeIf { it.isNotBlank() } ?: return null
    val end = pickupTimeEnd?.take(SHORT_TIME_LENGTH)?.takeIf { it.isNotBlank() } ?: return null
    return "$start - $end"
}

@Composable
private fun CartItemRow(
    item: CartItemData,
    showDivider: Boolean,
    updatingItemId: String?,
    removingItemId: String?,
    onEvent: (CartEvent) -> Unit,
    onRemove: () -> Unit,
    onListingClick: () -> Unit
) {
    val note = item.note()
    // One cart call at a time: the item being changed spins, the rest wait.
    val idle = updatingItemId == null && removingItemId == null
    Column(verticalArrangement = Arrangement.spacedBy(ListGap)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onListingClick),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(TileGap)
        ) {
            ProductThumbnail(imageUrl = item.imageUrl, contentDescription = null)
            Column(
                Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(LabelGap)
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                val expiryDate = item.expiryDate?.takeIf { it.isNotBlank() && note != CartItemNote.Expired }
                if (expiryDate != null) {
                    val daysUntilExpiry = remember(expiryDate) { daysUntil(expiryDate) }
                    CompactDetailRow(
                        icon = Icons.Default.CalendarToday,
                        text = expiryLabel(daysUntilExpiry, expiryDate),
                        textColor = expiryTextColor(daysUntilExpiry)
                    )
                }
                note?.let {
                    CompactDetailRow(
                        icon = Icons.Default.ErrorOutline,
                        text = it.text(item.unit),
                        textColor = MaterialTheme.colorScheme.error
                    )
                }
            }
            ClearChainActionIconButton(
                icon = Icons.Default.Delete,
                contentDescription = stringResource(R.string.cd_cart_remove, item.title),
                onClick = onRemove,
                tint = MaterialTheme.colorScheme.error,
                containerColor = MaterialTheme.colorScheme.errorContainer,
                enabled = idle,
                loading = removingItemId == item.id
            )
        }
        // An item that needs a smaller quantity can be changed; one that can't be requested at all can't.
        if (note == null || note is CartItemNote.OnlyLeft) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                ClearChainQuantityStepper(
                    quantity = item.requestedQuantity,
                    unit = item.unit,
                    itemName = item.title,
                    canIncrement = item.requestedQuantity.toDouble() < item.maxQuantity,
                    enabled = (item.isValid || note is CartItemNote.OnlyLeft) && idle,
                    loading = updatingItemId == item.id,
                    onDecrement = { onEvent(CartEvent.DecrementItem(item.id, item.requestedQuantity)) },
                    onIncrement = { onEvent(CartEvent.IncrementItem(item.id, item.requestedQuantity)) }
                )
            }
        }
        if (showDivider) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

private fun List<CartGroupData>.filterCartGroups(query: String): List<CartGroupData> {
    val normalized = query.trim()
    if (normalized.isEmpty()) return this
    return mapNotNull { group ->
        val groceryMatches = group.groceryName.contains(normalized, ignoreCase = true)
        val matchingItems = group.items.filter {
            groceryMatches ||
                it.title.contains(normalized, ignoreCase = true) ||
                it.category.contains(normalized, ignoreCase = true)
        }
        if (matchingItems.isEmpty()) null else group.copy(items = matchingItems)
    }
}

private fun List<CartGroupData>.sortCartGroups(sortValue: String): List<CartGroupData> {
    return when (sortValue) {
        "name_desc" -> sortedByDescending { it.groceryName.lowercase() }
        "expiry_asc" -> sortedBy { it.earliestExpiryDate ?: "9999-12-31" }
        "expiry_desc" -> sortedByDescending { it.earliestExpiryDate ?: "" }
        else -> sortedBy { it.groceryName.lowercase() }
    }
}
