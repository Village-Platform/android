package com.aghourservices.ui.food

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.HourglassTop
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aghourservices.R
import com.aghourservices.ui.components.GhostButton
import com.aghourservices.ui.components.ScreenTitle
import com.aghourservices.ui.components.SurfaceCard
import com.aghourservices.ui.theme.Aghour

/**
 * An order just placed: it waits for the restaurant to confirm (`pending`). [trackingToken] is
 * how the order is read later; android#75 turns this into the live status screen (polling
 * `GET /aghour/orders/{tracking_token}`, the timeline, cancel).
 */
@Composable
fun FoodOrderScreen(
    @Suppress("UNUSED_PARAMETER") trackingToken: String,
    restaurantName: String,
    onBack: () -> Unit,
    onRestaurants: () -> Unit,
) {
    val c = Aghour.colors
    Column(Modifier.fillMaxSize().background(c.page)) {
        ScreenTitle(title = stringResource(R.string.food_order_title), onBack = onBack)
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            SurfaceCard(padding = 20.dp) {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    // Gold: waiting on someone else, as elsewhere in the app.
                    Icon(Icons.Outlined.HourglassTop, contentDescription = null, tint = c.gold, modifier = Modifier.size(40.dp))
                    Text(stringResource(R.string.food_order_waiting), color = c.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(
                        stringResource(R.string.food_order_waiting_body, restaurantName),
                        color = c.muted, fontSize = 14.sp, textAlign = TextAlign.Center,
                    )
                }
            }
            GhostButton(stringResource(R.string.food_order_back), onClick = onRestaurants)
        }
    }
}
