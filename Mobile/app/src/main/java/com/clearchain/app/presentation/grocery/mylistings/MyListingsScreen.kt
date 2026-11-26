package com.clearchain.app.presentation.grocery.mylistings

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.navigation.NavController
import com.clearchain.app.R
import com.clearchain.app.domain.model.FoodCategory
import com.clearchain.app.domain.model.Listing
import com.clearchain.app.domain.model.ListingStatus
import com.clearchain.app.presentation.components.*
import com.clearchain.app.presentation.navigation.Screen
import com.clearchain.app.presentation.navigation.navigateToTab
import com.clearchain.app.ui.theme.DetailIconSize
import com.clearchain.app.ui.theme.ExpiryColors
import com.clearchain.app.ui.theme.IconGap
import com.clearchain.app.ui.theme.ListGap
import com.clearchain.app.ui.theme.ScreenPadding
import com.clearchain.app.ui.theme.StatusColors
import com.clearchain.app.util.UiEvent

/**
 * Set to true on My listings' back-stack entry after a listing is posted: the screen then shows every listing, with
 * no search or filters, so the new one is in view.
 */
const val SHOW_NEW_LISTING_KEY = "show_new_listing"

/** The chips on which listings can be selected for a bulk action. */
private val BulkTabs = setOf(MyListingsTab.AVAILABLE, MyListingsTab.ARCHIVED, MyListingsTab.EXPIRED)

