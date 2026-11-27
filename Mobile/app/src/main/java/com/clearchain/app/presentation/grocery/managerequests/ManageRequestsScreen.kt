package com.clearchain.app.presentation.grocery.managerequests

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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.clearchain.app.R
import com.clearchain.app.domain.model.FoodCategory
import com.clearchain.app.domain.model.OrganizationType
import com.clearchain.app.presentation.components.*
import com.clearchain.app.ui.theme.ListGap
import com.clearchain.app.ui.theme.ScreenPadding
import com.clearchain.app.util.UiEvent

/**
 * The grocery's Requests tab: its pickup requests grouped by whose turn it is (needs your action, waiting for
 * pickup, finished), with search, status chips, a sort and a filter sheet. Approve, Reject and Mark as ready work
 * from the cards.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManageRequestsScreen(
    onNavigateToRequestDetail: (String) -> Unit = {},
    viewModel: ManageRequestsViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    BlockBackWhile(state.pendingActions.isNotEmpty())
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.uiEvent.collect { event ->
            when (event) {
                is UiEvent.ShowSnackbar -> launchSnackbar(snackbarHostState, event.message)
                else -> {}
            }
        }
    }

    if (state.showFilterSheet) {
        ManageRequestsFilterSheet(
            state = state,
            onEvent = viewModel::onEvent,
            onDismiss = { viewModel.onEvent(ManageRequestsEvent.HideFilterSheet) }
        )
    }

    Scaffold(
        snackbarHost = { ClearChainSnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        val paneName = stringResource(R.string.nav_requests)
        Column(modifier = Modifier.fillMaxSize().padding(padding).semantics { paneTitle = paneName }) {
            val listAreaState = when {
                state.isLoading && state.allRequests.isEmpty() -> ListAreaState.Loading
                state.error != null && state.allRequests.isEmpty() -> ListAreaState.Error(
                    title = stringResource(R.string.error_generic),
                    message = state.error,
                    onRetry = { viewModel.onEvent(ManageRequestsEvent.LoadRequests) }
                )
                state.filteredRequests.isEmpty() -> ListAreaState.Empty(
                    icon = if (state.allRequests.isEmpty()) Icons.Default.Inbox else Icons.Default.FilterAlt,
                    title = if (state.allRequests.isEmpty()) {
                        stringResource(R.string.empty_no_pickup_requests)
                    } else {
                        stringResource(R.string.empty_no_requests_filter)
                    },
                    subtitle = if (state.allRequests.isEmpty()) {
                        stringResource(R.string.empty_requests_grocery_subtitle)
                    } else {
                        stringResource(R.string.empty_try_filters)
                    }
                )
                else -> ListAreaState.Content
            }

            ListScreenHeader {
                ListHeaderSearchRow(
                    query = state.searchQuery,
                    onQueryChange = { viewModel.onEvent(ManageRequestsEvent.SearchQueryChanged(it)) },
                    placeholder = stringResource(R.string.hint_search_by_item_ngo)
                ) {
                    ClearChainActionIconButton(
                        icon = Icons.Default.FileDownload,
                        contentDescription = stringResource(R.string.export_csv),
                        onClick = { viewModel.onEvent(ManageRequestsEvent.ExportCsv) }
                    )
                    RequestFilterButton(
                        activeCount = state.activeFilterCount,
                        onClick = { viewModel.onEvent(ManageRequestsEvent.ShowFilterSheet) }
                    )
                }

                FilterChipsRow(
                    filters = state.availableStatusFilters,
                    selectedFilter = state.selectedStatus,
                    onFilterSelected = { viewModel.onEvent(ManageRequestsEvent.StatusFilterChanged(it)) }
                )

                if (listAreaState is ListAreaState.Content) {
                    ResultsCountAndSort(
                        count = state.filteredRequests.size,
                        countLabel = R.plurals.n_requests,
                        selectedSort = state.selectedSort,
                        onSortSelected = { viewModel.onEvent(ManageRequestsEvent.SortOptionChanged(it)) },
                        sortOptions = state.availableSortOptions
                    )
                }
            }

            ListArea(
                state = listAreaState,
                isRefreshing = state.isRefreshing,
                onRefresh = { viewModel.onEvent(ManageRequestsEvent.RefreshRequests) },
                modifier = Modifier.fillMaxWidth().weight(1f)
            ) {
                LazyColumn(
                    contentPadding = ScreenPadding,
                    verticalArrangement = Arrangement.spacedBy(ListGap)
                ) {
                    requestSectionItems(state.filteredRequests, OrganizationType.GROCERY) { request ->
                        RequestCard(
                            request = request,
                            viewer = OrganizationType.GROCERY,
                            onOpen = { onNavigateToRequestDetail(request.id) },
                            onApprove = { viewModel.onEvent(ManageRequestsEvent.ApproveRequest(request.id)) },
                            onReject = { viewModel.onEvent(ManageRequestsEvent.RejectRequest(request.id)) },
                            onMarkReady = { viewModel.onEvent(ManageRequestsEvent.MarkReady(request.id)) },
                            pendingAction = state.pendingActions[request.id]
                        )
                    }
                }
            }
        }
    }
}

/** The filter button, named by what it opens and how many filters are on; its badge is only drawn. */
@Composable
private fun RequestFilterButton(activeCount: Int, onClick: () -> Unit) {
    BadgedBox(
        badge = {
            if (activeCount > 0) {
                Badge(Modifier.clearAndSetSemantics {}) { Text(activeCount.toString()) }
            }
        }
    ) {
        ClearChainActionIconButton(
            icon = Icons.Default.Tune,
            contentDescription = if (activeCount > 0) {
                pluralStringResource(R.plurals.cd_open_filters_active, activeCount, activeCount)
            } else {
                stringResource(R.string.cd_open_filters)
            },
            onClick = onClick
        )
    }
}

// ── Advanced filter sheet ────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ManageRequestsFilterSheet(
    state: ManageRequestsState,
    onEvent: (ManageRequestsEvent) -> Unit,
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
                        onClick = { onEvent(ManageRequestsEvent.ClearAdvancedFilters) }
                    )
                }
            }

            FilterSection(title = stringResource(R.string.filter_category)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(ListGap),
                    verticalArrangement = Arrangement.spacedBy(ListGap)
                ) {
                    FilterChip(
                        selected = state.filterCategory == null,
                        onClick = { onEvent(ManageRequestsEvent.FilterCategoryChanged(null)) },
                        label = { Text(stringResource(R.string.filter_all), style = MaterialTheme.typography.labelSmall) }
                    )
                    FoodCategory.entries.forEach { category ->
                        FilterChip(
                            selected = state.filterCategory == category.name,
                            onClick = {
                                onEvent(
                                    ManageRequestsEvent.FilterCategoryChanged(
                                        if (state.filterCategory == category.name) null else category.name
                                    )
                                )
                            },
                            label = {
                                Text(stringResource(category.labelResId), style = MaterialTheme.typography.labelSmall)
                            }
                        )
                    }
                }
            }

            FilterSection(title = stringResource(R.string.filter_pickup_date)) {
                DateFilterField(
                    date = state.filterPickupDate,
                    onDateChanged = { onEvent(ManageRequestsEvent.FilterPickupDateChanged(it)) }
                )
            }

            ExpiresByFilterSection(
                expiresBy = state.filterExpiresBy,
                onExpiresByChanged = { onEvent(ManageRequestsEvent.FilterExpiresByChanged(it)) }
            )

            val shownCount = state.filteredRequests.size
            ClearChainButton(
                text = pluralStringResource(R.plurals.filters_show_requests, shownCount, shownCount),
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
