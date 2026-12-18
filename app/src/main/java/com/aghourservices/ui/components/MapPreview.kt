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
import androidx.compose.foundation.layout.offset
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aghourservices.R
import com.aghourservices.ui.theme.Aghour

/**
 * A place's location as a small map image with a pin (see [OsmSnapshot]), in the map style the
 * user last picked ([rememberMapStyleChoice]). Any tap runs
 * [onOpen]: the firm page opens the phone's maps app, the firm form reopens the map picker.
 * While the image renders, or with no network, a plain tinted card with the pin shows instead.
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
    /** The layers button (streets / satellite …) in the corner; its pick applies to every map. */
    showStyleButton: Boolean = true,
) {
    val c = Aghour.colors
    val shape = RoundedCornerShape(18.dp)
    val style = rememberMapStyleChoice().style
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .clip(shape)
            .border(1.dp, c.line, shape)
            .clickable(onClick = onOpen)
            .semantics { contentDescription = title },
    ) {
        OsmSnapshot(latitude, longitude, modifier = Modifier.fillMaxSize(), style = style) {
            Box(Modifier.fillMaxSize().background(c.primary.copy(alpha = 0.08f)))
        }
        // The pin's tip sits on the point: the glyph's tip is near its bottom edge.
        Icon(
            Icons.Filled.LocationOn,
            contentDescription = null,
            tint = MapPin,
            modifier = Modifier.align(Alignment.Center).offset(y = -PreviewPinSize * PIN_TIP_FROM_CENTER).size(PreviewPinSize),
        )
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
        MapAttribution(style, Modifier.align(Alignment.TopEnd))
        if (showStyleButton) MapStyleButton(Modifier.align(Alignment.BottomEnd).padding(8.dp))
    }
}

/** The map's credits (OpenStreetMap's ODbL licence, and Esri's for the imagery): required wherever it shows. */
@Composable
internal fun MapAttribution(style: MapStyle, modifier: Modifier = Modifier) {
    Text(
        stringResource(style.attribution),
        fontSize = 9.sp,
        color = Color(0xFF333333),
        modifier = modifier
            .background(Color.White.copy(alpha = 0.75f), RoundedCornerShape(bottomStart = 6.dp))
            .padding(horizontal = 5.dp, vertical = 1.dp),
    )
}

/** Map pins are red on every theme, like the maps people know; the map tiles are light in both. */
internal val MapPin = Color(0xFFD1242F)
private val PreviewPinSize = 36.dp

/** LocationOn's tip is at 22/24 of the glyph: that far below the icon's centre. */
internal const val PIN_TIP_FROM_CENTER = 22f / 24f - 0.5f