/**
 * The grocery's own listings, grouped by what needs attention: expiring soon first, then reserved, then the rest.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyListingsScreen(
    navController: NavController,
    resultHandle: SavedStateHandle,
    viewModel: MyListingsViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    // The bulk action waiting for its dialog, with the count it was asked for.
    var pendingBulk by remember { mutableStateOf<PendingBulk?>(null) }

    LaunchedEffect(Unit) {
        viewModel.uiEvent.collect { event ->
            when (event) {
                is UiEvent.ShowSnackbar -> launchSnackbar(snackbarHostState, event.message)
                else -> Unit
            }
        }
    }

    // After a post: everything, unfiltered, so the new listing is in view.
    LaunchedEffect(resultHandle) {
        resultHandle.getStateFlow(SHOW_NEW_LISTING_KEY, false).collect { show ->
            if (show) {
                viewModel.onEvent(MyListingsEvent.TabChanged(MyListingsTab.ALL))
                viewModel.onEvent(MyListingsEvent.ClearAdvancedFilters)
                viewModel.onEvent(MyListingsEvent.SearchQueryChanged(""))
                resultHandle[SHOW_NEW_LISTING_KEY] = false
            }
        }
    }

    if (state.showFilterSheet) {
        MyListingsFilterSheet(
            state = state,
            onEvent = viewModel::onEvent,
            onDismiss = { viewModel.onEvent(MyListingsEvent.HideFilterSheet) }
        )
    }

    pendingBulk?.let { pending ->
        val running = state.bulkOperation == pending.operation
        DismissWhenFinished(running) { pendingBulk = null }
        BulkConfirmDialog(
            pending = pending,
            running = running,
            onConfirm = {
                viewModel.onEvent(
                    when (pending.operation) {
                        MyListingsBulkOperation.DELETE -> MyListingsEvent.BulkDelete
                        MyListingsBulkOperation.ARCHIVE -> MyListingsEvent.BulkArchive
                        MyListingsBulkOperation.RESTORE -> MyListingsEvent.BulkRestore
                    }
                )
            },
            onDismiss = { pendingBulk = null }
        )
    }

    BackHandler(state.isSelectionMode) { viewModel.onEvent(MyListingsEvent.ToggleSelectionMode) }
    BlockBackWhile(state.isBulkOperating)

    val openCreate = { navController.navigateToTab(Screen.CreateListing.route) }
    val showAll = { viewModel.onEvent(MyListingsEvent.TabChanged(MyListingsTab.ALL)) }

    Scaffold(
        contentWindowInsets = KeyboardOrNavigationBar,
        snackbarHost = { ClearChainSnackbarHost(snackbarHostState) },
        bottomBar = {
            AnimatedVisibility(
                visible = state.isSelectionMode && state.selectedCount > 0 && state.activeTab in BulkTabs,
                enter = slideInVertically { it },
                exit = slideOutVertically { it }
            ) {
                BulkActionBar(
                    tab = state.activeTab,
                    enabled = !state.isBulkOperating,
                    onAsk = { operation -> pendingBulk = PendingBulk(operation, state.selectedCount) }
                )
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        val paneName = stringResource(R.string.nav_listings)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .semantics { paneTitle = paneName }
        ) {
            val searchingOrFiltered = state.searchQuery.isNotBlank() || state.activeFilterCount > 0
            val listAreaState = when {
                state.isLoading && state.allListings.isEmpty() -> ListAreaState.Loading
                state.error != null && state.allListings.isEmpty() -> ListAreaState.Error(
                    title = stringResource(R.string.error_generic),
                    message = state.error,
                    onRetry = { viewModel.onEvent(MyListingsEvent.LoadListings) }
                )
                state.allListings.isEmpty() -> ListAreaState.Empty(
                    icon = Icons.Default.PostAdd,
                    title = stringResource(R.string.empty_no_listings),
                    subtitle = stringResource(R.string.empty_no_listings_subtitle),
                    actionLabel = stringResource(R.string.btn_create_listing),
                    onAction = openCreate
                )
                state.filteredListings.isEmpty() && searchingOrFiltered -> ListAreaState.Empty(
                    icon = Icons.Default.FilterAlt,
                    title = stringResource(R.string.empty_no_listings_filter),
                    subtitle = stringResource(R.string.empty_try_filters),
                    actionLabel = stringResource(R.string.action_clear_search_filters),
                    onAction = {
                        viewModel.onEvent(MyListingsEvent.ClearAdvancedFilters)
                        viewModel.onEvent(MyListingsEvent.SearchQueryChanged(""))
                    }
                )
                state.filteredListings.isEmpty() -> emptyChipState(state.activeTab, openCreate, showAll)
                else -> ListAreaState.Content
            }

            ListScreenHeader {
                ListHeaderSearchRow(
                    query = state.searchQuery,
                    onQueryChange = { viewModel.onEvent(MyListingsEvent.SearchQueryChanged(it)) },
                    placeholder = stringResource(R.string.search_listings_placeholder)
                ) {
                    ClearChainActionIconButton(
                        icon = Icons.Default.FileDownload,
                        contentDescription = stringResource(R.string.export_csv),
                        onClick = { viewModel.onEvent(MyListingsEvent.ExportCsv) }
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
                            onClick = { viewModel.onEvent(MyListingsEvent.ShowFilterSheet) }
                        )
                    }
                }

                FilterChipsRow(
                    tabs = listOf(
                        MyListingsTab.ALL to stringResource(R.string.filter_all),
                        MyListingsTab.AVAILABLE to stringResource(R.string.tab_available),
                        MyListingsTab.ARCHIVED to stringResource(R.string.tab_archived),
                        MyListingsTab.RESERVED to stringResource(R.string.status_reserved),
                        MyListingsTab.EXPIRED to stringResource(R.string.status_expired)
                    ),
                    selectedTab = state.activeTab,
                    onTabSelected = { viewModel.onEvent(MyListingsEvent.TabChanged(it)) }
                )

                if (listAreaState is ListAreaState.Content) {
                    ResultsCountAndSort(
                        count = state.filteredListings.size,
                        countLabel = R.plurals.n_listings,
                        selectedSort = state.selectedSort,
                        onSortSelected = { viewModel.onEvent(MyListingsEvent.SortOptionChanged(it)) },
                        sortOptions = state.availableSortOptions,
                        countText = if (state.isSelectionMode) {
                            pluralStringResource(R.plurals.n_listings_selected, state.selectedCount, state.selectedCount)
                        } else {
                            null
                        },
                        leadingContent = if (state.isSelectionMode) {
                            {
                                SelectionCircleButton(
                                    checked = state.allSelected,
                                    onCheckedChange = {
                                        if (state.allSelected) {
                                            viewModel.onEvent(MyListingsEvent.DeselectAll)
                                        } else {
                                            viewModel.onEvent(MyListingsEvent.SelectAll)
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
                onRefresh = { viewModel.onEvent(MyListingsEvent.RefreshListings) },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                val sections = remember(state.filteredListings) { groupBySection(state.filteredListings) }
                LazyColumn(
                    contentPadding = ScreenPadding,
                    verticalArrangement = Arrangement.spacedBy(ListGap)
                ) {
                    sections.forEach { (section, listings) ->
                        item(key = "section_${section.name}") {
                            SectionHeading(
                                section = section,
                                count = listings.size,
                                onViewRequests = if (section == ListingSection.RESERVED) {
                                    { navController.navigateToTab(Screen.PickupRequests.route) }
                                } else {
                                    null
                                }
                            )
                        }
                        items(listings, key = { it.id }) { listing ->
                            ListingRow(
                                listing = listing,
                                onOpen = { navController.navigate(Screen.ListingDetail.createRoute(listing.id)) },
                                onSelect = bulkTabFor(listing.status)?.let { tab ->
                                    {
                                        // Bulk actions work per chip, so a long-press on All moves to the row's chip.
                                        if (state.activeTab != tab) {
                                            viewModel.onEvent(MyListingsEvent.TabChanged(tab))
                                        }
                                        viewModel.onEvent(MyListingsEvent.ToggleItemSelection(listing.id))
                                    }
                                },
                                onEdit = if (listing.status == ListingStatus.AVAILABLE) {
                                    { navController.navigate(Screen.EditListing.createRoute(listing.id)) }
                                } else {
                                    null
                                },
                                selected = if (state.isSelectionMode) listing.id in state.selectedIds else null,
                                onToggleSelected = {
                                    viewModel.onEvent(MyListingsEvent.ToggleItemSelection(listing.id))
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

// ── Selection ────────────────────────────────────────────────────────────────

/** The chip on which a listing in [status] can be selected for a bulk action, or null when it can't be. */
private fun bulkTabFor(status: ListingStatus): MyListingsTab? = when (status) {
    ListingStatus.AVAILABLE -> MyListingsTab.AVAILABLE
    ListingStatus.ARCHIVED -> MyListingsTab.ARCHIVED
    ListingStatus.EXPIRED -> MyListingsTab.EXPIRED
    ListingStatus.RESERVED, ListingStatus.COMPLETED -> null
}

