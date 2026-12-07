package com.clearchain.app.presentation.admin.verification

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
import com.clearchain.app.presentation.components.*
import com.clearchain.app.ui.theme.ListGap
import com.clearchain.app.ui.theme.ScreenPadding
import com.clearchain.app.util.UiEvent

/**
 * The admin's Verify tab: organizations to review, grouped into Waiting for review, Approved and Rejected, with
 * search, a status chip, a type filter, sort and CSV export. A row opens the organization's review
 * ([onOpenReview]), where the admin approves or rejects it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VerificationQueueScreen(
    onOpenReview: (String) -> Unit,
    viewModel: VerificationQueueViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    // Only snackbars: a decision's close event belongs to the review screen.
    LaunchedEffect(Unit) {
        viewModel.uiEvent.collect { event ->
            if (event is UiEvent.ShowSnackbar) scope.launchSnackbar(snackbarHostState, event.message)
        }
    }

    if (state.showFilterSheet) {
        VerificationFilterSheet(
            state = state,
            onEvent = viewModel::onEvent,
            onDismiss = { viewModel.onEvent(VerificationQueueEvent.HideFilterSheet) }
        )
    }

    Scaffold(
        snackbarHost = { ClearChainSnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        val paneName = stringResource(R.string.nav_verify)
        Column(modifier = Modifier.fillMaxSize().padding(padding).semantics { paneTitle = paneName }) {
            val listAreaState = when {
                state.isLoading && state.organizations.isEmpty() -> ListAreaState.Loading
                state.organizations.isEmpty() -> ListAreaState.Empty(
                    icon = Icons.Default.Business,
                    title = stringResource(R.string.empty_no_organizations),
                    subtitle = stringResource(R.string.empty_no_organizations_subtitle)
                )
                state.selectedStatus == "PENDING" && state.searchQuery.isBlank() && state.filterOrgType == null &&
                    state.pendingOrgs.isEmpty() -> ListAreaState.Empty(
                    icon = Icons.Default.TaskAlt,
                    title = stringResource(R.string.verify_empty_title),
                    subtitle = stringResource(R.string.verify_empty_subtitle)
                )
                state.filteredOrgs.isEmpty() -> ListAreaState.Empty(
                    icon = Icons.Default.FilterAlt,
                    title = stringResource(R.string.empty_no_org_category),
                    subtitle = stringResource(R.string.empty_try_filters)
                )
                else -> ListAreaState.Content
            }

            ListScreenHeader {
                ListHeaderSearchRow(
                    query = state.searchQuery,
                    onQueryChange = { viewModel.onEvent(VerificationQueueEvent.SearchQueryChanged(it)) },
                    placeholder = stringResource(R.string.hint_search_organizations)
                ) {
                    ClearChainActionIconButton(
                        icon = Icons.Default.FileDownload,
                        contentDescription = stringResource(R.string.export_csv),
                        onClick = { viewModel.onEvent(VerificationQueueEvent.ExportCsv) }
                    )
                    BadgedBox(
                        badge = {
                            if (state.activeFilterCount > 0) Badge { Text(state.activeFilterCount.toString()) }
                        }
                    ) {
                        ClearChainActionIconButton(
                            icon = Icons.Default.Tune,
                            contentDescription = stringResource(R.string.advanced_filters),
                            onClick = { viewModel.onEvent(VerificationQueueEvent.ShowFilterSheet) }
                        )
                    }
                }

                // No counts on the status tabs; the sections count.
                FilterChipsRow(
                    tabs = listOf(
                        null to stringResource(R.string.filter_all),
                        "PENDING" to stringResource(R.string.status_pending),
                        "APPROVED" to stringResource(R.string.verify_status_approved),
                        "REJECTED" to stringResource(R.string.status_rejected)
                    ),
                    selectedTab = state.selectedStatus,
                    onTabSelected = { viewModel.onEvent(VerificationQueueEvent.StatusFilterChanged(it)) }
                )

                if (listAreaState is ListAreaState.Content) {
                    ResultsCountAndSort(
                        count = state.filteredOrgs.size,
                        countLabel = R.plurals.n_organizations,
                        selectedSort = state.selectedSort,
                        onSortSelected = { viewModel.onEvent(VerificationQueueEvent.SortOptionChanged(it)) },
                        sortOptions = state.availableSortOptions
                    )
                }
            }

            ListArea(
                state = listAreaState,
                isRefreshing = state.isRefreshing,
                onRefresh = { viewModel.onEvent(VerificationQueueEvent.RefreshOrganizations) },
                modifier = Modifier.fillMaxWidth().weight(1f)
            ) {
                LazyColumn(
                    contentPadding = ScreenPadding,
                    verticalArrangement = Arrangement.spacedBy(ListGap)
                ) {
                    verificationSectionItems(state.filteredOrgs) { org ->
                        OrganizationRow(organization = org, onOpen = { onOpenReview(org.id) })
                    }
                }
            }
        }
    }
}

// ── Filter sheet ─────────────────────────────────────────────────────────────

/** The organization-type filter, in the sheet every list shares, with a button that says how many it leaves. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun VerificationFilterSheet(
    state: VerificationQueueState,
    onEvent: (VerificationQueueEvent) -> Unit,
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
                        onClick = { onEvent(VerificationQueueEvent.ClearAdvancedFilters) }
                    )
                }
            }

            FilterSection(title = stringResource(R.string.filter_org_type)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(ListGap),
                    verticalArrangement = Arrangement.spacedBy(ListGap)
                ) {
                    listOf(
                        null to stringResource(R.string.filter_all),
                        "GROCERY" to stringResource(R.string.role_grocery),
                        "NGO" to stringResource(R.string.role_ngo)
                    ).forEach { (type, label) ->
                        FilterChip(
                            selected = state.filterOrgType == type,
                            onClick = { onEvent(VerificationQueueEvent.FilterOrgTypeChanged(type)) },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }

            val shownCount = state.filteredOrgs.size
            ClearChainButton(
                text = pluralStringResource(R.plurals.filters_show_organizations, shownCount, shownCount),
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
