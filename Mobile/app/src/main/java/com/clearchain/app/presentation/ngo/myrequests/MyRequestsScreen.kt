package com.clearchain.app.presentation.ngo.myrequests

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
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
import com.clearchain.app.ui.theme.CardPadding
import com.clearchain.app.ui.theme.ListGap
import com.clearchain.app.ui.theme.ScreenHPadding
import com.clearchain.app.ui.theme.ScreenPadding
import com.clearchain.app.ui.theme.ScreenVPadding
import com.clearchain.app.util.UiEvent

/** Uploads a confirm-pickup photo may be retried before the banner stops offering Retry. */
private const val MAX_UPLOAD_ATTEMPTS = 3

/**
 * The NGO's Requests tab: its pickup requests grouped by whose turn it is (ready to pick up, waiting for the grocery,
 * finished), with search, status chips, a sort and a filter sheet. Cancel request and Confirm pickup work from the
 * cards; a failed proof-photo upload shows a banner that says why and offers a retry.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyRequestsScreen(
    onNavigateToRequestDetail: (String) -> Unit = {},
    onNavigateToRoute: (String) -> Unit = {},
    onBrowseFood: () -> Unit = {},
    viewModel: MyRequestsViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    BlockBackWhile(state.pendingActions.isNotEmpty() || state.isUploading)
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    var showChecklistForId by remember { mutableStateOf<String?>(null) }
    var showPhotoPickerForId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        viewModel.uiEvent.collect { event ->
            when (event) {
                is UiEvent.ShowSnackbar -> launchSnackbar(snackbarHostState, event.message)
                is UiEvent.Navigate -> onNavigateToRoute(event.route)
                is UiEvent.ShareFile -> {
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = event.mimeType
                        putExtra(Intent.EXTRA_STREAM, event.uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(intent, event.title))
                }
                else -> {}
            }
        }
    }

    if (state.showFilterSheet) {
        MyRequestsFilterSheet(
            state = state,
            onEvent = viewModel::onEvent,
            onDismiss = { viewModel.onEvent(MyRequestsEvent.HideFilterSheet) }
        )
    }

    Scaffold(
        snackbarHost = { ClearChainSnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        val paneName = stringResource(R.string.nav_requests)
        Column(modifier = Modifier.fillMaxSize().padding(padding).semantics { paneTitle = paneName }) {
            AnimatedVisibility(
                visible = state.uploadError != null,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                UploadErrorBanner(
                    message = state.uploadError.orEmpty(),
                    canRetry = state.uploadAttempts < MAX_UPLOAD_ATTEMPTS,
                    isUploading = state.isUploading,
                    onClose = { viewModel.onEvent(MyRequestsEvent.DismissUploadError) },
                    onRetry = { viewModel.onEvent(MyRequestsEvent.RetryFailedUpload) }
                )
            }

            val listAreaState = when {
                state.isLoading && state.allRequests.isEmpty() -> ListAreaState.Loading
                state.error != null && state.allRequests.isEmpty() -> ListAreaState.Error(
                    title = stringResource(R.string.error_generic),
                    message = state.error,
                    onRetry = { viewModel.onEvent(MyRequestsEvent.LoadRequests) }
                )
                state.filteredRequests.isEmpty() -> if (state.allRequests.isEmpty()) {
                    ListAreaState.Empty(
                        icon = Icons.Default.Inbox,
                        title = stringResource(R.string.empty_no_pickup_requests),
                        subtitle = stringResource(R.string.empty_requests_ngo_subtitle),
                        actionLabel = stringResource(R.string.empty_action_browse_food),
                        onAction = onBrowseFood
                    )
                } else {
                    ListAreaState.Empty(
                        icon = Icons.Default.FilterAlt,
                        title = stringResource(R.string.empty_no_requests_filter),
                        subtitle = stringResource(R.string.empty_try_filters)
                    )
                }
                else -> ListAreaState.Content
            }

            ListScreenHeader {
                ListHeaderSearchRow(
                    query = state.searchQuery,
                    onQueryChange = { viewModel.onEvent(MyRequestsEvent.SearchQueryChanged(it)) },
                    placeholder = stringResource(R.string.hint_search_by_item_grocery)
                ) {
                    ClearChainActionIconButton(
                        icon = Icons.Default.FileDownload,
                        contentDescription = stringResource(R.string.export_csv),
                        onClick = { viewModel.onEvent(MyRequestsEvent.ExportCsv) }
                    )
                    RequestFilterButton(
                        activeCount = state.activeFilterCount,
                        onClick = { viewModel.onEvent(MyRequestsEvent.ShowFilterSheet) }
                    )
                }

                FilterChipsRow(
                    filters = state.availableStatusFilters,
                    selectedFilter = state.selectedStatus,
                    onFilterSelected = { viewModel.onEvent(MyRequestsEvent.StatusFilterChanged(it)) }
                )

                if (listAreaState is ListAreaState.Content) {
                    ResultsCountAndSort(
                        count = state.filteredRequests.size,
                        countLabel = R.plurals.n_requests,
                        selectedSort = state.selectedSort,
                        onSortSelected = { viewModel.onEvent(MyRequestsEvent.SortOptionChanged(it)) },
                        sortOptions = state.availableSortOptions
                    )
                }
            }

            ListArea(
                state = listAreaState,
                isRefreshing = state.isRefreshing,
                onRefresh = { viewModel.onEvent(MyRequestsEvent.RefreshRequests) },
                modifier = Modifier.fillMaxWidth().weight(1f)
            ) {
                LazyColumn(
                    contentPadding = ScreenPadding,
                    verticalArrangement = Arrangement.spacedBy(ListGap)
                ) {
                    requestSectionItems(state.filteredRequests, OrganizationType.NGO) { request ->
                        RequestCard(
                            request = request,
                            viewer = OrganizationType.NGO,
                            onOpen = { onNavigateToRequestDetail(request.id) },
                            onCancel = { viewModel.onEvent(MyRequestsEvent.CancelRequest(request.id)) },
                            onConfirmPickup = { showChecklistForId = request.id },
                            pendingAction = state.pendingActions[request.id]
                        )
                    }
                }
            }
        }
    }

    // Step 1 - Checklist verification
    showChecklistForId?.let { requestId ->
        PickupChecklistDialog(
            onDismiss = { showChecklistForId = null },
            onNext = {
                showChecklistForId = null
                showPhotoPickerForId = requestId
            }
        )
    }

    // Steps 2 & 3 - Photo source + preview
    DismissWhenFinished(state.isUploading) { showPhotoPickerForId = null }
    showPhotoPickerForId?.let { requestId ->
        PhotoPickerDialog(
            onPhotoSelected = { uri ->
                viewModel.onEvent(MyRequestsEvent.ConfirmPickupWithPhoto(requestId, uri))
            },
            confirmLoading = state.isUploading,
            onDismiss = { showPhotoPickerForId = null },
            title = stringResource(R.string.label_add_photo_proof),
            message = stringResource(R.string.msg_choose_photo_source),
            previewMessage = stringResource(R.string.msg_submit_photo_proof)
        )
    }
}

/**
 * Why a proof-photo upload failed (with the attempt count the ViewModel adds), and the ways out: Close, and Retry
 * while attempts remain. The buttons wrap below the text when they don't fit beside each other.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UploadErrorBanner(
    message: String,
    canRetry: Boolean,
    isUploading: Boolean,
    onClose: () -> Unit,
    onRetry: () -> Unit
) {
    ClearChainCard(
        modifier = Modifier.padding(horizontal = ScreenHPadding, vertical = ScreenVPadding),
        containerColor = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer
    ) {
        Column(
            modifier = Modifier.padding(CardPadding),
            verticalArrangement = Arrangement.spacedBy(ListGap)
        ) {
            Text(message, style = MaterialTheme.typography.bodySmall)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(ListGap, Alignment.End),
                verticalArrangement = Arrangement.spacedBy(ListGap)
            ) {
                ClearChainOutlinedButton(
                    text = stringResource(R.string.close),
                    onClick = onClose,
                    enabled = !isUploading
                )
                if (canRetry) {
                    ClearChainButton(
                        text = stringResource(R.string.retry),
                        onClick = onRetry,
                        fillMaxWidth = false,
                        loading = isUploading,
                        icon = Icons.Default.Refresh
                    )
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

// ── Advanced filter bottom sheet ─────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun MyRequestsFilterSheet(
    state: MyRequestsState,
    onEvent: (MyRequestsEvent) -> Unit,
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
                        onClick = { onEvent(MyRequestsEvent.ClearAdvancedFilters) }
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
                        onClick = { onEvent(MyRequestsEvent.FilterCategoryChanged(null)) },
                        label = { Text(stringResource(R.string.filter_all), style = MaterialTheme.typography.labelSmall) }
                    )
                    FoodCategory.entries.forEach { category ->
                        FilterChip(
                            selected = state.filterCategory == category.name,
                            onClick = {
                                onEvent(
                                    MyRequestsEvent.FilterCategoryChanged(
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
                    onDateChanged = { onEvent(MyRequestsEvent.FilterPickupDateChanged(it)) }
                )
            }

            ExpiresByFilterSection(
                expiresBy = state.filterExpiresBy,
                onExpiresByChanged = { onEvent(MyRequestsEvent.FilterExpiresByChanged(it)) }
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