/** A bulk action the user asked for, waiting for its dialog, and how many listings it was asked for. */
private data class PendingBulk(val operation: MyListingsBulkOperation, val count: Int)

/** The selected listings' actions on [tab]: archive or restore beside delete, or delete alone. */
@Composable
private fun BulkActionBar(tab: MyListingsTab, enabled: Boolean, onAsk: (MyListingsBulkOperation) -> Unit) {
    BottomActionBar {
        EqualOrStackedRow(modifier = Modifier.fillMaxWidth()) {
            when (tab) {
                MyListingsTab.AVAILABLE -> ClearChainOutlinedButton(
                    text = stringResource(R.string.action_archive),
                    onClick = { onAsk(MyListingsBulkOperation.ARCHIVE) },
                    enabled = enabled,
                    icon = Icons.Default.Archive,
                    fillMaxWidth = true
                )
                MyListingsTab.ARCHIVED -> ClearChainOutlinedButton(
                    text = stringResource(R.string.action_restore),
                    onClick = { onAsk(MyListingsBulkOperation.RESTORE) },
                    enabled = enabled,
                    icon = Icons.Default.Unarchive,
                    fillMaxWidth = true
                )
                else -> Unit
            }
            ClearChainButton(
                text = stringResource(R.string.delete),
                onClick = { onAsk(MyListingsBulkOperation.DELETE) },
                enabled = enabled,
                containerColor = MaterialTheme.colorScheme.error,
                contentColor = MaterialTheme.colorScheme.onError,
                icon = Icons.Default.Delete
            )
        }
    }
}

/** Asks before a bulk action, naming how many listings it touches, and spins while it runs. */
@Composable
private fun BulkConfirmDialog(pending: PendingBulk, running: Boolean, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val count = pending.count
    when (pending.operation) {
        MyListingsBulkOperation.DELETE -> ConfirmDialog(
            icon = Icons.Default.DeleteForever,
            title = pluralStringResource(R.plurals.bulk_delete_title, count, count),
            message = stringResource(R.string.msg_cannot_undo),
            confirmLabel = stringResource(R.string.delete),
            isDestructive = true,
            confirmLoading = running,
            onConfirm = onConfirm,
            onDismiss = onDismiss
        )
        MyListingsBulkOperation.ARCHIVE -> ConfirmDialog(
            icon = Icons.Default.Archive,
            title = pluralStringResource(R.plurals.bulk_archive_title, count, count),
            message = stringResource(R.string.bulk_archive_message),
            confirmLabel = stringResource(R.string.action_archive),
            confirmLoading = running,
            onConfirm = onConfirm,
            onDismiss = onDismiss
        )
        MyListingsBulkOperation.RESTORE -> ConfirmDialog(
            icon = Icons.Default.Unarchive,
            title = pluralStringResource(R.plurals.bulk_restore_title, count, count),
            message = stringResource(R.string.bulk_restore_message),
            confirmLabel = stringResource(R.string.action_restore),
            confirmLoading = running,
            onConfirm = onConfirm,
            onDismiss = onDismiss
        )
    }
}

// ── Sections ─────────────────────────────────────────────────────────────────

