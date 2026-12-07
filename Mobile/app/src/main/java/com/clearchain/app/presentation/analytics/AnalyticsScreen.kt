package com.clearchain.app.presentation.analytics

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.clearchain.app.R
import com.clearchain.app.data.remote.api.OrganizationApi
import com.clearchain.app.data.remote.dto.ActivityItemData
import com.clearchain.app.data.remote.dto.DashboardStatsData
import com.clearchain.app.data.remote.dto.InventoryStatusCounts
import com.clearchain.app.data.remote.dto.ListingStatusCounts
import com.clearchain.app.domain.model.OrganizationType
import com.clearchain.app.domain.usecase.auth.GetCurrentUserUseCase
import com.clearchain.app.presentation.components.*
import com.clearchain.app.ui.theme.ListGap
import com.clearchain.app.ui.theme.ScreenHPadding
import com.clearchain.app.ui.theme.ScreenPadding
import com.clearchain.app.ui.theme.StatusColors
import com.clearchain.app.util.DateTimeUtils
import com.clearchain.app.util.UiEvent
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

// ── ViewModel ────────────────────────────────────────────────────────────────

data class AnalyticsState(
    val stats: DashboardStatsData? = null,
    val orgType: OrganizationType = OrganizationType.GROCERY,
    val activities: List<ActivityItemData> = emptyList(),
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val error: String? = null
)

@HiltViewModel
class AnalyticsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val organizationApi: OrganizationApi
) : ViewModel() {

    private val _state = MutableStateFlow(AnalyticsState())
    val state: StateFlow<AnalyticsState> = _state.asStateFlow()

    private val _uiEvent = Channel<UiEvent>()
    val uiEvent = _uiEvent.receiveAsFlow()

    init {
        viewModelScope.launch { loadAll() }
    }

    fun refresh() {
        viewModelScope.launch {
            _state.update { it.copy(isRefreshing = true) }
            loadAll()
            _state.update { it.copy(isRefreshing = false) }
        }
    }

    private suspend fun loadAll(): Boolean {
        // Only a cold start blanks the page; a refresh keeps the figures on screen.
        _state.update { it.copy(isLoading = it.stats == null, error = null) }
        try {
            val user = getCurrentUserUseCase().first()
            val orgType = user?.type ?: OrganizationType.GROCERY
            val stats = organizationApi.getMyStats()

            // The activity feed only feeds the trend chart: if it fails, the rest still renders.
            val activities = runCatching { organizationApi.getMyActivity(days = ACTIVITY_DAYS).data }
                .getOrDefault(emptyList())
            _state.update {
                it.copy(
                    stats = stats.data,
                    orgType = orgType,
                    activities = activities,
                    isLoading = false
                )
            }
            return true
        } catch (e: Exception) {
            val msg = e.message ?: context.getString(R.string.error_load_statistics)
            if (_state.value.stats == null) {
                _state.update { it.copy(isLoading = false, error = msg) }
            } else {
                _state.update { it.copy(isLoading = false) }
                _uiEvent.send(UiEvent.ShowSnackbar(msg))
            }
            return false
        }
    }
}

// ── Screen ───────────────────────────────────────────────────────────────────

/**
 * A grocery's or an NGO's track record: what its food has added up to, how its requests end, how busy the last 30 days
 * were, and where its listings or inventory stand. The dashboard covers today and this week; this covers the long view.
 */
