package com.aghourservices.ui.components

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.aghourservices.R
import com.aghourservices.ui.theme.Aghour
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.CameraMoveStartedReason
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.rememberCameraPositionState
import com.google.maps.android.compose.rememberMarkerState
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch

internal fun Context.hasLocationPermission(): Boolean =
    ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
        ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

/** Camera moves the user made: a drag or pinch, or the map's own buttons (my location, zoom). */
private val CameraMoveStartedReason.byUser: Boolean
    get() = this == CameraMoveStartedReason.GESTURE || this == CameraMoveStartedReason.API_ANIMATION

/**
 * A full-screen Google map with one pin, for choosing where a place is.
 *
 * The pin always ends at the centre of the map, so the user's two gestures agree:
 * - dragging the map carries the pin along with its centre;
 * - dragging the pin (long-press, then move) drops it, and the map then glides to centre on it;
 * - a tap moves the pin to the tapped point the same way.
 * [onConfirm] gets the pin's final position.
 *
 * Full screen rather than a map inside the form: a map in a scrolling page fights the page for
 * vertical drags, and the user needs room to aim. Only shown when BuildConfig.MAPS_ENABLED.
 */
@SuppressLint("MissingPermission") // isMyLocationEnabled is only turned on after hasLocationPermission().
@Composable
fun MapPickerDialog(
    initialLatitude: Double?,
    initialLongitude: Double?,
    onConfirm: (latitude: Double, longitude: Double) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val c = Aghour.colors
    val scope = rememberCoroutineScope()
    val hasInitial = initialLatitude != null && initialLongitude != null
    val start = remember {
        if (initialLatitude != null && initialLongitude != null) LatLng(initialLatitude, initialLongitude)
        else LatLng(AGHOUR_DEFAULT_LAT, AGHOUR_DEFAULT_LNG)
    }
    val camera = rememberCameraPositionState { position = CameraPosition.fromLatLngZoom(start, if (hasInitial) 17f else 15f) }
    val marker = rememberMarkerState(position = start)
    val showMyLocation = remember { context.hasLocationPermission() }

    // Map dragged: the pin rides with the centre. Our own animations (below) don't count as the
    // user's, so they never move the pin.
    LaunchedEffect(camera, marker) {
        snapshotFlow { camera.position.target }.collect { target ->
            if (camera.cameraMoveStartedReason.byUser) marker.position = target
        }
    }
    // Pin dropped after a drag: centre the map on it.
    LaunchedEffect(camera, marker) {
        snapshotFlow { marker.isDragging }.drop(1).filter { dragging -> !dragging }.collect {
            camera.animate(CameraUpdateFactory.newLatLng(marker.position))
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(c.page)) {
            Row(
                Modifier.fillMaxWidth().background(c.surface).statusBarsPadding().padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.close), tint = c.ink)
                }
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.map_picker_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = c.ink)
                    Text(stringResource(R.string.map_picker_hint), style = MaterialTheme.typography.bodySmall, color = c.muted)
                }
            }
            HorizontalDivider(color = c.line)

            GoogleMap(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                cameraPositionState = camera,
                properties = MapProperties(isMyLocationEnabled = showMyLocation),
                uiSettings = MapUiSettings(
                    myLocationButtonEnabled = showMyLocation,
                    zoomControlsEnabled = false,
                    mapToolbarEnabled = false,
                    rotationGesturesEnabled = false,
                    tiltGesturesEnabled = false,
                ),
                onMapClick = { point ->
                    marker.position = point
                    scope.launch { camera.animate(CameraUpdateFactory.newLatLng(point)) }
                },
            ) {
                Marker(state = marker, draggable = true, title = stringResource(R.string.firm_place_label))
            }

            Column(Modifier.fillMaxWidth().background(c.surface).navigationBarsPadding().padding(16.dp)) {
                // Coordinates read left to right in any language.
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text(
                        "${formatCoordinate(marker.position.latitude)}, ${formatCoordinate(marker.position.longitude)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.muted,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Spacer(Modifier.height(10.dp))
                GoldButton(
                    text = stringResource(R.string.map_picker_confirm),
                    onClick = { onConfirm(marker.position.latitude, marker.position.longitude) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
