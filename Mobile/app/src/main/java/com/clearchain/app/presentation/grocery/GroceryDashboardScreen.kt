package com.clearchain.app.presentation.grocery

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.navigation.NavController
import com.clearchain.app.R
import com.clearchain.app.domain.model.OrganizationType
import com.clearchain.app.presentation.components.*
import com.clearchain.app.presentation.navigation.Screen
import com.clearchain.app.presentation.navigation.navigateToTab
import com.clearchain.app.util.UiEvent

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroceryDashboardScreen(
    navController: NavController,
    viewModel: GroceryDashboardViewModel = hiltViewModel()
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
        onRefresh = viewModel::refresh,
        // Nothing to refresh until the first load lands; a pull meanwhile would start a second load.
        refreshEnabled = !state.isLoading
    ) {
        DashboardIntro(
            role = stringResource(R.string.role_grocery),
            subtitle = stringResource(R.string.grocery_dashboard_subtitle)
        )

        if (state.isLoading) {
            LoadingState(Modifier.fillMaxWidth())
        } else {
            // ── Impact ───────────────────────────────────────────────────────
            // First card on the page: what the store has actually rescued leads,
            // before today's workload.
            state.stats?.let { stats ->
                DashboardSection(title = stringResource(R.string.analytics_impact)) {
                    ImpactSummaryRow(
                        kgSaved = stats.foodSaved,
                        mealsEstimate = stats.mealsEstimate,
                        co2EstimateKg = stats.co2EstimateKg
                    )
                }

                // ── Listings ─────────────────────────────────────────────────
                // The store's own listings, laid out like the admin home's.
                val listings = stats.listingStatus
                DashboardSection(title = stringResource(R.string.section_listings)) {
                    StatOverview(
                        hero = StatTile(Icons.Default.Inventory2, stringResource(R.string.status_active), listings.open),
                        secondary = listOf(
                            StatTile(Icons.Default.Bookmark, stringResource(R.string.stat_reserved), listings.reserved),
                            StatTile(Icons.Default.EventBusy, stringResource(R.string.status_expired), listings.expired)
                        )
                    )
                }
            }

            // ── Weekly pickups ───────────────────────────────────────────────
            // The same card the NGO home shows: both sides of a hand-over count
            // the same completed pickup.
            DashboardSection(title = "") {
                WeeklyGoalCard(
                    completed = state.weeklyCompleted,
                    goal = state.weeklyGoal,
                    progress = state.weeklyProgress
                )
            }

            // ── Today's pickups ──────────────────────────────────────────────
            val todaysPickups = state.todaySummary?.upcomingPickups.orEmpty()
            if (todaysPickups.isNotEmpty()) {
                TodaysPickupsCard(
                    pickups = todaysPickups,
                    viewer = OrganizationType.GROCERY,
                    onOpenRequest = { navController.navigate(Screen.RequestDetail.createRoute(it)) },
                    onViewAll = { navController.navigateToTab(Screen.PickupRequests.route) }
                )
            }

            // ── Activity this week ───────────────────────────────────────────
            ActivityWeekSection(
                week = state.activities,
                feed = activityFeed,
                viewer = OrganizationType.GROCERY,
                onOpen = { navController.navigate(it) },
                onViewAll = { showActivitySheet = true }
            )

            // ── Quick actions ────────────────────────────────────────────────
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DashboardActionCard(
                    icon = Icons.Default.AddCircle,
                    title = stringResource(R.string.action_create_listing),
                    subtitle = stringResource(R.string.action_create_listing_subtitle),
                    onClick = { navController.navigate(Screen.CreateListing.route) }
                )
                DashboardActionCard(
                    icon = Icons.AutoMirrored.Filled.List,
                    title = stringResource(R.string.action_my_listings),
                    subtitle = stringResource(R.string.action_my_listings_subtitle),
                    onClick = { navController.navigate(Screen.MyListings.route) }
                )
                DashboardActionCard(
                    icon = Icons.Default.LocalShipping,
                    title = stringResource(R.string.action_pickup_requests),
                    subtitle = stringResource(R.string.action_pickup_requests_subtitle),
                    onClick = { navController.navigate(Screen.PickupRequests.route) }
                )
            }
        }
    }

    // ── Activity bottom sheet ────────────────────────────────────────────────
    if (showActivitySheet) {
        ActivitySheet(
            feed = activityFeed,
            viewer = OrganizationType.GROCERY,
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
