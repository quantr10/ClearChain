package com.clearchain.app.presentation.grocery

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.navigation.NavController
import com.clearchain.app.R
import com.clearchain.app.domain.model.OrganizationType
import com.clearchain.app.presentation.components.*
import com.clearchain.app.presentation.navigation.Screen
import com.clearchain.app.presentation.navigation.navigateToTab
import com.clearchain.app.ui.theme.StatusColors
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
            state.stats?.let { stats ->
                // ── Waiting on you ───────────────────────────────────────────
                // The store's turn, as the Requests tab's "Needs your action" counts it.
                val openRequests = { navController.navigateToTab(Screen.PickupRequests.route) }
                WaitingOnYouCard(
                    items = listOf(
                        WaitingItem(
                            count = stats.requestStatus.pending,
                            text = pluralStringResource(
                                R.plurals.waiting_requests_to_approve,
                                stats.requestStatus.pending,
                                stats.requestStatus.pending
                            ),
                            icon = Icons.Default.Schedule,
                            background = StatusColors.PendingBg,
                            content = StatusColors.PendingOnBg,
                            clickLabel = stringResource(R.string.cd_open_tab, requestsTab),
                            onClick = openRequests
                        ),
                        WaitingItem(
                            count = stats.requestStatus.approved,
                            text = pluralStringResource(
                                R.plurals.waiting_requests_to_prepare,
                                stats.requestStatus.approved,
                                stats.requestStatus.approved
                            ),
                            icon = Icons.Default.ThumbUp,
                            background = StatusColors.ApprovedBg,
                            content = StatusColors.ApprovedOnBg,
                            clickLabel = stringResource(R.string.cd_open_tab, requestsTab),
                            onClick = openRequests
                        )
                    )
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

            state.stats?.let { stats ->
                // ── Impact ───────────────────────────────────────────────────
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
            // the same completed pickup. The card titles itself.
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
                viewer = OrganizationType.GROCERY,
                onOpen = { navController.navigate(it) },
                onViewAll = { showActivitySheet = true }
            )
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
