package com.clearchain.app.presentation.admin.dashboard

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.clearchain.app.R
import com.clearchain.app.data.remote.api.AdminApi
import com.clearchain.app.data.remote.dto.AdminAlertItem
import com.clearchain.app.data.remote.dto.toDomain
import com.clearchain.app.data.remote.signalr.SignalRService
import com.clearchain.app.domain.usecase.auth.GetCurrentUserUseCase
import com.clearchain.app.presentation.dispute.NgoDisputeReason
import com.clearchain.app.util.FeedPage
import com.clearchain.app.util.FeedPager
import com.clearchain.app.util.PagedFeed
import com.clearchain.app.util.UiEvent
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@HiltViewModel
class AdminDashboardViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val adminApi: AdminApi,
    val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val signalRService: SignalRService
) : ViewModel() {

    private val _state = MutableStateFlow(AdminDashboardState())
    val state: StateFlow<AdminDashboardState> = _state.asStateFlow()

    private val _uiEvent = Channel<UiEvent>()
    val uiEvent = _uiEvent.receiveAsFlow()

    /**
     * Open disputes: the dashboard card shows the first few, its sheet pages through the rest.
     * The API serves at most 100 a page.
     */
    private val alertPager = FeedPager(
        viewModelScope,
        pageSize = 20,
        maxPageSize = 100,
        id = AdminAlertItem::id
    ) { page, pageSize ->
        val response = adminApi.getAlertFeed(page, pageSize)
        FeedPage(response.data, response.total, response.totalPages)
    }
    val alertFeed: StateFlow<PagedFeed<AdminAlertItem>> = alertPager.state

    /**
     * One load at a time, so the first load, a pull, a SignalR reload and a reload on return never
     * overlap.
     */
    private val loadMutex = Mutex()

    init {
        loadStats()
        setupSignalR()
    }

    private fun setupSignalR() {
        // This screen only listens for the events themselves; connection state is not surfaced.
        // Each event the admin should know about reloads the dashboard's figures and alerts.
        viewModelScope.launch {
            signalRService.newOrganizationRegistered.collect { notification ->
                loadStats()
                _uiEvent.send(UiEvent.ShowSnackbar(context.getString(R.string.snack_new_admin_notification, notification.type, notification.name)))
            }
        }

        viewModelScope.launch {
            signalRService.transactionCompleted.collect { notification ->
                loadStats()
                _uiEvent.send(UiEvent.ShowSnackbar(context.getString(R.string.snack_new_transaction, notification.productName)))
            }
        }

        viewModelScope.launch {
            signalRService.newDisputeCreated.collect { notification ->
                loadStats()
                val reason = NgoDisputeReason.label(context, notification.reason)
                _uiEvent.send(UiEvent.ShowSnackbar(context.getString(R.string.snack_new_dispute, reason, notification.ngoName)))
            }
        }

        // The hourly stats push only refreshes the figures; it is not activity and says nothing.
        viewModelScope.launch {
            signalRService.statsUpdated.collect { stats ->
                _state.update {
                    it.copy(
                        // Merged into the existing stats rather than replaced — this push
                        // payload only carries a subset of AdminStats' fields, and the rest
                        // (reserved/expired listings, approved/ready requests, etc., loaded
                        // via REST) must not be zeroed out by every real-time update. If the
                        // initial REST load hasn't landed yet, there's nothing to merge into —
                        // leave it null rather than show a partially-populated AdminStats.
                        stats = it.stats?.copy(
                            totalOrganizations = stats.totalNGOs + stats.totalGroceries,
                            totalGroceries = stats.totalGroceries,
                            totalNgos = stats.totalNGOs,
                            activeListings = stats.activeListings,
                            totalPickupRequests = stats.totalDonations,
                            pendingRequests = stats.pendingRequests,
                            completedRequests = stats.completedToday
                        )
                    )
                }
            }
        }

        viewModelScope.launch {
            signalRService.systemAlert.collect { alert ->
                val level = when (alert.level.lowercase()) {
                    "error" -> AlertLevel.ERROR
                    "warning" -> AlertLevel.WARNING
                    else -> AlertLevel.INFO
                }
                val systemAlert = SystemAlert(
                    id = UUID.randomUUID().toString(),
                    level = level,
                    message = alert.message,
                    details = alert.details,
                    timestamp = alert.timestamp
                )
                _state.update { it.copy(recentAlerts = listOf(systemAlert) + it.recentAlerts.take(9)) }
                _uiEvent.send(UiEvent.ShowSnackbar(alert.message))
            }
        }
    }

    fun onEvent(event: AdminDashboardEvent) {
        when (event) {
            AdminDashboardEvent.RefreshStats -> refreshStats()
            AdminDashboardEvent.LoadMoreAlerts -> alertPager.loadMore()
            AdminDashboardEvent.ReloadOnReturn -> reloadOnReturn()
        }
    }

    private fun loadStats() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true) }
            loadAndReport()
            _state.update { it.copy(isLoading = false) }
        }
    }

    private fun refreshStats() {
        viewModelScope.launch {
            _state.update { it.copy(isRefreshing = true) }
            loadAndReport()
            _state.update { it.copy(isRefreshing = false) }
        }
    }

    /**
     * Reloads quietly when the dashboard comes back into view, say after resolving a dispute: no
     * spinner, and nothing said if it fails, so what's on screen stays. Skipped while another load
     * runs, the first one included.
     */
    private fun reloadOnReturn() {
        viewModelScope.launch {
            if (!loadMutex.tryLock()) return@launch
            try {
                loadSections()
            } finally {
                loadMutex.unlock()
            }
        }
    }

    /** Waits for a load in progress, then loads every section and reports a failure once. */
    private suspend fun loadAndReport() {
        val loaded = loadMutex.withLock { loadSections() }
        if (!loaded) {
            _uiEvent.send(UiEvent.ShowSnackbar(context.getString(R.string.error_dashboard_partial)))
        }
    }

    /**
     * Reloads every dashboard section concurrently and suspends until all have settled, so
     * pull-to-refresh keeps its spinner until the statistics and alert feed are actually up to
     * date. Returns whether every section loaded; callers hold [loadMutex] and report a failure
     * once, the same way the NGO and grocery dashboards do it — an empty alert feed must not pass
     * for "no alerts".
     *
     * Every section writes through [MutableStateFlow.update]: these loaders run in parallel and
     * each one only owns a few fields, so a plain `_state.value = ... .copy()` would read a
     * snapshot, then overwrite whatever a sibling wrote in the meantime.
     */
    private suspend fun loadSections(): Boolean {
        val results = coroutineScope {
            listOf(
                async { loadStatistics() },
                async { alertPager.refresh() }
            ).awaitAll()
        }
        return false !in results
    }

    private suspend fun loadStatistics(): Boolean =
        try {
            val stats = adminApi.getStatistics().data.toDomain()
            _state.update { it.copy(stats = stats) }
            true
        } catch (_: Exception) {
            false
        }
}