/** My listings' groups, in the order they're shown, each with its heading's label and icon. */
private enum class ListingSection(@StringRes val label: Int, val icon: ImageVector, val tint: Color) {
    EXPIRING_SOON(R.string.listing_expiring_soon, Icons.Default.Schedule, ExpiryColors.Soon),
    RESERVED(R.string.status_reserved, Icons.Default.Lock, StatusColors.Reserved),
    AVAILABLE(R.string.status_available, Icons.Default.CheckCircle, StatusColors.Available),
    EXPIRED(R.string.status_expired, Icons.Default.Warning, StatusColors.Expired),
    ARCHIVED(R.string.status_archived, Icons.Default.Archive, StatusColors.Expired),
    COMPLETED(R.string.status_completed, Icons.Default.Done, StatusColors.Completed)
}

/** Days within which an available listing counts as expiring soon, as the photo strip and expiry colour do. */
private const val EXPIRING_SOON_DAYS = 3L

/**
 * An available listing within three days of its date, or already past it (the nightly job hasn't caught it yet), is
 * expiring soon. An unreadable date isn't.
 */
private fun Listing.section(): ListingSection = when (status) {
    ListingStatus.AVAILABLE ->
        if (daysUntil(expiryDate) <= EXPIRING_SOON_DAYS) ListingSection.EXPIRING_SOON else ListingSection.AVAILABLE
    ListingStatus.RESERVED -> ListingSection.RESERVED
    ListingStatus.EXPIRED -> ListingSection.EXPIRED
    ListingStatus.ARCHIVED -> ListingSection.ARCHIVED
    ListingStatus.COMPLETED -> ListingSection.COMPLETED
}

/** [listings] grouped by section, sections in order, each keeping the listings' order. */
private fun groupBySection(listings: List<Listing>): List<Pair<ListingSection, List<Listing>>> {
    val grouped = listings.groupBy { it.section() }
    return ListingSection.entries.mapNotNull { section -> grouped[section]?.let { section to it } }
}

/** A section's heading: its icon, name and count, read as one heading; Reserved's leads on to Requests. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SectionHeading(section: ListingSection, count: Int, onViewRequests: (() -> Unit)?) {
    val label = stringResource(section.label)
    val name = "$label, ${pluralStringResource(R.plurals.n_listings, count, count)}"
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.clearAndSetSemantics {
                heading()
                contentDescription = name
            },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(IconGap)
        ) {
            Icon(section.icon, contentDescription = null, modifier = Modifier.size(DetailIconSize), tint = section.tint)
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (onViewRequests != null) {
            TextButton(onClick = onViewRequests) {
                Text(
                    text = stringResource(R.string.action_view_requests),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

/** What an empty chip says, with nothing searched or filtered, and its one way out. */
@Composable
private fun emptyChipState(tab: MyListingsTab, onCreate: () -> Unit, onShowAll: () -> Unit): ListAreaState.Empty {
    val createLabel = stringResource(R.string.btn_create_listing)
    val showAllLabel = stringResource(R.string.action_show_all_listings)
    return when (tab) {
        MyListingsTab.ALL, MyListingsTab.AVAILABLE -> ListAreaState.Empty(
            icon = Icons.Default.Inventory2,
            title = stringResource(R.string.empty_no_available_listings),
            actionLabel = createLabel,
            onAction = onCreate
        )
        MyListingsTab.RESERVED -> ListAreaState.Empty(
            icon = Icons.Default.Lock,
            title = stringResource(R.string.empty_no_reserved_listings),
            actionLabel = showAllLabel,
            onAction = onShowAll
        )
        MyListingsTab.EXPIRED -> ListAreaState.Empty(
            icon = Icons.Default.EventBusy,
            title = stringResource(R.string.empty_no_expired_listings),
            actionLabel = showAllLabel,
            onAction = onShowAll
        )
        MyListingsTab.ARCHIVED -> ListAreaState.Empty(
            icon = Icons.Default.Archive,
            title = stringResource(R.string.empty_no_archived_listings),
            actionLabel = showAllLabel,
            onAction = onShowAll
        )
    }
}

// ── Filter sheet ─────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun MyListingsFilterSheet(
    state: MyListingsState,
    onEvent: (MyListingsEvent) -> Unit,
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
                        onClick = { onEvent(MyListingsEvent.ClearAdvancedFilters) }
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
                        onClick = { onEvent(MyListingsEvent.CategoryFilterChanged(null)) },
                        label = { Text(stringResource(R.string.filter_all), style = MaterialTheme.typography.labelSmall) }
                    )
                    FoodCategory.entries.forEach { category ->
                        FilterChip(
                            selected = state.selectedCategory == category.name,
                            onClick = {
                                onEvent(
                                    MyListingsEvent.CategoryFilterChanged(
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
                onExpiresByChanged = { onEvent(MyListingsEvent.FilterExpiresByChanged(it)) }
            )

            val shownCount = state.filteredListings.size
            ClearChainButton(
                text = pluralStringResource(R.plurals.filters_show_listings, shownCount, shownCount),
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
