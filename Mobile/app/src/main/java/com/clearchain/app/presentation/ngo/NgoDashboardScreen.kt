package com.clearchain.app.presentation.ngo

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.navigation.NavController
import coil.compose.AsyncImagePainter
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import com.clearchain.app.R
import com.clearchain.app.domain.model.Listing
import com.clearchain.app.domain.model.OrganizationType
import com.clearchain.app.presentation.components.*
import com.clearchain.app.presentation.navigation.Screen
import com.clearchain.app.presentation.navigation.navigateToTab
import com.clearchain.app.ui.theme.ActionCardShape
import com.clearchain.app.ui.theme.ButtonShape
import com.clearchain.app.ui.theme.DetailIconSize
import com.clearchain.app.ui.theme.IconGap
import com.clearchain.app.ui.theme.LabelGap
import com.clearchain.app.ui.theme.MiniMapHeight
import com.clearchain.app.ui.theme.OverlayElevation
import com.clearchain.app.ui.theme.StatusColors
import com.clearchain.app.ui.theme.TileGap
import com.clearchain.app.util.UiEvent
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NgoDashboardScreen(
    navController: NavController,
    viewModel: NgoDashboardViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val activityFeed by viewModel.activityFeed.collectAsState()
    // Saved, with the list's place, so the sheet comes back after Back from a row it opened.
    var showActivitySheet by rememberSaveable { mutableStateOf(false) }
    var reopenActivitySheet by rememberSaveable { mutableStateOf(false) }
    val activitySheetListState = rememberLazyListState()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        // Back from what the user acted on: the counts and rows may have moved.
        viewModel.reloadOnReturn()
        if (reopenActivitySheet) {
            reopenActivitySheet = false
            showActivitySheet = true
        }
    }
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        viewModel.uiEvent.collect { event ->
            if (event is UiEvent.ShowSnackbar) launchSnackbar(snackbarHostState, event.message)
        }
    }
    val requestsTab = stringResource(R.string.nav_requests)

    val homeTitle = stringResource(R.string.nav_home)
    BrandScaffold(
        header = BrandHeader.Hero {
            DashboardGreeting(
                userName = state.userName,
                profilePictureUrl = state.profilePictureUrl,
                onAvatarClick = { navController.navigate(Screen.AccountDetail.route) },
                onNotificationsClick = { navController.navigate(Screen.NotificationInbox.route) }
            )
        },
        modifier = Modifier.semantics { paneTitle = homeTitle },
        snackbarHostState = snackbarHostState,
        isRefreshing = state.isRefreshing,
        onRefresh = { viewModel.refresh() },
        // Nothing to refresh until the first load lands; a pull meanwhile would start a second load.
        refreshEnabled = !state.isLoading
    ) {
        DashboardIntro(
            role = stringResource(R.string.role_ngo),
            subtitle = stringResource(R.string.ngo_dashboard_subtitle)
        )

        if (state.isLoading) {
            LoadingState(Modifier.fillMaxWidth())
        } else {
            // ── Waiting on you ───────────────────────────────────────────────
            // The NGO's turn is the pickup, as My requests' "Ready to pick up" counts it.
            state.stats?.let { stats ->
                val ready = stats.requestStatus.ready
                WaitingOnYouCard(
                    items = listOf(
                        WaitingItem(
                            count = ready,
                            text = pluralStringResource(R.plurals.waiting_requests_to_pick_up, ready, ready),
                            icon = Icons.Default.CheckCircle,
                            background = StatusColors.ReadyBg,
                            content = StatusColors.ReadyOnBg,
                            clickLabel = stringResource(R.string.cd_open_tab, requestsTab),
                            onClick = { navController.navigateToTab(Screen.MyRequests.route) }
                        )
                    )
                )
            }

            // ── Today's pickups ──────────────────────────────────────────────
            val todaysPickups = state.todaySummary?.upcomingPickups.orEmpty()
            if (todaysPickups.isNotEmpty()) {
                TodaysPickupsCard(
                    pickups = todaysPickups,
                    viewer = OrganizationType.NGO,
                    onOpenRequest = { navController.navigate(Screen.RequestDetail.createRoute(it)) },
                    onViewAll = { navController.navigateToTab(Screen.MyRequests.route) }
                )
            }

            // ── Impact ───────────────────────────────────────────────────────
            DashboardSection(title = stringResource(R.string.analytics_impact)) {
                ImpactSummaryRow(
                    kgSaved = state.impact.kgSaved,
                    mealsEstimate = state.impact.mealsProvided,
                    co2EstimateKg = state.impact.co2AvoidedKg
                )
            }

            // ── Inventory ────────────────────────────────────────────────────
            // What the NGO holds, laid out like the listings tiles on the
            // grocery and admin homes.
            state.stats?.inventoryStatus?.let { inventory ->
                DashboardSection(title = stringResource(R.string.nav_inventory)) {
                    StatOverview(
                        hero = StatTile(Icons.Default.Inventory2, stringResource(R.string.status_in_stock), inventory.active),
                        secondary = listOf(
                            StatTile(Icons.Default.VolunteerActivism, stringResource(R.string.status_distributed), inventory.distributed),
                            StatTile(Icons.Default.EventBusy, stringResource(R.string.status_expired), inventory.expired)
                        )
                    )
                }
            }

            // ── Food near you ────────────────────────────────────────────────
            val mapListings = state.availableListings.filter {
                it.groceryLatitude != null && it.groceryLongitude != null
            }
            val userLat = state.userLatitude
            val userLng = state.userLongitude
            if (userLat != null && userLng != null) {
                FoodNearYouCard(
                    userLat = userLat,
                    userLng = userLng,
                    listings = mapListings,
                    totalAvailable = state.stats?.availableFood ?: mapListings.size,
                    onOpen = { navController.navigateToTab(Screen.BrowseListings.route) }
                )
            }

            // ── Weekly pickups ───────────────────────────────────────────────
            // The card titles itself.
            DashboardSection(title = "") {
                WeeklyGoalCard(
                    completed = state.weeklyCompleted,
                    goal = state.weeklyGoal,
                    progress = state.weeklyProgress
                )
            }

            // ── Activity this week ───────────────────────────────────────────
            ActivityWeekSection(
                week = state.activities,
                feed = activityFeed,
                viewer = OrganizationType.NGO,
                onOpen = { navController.navigate(it) },
                onViewAll = { showActivitySheet = true }
            )
        }
    }

    // ── Activity bottom sheet ────────────────────────────────────────────────
    if (showActivitySheet) {
        ActivitySheet(
            feed = activityFeed,
            viewer = OrganizationType.NGO,
            onLoadMore = viewModel::loadMoreActivity,
            onOpen = { route ->
                showActivitySheet = false
                reopenActivitySheet = true
                navController.navigate(route)
            },
            onDismiss = { showActivitySheet = false },
            listState = activitySheetListState
        )
    }
}

