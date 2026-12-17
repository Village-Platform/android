package com.aghourservices.ui.components

import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.snapshotter.MapSnapshotter

/*
 * In-app maps are drawn by MapLibre Native. Their look comes from a style document ([MapStyle]):
 * OpenStreetMap data from OpenFreeMap (free, no key), or Esri satellite imagery with an ArcGIS key.
 * Every map needs its credits visible (OSM's ODbL licence, Esri's terms): MapLibre's "i" button on
 * the live map, [MapAttribution] on the still image.
 */

/** MapLibre must be initialised once before any map or snapshot; later calls are no-ops. */
internal fun Context.ensureMapLibre() {
    MapLibre.getInstance(applicationContext)
}

/**
 * A MapLibre [MapView] that follows the screen's lifecycle (start / resume / pause / stop) and is
 * destroyed when it leaves the composition. A MapView owns a GL surface and network work, so
 * skipping these calls leaks memory and keeps downloading tiles in the background.
 */
@Composable
internal fun rememberMapView(): MapView {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val mapView = remember {
        context.ensureMapLibre()
        MapView(context).apply { onCreate(null) }
    }
    DisposableEffect(lifecycle, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer) // replays ON_START / ON_RESUME up to the current state
        onDispose {
            lifecycle.removeObserver(observer)
            // Wind down only the steps that ran, so start/stop calls stay balanced.
            val state = lifecycle.currentState
            if (state.isAtLeast(Lifecycle.State.RESUMED)) mapView.onPause()
            if (state.isAtLeast(Lifecycle.State.STARTED)) mapView.onStop()
            mapView.onDestroy()
        }
    }
    return mapView
}

/**
 * A still image of the map around a point (no pin; callers draw their own on top). A rendered
 * bitmap rather than a live map: it scrolls with the page without fighting it for drags and holds
 * no GL surface. [placeholder] shows while it renders, and stays if it can't (offline).
 */
@Composable
internal fun OsmSnapshot(
    latitude: Double,
    longitude: Double,
    modifier: Modifier = Modifier,
    style: MapStyle = MapStyle.Streets,
    zoom: Double = 16.0,
    placeholder: @Composable () -> Unit = {},
) {
    val context = LocalContext.current
    val density = LocalDensity.current.density
    var size by remember { mutableStateOf(IntSize.Zero) }
    var image by remember(latitude, longitude, style) { mutableStateOf<ImageBitmap?>(null) }
    var styleBuilder by remember(style) { mutableStateOf<Style.Builder?>(null) }
    LaunchedEffect(style) { styleBuilder = MapStyleLoader.builder(context, style) }

    Box(modifier.onSizeChanged { size = it }) {
        val current = image
        if (current == null) placeholder()
        else Image(current, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
    }

    DisposableEffect(latitude, longitude, size, styleBuilder) {
        val builder = styleBuilder
        if (size.width == 0 || size.height == 0 || builder == null) return@DisposableEffect onDispose {}
        context.ensureMapLibre()
        // Options take dp; the pixel ratio renders labels at the screen's density.
        val options = MapSnapshotter.Options((size.width / density).toInt(), (size.height / density).toInt())
            .withPixelRatio(density)
            .withStyleBuilder(builder)
            .withCameraPosition(CameraPosition.Builder().target(LatLng(latitude, longitude)).zoom(zoom).build())
            .withLogo(false)
            .withAttribution(false) // drawn by the caller, where it doesn't collide with its buttons
        val snapshotter = MapSnapshotter(context, options)
        snapshotter.start({ snapshot -> image = snapshot.bitmap.asImageBitmap() }, { /* keep the placeholder */ })
        onDispose { snapshotter.cancel() }
    }
}
