package com.clearchain.app.presentation.ngo.browselistings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.navigation.NavController
import coil.compose.AsyncImagePainter
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import com.clearchain.app.R
import com.clearchain.app.data.remote.dto.CartItemData
import com.clearchain.app.domain.model.FoodCategory
import com.clearchain.app.domain.model.Listing
import com.clearchain.app.presentation.components.*
import com.clearchain.app.presentation.navigation.Screen
import com.clearchain.app.ui.theme.ActionIconButtonSize
import com.clearchain.app.ui.theme.ButtonShape
import com.clearchain.app.ui.theme.ControlHeight
import com.clearchain.app.ui.theme.ControlIconSize
import com.clearchain.app.ui.theme.ControlPadding
import com.clearchain.app.ui.theme.IconGap
import com.clearchain.app.ui.theme.LabelGap
import com.clearchain.app.ui.theme.ListGap
import com.clearchain.app.ui.theme.ScreenHPadding
import com.clearchain.app.ui.theme.ScreenPadding
import com.clearchain.app.util.HapticUtils
import com.clearchain.app.util.UiEvent
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.*
import kotlinx.coroutines.launch

/** The most listings the cart badge counts before it shows "99+". */
private const val CART_BADGE_MAX = 99

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BrowseListingsScreen(
    navController: NavController,
    viewModel: BrowseListingsViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    BlockBackWhile(state.isUpdatingCart)
    val snackbarHostState = remember { SnackbarHostState() }
    val touchTracker = rememberGlobalTouchTracker()
    val globalTouch = touchTracker.current
    val openLocationPicker = {
        navController.navigate(Screen.LocationPicker.route) { launchSingleTop = true }
    }

    // With no area saved, the picker opens by itself, once. Saved with the tab's state, so coming
    // back without choosing doesn't open it again.
    var pickerOffered by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(state.isLocationSet, state.isCheckingLocation) {
        if (!state.isCheckingLocation && !state.isLocationSet && !pickerOffered) {
            pickerOffered = true
            openLocationPicker()
        }
    }

    LaunchedEffect(key1 = true) {
        viewModel.uiEvent.collect { event ->
            when (event) {
                is UiEvent.ShowSnackbar -> launchSnackbar(snackbarHostState, event.message)
                is UiEvent.Navigate -> navController.navigate(event.route)
                else -> Unit
            }
        }
    }

    // Back from Cart, from a listing or from another tab, the cart may have changed. The first
    // resume of a new screen is skipped: the view model has only just loaded the cart. Saved with
    // the tab's state, as the view model is, so returning to the tab still reloads.
    var skipNextResume by rememberSaveable { mutableStateOf(true) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (skipNextResume) {
            skipNextResume = false
        } else {
            viewModel.onEvent(BrowseListingsEvent.ReloadCart)
        }
    }

    if (state.showFilterSheet) {
        AdvancedFilterSheet(
            state = state,
            onEvent = { viewModel.onEvent(it) },
            onDismiss = { viewModel.onEvent(BrowseListingsEvent.HideFilterSheet) }
        )
    }

    Scaffold(
        snackbarHost = { ClearChainSnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        val paneName = stringResource(R.string.nav_browse)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .trackGlobalTouch(touchTracker)
                .semantics { paneTitle = paneName }
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                val listAreaState = when {
                    state.isCheckingLocation -> ListAreaState.Loading
                    !state.isLocationSet -> ListAreaState.Empty(
                        icon = Icons.Default.Place,
                        title = stringResource(R.string.empty_no_location_title),
                        subtitle = stringResource(R.string.msg_choose_location),
                        actionLabel = stringResource(R.string.action_choose_location),
                        onAction = openLocationPicker
                    )
                    state.isLoading && state.allListings.isEmpty() -> ListAreaState.Loading
                    state.error != null && state.allListings.isEmpty() -> ListAreaState.Error(
                        title = stringResource(R.string.error_generic),
                        message = state.error,
                        onRetry = { viewModel.onEvent(BrowseListingsEvent.LoadListings) }
                    )
                    state.filteredListings.isEmpty() -> {
                        val nothingNearby = !state.showFavoritesOnly && state.allListings.isEmpty()
                        ListAreaState.Empty(
                            icon = if (state.showFavoritesOnly) {
                                Icons.Default.FavoriteBorder
                            } else if (state.allListings.isEmpty()) {
                                Icons.Default.SearchOff
                            } else {
                                Icons.Default.FilterAlt
                            },
                            title = if (state.showFavoritesOnly) {
                                stringResource(R.string.empty_no_saved_listings)
                            } else if (state.allListings.isEmpty()) {
                                stringResource(R.string.empty_no_nearby_listings)
                            } else {
                                stringResource(R.string.empty_no_listings_browse_filter)
                            },
                            subtitle = if (state.showFavoritesOnly) {
                                stringResource(R.string.empty_no_saved_subtitle)
                            } else if (state.allListings.isEmpty()) {
                                stringResource(R.string.empty_no_nearby_subtitle)
                            } else {
                                stringResource(R.string.empty_try_filters)
                            },
                            // Nothing nearby: the way forward is a wider area or another place.
                            actionLabel = if (nothingNearby) stringResource(R.string.empty_action_change_location) else null,
                            onAction = if (nothingNearby) {
                                openLocationPicker
                            } else {
                                null
                            }
                        )
                    }
                    else -> ListAreaState.Content
                }

                // ── Static header ────────────────────────────────────────────
                ListScreenHeader {
                    // Row 1: Search + cart + filter
                    ListHeaderSearchRow(
                        query = state.searchQuery,
                        onQueryChange = { viewModel.onEvent(BrowseListingsEvent.SearchQueryChanged(it)) },
                        placeholder = stringResource(R.string.hint_search_by_name_grocery)
                    ) {
                        val cartCount = state.cartItemsByListingId.size
                        BadgedBox(
                            badge = {
                                if (cartCount > 0) {
                                    Badge(Modifier.clearAndSetSemantics {}) {
                                        Text(if (cartCount > CART_BADGE_MAX) "$CART_BADGE_MAX+" else cartCount.toString())
                                    }
                                }
                            }
                        ) {
                            ClearChainActionIconButton(
                                icon = Icons.Default.ShoppingCart,
                                contentDescription = if (cartCount > 0) {
                                    pluralStringResource(R.plurals.cd_open_cart_items, cartCount, cartCount)
                                } else {
                                    stringResource(R.string.cd_open_cart)
                                },
                                onClick = { viewModel.onEvent(BrowseListingsEvent.OpenCart) },
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        val filterCount = state.activeFilterCount
                        BadgedBox(
                            badge = {
                                if (filterCount > 0) {
                                    Badge(Modifier.clearAndSetSemantics {}) { Text(filterCount.toString()) }
                                }
                            }
                        ) {
                            ClearChainActionIconButton(
                                icon = Icons.Default.Tune,
                                contentDescription = if (filterCount > 0) {
                                    pluralStringResource(R.plurals.cd_open_filters_active, filterCount, filterCount)
                                } else {
                                    stringResource(R.string.cd_open_filters)
                                },
                                onClick = { viewModel.onEvent(BrowseListingsEvent.ShowFilterSheet) }
                            )
                        }
                    }

                    // Row 2: Search area + view switch
                    SearchAreaRow(
                        state = state,
                        onChangeArea = openLocationPicker,
                        onToggleMapView = { viewModel.onEvent(BrowseListingsEvent.ToggleMapView) }
                    )

                    // Row 3: Sort (list mode only)
                    if (!state.showMapView && listAreaState is ListAreaState.Content) {
                        ResultsCountAndSort(
                            count = state.filteredListings.size,
                            countLabel = R.plurals.n_listings,
                            selectedSort = state.selectedSort,
                            onSortSelected = { viewModel.onEvent(BrowseListingsEvent.SortOptionChanged(it)) },
                            sortOptions = state.availableSortOptions
                        )
                    }
                }

                // ── Content ──────────────────────────────────────────────────
                Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                    if (state.showMapView) {
                        when {
                            listAreaState is ListAreaState.Loading -> LoadingState(Modifier.fillMaxSize())
                            listAreaState is ListAreaState.Error -> EmptyState(
                                icon = Icons.Default.ErrorOutline,
                                title = listAreaState.title,
                                subtitle = listAreaState.message,
                                actionLabel = stringResource(R.string.retry),
                                onAction = listAreaState.onRetry
                            )
                            // With a location, an empty result still shows the map.
                            listAreaState is ListAreaState.Empty && !state.isLocationSet -> EmptyState(
                                icon = listAreaState.icon,
                                title = listAreaState.title,
                                subtitle = listAreaState.subtitle,
                                actionLabel = listAreaState.actionLabel,
                                onAction = listAreaState.onAction
                            )
                            else -> GroceryMapView(
                                state = state,
                                viewModel = viewModel,
                                navController = navController,
                                globalTouch = globalTouch
                            )
                        }
                    } else {
                        ListingsListView(
                            state = state,
                            areaState = listAreaState,
                            viewModel = viewModel,
                            navController = navController,
                            globalTouch = globalTouch
                        )
                    }
                }
            }
        }
    }
}

