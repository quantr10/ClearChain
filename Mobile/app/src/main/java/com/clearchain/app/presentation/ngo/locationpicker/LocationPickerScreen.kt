package com.clearchain.app.presentation.ngo.locationpicker

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.location.Geocoder
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.min
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.clearchain.app.R
import com.clearchain.app.data.local.LocationPreferenceStore
import com.clearchain.app.domain.model.LocationPreference
import com.clearchain.app.domain.usecase.auth.GetCurrentUserUseCase
import com.clearchain.app.presentation.components.*
import com.clearchain.app.ui.theme.ButtonShape
import com.clearchain.app.ui.theme.CardPadding
import com.clearchain.app.ui.theme.ControlHeight
import com.clearchain.app.ui.theme.ControlIconSize
import com.clearchain.app.ui.theme.DetailIconSize
import com.clearchain.app.ui.theme.IconGap
import com.clearchain.app.ui.theme.LabelGap
import com.clearchain.app.ui.theme.ListGap
import com.clearchain.app.ui.theme.MapMinHeight
import com.clearchain.app.ui.theme.MapPinSize
import com.clearchain.app.ui.theme.MinTouchTarget
import com.clearchain.app.ui.theme.OverlayElevation
import com.clearchain.app.ui.theme.ScreenHPadding
import com.clearchain.app.ui.theme.ScreenPadding
import com.clearchain.app.util.UiEvent
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import com.google.android.gms.location.LocationServices
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.*
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.tasks.await

data class PlaceSuggestion(
    val name: String,
    val fullAddress: String,
    val latitude: Double,
    val longitude: Double
)

data class LocationPickerState(
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val displayName: String = "",
    val radiusKm: Int = 10,
    val searchQuery: String = "",
    val searchSuggestions: List<PlaceSuggestion> = emptyList(),
    val showSuggestions: Boolean = false,
    val isSearching: Boolean = false,
    val isLoadingGps: Boolean = false,
    val isSavingLocation: Boolean = false,
    val isReverseGeocoding: Boolean = false,
    val isInitializing: Boolean = true, // True until first position resolved
    val needsGpsAutoDetect: Boolean = false, // True if no saved/profile location
    val profileLat: Double? = null,
    val profileLng: Double? = null,
    val profileCity: String? = null,
    val hasProfileLocation: Boolean = false,
    val cameraMoveId: Int = 0
)