// ── Food near you ────────────────────────────────────────────────────────────

/** The size, in pixels, a grocery's avatar is loaded at for its map pin. */
private const val AVATAR_PIN_PX = 132

/**
 * "Food near you": a still map of the groceries around the NGO with what's on offer, the whole
 * card one button that opens Browse. The map itself isn't read; the title and count are.
 */
@Composable
private fun FoodNearYouCard(
    userLat: Double,
    userLng: Double,
    listings: List<Listing>,
    totalAvailable: Int,
    onOpen: () -> Unit
) {
    val center = LatLng(userLat, userLng)
    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(center, 12f)
    }
    val clickLabel = stringResource(R.string.cd_open_tab, stringResource(R.string.nav_browse))

    DashboardSection(
        title = stringResource(R.string.section_food_near_you),
        modifier = Modifier.clickable(role = Role.Button, onClickLabel = clickLabel, onClick = onOpen),
        action = {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    ) {
        // A clipped Box rather than a Card: the section around it already supplies the
        // surface and elevation, so all this needs is rounded corners for the map itself.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(MiniMapHeight)
                .clip(ActionCardShape)
        ) {
            ClearChainMap(
                cameraPositionState = cameraPositionState,
                modifier = Modifier
                    .fillMaxSize()
                    .clearAndSetSemantics { },
                gesturesEnabled = false
            ) {
                // User location marker (azure)
                Marker(
                    state = rememberUpdatedMarkerState(position = center),
                    icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_AZURE),
                    title = stringResource(R.string.label_your_location)
                )

                // Grocery pins grouped by location
                val groceryPins = remember(listings) {
                    listings.groupBy { LatLng(it.groceryLatitude!!, it.groceryLongitude!!) }
                        .mapValues { (_, list) ->
                            Triple(
                                list.first().groceryName,
                                list.first().groceryProfilePictureUrl,
                                list.size
                            )
                        }
                }
                groceryPins.forEach { (pos, pin) ->
                    val (name, avatarUrl, count) = pin
                    // A marker is rasterised once per key set, so an AsyncImage inside it
                    // would snapshot before the avatar arrives. Load it here instead and
                    // key the marker on the result so the pin is redrawn once it lands.
                    val avatarPainter = rememberAsyncImagePainter(
                        ImageRequest.Builder(LocalContext.current)
                            .data(avatarUrl)
                            .size(AVATAR_PIN_PX)
                            // The marker is drawn onto a software canvas, which rejects
                            // Coil's default hardware bitmaps outright.
                            .allowHardware(false)
                            .build()
                    )
                    val avatarReady = avatarPainter.state is AsyncImagePainter.State.Success
                    MarkerComposable(
                        keys = arrayOf<Any>(pos.latitude, pos.longitude, count, avatarReady),
                        state = rememberUpdatedMarkerState(position = pos)
                    ) {
                        GroceryPinContent(
                            name = name,
                            avatar = avatarPainter.takeIf { avatarReady },
                            count = count
                        )
                    }
                }
            }

            // Count badge — uses the exact total from backend stats
            Surface(
                modifier = Modifier.align(Alignment.TopEnd).padding(TileGap),
                shape = ButtonShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                shadowElevation = OverlayElevation
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = TileGap, vertical = IconGap),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(LabelGap)
                ) {
                    Icon(
                        Icons.Default.RestaurantMenu,
                        null,
                        Modifier.size(DetailIconSize),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        pluralStringResource(R.plurals.label_n_available, totalAvailable, totalAvailable),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            // The map view takes touches even with its gestures off, so this layer over it
            // passes a tap on to the card's action. Screen readers use the card's own click.
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .pointerInput(onOpen) { detectTapGestures { onOpen() } }
            )
        }
    }
}