// ── Header ───────────────────────────────────────────────────────────────────

/**
 * The area being searched, which opens the location picker, and a switch to the other view. When
 * they don't fit on one line, the switch moves below.
 */
@Composable
private fun SearchAreaRow(
    state: BrowseListingsState,
    onChangeArea: () -> Unit,
    onToggleMapView: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Keeps the row at its controls' height, as the search row above it does; Compose widens the
    // touch areas to 48.dp on its own.
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
        FlowRow(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = ScreenHPadding),
            horizontalArrangement = Arrangement.spacedBy(ListGap),
            verticalArrangement = Arrangement.spacedBy(ListGap),
            itemVerticalAlignment = Alignment.CenterVertically
        ) {
            SearchAreaButton(state = state, onClick = onChangeArea, modifier = Modifier.weight(1f))
            val switchName = stringResource(if (state.showMapView) R.string.cd_show_list else R.string.cd_show_map)
            ClearChainOutlinedButton(
                text = stringResource(if (state.showMapView) R.string.tab_list_view else R.string.tab_map_view),
                onClick = onToggleMapView,
                modifier = Modifier.semantics { contentDescription = switchName },
                icon = if (state.showMapView) Icons.AutoMirrored.Filled.ViewList else Icons.Default.Map
            )
        }
    }
}

