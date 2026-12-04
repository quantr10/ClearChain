package com.clearchain.app.presentation.ngo.inventory

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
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
import com.clearchain.app.domain.model.InventoryStatus
import com.clearchain.app.presentation.components.*
import com.clearchain.app.ui.theme.ListGap
import com.clearchain.app.ui.theme.ScreenPadding
import com.clearchain.app.util.UiEvent

/**
 * The NGO's inventory, grouped by what to hand out next: expiring soon, in stock, expired and distributed. A label's
 * QR code scanned from the search row opens its item.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InventoryScreen(
    onNavigateToItemDetail: (String) -> Unit = {},
    onBrowseFood: () -> Unit = {},
    viewModel: InventoryViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    // The item whose Distribute is waiting for its dialog.
    var confirmingItemId by rememberSaveable { mutableStateOf<String?>(null) }
    // The selection's count when its bulk distribute was asked for; null while no dialog is open.
    var bulkCount by rememberSaveable { mutableStateOf<Int?>(null) }

    LaunchedEffect(Unit) {
        viewModel.uiEvent.collect { event ->
            when (event) {
                is UiEvent.ShowSnackbar -> launchSnackbar(snackbarHostState, event.message)
                else -> Unit
            }
        }
    }

    val notALabel = stringResource(R.string.snack_not_a_clearchain_label)
    val scannerUnavailable = stringResource(R.string.snack_scanner_unavailable)
    val scanLabel = rememberLabelScanner(
        onItem = onNavigateToItemDetail,
        onNotALabel = { scope.launchSnackbar(snackbarHostState, notALabel) },
        onUnavailable = { scope.launchSnackbar(snackbarHostState, scannerUnavailable) }
    )

    BackHandler(state.isSelectionMode) { viewModel.onEvent(InventoryEvent.ToggleSelectionMode) }
    BlockBackWhile(state.isBulkOperating || state.distributingItemId != null)

    if (state.showFilterSheet) {
        InventoryFilterSheet(
            state = state,
            onEvent = { viewModel.onEvent(it) },
            onDismiss = { viewModel.onEvent(InventoryEvent.HideFilterSheet) }
        )
    }

    confirmingItemId?.let { id ->
        val item = state.filteredItems.firstOrNull { it.id == id }
        if (item == null) {
            // It left the list (expired, distributed elsewhere or filtered out): nothing is left to confirm.
            LaunchedEffect(id) { confirmingItemId = null }
        } else {
            val running = state.distributingItemId == id
            DismissWhenFinished(running) { confirmingItemId = null }
            DistributeConfirmDialog(
                productName = item.productName,
                running = running,
                onConfirm = { viewModel.onEvent(InventoryEvent.DistributeItem(id)) },
                onDismiss = { confirmingItemId = null }
            )
        }
    }

    bulkCount?.let { count ->
        DismissWhenFinished(state.isBulkOperating) { bulkCount = null }
        ConfirmDialog(
            onDismiss = { bulkCount = null },
            icon = Icons.Default.VolunteerActivism,
            title = pluralStringResource(R.plurals.bulk_distribute_confirm_title, count, count),
            message = pluralStringResource(R.plurals.bulk_distribute_confirm_message, count),
            confirmLabel = stringResource(R.string.action_mark_distributed),
            confirmIcon = Icons.Default.VolunteerActivism,
            confirmLoading = state.isBulkOperating,
            dismissEnabled = !state.isBulkOperating,
            onConfirm = { viewModel.onEvent(InventoryEvent.BulkDistribute) }
        )
    }

    Scaffold(
        contentWindowInsets = KeyboardOrNavigationBar,
        bottomBar = {
            AnimatedVisibility(
                visible = state.isSelectionMode && state.selectedCount > 0,
                enter = slideInVertically { it },
                exit = slideOutVertically { it }
            ) {
                val count = state.activeSelectedCount
                BottomActionBar {
                    ClearChainButton(
                        text = pluralStringResource(R.plurals.action_mark_n_distributed, count, count),
                        onClick = { bulkCount = count },
                        enabled = count > 0 && !state.isBulkOperating,
                        loading = state.isBulkOperating,
                        icon = Icons.Default.VolunteerActivism
                    )
                }
            }
        },
        snackbarHost = { ClearChainSnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        val paneName = stringResource(R.string.nav_inventory)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .semantics { paneTitle = paneName }
        ) {
            val chip = state.selectedStatusTab
            val onlyChip = state.searchQuery.isBlank() &&
                state.selectedCategory == null &&
                state.filterExpiresBy == null
            val listAreaState = when {
                state.isLoading && state.allItems.isEmpty() -> ListAreaState.Loading
                state.error != null && state.allItems.isEmpty() -> ListAreaState.Error(
                    title = stringResource(R.string.error_generic),
                    message = state.error,
                    onRetry = { viewModel.onEvent(InventoryEvent.LoadInventory) }
                )
                state.allItems.isEmpty() -> ListAreaState.Empty(
                    icon = Icons.Default.Inventory2,
                    title = stringResource(R.string.empty_no_inventory),
                    subtitle = stringResource(R.string.empty_no_inventory_subtitle),
                    actionLabel = stringResource(R.string.empty_action_browse_food),
                    onAction = onBrowseFood
                )
                state.filteredItems.isEmpty() && onlyChip && chip != null -> emptyChipState(chip, onBrowseFood)
                state.filteredItems.isEmpty() -> ListAreaState.Empty(
                    icon = Icons.Default.FilterAlt,
                    title = stringResource(R.string.empty_no_inventory_filter),
                    subtitle = stringResource(R.string.empty_try_filters)
                )
                else -> ListAreaState.Content
            }

            ListScreenHeader {
                ListHeaderSearchRow(
                    query = state.searchQuery,
                    onQueryChange = { viewModel.onEvent(InventoryEvent.SearchQueryChanged(it)) },
                    placeholder = stringResource(R.string.search_inventory_placeholder)
                ) {
                    ClearChainActionIconButton(
                        icon = Icons.Default.QrCodeScanner,
                        contentDescription = stringResource(R.string.cd_scan_qr_label),
                        onClick = scanLabel
                    )
                    ClearChainActionIconButton(
                        icon = Icons.Default.FileDownload,
                        contentDescription = stringResource(R.string.export_csv),
                        onClick = { viewModel.onEvent(InventoryEvent.ExportCsv) }
                    )
                    val filterCount = state.activeFilterCount
                    BadgedBox(
                        badge = {
                            if (filterCount > 0) {
                                Badge(Modifier.clearAndSetSemantics {}) { Text(filterCount.toString()) }
                            }
                        }
                    ) {
                        ClearChainActionIconButton(
                            icon = Icons.Default.Tune,
                            contentDescription = if (filterCount > 0) {
                                pluralStringResource(R.plurals.cd_open_filters_active, filterCount, filterCount)
                            } else {
                                stringResource(R.string.cd_open_filters)
                            },
                            onClick = { viewModel.onEvent(InventoryEvent.ShowFilterSheet) }
                        )
                    }
                }

                FilterChipsRow(
                    tabs = listOf<Pair<InventoryStatus?, String>>(
                        null to stringResource(R.string.filter_all),
                        InventoryStatus.ACTIVE to stringResource(R.string.status_in_stock),
                        InventoryStatus.DISTRIBUTED to stringResource(R.string.status_distributed),
                        InventoryStatus.EXPIRED to stringResource(R.string.status_expired)
                    ),
                    selectedTab = state.selectedStatusTab,
                    onTabSelected = {
                        // Rows a chip shows may not be distributable, so a new chip starts without a selection.
                        if (state.isSelectionMode) viewModel.onEvent(InventoryEvent.DeselectAll)
                        viewModel.onEvent(InventoryEvent.StatusTabChanged(it))
                    }
                )

                if (listAreaState is ListAreaState.Content) {
                    ResultsCountAndSort(
                        count = state.filteredItems.size,
                        countLabel = R.plurals.n_items,
                        selectedSort = state.selectedSort,
                        onSortSelected = { viewModel.onEvent(InventoryEvent.SortOptionChanged(it)) },
                        sortOptions = state.availableSortOptions,
                        countText = if (state.isSelectionMode) {
                            pluralStringResource(R.plurals.n_items_selected, state.selectedCount, state.selectedCount)
                        } else {
                            null
                        },
                        leadingContent = if (state.isSelectionMode) {
                            {
                                SelectionCircleButton(
                                    checked = state.allSelected,
                                    onCheckedChange = {
                                        if (state.allSelected) {
                                            viewModel.onEvent(InventoryEvent.DeselectAll)
                                        } else {
                                            viewModel.onEvent(InventoryEvent.SelectAll)
                                        }
                                    },
                                    enabled = !state.isBulkOperating,
                                    name = stringResource(
                                        if (state.allSelected) R.string.cd_clear_selection else R.string.cd_select_all
                                    )
                                )
                            }
                        } else {
                            null
                        }
                    )
                }
            }

            ListArea(
                state = listAreaState,
                isRefreshing = state.isRefreshing,
                onRefresh = { viewModel.onEvent(InventoryEvent.RefreshInventory) },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                val sections = remember(state.filteredItems) { groupBySection(state.filteredItems) }
                LazyColumn(
                    contentPadding = ScreenPadding,
                    verticalArrangement = Arrangement.spacedBy(ListGap)
                ) {
                    sections.forEach { (section, sectionItems) ->
                        item(key = "section_${section.name}") {
                            ListSectionHeading(
                                icon = section.icon,
                                iconTint = section.tint,
                                label = stringResource(section.label),
                                count = sectionItems.size,
                                countLabel = R.plurals.n_items
                            )
                        }
                        items(sectionItems, key = { it.id }) { item ->
                            val inStock = item.status == InventoryStatus.ACTIVE
                            InventoryRow(
                                item = item,
                                onOpen = { onNavigateToItemDetail(item.id) },
                                onSelect = if (inStock) {
                                    {
                                        // Only stock still held can be distributed in bulk, so selecting moves to
                                        // In stock.
                                        if (state.selectedStatusTab != InventoryStatus.ACTIVE) {
                                            viewModel.onEvent(InventoryEvent.StatusTabChanged(InventoryStatus.ACTIVE))
                                        }
                                        viewModel.onEvent(InventoryEvent.ToggleItemSelection(item.id))
                                    }
                                } else {
                                    null
                                },
                                onDistribute = if (inStock && !state.isSelectionMode) {
                                    { confirmingItemId = item.id }
                                } else {
                                    null
                                },
                                selected = if (state.isSelectionMode) item.id in state.selectedIds else null,
                                onToggleSelected = { viewModel.onEvent(InventoryEvent.ToggleItemSelection(item.id)) }
                            )
                        }
                    }
                }
            }
        }
    }
}

// ── Empty chips and confirmation ─────────────────────────────────────────────

/** What an empty chip says when nothing but the chip narrows the list. */
@Composable
private fun emptyChipState(status: InventoryStatus, onBrowseFood: () -> Unit): ListAreaState.Empty = when (status) {
    InventoryStatus.ACTIVE -> ListAreaState.Empty(
        icon = Icons.Default.Inventory2,
        title = stringResource(R.string.empty_nothing_in_stock),
        subtitle = stringResource(R.string.empty_nothing_in_stock_subtitle),
        actionLabel = stringResource(R.string.empty_action_browse_food),
        onAction = onBrowseFood
    )
    InventoryStatus.DISTRIBUTED -> ListAreaState.Empty(
        icon = Icons.Default.VolunteerActivism,
        title = stringResource(R.string.empty_nothing_distributed)
    )
    InventoryStatus.EXPIRED -> ListAreaState.Empty(
        icon = Icons.Default.EventBusy,
        title = stringResource(R.string.empty_nothing_expired)
    )
}

