package com.aghourservices.ui.food

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.aghourservices.R
import com.aghourservices.data.food.FoodPositionDto
import com.aghourservices.data.food.FoodTrackingDto
import com.aghourservices.ui.components.MapPin
import com.aghourservices.ui.components.MapStyleLoader
import com.aghourservices.ui.components.SurfaceCard
import com.aghourservices.ui.components.arabicDigits
import com.aghourservices.ui.components.rememberMapStyleChoice
import com.aghourservices.ui.components.rememberMapView
import com.aghourservices.ui.theme.Aghour
import java.util.Locale
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.PropertyFactory.circleColor
import org.maplibre.android.style.layers.PropertyFactory.circleRadius
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeColor
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeWidth
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point

/**
 * While the order is out for delivery: the driver's first name, the distance, and a small live map
 * with the driver's dot and the delivery pin. The map takes no gestures (it sits in a scrolling page)
 * and frames both points on every update. A driver with no recent fix keeps the last dot, greyed.
 */
@Composable
internal fun DriverMapCard(
    tracking: FoodTrackingDto?,
    driverPosition: FoodPositionDto?,
    stale: Boolean,
    deliveryLat: Double?,
    deliveryLng: Double?,
) {
    val c = Aghour.colors
    val name = tracking?.driver?.firstName?.takeIf { it.isNotBlank() }
    val delivery = if (deliveryLat != null && deliveryLng != null) LatLng(deliveryLat, deliveryLng) else null
    val driver = driverPosition?.let { LatLng(it.lat, it.lng) }
    SurfaceCard(padding = 16.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                if (name != null) stringResource(R.string.food_driver_on_way, name) else stringResource(R.string.food_driver_on_way_unnamed),
                color = c.ink,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            )
            val note = when {
                driver == null -> stringResource(R.string.food_driver_waiting)
                stale -> stringResource(R.string.food_driver_stale)
                else -> tracking?.distanceM?.let { distanceText(it) }
            }
            note?.let { Text(it, color = c.muted, fontSize = 14.sp) }
            if (driver != null || delivery != null) {
                val shape = RoundedCornerShape(14.dp)
                DriverMap(
                    driver = driver,
                    driverColor = if (stale) c.muted else c.ok,
                    delivery = delivery,
                    modifier = Modifier.fillMaxWidth().height(200.dp).clip(shape).border(1.dp, c.line, shape),
                )
            }
        }
    }
}

@Composable
private fun distanceText(meters: Int): String = if (meters < 1000) {
    stringResource(R.string.food_driver_distance_m, arabicDigits(((meters + 5) / 10 * 10).toString()))
} else {
    val km = String.format(Locale.US, "%.1f", meters / 1000.0).removeSuffix(".0").replace('.', '٫')
    stringResource(R.string.food_driver_distance_km, arabicDigits(km))
}

@Composable
private fun DriverMap(driver: LatLng?, driverColor: Color, delivery: LatLng?, modifier: Modifier) {
    val mapView = rememberMapView()
    val context = LocalContext.current
    val styleChoice = rememberMapStyleChoice()
    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    var style by remember { mutableStateOf<Style?>(null) }

    DisposableEffect(mapView) {
        mapView.getMapAsync { m ->
            m.uiSettings.setAllGesturesEnabled(false)
            m.uiSettings.isCompassEnabled = false
            m.uiSettings.isLogoEnabled = false // the "i" attribution button stays
            map = m
        }
        onDispose { map = null }
    }
    LaunchedEffect(map, styleChoice.style) {
        val m = map ?: return@LaunchedEffect
        style = null
        m.setStyle(MapStyleLoader.builder(context, styleChoice.style)) { loaded ->
            loaded.addSource(GeoJsonSource(DELIVERY_SOURCE))
            loaded.addSource(GeoJsonSource(DRIVER_SOURCE))
            loaded.addLayer(
                CircleLayer(DELIVERY_LAYER, DELIVERY_SOURCE).withProperties(
                    circleRadius(7f), circleColor(MapPin.toArgb()), circleStrokeWidth(3f), circleStrokeColor(android.graphics.Color.WHITE),
                ),
            )
            loaded.addLayer(
                CircleLayer(DRIVER_LAYER, DRIVER_SOURCE).withProperties(
                    circleRadius(9f), circleStrokeWidth(3f), circleStrokeColor(android.graphics.Color.WHITE),
                ),
            )
            style = loaded
        }
    }
    LaunchedEffect(map, style, driver, driverColor, delivery) {
        val m = map ?: return@LaunchedEffect
        val s = style ?: return@LaunchedEffect
        s.getSourceAs<GeoJsonSource>(DRIVER_SOURCE)?.setPoint(driver)
        s.getSourceAs<GeoJsonSource>(DELIVERY_SOURCE)?.setPoint(delivery)
        s.getLayerAs<CircleLayer>(DRIVER_LAYER)?.setProperties(circleColor(driverColor.toArgb()))
        val points = listOfNotNull(driver, delivery)
        val update = when {
            points.size >= 2 && points[0] != points[1] ->
                CameraUpdateFactory.newLatLngBounds(LatLngBounds.Builder().includes(points).build(), FRAME_PADDING)
            points.isNotEmpty() -> CameraUpdateFactory.newLatLngZoom(points[0], 16.0)
            else -> return@LaunchedEffect
        }
        m.easeCamera(update, 600)
    }

    AndroidView(factory = { mapView }, modifier = modifier)
}

private fun GeoJsonSource.setPoint(point: LatLng?) {
    if (point == null) setGeoJson(FeatureCollection.fromFeatures(emptyList()))
    else setGeoJson(Point.fromLngLat(point.longitude, point.latitude))
}

private const val DRIVER_SOURCE = "driver"
private const val DRIVER_LAYER = "driver-dot"
private const val DELIVERY_SOURCE = "delivery"
private const val DELIVERY_LAYER = "delivery-dot"
private const val FRAME_PADDING = 80