/** The searched place and radius, on a button that opens the location picker. */
@Composable
private fun SearchAreaButton(state: BrowseListingsState, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val changeLocation = stringResource(R.string.cd_change_location)
    val chooseArea = stringResource(R.string.browse_choose_area)
    val place = state.locationDisplayName.ifBlank { stringResource(R.string.label_selected_location) }
    val area = when {
        state.isLocationSet -> stringResource(R.string.browse_area, place, state.radiusKm)
        state.isCheckingLocation -> ""
        else -> chooseArea
    }
    val name = when {
        state.isLocationSet -> stringResource(R.string.cd_search_area, place, state.radiusKm)
        else -> chooseArea
    }
    Row(
        modifier = modifier
            .heightIn(min = ControlHeight)
            .clip(ButtonShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClickLabel = changeLocation, role = Role.Button) {
                HapticUtils.tick(context)
                onClick()
            }
            .semantics { contentDescription = name }
            .padding(horizontal = ControlPadding, vertical = LabelGap),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(IconGap)
    ) {
        Icon(
            Icons.Default.Place,
            contentDescription = null,
            modifier = Modifier.size(ControlIconSize),
            tint = MaterialTheme.colorScheme.primary
        )
        Text(
            area,
            modifier = Modifier.weight(1f).clearAndSetSemantics { },
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Icon(
            Icons.Default.KeyboardArrowDown,
            contentDescription = null,
            modifier = Modifier.size(ControlIconSize),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

// ── List view ────────────────────────────────────────────────────────────────

@Composable
private fun ListingsListView(
    state: BrowseListingsState,
    areaState: ListAreaState,
    viewModel: BrowseListingsViewModel,
    navController: NavController,
    globalTouch: GlobalTouch
) {
    ListArea(
        state = areaState,
        isRefreshing = state.isRefreshing,
        // With no area chosen there's nothing to refresh.
        onRefresh = if (state.isLocationSet || state.isCheckingLocation) {
            { viewModel.onEvent(BrowseListingsEvent.RefreshListings) }
        } else {
            null
        }
    ) {
        LazyColumn(
            contentPadding = ScreenPadding,
            verticalArrangement = Arrangement.spacedBy(ListGap)
        ) {
            items(items = state.filteredListings, key = { it.id }) { listing ->
                val isFavorited = listing.id in state.favoritedIds
                val cartItem = state.cartItemsByListingId[listing.id]
                ListingCard(
                    listing = listing,
                    showGroceryInfo = true,
                    onClick = { navController.navigate(Screen.ListingDetail.createRoute(listing.id)) },
                    topRightAction = {
                        IconButton(
                            onClick = { viewModel.onEvent(BrowseListingsEvent.ToggleFavorite(listing.id)) },
                            modifier = Modifier.size(ActionIconButtonSize)
                        ) {
                            Icon(
                                imageVector = if (isFavorited) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                contentDescription = stringResource(
                                    if (isFavorited) R.string.cd_remove_from_saved else R.string.cd_save_listing
                                ),
                                tint = if (isFavorited) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(ControlIconSize)
                            )
                        }
                    },
                    onGroceryAvatarClick = {
                        navController.navigate(Screen.PublicProfile.createRoute(listing.groceryId))
                    },
                    cartAction = {
                        ListingCartAction(
                            listing = listing,
                            cartItem = cartItem,
                            enabled = !state.isUpdatingCart,
                            loading = state.updatingCartListingId == listing.id,
                            globalTouch = globalTouch,
                            onAddToCart = { viewModel.onEvent(BrowseListingsEvent.AddToCart(it)) },
                            onIncrementCartItem = { viewModel.onEvent(BrowseListingsEvent.IncrementCartItem(it)) },
                            onDecrementCartItem = { viewModel.onEvent(BrowseListingsEvent.DecrementCartItem(it)) },
                            onRemoveFromCart = { viewModel.onEvent(BrowseListingsEvent.RemoveCartItem(it)) }
                        )
                    }
                )
            }
            item { Spacer(Modifier.height(ScreenHPadding)) }
        }
    }
}

// ── Map view ─────────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GroceryMapView(
    state: BrowseListingsState,
    viewModel: BrowseListingsViewModel,
    navController: NavController,
    globalTouch: GlobalTouch
) {
    val prefLat = state.userLat ?: 10.8231
    val prefLng = state.userLng ?: 106.6297
    val prefPos = remember(prefLat, prefLng) { LatLng(prefLat, prefLng) }

    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(prefPos, 12f)
    }
    val scope = rememberCoroutineScope()

    // Animate to updated preference location
    LaunchedEffect(state.userLat, state.userLng) {
        if (state.userLat != null && state.userLng != null) {
            cameraPositionState.animate(
                CameraUpdateFactory.newLatLngZoom(LatLng(state.userLat, state.userLng), 12f)
            )
        }
    }

    val grouped = remember(state.mapFilteredListings) {
        state.mapFilteredListings
            .filter { it.groceryLatitude != null && it.groceryLongitude != null }
            .groupBy { "${it.groceryLatitude}_${it.groceryLongitude}" }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        GoogleMap(
            modifier = Modifier.fillMaxSize(),
            cameraPositionState = cameraPositionState,
            uiSettings = MapUiSettings(zoomControlsEnabled = false, myLocationButtonEnabled = false),
            properties = MapProperties(),
            // Tapping empty map closes the pop-up.
            onMapClick = {
                if (state.selectedGroceryKey != null) viewModel.onEvent(BrowseListingsEvent.DismissGrocerySheet)
            }
        ) {
            // Preference location pin (distinct blue marker)
            if (state.userLat != null && state.userLng != null) {
                Marker(
                    state = rememberUpdatedMarkerState(position = prefPos),
                    title = state.locationDisplayName.ifBlank { "My Location" },
                    snippet = pluralStringResource(R.plurals.label_n_listings_nearby, state.filteredListings.size, state.filteredListings.size),
                    icon = com.google.android.gms.maps.model.BitmapDescriptorFactory
                        .defaultMarker(com.google.android.gms.maps.model.BitmapDescriptorFactory.HUE_AZURE)
                )
            }

            // Grocery pins with avatar (initial letter) + count badge
            grouped.forEach { (key, group) ->
                val lat = group.first().groceryLatitude ?: return@forEach
                val lng = group.first().groceryLongitude ?: return@forEach
                val pos = LatLng(lat, lng)
                val count = group.size
                val groceryName = group.first().groceryName

                // A marker is rasterised once per key set, so an AsyncImage inside it
                // would snapshot before the avatar arrives. Load it here instead and
                // key the marker on the result so the pin is redrawn once it lands.
                val avatarPainter = rememberAsyncImagePainter(
                    ImageRequest.Builder(LocalContext.current)
                        .data(group.first().groceryProfilePictureUrl)
                        .size(AVATAR_PIN_PX)
                        // The marker is drawn onto a software canvas, which rejects
                        // Coil's default hardware bitmaps outright.
                        .allowHardware(false)
                        .build()
                )
                val avatarReady = avatarPainter.state is AsyncImagePainter.State.Success

                MarkerComposable(
                    keys = arrayOf<Any>(pos.latitude, pos.longitude, count, avatarReady),
                    state = rememberUpdatedMarkerState(position = pos),
                    onClick = {
                        viewModel.onEvent(BrowseListingsEvent.GroceryPinTapped(key))
                        true
                    }
                ) {
                    GroceryPinContent(
                        name = groceryName,
                        avatar = avatarPainter.takeIf { avatarReady },
                        count = count
                    )
                }
            }
        }

        // Listing count badge (top-right): 8dp below the chips, and 16dp in from the right edge so
        // it lines up with the Sort pill that takes its place in List mode.
        Surface(
            modifier = Modifier.align(Alignment.TopEnd).padding(top = 8.dp, end = 16.dp),
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            shadowElevation = 4.dp
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    Icons.Default.RestaurantMenu,
                    null,
                    Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    text = "${grouped.values.sumOf { it.size }} listing${if (grouped.values.sumOf { it.size } != 1) "s" else ""}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // "Return to preference location" FAB (bottom-left)
        SmallFloatingActionButton(
            onClick = {
                scope.launch {
                    cameraPositionState.animate(CameraUpdateFactory.newLatLngZoom(prefPos, 12f))
                }
            },
            modifier = Modifier.align(Alignment.BottomStart).padding(16.dp).navigationBarsPadding(),
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
        ) {
            Icon(Icons.Default.MyLocation, stringResource(R.string.cd_return_to_location), Modifier.size(20.dp))
        }

        // Pop-up card for the tapped grocery pin; it fades in over the map instead of sliding up.
        state.selectedGroceryKey?.let { key ->
            val listings = grouped[key] ?: emptyList()
            if (listings.isNotEmpty()) {
                val visibleState = remember(key) { MutableTransitionState(false).apply { targetState = true } }
                AnimatedVisibility(
                    visibleState = visibleState,
                    enter = fadeIn() + scaleIn(initialScale = 0.92f),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(12.dp)
                        .navigationBarsPadding()
                ) {
                    GroceryPinPopup(
                        listings = listings,
                        favoritedIds = state.favoritedIds,
                        cartItemsByListingId = state.cartItemsByListingId,
                        updatingCartListingId = state.updatingCartListingId,
                        globalTouch = globalTouch,
                        onNavigateToDetail = { navController.navigate(Screen.ListingDetail.createRoute(it)) },
                        onNavigateToProfile = { navController.navigate(Screen.PublicProfile.createRoute(it)) },
                        onAddToCart = { viewModel.onEvent(BrowseListingsEvent.AddToCart(it)) },
                        onIncrementCartItem = { viewModel.onEvent(BrowseListingsEvent.IncrementCartItem(it)) },
                        onDecrementCartItem = { viewModel.onEvent(BrowseListingsEvent.DecrementCartItem(it)) },
                        onRemoveFromCart = { viewModel.onEvent(BrowseListingsEvent.RemoveCartItem(it)) },
                        onToggleFavorite = { viewModel.onEvent(BrowseListingsEvent.ToggleFavorite(it)) },
                        onDismiss = { viewModel.onEvent(BrowseListingsEvent.DismissGrocerySheet) }
                    )
                }
            }
        }

        // The map and its pins stay; the bar says the pins are being refreshed.
        UpdatingBar(visible = state.isLoadingMapListings, modifier = Modifier.align(Alignment.TopCenter))
    }
}

/** Pixel size of the avatar bitmap drawn into a grocery map pin. */
private const val AVATAR_PIN_PX = 132

/** Pop-up card showing the listings of a tapped grocery pin. */
@Composable
private fun GroceryPinPopup(
    listings: List<Listing>,
    favoritedIds: Set<String>,
    cartItemsByListingId: Map<String, CartItemData>,
    updatingCartListingId: String?,
    globalTouch: GlobalTouch,
    onNavigateToDetail: (String) -> Unit,
    onNavigateToProfile: (String) -> Unit,
    onAddToCart: (String) -> Unit,
    onIncrementCartItem: (String) -> Unit,
    onDecrementCartItem: (String) -> Unit,
    onRemoveFromCart: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onDismiss: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 8.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    listings.first().groceryName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                if (listings.size > 1) {
                    Text(
                        "${listings.size} listings",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.close))
                }
            }

            if (listings.size == 1) {
                val listing = listings.first()
                val isFavorited = listing.id in favoritedIds
                val cartItem = cartItemsByListingId[listing.id]
                ListingCard(
                    listing = listing,
                    showGroceryInfo = false,
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .clickable { onNavigateToDetail(listing.id) },
                    topRightAction = {
                        IconButton(
                            onClick = { onToggleFavorite(listing.id) },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                imageVector = if (isFavorited) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                contentDescription = null,
                                tint = if (isFavorited) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    },
                    onGroceryAvatarClick = { onNavigateToProfile(listing.groceryId) },
                    cartAction = {
                        ListingCartAction(
                            listing = listing,
                            cartItem = cartItem,
                            enabled = updatingCartListingId == null,
                            loading = updatingCartListingId == listing.id,
                            globalTouch = globalTouch,
                            onAddToCart = onAddToCart,
                            onIncrementCartItem = onIncrementCartItem,
                            onDecrementCartItem = onDecrementCartItem,
                            onRemoveFromCart = onRemoveFromCart
                        )
                    }
                )
            } else {
                val pagerState = rememberPagerState { listings.size }
                HorizontalPager(
                    state = pagerState,
                    contentPadding = PaddingValues(horizontal = 24.dp),
                    pageSpacing = 16.dp,
                    modifier = Modifier.fillMaxWidth()
                ) { page ->
                    val listing = listings[page]
                    val isFavorited = listing.id in favoritedIds
                    val cartItem = cartItemsByListingId[listing.id]
                    ListingCard(
                        listing = listing,
                        showGroceryInfo = false,
                        modifier = Modifier.clickable { onNavigateToDetail(listing.id) },
                        topRightAction = {
                            IconButton(
                                onClick = { onToggleFavorite(listing.id) },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    imageVector = if (isFavorited) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                    contentDescription = null,
                                    tint = if (isFavorited) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        },
                        onGroceryAvatarClick = { onNavigateToProfile(listing.groceryId) },
                        cartAction = {
                            ListingCartAction(
                                listing = listing,
                                cartItem = cartItem,
                                enabled = updatingCartListingId == null,
                                loading = updatingCartListingId == listing.id,
                                globalTouch = globalTouch,
                                onAddToCart = onAddToCart,
                                onIncrementCartItem = onIncrementCartItem,
                                onDecrementCartItem = onDecrementCartItem,
                                onRemoveFromCart = onRemoveFromCart
                            )
                        }
                    )
                }

                // Page indicator dots
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.Center
                ) {
                    repeat(listings.size) { index ->
                        val selected = pagerState.currentPage == index
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 3.dp)
                                .size(if (selected) 8.dp else 6.dp)
                                .clip(CircleShape)
                                .background(
                                    if (selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                    }
                                )
                        )
                    }
                }
            }
        }
    }
}

