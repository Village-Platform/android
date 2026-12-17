package com.aghourservices.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aghourservices.BuildConfig
import com.aghourservices.R
import com.aghourservices.ui.theme.Aghour
import com.google.android.gms.maps.GoogleMapOptions
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapType
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.rememberCameraPositionState

/**
 * A firm's location as a small Google map with a pin. Lite mode: a static map image rather than an
 * interactive map, which scrolls smoothly inside a page and costs far less memory. Any tap opens
 * the location in the phone's maps app ([onOpen]); the firm form passes its own action instead.
 *
 * Without a Maps key (BuildConfig.MAPS_ENABLED false, e.g. a local build) it shows a plain card with
 * the same action, so the page never shows a grey, broken map.
 */
@Composable
fun MapPreview(
    latitude: Double,
    longitude: Double,
    title: String,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 170.dp,
    actionLabel: String = stringResource(R.string.open_in_maps),
    actionIcon: ImageVector = Icons.AutoMirrored.Outlined.OpenInNew,
) {
    val c = Aghour.colors
    val shape = RoundedCornerShape(18.dp)
    Box(modifier.fillMaxWidth().height(height).clip(shape).border(1.dp, c.line, shape)) {
        if (BuildConfig.MAPS_ENABLED) {
            val position = remember(latitude, longitude) { LatLng(latitude, longitude) }
            val camera = rememberCameraPositionState { this.position = CameraPosition.fromLatLngZoom(position, 16f) }
            GoogleMap(
                modifier = Modifier.fillMaxSize(),
                cameraPositionState = camera,
                googleMapOptionsFactory = { GoogleMapOptions().liteMode(true).mapToolbarEnabled(false) },
                properties = MapProperties(mapType = MapType.NORMAL, isMyLocationEnabled = false),
                uiSettings = MapUiSettings(zoomControlsEnabled = false, mapToolbarEnabled = false, scrollGesturesEnabled = false, zoomGesturesEnabled = false),
                onMapClick = { onOpen() },
            ) {
                Marker(state = remember(position) { MarkerState(position) }, title = title, onClick = { onOpen(); true })
            }
        } else {
            Box(
                Modifier.fillMaxSize().background(c.primary.copy(alpha = 0.08f)).clickable(onClick = onOpen),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.LocationOn, contentDescription = null, tint = MapPin, modifier = Modifier.size(40.dp))
            }
        }
        Row(
            Modifier
                .align(Alignment.BottomStart)
                .padding(10.dp)
                .clip(RoundedCornerShape(50))
                .background(c.surface)
                .clickable(onClick = onOpen)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(actionIcon, contentDescription = null, tint = c.brand, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(5.dp))
            Text(actionLabel, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = c.ink)
        }
    }
}

private val MapPin = Color(0xFFD1242F)
