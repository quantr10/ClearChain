package com.clearchain.app.presentation.admin.transactions

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.clearchain.app.R
import com.clearchain.app.domain.model.FoodCategory
import com.clearchain.app.domain.model.OrganizationType
import com.clearchain.app.domain.model.PickupRequest
import com.clearchain.app.presentation.components.*
import com.clearchain.app.ui.theme.ListGap
import com.clearchain.app.ui.theme.ScreenPadding
import com.clearchain.app.util.UiEvent
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * The admin's History tab: every pickup request on the platform, on the shared request card, grouped into open
 * disputes, requests waiting over 3 days, those under way and the finished. Search, the status chips, the filter
 * sheet, sort and CSV export narrow it, and a card opens the request's details.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionsScreen(
    onNavigateToRequestDetail: (String) -> Unit = {},
    viewModel: TransactionsViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        viewModel.uiEvent.collect { event ->
            if (event is UiEvent.ShowSnackbar) scope.launchSnackbar(snackbarHostState, event.message)
        }
    }

    if (state.showFilterSheet) {
        TransactionsFilterSheet(
            state = state,
            onEvent = viewModel::onEvent,
            onDismiss = { viewModel.onEvent(TransactionsEvent.HideFilterSheet) }
        )
    }

    Scaffold(
        snackbarHost = { ClearChainSnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        val paneName = stringResource(R.string.nav_history)
        Column(modifier = Modifier.fillMaxSize().padding(padding).semantics { paneTitle = paneName }) {
            val listAreaState = when {
                state.isLoading && state.allTransactions.isEmpty() -> ListAreaState.Loading
                state.allTransactions.isEmpty() -> ListAreaState.Empty(
                    icon = Icons.Default.Receipt,
                    title = stringResource(R.string.admin_transactions_empty),
                    subtitle = stringResource(R.string.transactions_empty_subtitle)
                )
                state.filteredTransactions.isEmpty() -> ListAreaState.Empty(
                    icon = Icons.Default.FilterAlt,
                    title = stringResource(R.string.empty_no_transactions_filter),
                    subtitle = stringResource(R.string.empty_try_filters)
                )
                else -> ListAreaState.Content
            }

            ListScreenHeader {
                ListHeaderSearchRow(
                    query = state.searchQuery,
                    onQueryChange = { viewModel.onEvent(TransactionsEvent.SearchQueryChanged(it)) },
                    placeholder = stringResource(R.string.search_transactions_placeholder)
                ) {
                    ClearChainActionIconButton(
                        icon = Icons.Default.FileDownload,
                        contentDescription = stringResource(R.string.export_csv),
                        onClick = { viewModel.onEvent(TransactionsEvent.ExportCsv) }
                    )
                    BadgedBox(
                        badge = {
                            if (state.activeFilterCount > 0) Badge { Text(state.activeFilterCount.toString()) }
                        }
                    ) {
                        ClearChainActionIconButton(
                            icon = Icons.Default.Tune,
                            contentDescription = stringResource(R.string.advanced_filters),
                            onClick = { viewModel.onEvent(TransactionsEvent.ShowFilterSheet) }
                        )
                    }
                }

                FilterChipsRow(
                    filters = listOf(
                        FilterChipData(null, stringResource(R.string.filter_all)),
                        FilterChipData("PENDING", stringResource(R.string.status_pending)),
                        FilterChipData("APPROVED", stringResource(R.string.status_approved)),
                        FilterChipData("READY", stringResource(R.string.status_ready)),
                        FilterChipData("COMPLETED", stringResource(R.string.status_completed)),
                        FilterChipData("CANCELLED", stringResource(R.string.status_cancelled)),
                        FilterChipData("REJECTED", stringResource(R.string.status_rejected))
                    ),
                    selectedFilter = state.selectedStatus,
                    onFilterSelected = { viewModel.onEvent(TransactionsEvent.StatusFilterChanged(it)) }
                )

                if (listAreaState is ListAreaState.Content) {
                    ResultsCountAndSort(
                        count = state.filteredTransactions.size,
                        countLabel = R.plurals.n_requests,
                        selectedSort = state.selectedSort,
                        onSortSelected = { viewModel.onEvent(TransactionsEvent.SortOptionChanged(it)) },
                        sortOptions = state.availableSortOptions
                    )
                }
            }

            ListArea(
                state = listAreaState,
                isRefreshing = state.isRefreshing,
                onRefresh = { viewModel.onEvent(TransactionsEvent.RefreshTransactions) },
                modifier = Modifier.fillMaxWidth().weight(1f)
            ) {
                LazyColumn(
                    contentPadding = ScreenPadding,
                    verticalArrangement = Arrangement.spacedBy(ListGap)
                ) {
                    adminRequestSectionItems(state.filteredTransactions, state.flaggedIds) { request ->
                        RequestCard(
                            request = request,
                            viewer = OrganizationType.ADMIN,
                            onOpen = { onNavigateToRequestDetail(request.id) },
                            waitingDays = if (request.id in state.flaggedIds) waitingDays(request) else null
                        )
                    }
                }
            }
        }
    }
}