@Composable
fun AnalyticsScreen(
    onNavigateBack: () -> Unit,
    viewModel: AnalyticsViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        viewModel.uiEvent.collect { event ->
            if (event is UiEvent.ShowSnackbar) launchSnackbar(snackbarHostState, event.message)
        }
    }

    Scaffold(
        snackbarHost = { ClearChainSnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            ScreenTitleRow(
                title = stringResource(R.string.label_analytics),
                onBack = onNavigateBack,
                modifier = Modifier.padding(horizontal = ScreenHPadding)
            )
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (state.isLoading && state.stats == null) {
                    LoadingState(Modifier.fillMaxSize())
                } else {
                    // Pull is off on an error: the empty state's Retry does that job.
                    HapticPullToRefreshBox(
                        isRefreshing = state.isRefreshing,
                        onRefresh = viewModel::refresh,
                        enabled = state.stats != null
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(ScreenPadding),
                            verticalArrangement = Arrangement.spacedBy(ListGap)
                        ) {
                            val s = state.stats
                            if (s != null) {
                                AnalyticsContent(s, state.orgType, state.activities)
                            } else if (state.error != null) {
                                EmptyState(
                                    icon = Icons.Default.BarChart,
                                    title = stringResource(R.string.error_load_statistics),
                                    subtitle = state.error ?: stringResource(R.string.error_generic),
                                    actionLabel = stringResource(R.string.retry),
                                    onAction = viewModel::refresh
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** The four cards, in the same order for both roles; only the last one differs. */
@Composable
private fun AnalyticsContent(
    s: DashboardStatsData,
    orgType: OrganizationType,
    activities: List<ActivityItemData>
) {
    DashboardSection(title = stringResource(R.string.analytics_impact)) {
        ImpactSummaryRow(
            kgSaved = s.foodSaved,
            mealsEstimate = s.mealsEstimate,
            co2EstimateKg = s.co2EstimateKg
        )
    }

    val requests = s.requestStatus
    DashboardSection(title = stringResource(R.string.analytics_your_requests)) {
        RequestsRing(
            pending = requests.pending,
            approved = requests.approved,
            ready = requests.ready,
            completed = requests.completed,
            cancelled = requests.cancelled,
            rejected = requests.rejected
        )
    }

    ActivitySection(activities)

    if (orgType == OrganizationType.GROCERY) {
        ListingsSection(s.listingStatus)
    } else {
        InventorySection(s.inventoryStatus)
    }
}

/** The last 30 days as a sparkline, read to screen readers as one sentence ("4 actions in the last 30 days"). */
@Composable
private fun ActivitySection(activities: List<ActivityItemData>) {
    val days = buildDailyActivityCounts(activities, days = ACTIVITY_DAYS, labelOf = DateTimeUtils::formatShortDate)
    val total = days.sumOf { it.second }
    DashboardSection(
        title = stringResource(R.string.analytics_activity_trend),
        action = {
            Text(
                stringResource(R.string.analytics_last_30_days),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    ) {
        ActivitySparklineCard(
            data = days,
            labelCount = ACTIVITY_LABELS,
            summary = pluralStringResource(R.plurals.analytics_activity_summary, total, total)
        )
    }
}

/**
 * A store's listings as they stand. Collected listings are deleted on pickup, so the ring covers the listings that
 * haven't been picked up: on offer, held, or left over.
 */
@Composable
private fun ListingsSection(status: ListingStatusCounts) {
    DashboardSection(title = stringResource(R.string.analytics_listings_overview)) {
        if (status.total == 0) {
            ChartEmptyNote(stringResource(R.string.analytics_no_listings))
        } else {
            DonutChart(
                slices = listOf(
                    BarData(stringResource(R.string.status_active), status.open, StatusColors.Available),
                    BarData(stringResource(R.string.stat_reserved), status.reserved, StatusColors.Reserved),
                    BarData(stringResource(R.string.status_expired), status.expired, StatusColors.Expired),
                    // On a badge Archived shares Expired's grey; side by side in a ring the two would read as one.
                    BarData(
                        stringResource(R.string.status_archived),
                        status.archived,
                        MaterialTheme.colorScheme.outline
                    )
                ),
                centerValue = status.total.toString(),
                centerLabel = stringResource(R.string.stat_total)
            )
        }
    }
}

/** What an NGO holds: on the shelf, handed on, or spoiled before it could be. */
@Composable
private fun InventorySection(status: InventoryStatusCounts) {
    DashboardSection(title = stringResource(R.string.analytics_inventory_status)) {
        if (status.total == 0) {
            ChartEmptyNote(stringResource(R.string.analytics_no_inventory))
        } else {
            DonutChart(
                slices = listOf(
                    BarData(stringResource(R.string.status_in_stock), status.active, StatusColors.Available),
                    BarData(stringResource(R.string.status_distributed), status.distributed, StatusColors.Distributed),
                    BarData(stringResource(R.string.status_expired), status.expired, StatusColors.Expired)
                ),
                centerValue = status.total.toString(),
                centerLabel = stringResource(R.string.stat_total)
            )
        }
    }
}

/** The activity window, the same for the feed the ViewModel loads and the chart drawn from it. */
private const val ACTIVITY_DAYS = 30

/** The chart's date labels: the first day, the middle day and today. */
private const val ACTIVITY_LABELS = 3
