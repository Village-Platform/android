package com.aghourservices.ui.components

import android.graphics.PointF
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.aghourservices.R
import com.aghourservices.ui.theme.Aghour
import kotlinx.coroutines.launch
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import kotlin.math.roundToInt

private const val DROP_MS = 300
private val PickerPinSize = 44.dp

/**
 * A full-screen OpenStreetMap with one pin, for choosing where a place is (the firm form, the food
 * delivery pin). The pin always ends on the map's centre, and the centre is the answer:
 * - dragging the map moves the ground under the pin;
 * - dragging the pin moves it, and when it's let go the map glides to centre on it, pin and all;
 * - a tap glides the map to the tapped point;
 * - "my location" glides it to the phone's position.
 * [onConfirm] gets the pin's final position.
 *
 * Full screen rather than a map inside the form: a map in a scrolling page fights the page for
 * vertical drags, and the user needs room to aim.
 */
@Composable
fun MapPickerDialog(
    initialLatitude: Double?,
    initialLongitude: Double?,
    onConfirm: (latitude: Double, longitude: Double) -> Unit,
    onDismiss: () -> Unit,
    title: String = stringResource(R.string.map_picker_title),
    hint: String = stringResource(R.string.map_picker_hint),
    confirmLabel: String = stringResource(R.string.map_picker_confirm),
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        MapPickerContent(initialLatitude, initialLongitude, title, hint, confirmLabel, onConfirm, onDismiss)
    }
}

@Composable
private fun MapPickerContent(
    initialLatitude: Double?,
    initialLongitude: Double?,
    title: String,
    hint: String,
    confirmLabel: String,
    onConfirm: (Double, Double) -> Unit,
    onDismiss: () -> Unit,
) {
    val c = Aghour.colors
    val scope = rememberCoroutineScope()
    val pinTipPx = with(LocalDensity.current) { (PickerPinSize * PIN_TIP_FROM_CENTER).toPx() }
    val start = remember {
        if (initialLatitude != null && initialLongitude != null) LatLng(initialLatitude, initialLongitude)
        else LatLng(AGHOUR_DEFAULT_LAT, AGHOUR_DEFAULT_LNG)
    }
    // The map's centre: where the pin points once it's dropped.
    var center by remember { mutableStateOf(start) }
    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    // How far the pin has been dragged from the centre, in screen pixels.
    val pinOffset = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    val mapView = rememberMapView()
    val context = LocalContext.current
    val styleChoice = rememberMapStyleChoice()
    var stylesOpen by remember { mutableStateOf(false) }

    DisposableEffect(mapView) {
        mapView.getMapAsync { m ->
            m.uiSettings.isRotateGesturesEnabled = false
            m.uiSettings.isTiltGesturesEnabled = false
            m.uiSettings.isCompassEnabled = false
            m.uiSettings.isLogoEnabled = false // the "i" attribution button stays
            val zoom = if (initialLatitude != null && initialLongitude != null) 17.0 else 15.0
            m.moveCamera(CameraUpdateFactory.newCameraPosition(CameraPosition.Builder().target(start).zoom(zoom).build()))
            m.addOnCameraMoveListener { m.cameraPosition.target?.let { center = it } }
            m.addOnCameraIdleListener { m.cameraPosition.target?.let { center = it } }
            m.addOnMapClickListener { point ->
                m.easeCamera(CameraUpdateFactory.newLatLng(point), DROP_MS)
                true
            }
            map = m
        }
        onDispose { map = null }
    }

    // The look follows the user's pick (saved for every map); switching keeps the camera where it is.
    LaunchedEffect(map, styleChoice.style) {
        val m = map ?: return@LaunchedEffect
        m.setStyle(MapStyleLoader.builder(context, styleChoice.style))
    }

    val here = rememberCurrentLocation { lat, lng ->
        map?.easeCamera(CameraUpdateFactory.newLatLngZoom(LatLng(lat, lng), 17.0), 600)
    }

    // The pin was let go: find the spot under its tip, then move map and pin together until that
    // spot is the centre. A map pan is linear on screen, so a linear ease keeps the pin on the spot.
    fun dropPin() {
        val m = map
        val offset = pinOffset.value
        if (m != null && offset != Offset.Zero) {
            val target = m.projection.fromScreenLocation(PointF(mapView.width / 2f + offset.x, mapView.height / 2f + offset.y))
            m.easeCamera(CameraUpdateFactory.newLatLng(target), DROP_MS, false)
        }
        scope.launch { pinOffset.animateTo(Offset.Zero, tween(DROP_MS, easing = LinearEasing)) }
    }

    Column(Modifier.fillMaxSize().background(c.page)) {
        Row(
            Modifier.fillMaxWidth().background(c.surface).statusBarsPadding().padding(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onDismiss) {
                Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.close), tint = c.ink)
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = c.ink)
                Text(hint, style = MaterialTheme.typography.bodySmall, color = c.muted)
            }
        }
        HorizontalDivider(color = c.line)

        Box(Modifier.weight(1f).fillMaxWidth()) {
            AndroidView(factory = { mapView }, modifier = Modifier.fillMaxSize())
            // absoluteOffset: drag deltas are screen pixels, which RTL must not mirror.
            Icon(
                Icons.Filled.LocationOn,
                contentDescription = stringResource(R.string.map_picker_pin),
                tint = MapPin,
                modifier = Modifier
                    .align(Alignment.Center)
                    .absoluteOffset { IntOffset(pinOffset.value.x.roundToInt(), (pinOffset.value.y - pinTipPx).roundToInt()) }
                    .size(PickerPinSize)
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDrag = { change, drag ->
                                change.consume()
                                scope.launch { pinOffset.snapTo(pinOffset.value + drag) }
                            },
                            onDragEnd = { dropPin() },
                            onDragCancel = { dropPin() },
                        )
                    },
            )
            Box(Modifier.align(Alignment.TopStart).padding(12.dp)) {
                SmallFloatingActionButton(onClick = { stylesOpen = true }, containerColor = c.surface) {
                    Icon(Icons.Outlined.Layers, contentDescription = stringResource(R.string.map_style_pick), tint = c.brand)
                }
                DropdownMenu(expanded = stylesOpen, onDismissRequest = { stylesOpen = false }, containerColor = c.surface) {
                    availableMapStyles().forEach { style ->
                        val selected = style == styleChoice.style
                        DropdownMenuItem(
                            text = { Text(stringResource(style.label), color = c.ink, fontWeight = if (selected) FontWeight.Bold else null) },
                            leadingIcon = { Icon(style.icon, contentDescription = null, tint = if (selected) c.brand else c.muted) },
                            trailingIcon = if (selected) ({ Icon(Icons.Filled.Check, contentDescription = null, tint = c.brand) }) else null,
                            onClick = {
                                stylesOpen = false
                                styleChoice.choose(style)
                            },
                        )
                    }
                }
            }
            SmallFloatingActionButton(
                onClick = here.request,
                containerColor = c.surface,
                modifier = Modifier.align(Alignment.BottomStart).padding(12.dp),
            ) {
                if (here.fetching) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = c.brand)
                else Icon(Icons.Outlined.MyLocation, contentDescription = stringResource(R.string.use_current_location), tint = c.brand)
            }
        }

        Column(Modifier.fillMaxWidth().background(c.surface).navigationBarsPadding().padding(16.dp)) {
            // Coordinates read left to right in any language.
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Text(
                    "${formatCoordinate(center.latitude)}, ${formatCoordinate(center.longitude)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.muted,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(10.dp))
            GoldButton(
                text = confirmLabel,
                onClick = { onConfirm(center.latitude, center.longitude) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