/**
 * Whole days since [request] was made, counted the way `TransactionsViewModel.computeFlaggedIds` decides that a
 * request has waited over 3 days: its date against today's.
 */
private fun waitingDays(request: PickupRequest): Int? = runCatching {
    ChronoUnit.DAYS.between(LocalDate.parse(request.createdAt.take(10)), LocalDate.now()).toInt()
}.getOrNull()

// ── Filter sheet ─────────────────────────────────────────────────────────────

/** History's filters, in the sheet every list shares, with a button that says how many requests they leave. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun TransactionsFilterSheet(
    state: TransactionsState,
    onEvent: (TransactionsEvent) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        FilterSheetContent {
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
                        onClick = { onEvent(TransactionsEvent.ClearAdvancedFilters) }
                    )
                }
            }

            // Dispute first: a disputed pickup is what an admin most often hunts for.
            FilterSection(title = stringResource(R.string.filter_dispute)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(ListGap),
                    verticalArrangement = Arrangement.spacedBy(ListGap)
                ) {
                    // No "All" chip: leaving both off shows everything, like the NGO "Saved only" toggle.
                    DisputeFilter.entries.forEach { filter ->
                        FilterChip(
                            selected = filter in state.filterDisputes,
                            onClick = { onEvent(TransactionsEvent.ToggleDisputeFilter(filter)) },
                            label = { Text(stringResource(filter.labelRes), style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }

            FilterSection(title = stringResource(R.string.filter_category)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(ListGap),
                    verticalArrangement = Arrangement.spacedBy(ListGap)
                ) {
                    FilterChip(
                        selected = state.filterCategory == null,
                        onClick = { onEvent(TransactionsEvent.FilterCategoryChanged(null)) },
                        label = { Text(stringResource(R.string.filter_all), style = MaterialTheme.typography.labelSmall) }
                    )
                    FoodCategory.entries.forEach { category ->
                        FilterChip(
                            selected = state.filterCategory == category.name,
                            onClick = {
                                onEvent(
                                    TransactionsEvent.FilterCategoryChanged(
                                        if (state.filterCategory == category.name) null else category.name
                                    )
                                )
                            },
                            label = { Text(stringResource(category.labelResId), style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }

            FilterSection(title = stringResource(R.string.filter_pickup_date)) {
                DateFilterField(
                    date = state.filterPickupDate,
                    onDateChanged = { onEvent(TransactionsEvent.FilterPickupDateChanged(it)) }
                )
            }

            ExpiresByFilterSection(
                expiresBy = state.filterExpiresBy,
                onExpiresByChanged = { onEvent(TransactionsEvent.FilterExpiresByChanged(it)) }
            )

            val shownCount = state.filteredTransactions.size
            ClearChainButton(
                text = pluralStringResource(R.plurals.filters_show_requests, shownCount, shownCount),
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
