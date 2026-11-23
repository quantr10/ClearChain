package com.clearchain.app.presentation.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import com.clearchain.app.ui.theme.Alpha
import com.clearchain.app.ui.theme.MapCircleStroke
import com.clearchain.app.ui.theme.isDark
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.CameraPositionState
import com.google.maps.android.compose.Circle
import com.google.maps.android.compose.ComposeMapColorScheme
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.GoogleMapComposable
import com.google.maps.android.compose.MapUiSettings
import kotlin.math.cos
import kotlin.math.log2

/** How many metres one dp of a map covers at zoom 0, on the equator. */
private const val METERS_PER_DP_AT_ZOOM_0 = 156543.03392

private const val METERS_PER_KM = 1000.0

/** How much wider than the search area the map shows, so the circle's edge stays inside it. */
private const val SEARCH_AREA_MARGIN = 1.15

private const val MIN_SEARCH_AREA_ZOOM = 2f
private const val MAX_SEARCH_AREA_ZOOM = 18f

/**
 * The app's Google map. It follows the app's theme rather than the system's, because Settings can override the
 * system, and has no zoom or my-location buttons. Without [gesturesEnabled] it's a still picture.
 */
@Composable
fun ClearChainMap(
    cameraPositionState: CameraPositionState,
    modifier: Modifier = Modifier,
    gesturesEnabled: Boolean = true,
    onMapClick: ((LatLng) -> Unit)? = null,
    content: @Composable @GoogleMapComposable () -> Unit
) {
    GoogleMap(
        modifier = modifier,
        cameraPositionState = cameraPositionState,
        uiSettings = MapUiSettings(
            myLocationButtonEnabled = false,
            zoomControlsEnabled = false,
            rotationGesturesEnabled = gesturesEnabled,
            scrollGesturesEnabled = gesturesEnabled,
            tiltGesturesEnabled = gesturesEnabled,
            zoomGesturesEnabled = gesturesEnabled
        ),
        onMapClick = onMapClick,
        mapColorScheme = if (MaterialTheme.colorScheme.isDark) {
            ComposeMapColorScheme.DARK
        } else {
            ComposeMapColorScheme.LIGHT
        },
        content = content
    )
}

/** The area within [radiusKm] of [center], on a [ClearChainMap]. */
@Composable
@GoogleMapComposable
fun SearchAreaCircle(center: LatLng, radiusKm: Int) {
    val primary = MaterialTheme.colorScheme.primary
    Circle(
        center = center,
        radius = radiusKm * METERS_PER_KM,
        strokeColor = primary,
        strokeWidth = with(LocalDensity.current) { MapCircleStroke.toPx() },
        fillColor = primary.copy(alpha = Alpha.TileTint)
    )
}

/**
 * The zoom at which a search area of [radiusKm] around [latitude] fits a map whose smaller side is [mapSize],
 * with a margin around its edge.
 */
fun searchAreaZoom(radiusKm: Int, latitude: Double, mapSize: Dp): Float {
    val metersPerDp = METERS_PER_DP_AT_ZOOM_0 * cos(Math.toRadians(latitude))
    val metersToShow = 2 * radiusKm * METERS_PER_KM * SEARCH_AREA_MARGIN
    return log2(metersPerDp * mapSize.value / metersToShow)
        .toFloat()
        .coerceIn(MIN_SEARCH_AREA_ZOOM, MAX_SEARCH_AREA_ZOOM)
}
