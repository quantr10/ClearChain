package com.clearchain.app.presentation.publicprofile

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.*
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.clearchain.app.R
import com.clearchain.app.data.remote.api.ListingApi
import com.clearchain.app.data.remote.api.OrganizationApi
import com.clearchain.app.data.remote.api.PublicProfileData
import com.clearchain.app.data.remote.dto.toDomain
import com.clearchain.app.domain.model.Listing
import com.clearchain.app.presentation.components.*
import com.clearchain.app.ui.theme.ListGap
import com.clearchain.app.ui.theme.ScreenHPadding
import com.clearchain.app.ui.theme.ScreenPadding
import com.clearchain.app.ui.theme.SimilarCardWidth
import com.clearchain.app.util.UiEvent
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

// ── State ────────────────────────────────────────────────────────────────────

data class PublicProfileState(
    val profile: PublicProfileData? = null,
    val moreFromStore: List<Listing> = emptyList(),
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val error: String? = null
)

// ── ViewModel ────────────────────────────────────────────────────────────────

@HiltViewModel
class PublicProfileViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    savedStateHandle: SavedStateHandle,
    private val organizationApi: OrganizationApi,
    private val listingApi: ListingApi
) : ViewModel() {

    private val orgId: String = savedStateHandle["orgId"] ?: ""

    private val _state = MutableStateFlow(PublicProfileState())
    val state: StateFlow<PublicProfileState> = _state.asStateFlow()

    private val _uiEvent = Channel<UiEvent>()
    val uiEvent = _uiEvent.receiveAsFlow()

    init {
        load()
    }

    fun refresh() {
        viewModelScope.launch {
            _state.update { it.copy(isRefreshing = true) }
            // Awaited, so the pull-to-refresh spinner stays until the profile is back.
            fetch()
            _state.update { it.copy(isRefreshing = false) }
        }
    }

    private fun load() {
        viewModelScope.launch { fetch() }
    }

    private suspend fun fetch(): Boolean {
        // Only a cold start blanks the page; a refresh keeps the profile on screen.
        _state.update { it.copy(isLoading = it.profile == null, error = null) }
        return try {
            val response = organizationApi.getPublicProfile(orgId)
            _state.update { it.copy(profile = response.data, isLoading = false) }
            if (response.data.type.equals("grocery", ignoreCase = true)) {
                loadMoreFromStore(response.data.id)
            }
            true
        } catch (e: Exception) {
            val msg = e.message ?: context.getString(R.string.error_failed_load_profile)
            if (_state.value.profile == null) {
                _state.update { it.copy(error = msg, isLoading = false) }
            } else {
                _state.update { it.copy(isLoading = false) }
                _uiEvent.send(UiEvent.ShowSnackbar(msg))
            }
            false
        }
    }

    private fun loadMoreFromStore(groceryId: String) {
        viewModelScope.launch {
            runCatching {
                listingApi.getAllListings(status = "open", groceryId = groceryId, pageSize = 6)
                    .data
                    .map { it.toDomain() }
            }.onSuccess { listings ->
                _state.update { it.copy(moreFromStore = listings) }
            }
        }
    }
}

// ── Screen ───────────────────────────────────────────────────────────────────

/**
 * Another organization's page, as the shared organization page draws it for a visitor (blanks left out, Impact
 * shown), then a grocery's other open listings.
 */
@Composable
fun PublicProfileScreen(
    onNavigateBack: () -> Unit,
    onNavigateToListingDetail: (String) -> Unit = {},
    viewModel: PublicProfileViewModel = hiltViewModel()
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
                title = stringResource(R.string.title_organization_profile),
                onBack = onNavigateBack,
                modifier = Modifier.padding(horizontal = ScreenHPadding)
            )
            Box(Modifier.weight(1f).fillMaxWidth()) {
                val profile = state.profile
                when {
                    state.isLoading && profile == null ->
                        LoadingState(Modifier.fillMaxSize())

                    profile == null ->
                        EmptyState(
                            icon = Icons.Default.ErrorOutline,
                            title = stringResource(R.string.error_generic),
                            subtitle = state.error,
                            actionLabel = stringResource(R.string.retry),
                            onAction = { viewModel.refresh() }
                        )

                    else -> HapticPullToRefreshBox(
                        isRefreshing = state.isRefreshing,
                        onRefresh = viewModel::refresh
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(ScreenPadding),
                            verticalArrangement = Arrangement.spacedBy(ListGap)
                        ) {
                            OrganizationProfileSections(info = profile.toProfileInfo(), isOwner = false)

                            if (profile.type.equals("grocery", ignoreCase = true) &&
                                state.moreFromStore.isNotEmpty()
                            ) {
                                SectionCard(stringResource(R.string.label_more_from_store)) {
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(ListGap)) {
                                        items(state.moreFromStore, key = { it.id }) { listing ->
                                            ListingCard(
                                                listing = listing,
                                                onClick = { onNavigateToListingDetail(listing.id) },
                                                modifier = Modifier.width(SimilarCardWidth)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
