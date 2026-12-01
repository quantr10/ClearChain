package com.clearchain.app.presentation.ngo

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.navigation.NavController
import coil.compose.AsyncImagePainter
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import com.clearchain.app.R
import com.clearchain.app.data.remote.dto.UpcomingPickupData
import com.clearchain.app.domain.model.OrganizationType
import com.clearchain.app.domain.model.Listing
import com.clearchain.app.presentation.components.*
import com.clearchain.app.presentation.navigation.Screen
import com.clearchain.app.ui.theme.BrandGreen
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
        if (reopenActivitySheet) {
            reopenActivitySheet = false
            showActivitySheet = true
        }
    }
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        viewModel.uiEvent.collect { event ->
            if (event is UiEvent.ShowSnackbar) snackbarHostState.showSnackbar(event.message)
        }
    }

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
            // ── Impact ───────────────────────────────────────────────────────
            // First card on the page: what the organization has actually achieved
            // leads, before today's workload.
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
                        hero = StatTile(Icons.Default.Inventory2, stringResource(R.string.status_active), inventory.active),
                        secondary = listOf(
                            StatTile(Icons.Default.VolunteerActivism, stringResource(R.string.status_distributed), inventory.distributed),
                            StatTile(Icons.Default.EventBusy, stringResource(R.string.status_expired), inventory.expired)
                        )
                    )
                }
            }

            // ── Nearby listings mini-map ─────────────────────────────────────
            val mapListings = state.availableListings.filter {
                it.groceryLatitude != null && it.groceryLongitude != null
            }
            val userLat = state.userLatitude
            val userLng = state.userLongitude
            if (userLat != null && userLng != null) {
                DashboardSection(title = "") {
                    NearbyListingsMiniMap(
                        userLat = userLat,
                        userLng = userLng,
                        listings = mapListings,
                        totalAvailable = state.stats?.availableFood ?: mapListings.size,
                        onViewAll = { navController.navigate(Screen.BrowseListings.route) }
                    )
                }
            }

            // ── Weekly goal ──────────────────────────────────────────────────
            DashboardSection(title = "") {
                WeeklyGoalCard(
                    completed = state.weeklyCompleted,
                    goal = state.weeklyGoal,
                    progress = state.weeklyProgress
                )
            }

            // ── Upcoming pickups ─────────────────────────────────────────────
            val upcoming = state.todaySummary?.upcomingPickups.orEmpty()
            if (upcoming.isNotEmpty()) {
                DashboardSection(title = "") {
                    UpcomingPickupsTimeline(
                        pickups = upcoming,
                        onViewAll = { navController.navigate(Screen.MyRequests.route) }
                    )
                }
            }

            // ── Activity this week ───────────────────────────────────────────
            ActivityWeekSection(
                week = state.activities,
                feed = activityFeed,
                viewer = OrganizationType.NGO,
                onOpen = { navController.navigate(it) },
                onViewAll = { showActivitySheet = true }
            )

            // ── Quick actions ────────────────────────────────────────────────
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DashboardActionCard(
                    icon = Icons.Default.RestaurantMenu,
                    title = stringResource(R.string.action_browse_food),
                    subtitle = stringResource(R.string.action_browse_food_subtitle),
                    onClick = { navController.navigate(Screen.BrowseListings.route) }
                )
                DashboardActionCard(
                    icon = Icons.Default.LocalShipping,
                    title = stringResource(R.string.action_my_requests),
                    subtitle = stringResource(R.string.action_my_requests_subtitle),
                    onClick = { navController.navigate(Screen.MyRequests.route) }
                )
                DashboardActionCard(
                    icon = Icons.Default.Inventory,
                    title = stringResource(R.string.action_inventory),
                    subtitle = stringResource(R.string.action_inventory_subtitle),
                    onClick = { navController.navigate(Screen.Inventory.route) }
                )
            }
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

// ── Upcoming pickups timeline ────────────────────────────────────────────────

@Composable
private fun UpcomingPickupsTimeline(
    pickups: List<UpcomingPickupData>,
    onViewAll: () -> Unit
) {
    // Rendered straight onto the DashboardSection that hosts it — a Card here would
    // put a second rounded, elevated surface inside the section's own.
    Column(modifier = Modifier.fillMaxWidth()) {
        pickups.take(3).forEachIndexed { index, pickup ->
            PickupTimelineItem(pickup = pickup, isLast = index == minOf(pickups.size, 3) - 1)
        }
        if (pickups.size > 3) {
            ClearChainOutlinedButton(
                text = pluralStringResource(R.plurals.view_all_pickups, pickups.size, pickups.size),
                onClick = onViewAll,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                fillMaxWidth = true
            )
        }
    }
}

@Composable
private fun PickupTimelineItem(pickup: UpcomingPickupData, isLast: Boolean) {
    val statusColor = when (pickup.status.uppercase()) {
        "APPROVED" -> BrandGreen
        "READY" -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.outline
    }
    val approvedLabel = stringResource(R.string.status_approved)
    val readyLabel = stringResource(R.string.status_ready)
    val pendingLabel = stringResource(R.string.status_pending)
    val statusLabel = when (pickup.status.uppercase()) {
        "APPROVED" -> approvedLabel
        "READY" -> readyLabel
        "PENDING" -> pendingLabel
        else -> pickup.status
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Timeline indicator
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(statusColor)
            )
            if (!isLast) {
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .height(36.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant)
                )
            }
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = pickup.listingTitle,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = pickup.groceryName,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = pickup.pickupTime,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium
            )
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = statusColor.copy(alpha = 0.15f)
            ) {
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = statusColor,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
    }

    if (!isLast) {
        HorizontalDivider(modifier = Modifier.padding(start = 38.dp), thickness = 0.5.dp)
    }
}

// ── Nearby listings mini-map ─────────────────────────────────────────────────

@Composable
private fun NearbyListingsMiniMap(
    userLat: Double,
    userLng: Double,
    listings: List<Listing>,
    totalAvailable: Int,
    onViewAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    val center = LatLng(userLat, userLng)
    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(center, 12f)
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // A clipped Box rather than a Card: the DashboardSection around it already
        // supplies the surface and elevation, so all this needs is rounded corners
        // for the map itself.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .clip(RoundedCornerShape(16.dp))
        ) {
            ClearChainMap(
                cameraPositionState = cameraPositionState,
                modifier = Modifier.fillMaxSize(),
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
                modifier = Modifier.align(Alignment.TopEnd).padding(10.dp),
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                shadowElevation = 3.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        Icons.Default.RestaurantMenu,
                        null,
                        Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        stringResource(R.string.label_n_available, totalAvailable),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }

        ClearChainOutlinedButton(
            text = stringResource(R.string.action_browse_all_listings),
            onClick = onViewAll,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
