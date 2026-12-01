package com.clearchain.app.presentation.admin.dashboard

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import com.clearchain.app.R
import com.clearchain.app.data.remote.dto.AdminAlertItem
import com.clearchain.app.presentation.admin.analytics.AnalyticsSection
import com.clearchain.app.presentation.components.*
import com.clearchain.app.presentation.navigation.Screen
import com.clearchain.app.ui.theme.BorderWidth
import com.clearchain.app.ui.theme.BrandGreen
import com.clearchain.app.ui.theme.StatusColors
import com.clearchain.app.util.UiEvent
import kotlinx.coroutines.launch

@Composable
fun AdminDashboardScreen(
    navController: NavController,
    viewModel: AdminDashboardViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val alertFeed by viewModel.alertFeed.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val adminDefault = stringResource(R.string.label_admin)
    var userName by remember { mutableStateOf(adminDefault) }
    var profilePictureUrl by remember { mutableStateOf<String?>(null) }
    var showAlertSheet by remember { mutableStateOf(false) }
    val openRequest: (String) -> Unit = { requestId ->
        showAlertSheet = false
        navController.navigate(Screen.RequestDetail.createRoute(requestId))
    }

    // Collected rather than read once, so a freshly uploaded avatar shows up here
    // without a re-login.
    LaunchedEffect(true) {
        scope.launch {
            viewModel.getCurrentUserUseCase().collect { user ->
                if (user != null) {
                    userName = user.name
                    profilePictureUrl = user.profilePictureUrl
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.uiEvent.collect { event ->
            when (event) {
                is UiEvent.ShowSnackbar -> snackbarHostState.showSnackbar(event.message, duration = SnackbarDuration.Short)
                else -> {}
            }
        }
    }

    val homeTitle = stringResource(R.string.nav_home)
    BrandScaffold(
        header = BrandHeader.Hero {
            DashboardGreeting(
                userName = userName,
                profilePictureUrl = profilePictureUrl,
                onAvatarClick = { navController.navigate(Screen.AccountDetail.route) },
                onNotificationsClick = { navController.navigate(Screen.NotificationInbox.route) }
            )
        },
        modifier = Modifier.semantics { paneTitle = homeTitle },
        snackbarHostState = snackbarHostState,
        isRefreshing = state.isRefreshing,
        onRefresh = { viewModel.onEvent(AdminDashboardEvent.RefreshStats) },
        // Nothing to refresh until the first load lands; a pull meanwhile would start a second load.
        refreshEnabled = !(state.isLoading && state.stats == null)
    ) {
        DashboardIntro(
            role = stringResource(R.string.role_admin),
            subtitle = stringResource(R.string.system_health)
        )

        if (state.isLoading && state.stats == null) {
            LoadingState(Modifier.fillMaxWidth())
        } else {
            // ── Platform stats ───────────────────────────────────────────────
            state.stats?.let { stats ->
                // Listing supply only. Request counts live in the status breakdown
                // and the completion meter below, so they are not repeated here.
                // Live counts with no card of their own in the statistics, so the
                // tile doesn't drill down anywhere.
                DashboardSection(title = stringResource(R.string.section_listings)) {
                    StatOverview(
                        hero = StatTile(Icons.Default.Inventory2, stringResource(R.string.status_active), stats.activeListings),
                        secondary = listOf(
                            StatTile(Icons.Default.Bookmark, stringResource(R.string.stat_reserved), stats.reservedListings),
                            StatTile(Icons.Default.EventBusy, stringResource(R.string.status_expired), stats.expiredListings)
                        )
                    )
                }

                // Completion rate meter
                if (stats.totalPickupRequests > 0) {
                    val rate = (stats.completedRequests.toFloat() / stats.totalPickupRequests * 100).toInt()
                    DrillDownSection(
                        // The meter inside already names itself, next to the figure
                        // it belongs to; a section title above would say it twice.
                        title = "",
                        section = AnalyticsSection.REQUESTS,
                        navController = navController
                    ) {
                        // Same layout as the NGO dashboard's weekly goal card.
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.TrendingUp,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.stat_completion_rate),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 14.sp
                                    )
                                }
                                Text(
                                    text = "$rate%",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp
                                )
                            }
                            LinearProgressIndicator(
                                progress = { rate / 100f },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                color = if (rate >= 100) BrandGreen else MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = pluralStringResource(R.plurals.admin_completion_detail, stats.totalPickupRequests, stats.completedRequests, stats.totalPickupRequests),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // ── Request status bar chart ─────────────────────────────────────
            state.stats?.let { stats ->
                val barData = listOf(
                    BarData(stringResource(R.string.status_pending), stats.pendingRequests, StatusColors.Pending),
                    BarData(stringResource(R.string.status_approved), stats.approvedRequests, StatusColors.Approved),
                    BarData(stringResource(R.string.status_ready), stats.readyRequests, StatusColors.Ready),
                    BarData(stringResource(R.string.status_completed), stats.completedRequests, StatusColors.Completed),
                    BarData(stringResource(R.string.status_cancelled), stats.cancelledRequests, StatusColors.Expired)
                )
                if (barData.any { it.value > 0 }) {
                    DrillDownSection(
                        title = stringResource(R.string.section_request_status_breakdown),
                        section = AnalyticsSection.REQUESTS,
                        navController = navController
                    ) {
                        ColumnBarChart(bars = barData)
                    }
                }

                // ── Org type donut chart ─────────────────────────────────────
                if (stats.totalOrganizations > 0) {
                    DrillDownSection(
                        title = stringResource(R.string.section_organizations),
                        section = AnalyticsSection.ORGANIZATIONS,
                        navController = navController
                    ) {
                        // Same split as the stats screen: an applicant still in the
                        // queue is counted as awaiting, not under its type as well.
                        DonutChart(
                            slices = listOf(
                                BarData(stringResource(R.string.org_type_groceries), stats.totalGroceries - stats.pendingGroceries, StatusColors.Available),
                                BarData(stringResource(R.string.org_type_ngos), stats.totalNgos - stats.pendingNgos, StatusColors.Approved),
                                BarData(stringResource(R.string.stat_awaiting_verification), stats.pendingGroceries + stats.pendingNgos, StatusColors.Pending)
                            ),
                            centerValue = stats.totalOrganizations.toString(),
                            centerLabel = stringResource(R.string.stat_total),
                            legendFirst = true
                        )
                    }
                }
            }
        }

        // ── Alert feed ───────────────────────────────────────────────────────
        // Above the quick actions: open disputes are the one thing here that
        // waits on the admin.
        if (alertFeed.items.isNotEmpty()) {
            DashboardSection(
                title = stringResource(R.string.section_alert_feed),
                action = { AlertCountPill(alertFeed.total) }
            ) {
                // Same pattern as the NGO and grocery activity feeds: five here, the
                // rest in a sheet.
                alertFeed.items.take(5).forEachIndexed { index, alert ->
                    if (index > 0) {
                        HorizontalDivider(thickness = BorderWidth, color = MaterialTheme.colorScheme.outlineVariant)
                    }
                    DisputeRow(alert = alert, onOpenRequest = openRequest)
                }
                if (alertFeed.total > 5) {
                    Spacer(Modifier.height(8.dp))
                    ClearChainOutlinedButton(
                        text = stringResource(R.string.action_view_more),
                        onClick = { showAlertSheet = true },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // ── Quick actions ────────────────────────────────────────────────────
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            DashboardActionCard(
                icon = Icons.Default.VerifiedUser,
                title = stringResource(R.string.verification_queue),
                subtitle = stringResource(R.string.admin_review_organizations),
                onClick = { navController.navigate(Screen.Verification.route) }
            )
            DashboardActionCard(
                icon = Icons.Default.History,
                title = stringResource(R.string.transactions),
                subtitle = stringResource(R.string.admin_view_transactions),
                onClick = { navController.navigate(Screen.Transactions.route) }
            )
            DashboardActionCard(
                icon = Icons.Default.BarChart,
                title = stringResource(R.string.statistics),
                subtitle = stringResource(R.string.system_health),
                onClick = { navController.navigate(Screen.AdminStatistics.route) }
            )
        }
    }

    if (showAlertSheet) {
        DisputesSheet(
            feed = alertFeed,
            onLoadMore = { viewModel.onEvent(AdminDashboardEvent.LoadMoreAlerts) },
            onOpenRequest = openRequest,
            onDismiss = { showAlertSheet = false }
        )
    }
}

// ── Drill-down sections ──────────────────────────────────────────────────────

/**
 * A dashboard card whose figures are a summary of one analytics section, and which opens
 * that section when tapped. The home screen shows the headline; the number keeps its
 * meaning on the next screen because it lands on the card that explains it rather than at
 * the top of a long report.
 */
@Composable
private fun DrillDownSection(
    title: String,
    section: AnalyticsSection,
    navController: NavController,
    content: @Composable ColumnScope.() -> Unit
) {
    DashboardSection(
        title = title,
        modifier = Modifier.clickable {
            navController.navigate(Screen.AdminStatistics.createRoute(section.key))
        },
        content = content
    )
}