@HiltViewModel
class LocationPickerViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val locationPreferenceStore: LocationPreferenceStore,
    private val getCurrentUserUseCase: GetCurrentUserUseCase
) : ViewModel() {
    private val _state = MutableStateFlow(LocationPickerState())
    val state: StateFlow<LocationPickerState> = _state.asStateFlow()

    private val _uiEvent = Channel<UiEvent>()
    val uiEvent = _uiEvent.receiveAsFlow()
    private var searchJob: Job? = null

    init {
        viewModelScope.launch {
            // 1. Load profile location (for "Profile" button)
            val user = getCurrentUserUseCase().first()
            if (user != null && user.latitude != null && user.longitude != null) {
                _state.update {
                    it.copy(
                        profileLat = user.latitude,
                        profileLng = user.longitude,
                        profileCity = user.location.ifBlank { user.address },
                        hasProfileLocation = true
                    )
                }
            }

            // 2. Check saved preference
            val savedPref = locationPreferenceStore.locationPreference.first()

            when {
                // Priority 1: Saved preference exists → use it
                savedPref != null -> {
                    _state.update {
                        it.copy(
                            latitude = savedPref.latitude,
                            longitude = savedPref.longitude,
                            displayName = savedPref.displayName,
                            radiusKm = savedPref.radiusKm,
                            isInitializing = false,
                            cameraMoveId = it.cameraMoveId + 1
                        )
                    }
                }

                // Priority 2: Profile has location → use it as starting point
                user != null && user.latitude != null && user.longitude != null -> {
                    _state.update {
                        it.copy(
                            latitude = user.latitude,
                            longitude = user.longitude,
                            displayName = user.location.ifBlank { user.address },
                            isInitializing = false,
                            cameraMoveId = it.cameraMoveId + 1
                        )
                    }
                }

                // Priority 3: Nothing saved → need GPS auto-detect
                else -> {
                    _state.update {
                        it.copy(needsGpsAutoDetect = true)
                    }
                }
            }
        }
    }

    /**
     * Called from Screen once GPS permission is available and needsGpsAutoDetect is true.
     * Auto-detects current location for first-time users.
     */
    @SuppressLint("MissingPermission")
    fun autoDetectLocation(context: android.content.Context, geocoder: Geocoder) {
        if (!_state.value.needsGpsAutoDetect) return

        viewModelScope.launch {
            _state.update { it.copy(isLoadingGps = true, needsGpsAutoDetect = false) }
            try {
                val fusedClient = LocationServices.getFusedLocationProviderClient(context)
                val location = fusedClient.lastLocation.await()
                if (location != null) {
                    val name = reverseGeocodeSync(location.latitude, location.longitude, geocoder)
                    _state.update {
                        it.copy(
                            latitude = location.latitude,
                            longitude = location.longitude,
                            displayName = name,
                            isLoadingGps = false,
                            isInitializing = false,
                            cameraMoveId = it.cameraMoveId + 1
                        )
                    }
                } else {
                    // GPS failed → fallback to 0,0 with message
                    _state.update {
                        it.copy(
                            isLoadingGps = false,
                            isInitializing = false
                        )
                    }
                    _uiEvent.send(UiEvent.ShowSnackbar(context.getString(R.string.error_location_autodetect_failed)))
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isLoadingGps = false,
                        isInitializing = false
                    )
                }
                _uiEvent.send(UiEvent.ShowSnackbar(context.getString(R.string.error_location_autodetect_failed)))
            }
        }
    }

    fun onMapCenterChanged(latLng: LatLng, geocoder: Geocoder) {
        if (_state.value.isInitializing) return // Ignore until initialized
        _state.update { it.copy(latitude = latLng.latitude, longitude = latLng.longitude) }
        viewModelScope.launch {
            _state.update { it.copy(isReverseGeocoding = true) }
            val name = reverseGeocodeSync(latLng.latitude, latLng.longitude, geocoder)
            _state.update { it.copy(displayName = name, isReverseGeocoding = false) }
        }
    }

    fun onRadiusChanged(radius: Int) {
        _state.update { it.copy(radiusKm = radius) }
    }

    fun onSearchQueryChanged(query: String, geocoder: Geocoder) {
        _state.update { it.copy(searchQuery = query) }
        searchJob?.cancel()
        if (query.length >= 2) {
            searchJob = viewModelScope.launch {
                delay(350)
                _state.update { it.copy(isSearching = true) }
                try {
                    val results = withContext(Dispatchers.IO) {
                        @Suppress("DEPRECATION")
                        geocoder.getFromLocationName(query, 8)
                    }
                    val suggestions = results?.mapNotNull { addr ->
                        val line = addr.getAddressLine(0) ?: return@mapNotNull null
                        PlaceSuggestion(
                            addr.locality ?: addr.subAdminArea ?: addr.adminArea ?: line.split(",").first(),
                            line, addr.latitude, addr.longitude
                        )
                    }?.distinctBy { "%.4f,%.4f".format(it.latitude, it.longitude) } ?: emptyList()
                    _state.update { it.copy(searchSuggestions = suggestions, showSuggestions = suggestions.isNotEmpty(), isSearching = false) }
                } catch (_: Exception) {
                    _state.update { it.copy(isSearching = false, showSuggestions = false) }
                }
            }
        } else {
            _state.update { it.copy(searchSuggestions = emptyList(), showSuggestions = false) }
        }
    }

    fun onSuggestionSelected(s: PlaceSuggestion) {
        _state.update {
            it.copy(
                latitude = s.latitude,
                longitude = s.longitude,
                displayName = s.name,
                searchQuery = "",
                searchSuggestions = emptyList(),
                showSuggestions = false,
                cameraMoveId = it.cameraMoveId + 1
            )
        }
    }

    fun useProfileLocation() {
        val s = _state.value
        if (s.profileLat != null && s.profileLng != null) {
            _state.update {
                it.copy(
                    latitude = s.profileLat,
                    longitude = s.profileLng,
                    displayName = s.profileCity ?: "",
                    cameraMoveId = it.cameraMoveId + 1
                )
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun useCurrentLocation(ctx: android.content.Context, geocoder: Geocoder) {
        viewModelScope.launch {
            _state.update { it.copy(isLoadingGps = true) }
            try {
                val loc = LocationServices.getFusedLocationProviderClient(ctx).lastLocation.await()
                if (loc != null) {
                    val name = reverseGeocodeSync(loc.latitude, loc.longitude, geocoder)
                    _state.update {
                        it.copy(
                            latitude = loc.latitude,
                            longitude = loc.longitude,
                            displayName = name,
                            isLoadingGps = false,
                            cameraMoveId = it.cameraMoveId + 1
                        )
                    }
                } else {
                    _state.update { it.copy(isLoadingGps = false) }
                    _uiEvent.send(UiEvent.ShowSnackbar(context.getString(R.string.error_location_gps_unavailable)))
                }
            } catch (e: Exception) {
                _state.update { it.copy(isLoadingGps = false) }
                _uiEvent.send(UiEvent.ShowSnackbar(context.getString(R.string.error_location_gps_unavailable)))
            }
        }
    }

    fun saveAndFinish(onDone: () -> Unit) {
        val s = _state.value
        viewModelScope.launch {
            _state.update { it.copy(isSavingLocation = true) }
            try {
                locationPreferenceStore.save(LocationPreference(s.latitude, s.longitude, s.radiusKm, s.displayName.ifBlank { context.getString(R.string.label_selected_location) }))
                onDone()
            } catch (e: Exception) {
                _state.update { it.copy(isSavingLocation = false) }
                _uiEvent.send(UiEvent.ShowSnackbar(e.message ?: context.getString(R.string.error_save_location_failed)))
            }
        }
    }

    private suspend fun reverseGeocodeSync(lat: Double, lng: Double, geocoder: Geocoder): String = try {
        withContext(Dispatchers.IO) {
            @Suppress("DEPRECATION")
            geocoder.getFromLocation(lat, lng, 1)
        }
            ?.firstOrNull()?.let { it.locality ?: it.subAdminArea ?: it.adminArea ?: "" } ?: ""
    } catch (_: Exception) {
        ""
    }
}

// ── Screen ───────────────────────────────────────────────────────────────────

private const val MIN_RADIUS_KM = 1
private const val MAX_RADIUS_KM = 50

/** How long the camera takes to move to a spot chosen off the map. */
private const val CAMERA_MOVE_MS = 600

/** Where the camera starts when there's no spot to show: the whole US, where the organizations are. */
private val NoSpotCamera = CameraPosition.fromLatLngZoom(LatLng(39.8, -98.6), 3f)

/** Whether a spot has been chosen; until then the view model's is 0, 0. */
private val LocationPickerState.hasSpot: Boolean
    get() = latitude != 0.0 || longitude != 0.0

/**
 * Chooses the area Browse searches: a spot, found by searching, moving the map, GPS or the organization's address,
 * and a radius around it. [onLocationSelected] runs once the choice is saved.
 */
@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun LocationPickerScreen(
    onLocationSelected: () -> Unit,
    onNavigateBack: () -> Unit,
    viewModel: LocationPickerViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val geocoder = remember { Geocoder(context, Locale.getDefault()) }
    // "Use my location" is waiting for the permission.
    var pendingGps by remember { mutableStateOf(false) }
    val locationPermission = rememberPermissionState(Manifest.permission.ACCESS_FINE_LOCATION) { granted ->
        if (!granted) {
            pendingGps = false
            // If the first detection was waiting for this, it can't work, and calling it ends the wait.
            viewModel.autoDetectLocation(context, geocoder)
        }
    }

    // Auto-detect GPS for first-time users
    LaunchedEffect(state.needsGpsAutoDetect, locationPermission.status.isGranted) {
        if (state.needsGpsAutoDetect) {
            if (locationPermission.status.isGranted) {
                viewModel.autoDetectLocation(context, geocoder)
            } else {
                locationPermission.launchPermissionRequest()
            }
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        viewModel.uiEvent.collect { event ->
            if (event is UiEvent.ShowSnackbar) launchSnackbar(snackbarHostState, event.message)
        }
    }

    // After permission granted → retry auto-detect
    LaunchedEffect(locationPermission.status.isGranted) {
        if (locationPermission.status.isGranted && pendingGps) {
            pendingGps = false
            viewModel.useCurrentLocation(context, geocoder)
        }
    }

    Scaffold(
        contentWindowInsets = KeyboardOrNavigationBar,
        snackbarHost = { ClearChainSnackbarHost(snackbarHostState) },
        bottomBar = {
            if (!state.isInitializing && !state.showSuggestions) {
                BottomActionBar {
                    ClearChainButton(
                        text = stringResource(R.string.location_choose_this),
                        onClick = { viewModel.saveAndFinish(onLocationSelected) },
                        enabled = state.hasSpot && !state.isLoadingGps,
                        loading = state.isSavingLocation,
                        icon = Icons.Default.Check
                    )
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            ScreenTitleRow(
                title = stringResource(R.string.location_picker_title),
                backEnabled = !state.isSavingLocation,
                onBack = onNavigateBack,
                modifier = Modifier.padding(horizontal = ScreenHPadding)
            )
            if (state.isInitializing) {
                LoadingState(
                    modifier = Modifier.fillMaxSize(),
                    message = stringResource(R.string.location_detecting)
                )
            } else {
                Column(Modifier.padding(horizontal = ScreenHPadding)) {
                    SearchBar(
                        query = state.searchQuery,
                        onQueryChange = { viewModel.onSearchQueryChanged(it, geocoder) },
                        placeholder = stringResource(R.string.location_search_hint),
                        enabled = !state.isSavingLocation
                    )
                    UpdatingBar(visible = state.isSearching)
                }
                Box(Modifier.fillMaxWidth().weight(1f)) {
                    PickerBody(
                        state = state,
                        onCenterChanged = { viewModel.onMapCenterChanged(it, geocoder) },
                        onRadiusChanged = viewModel::onRadiusChanged,
                        onUseCurrentLocation = {
                            if (locationPermission.status.isGranted) {
                                viewModel.useCurrentLocation(context, geocoder)
                            } else {
                                pendingGps = true
                                locationPermission.launchPermissionRequest()
                            }
                        },
                        onUseProfileLocation = viewModel::useProfileLocation,
                        // Under the suggestions it stays composed, so the map isn't built again, but isn't read.
                        modifier = Modifier
                            .fillMaxSize()
                            .then(if (state.showSuggestions) Modifier.clearAndSetSemantics { } else Modifier)
                    )
                    if (state.showSuggestions) {
                        SuggestionList(
                            suggestions = state.searchSuggestions,
                            enabled = !state.isSavingLocation,
                            onSelect = {
                                focusManager.clearFocus()
                                viewModel.onSuggestionSelected(it)
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }
    }
}

/** The map, over the controls that choose its spot and radius. */
@Composable
private fun PickerBody(
    state: LocationPickerState,
    onCenterChanged: (LatLng) -> Unit,
    onRadiusChanged: (Int) -> Unit,
    onUseCurrentLocation: () -> Unit,
    onUseProfileLocation: () -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(modifier.padding(ScreenPadding)) {
        val roomUnderMap = maxHeight - MapMinHeight - ListGap
        // In landscape and above the keyboard there isn't room for both, so they share what there is.
        val controlsMaxHeight = if (roomUnderMap >= MinTouchTarget) roomUnderMap else maxHeight / 2
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(ListGap)) {
            PickerMap(
                state = state,
                onCenterChanged = onCenterChanged,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(MaterialTheme.shapes.medium)
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = controlsMaxHeight)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(ListGap)
            ) {
                RadiusCard(
                    radiusKm = state.radiusKm,
                    enabled = !state.isSavingLocation,
                    onRadiusChanged = onRadiusChanged
                )
                EqualOrStackedRow(Modifier.fillMaxWidth()) {
                    ClearChainOutlinedButton(
                        text = stringResource(R.string.location_current),
                        onClick = onUseCurrentLocation,
                        enabled = !state.isSavingLocation,
                        loading = state.isLoadingGps,
                        icon = Icons.Default.MyLocation
                    )
                    if (state.hasProfileLocation) {
                        ClearChainOutlinedButton(
                            text = stringResource(R.string.location_profile),
                            onClick = onUseProfileLocation,
                            enabled = !state.isLoadingGps && !state.isSavingLocation,
                            icon = Icons.Default.Business
                        )
                    }
                }
            }
        }
    }
}

/** The map the spot is chosen on: a pin held at its centre, the search area around it, and the place's name. */
@Composable
private fun PickerMap(
    state: LocationPickerState,
    onCenterChanged: (LatLng) -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(modifier) {
        val mapSize = min(maxWidth, maxHeight)
        val areaZoom by rememberUpdatedState(searchAreaZoom(state.radiusKm, state.latitude, mapSize))
        val cameraPositionState = rememberCameraPositionState {
            position = if (state.hasSpot) {
                CameraPosition.fromLatLngZoom(LatLng(state.latitude, state.longitude), areaZoom)
            } else {
                NoSpotCamera
            }
        }

        // Camera animation trigger
        LaunchedEffect(state.cameraMoveId) {
            if (state.cameraMoveId > 0) {
                cameraPositionState.animate(
                    CameraUpdateFactory.newLatLngZoom(LatLng(state.latitude, state.longitude), areaZoom),
                    CAMERA_MOVE_MS
                )
            }
        }

        // Map stopped → get center. With no spot yet, only a move the user made chooses one.
        LaunchedEffect(cameraPositionState.isMoving) {
            val movedByUser = cameraPositionState.cameraMoveStartedReason == CameraMoveStartedReason.GESTURE
            if (!cameraPositionState.isMoving && (state.hasSpot || movedByUser)) {
                onCenterChanged(cameraPositionState.position.target)
            }
        }

        // Radius zoom
        LaunchedEffect(state.radiusKm) {
            if (state.hasSpot) {
                cameraPositionState.animate(
                    CameraUpdateFactory.newLatLngZoom(cameraPositionState.position.target, areaZoom)
                )
            }
        }

        ClearChainMap(cameraPositionState = cameraPositionState, modifier = Modifier.fillMaxSize()) {
            SearchAreaCircle(center = cameraPositionState.position.target, radiusKm = state.radiusKm)
        }
        // Its tip marks the centre.
        Icon(
            Icons.Default.Place,
            contentDescription = null,
            modifier = Modifier
                .align(Alignment.Center)
                .offset(y = -MapPinSize / 2)
                .size(MapPinSize),
            tint = MaterialTheme.colorScheme.primary
        )
        PlaceLabel(
            place = when {
                !state.hasSpot -> stringResource(R.string.location_move_to_select)
                else -> state.displayName.ifBlank { stringResource(R.string.label_selected_location) }
            },
            lookingUp = state.isReverseGeocoding,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(ListGap)
        )
    }
}

/** The chosen place's name on the map, with a spinner while it's [lookingUp] a new one. */
@Composable
private fun PlaceLabel(place: String, lookingUp: Boolean, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.clearAndSetSemantics {
            contentDescription = place
            liveRegion = LiveRegionMode.Polite
        },
        shape = ButtonShape,
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = OverlayElevation
    ) {
        Row(
            modifier = Modifier.padding(horizontal = CardPadding, vertical = IconGap),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(IconGap)
        ) {
            if (lookingUp) {
                InlineSpinner()
            } else {
                Icon(
                    Icons.Default.Place,
                    contentDescription = null,
                    modifier = Modifier.size(DetailIconSize),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            Text(place, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** The search radius and its slider. */
@Composable
private fun RadiusCard(radiusKm: Int, enabled: Boolean, onRadiusChanged: (Int) -> Unit) {
    val label = stringResource(R.string.location_search_radius)
    val value = stringResource(R.string.location_radius_value, radiusKm)
    SectionCard(
        title = label,
        action = {
            Text(
                value,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
    ) {
        Slider(
            value = radiusKm.toFloat(),
            onValueChange = { onRadiusChanged(it.toInt()) },
            valueRange = MIN_RADIUS_KM.toFloat()..MAX_RADIUS_KM.toFloat(),
            enabled = enabled,
            modifier = Modifier
                .height(ControlHeight)
                .semantics {
                    contentDescription = label
                    stateDescription = value
                }
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf(MIN_RADIUS_KM, MAX_RADIUS_KM).forEach { end ->
                Text(
                    stringResource(R.string.location_radius_value, end),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** The places a search found, covering everything under the search field. */
@Composable
private fun SuggestionList(
    suggestions: List<PlaceSuggestion>,
    enabled: Boolean,
    onSelect: (PlaceSuggestion) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.background(MaterialTheme.colorScheme.background),
        contentPadding = ScreenPadding
    ) {
        itemsIndexed(suggestions) { index, suggestion ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = MinTouchTarget)
                    .clickable(enabled = enabled) { onSelect(suggestion) }
                    .disabledIf(!enabled)
                    .padding(vertical = ListGap),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(ListGap)
            ) {
                Icon(
                    Icons.Default.Place,
                    contentDescription = null,
                    modifier = Modifier.size(ControlIconSize),
                    tint = MaterialTheme.colorScheme.primary
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(LabelGap)) {
                    Text(
                        suggestion.name,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        suggestion.fullAddress,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (index < suggestions.lastIndex) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
}