// ── Advanced filter bottom sheet ─────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun AdvancedFilterSheet(
    state: BrowseListingsState,
    onEvent: (BrowseListingsEvent) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        FilterSheetContent {
            // Header
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(ListGap),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    stringResource(R.string.advanced_filters),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                if (state.activeFilterCount > 0) {
                    ClearChainOutlinedButton(
                        text = stringResource(R.string.action_clear_all),
                        onClick = { onEvent(BrowseListingsEvent.ClearAdvancedFilters) }
                    )
                }
            }

            FilterSection(title = stringResource(R.string.saved_listings)) {
                FilterChip(
                    selected = state.showFavoritesOnly,
                    onClick = { onEvent(BrowseListingsEvent.ToggleFavoritesOnly) },
                    label = { Text(stringResource(R.string.cd_saved_only), style = MaterialTheme.typography.labelSmall) },
                    leadingIcon = {
                        Icon(
                            imageVector = if (state.showFavoritesOnly) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = null,
                            modifier = Modifier.size(ControlIconSize)
                        )
                    }
                )
            }

            FilterSection(title = stringResource(R.string.filter_category)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(ListGap),
                    verticalArrangement = Arrangement.spacedBy(ListGap)
                ) {
                    FilterChip(
                        selected = state.selectedCategory == null,
                        onClick = { onEvent(BrowseListingsEvent.CategoryFilterChanged(null)) },
                        label = { Text(stringResource(R.string.filter_all), style = MaterialTheme.typography.labelSmall) }
                    )
                    FoodCategory.entries.forEach { category ->
                        FilterChip(
                            selected = state.selectedCategory == category.name,
                            onClick = {
                                onEvent(
                                    BrowseListingsEvent.CategoryFilterChanged(
                                        if (state.selectedCategory == category.name) null else category.name
                                    )
                                )
                            },
                            label = { Text(stringResource(category.labelResId), style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }

            ExpiresByFilterSection(
                expiresBy = state.filterExpiresBy,
                onExpiresByChanged = { onEvent(BrowseListingsEvent.FilterExpiresByChanged(it)) }
            )

            val shownCount = if (state.showMapView) {
                state.mapFilteredListings.count { it.groceryLatitude != null && it.groceryLongitude != null }
            } else {
                state.filteredListings.size
            }
            ClearChainButton(
                text = pluralStringResource(R.plurals.filters_show_listings, shownCount, shownCount),
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