/**
 * Asks before marking [productName] distributed, which the server can't undo. [running] keeps it open with its
 * spinner while the call is in flight.
 */
@Composable
internal fun DistributeConfirmDialog(
    productName: String,
    running: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    ConfirmDialog(
        onDismiss = onDismiss,
        icon = Icons.Default.VolunteerActivism,
        title = stringResource(R.string.distribute_confirm_title, productName),
        message = stringResource(R.string.distribute_confirm_message),
        confirmLabel = stringResource(R.string.action_mark_distributed),
        confirmIcon = Icons.Default.VolunteerActivism,
        confirmLoading = running,
        dismissEnabled = !running,
        onConfirm = onConfirm
    )
}

// ── Advanced filter sheet ────────────────────────────────────────────────────

/** Category and expires-by filters; the button says how many items they leave and closes the sheet. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun InventoryFilterSheet(
    state: InventoryState,
    onEvent: (InventoryEvent) -> Unit,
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
                        onClick = { onEvent(InventoryEvent.ClearAdvancedFilters) }
                    )
                }
            }

            FilterSection(title = stringResource(R.string.filter_category)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(ListGap),
                    verticalArrangement = Arrangement.spacedBy(ListGap)
                ) {
                    FilterChip(
                        selected = state.selectedCategory == null,
                        onClick = { onEvent(InventoryEvent.CategoryFilterChanged(null)) },
                        label = {
                            Text(stringResource(R.string.filter_all), style = MaterialTheme.typography.labelSmall)
                        }
                    )
                    FoodCategory.entries.forEach { category ->
                        FilterChip(
                            selected = state.selectedCategory == category.name,
                            onClick = {
                                onEvent(
                                    InventoryEvent.CategoryFilterChanged(
                                        if (state.selectedCategory == category.name) null else category.name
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

            ExpiresByFilterSection(
                expiresBy = state.filterExpiresBy,
                onExpiresByChanged = { onEvent(InventoryEvent.FilterExpiresByChanged(it)) }
            )

            val shownCount = state.filteredItems.size
            ClearChainButton(
                text = pluralStringResource(R.plurals.filters_show_items, shownCount, shownCount),
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
