package com.aghourservices.ui.food

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.aghourservices.BuildConfig
import com.aghourservices.R
import com.aghourservices.ui.components.AGHOUR_DEFAULT_LAT
import com.aghourservices.ui.components.AGHOUR_DEFAULT_LNG
import com.aghourservices.ui.components.ErrorBanner
import com.aghourservices.ui.components.FormField
import com.aghourservices.ui.components.GoldButton
import com.aghourservices.ui.components.MessageBox
import com.aghourservices.ui.components.ScreenTitle
import com.aghourservices.ui.components.SurfaceCard
import com.aghourservices.ui.components.appContainer
import com.aghourservices.ui.components.egp
import com.aghourservices.ui.components.rememberCurrentLocation
import com.aghourservices.ui.theme.Aghour
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.rememberUpdatedMarkerState
import com.google.maps.android.compose.rememberCameraPositionState

/**
 * Checkout (android#74): the account's name and phone (read-only: DorfSys takes them from the
 * DorfSys token), the address, an optional pin, notes, and the order. Signed-in users only: the
 * navigation sends a guest to sign in first and leaves this screen if the user signs out.
 */
@Composable
fun CheckoutScreen(
    onBack: () -> Unit,
    onEditProfile: () -> Unit,
    onBackToCart: () -> Unit,
    onPlaced: (trackingToken: String, restaurantName: String) -> Unit,
) {
    val container = appContainer()
    val vm: CheckoutViewModel = viewModel {
        CheckoutViewModel(container.food, container.cart, container.checkout, container.auth.currentUser)
    }
    val state by vm.state.collectAsStateWithLifecycle()
    val c = Aghour.colors

    LaunchedEffect(state.event) {
        when (val event = state.event) {
            is CheckoutEvent.Placed -> onPlaced(event.trackingToken, event.restaurantName)
            CheckoutEvent.BackToCart -> onBackToCart()
            null -> return@LaunchedEffect
        }
        vm.eventHandled()
    }

    Column(Modifier.fillMaxSize().background(c.page).imePadding()) {
        ScreenTitle(
            title = stringResource(R.string.food_checkout),
            subtitle = state.cart?.let { stringResource(R.string.food_cart_from, it.restaurantName) },
            onBack = onBack,
        )
        val cart = state.cart
        if (cart == null || cart.lines.isEmpty()) {
            MessageBox(stringResource(R.string.food_cart_gone))
            return@Column
        }
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            state.user?.let { user ->
                SurfaceCard(padding = 14.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(stringResource(R.string.food_your_details), color = c.muted, fontSize = 13.sp)
                            Text(user.name, color = c.ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            Text(user.phone, color = c.ink, fontSize = 14.sp, style = androidx.compose.ui.text.TextStyle(textDirection = TextDirection.Ltr))
                        }
                        TextButton(onClick = onEditProfile) { Text(stringResource(R.string.food_edit_profile), color = c.brand) }
                    }
                    Text(stringResource(R.string.food_details_note), color = c.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                }
            }

            FormField(
                label = stringResource(R.string.food_address),
                value = state.address,
                onChange = vm::setAddress,
                placeholder = stringResource(R.string.food_address_hint),
                error = state.addressError,
                imeAction = ImeAction.Default,
                multiline = true,
            )

            DeliveryPin(
                lat = state.lat,
                lng = state.lng,
                enabled = !state.locked && !state.placing,
                onPin = vm::setPin,
                onClear = vm::clearPin,
            )

            FormField(
                label = stringResource(R.string.food_notes),
                value = state.notes,
                onChange = vm::setNotes,
                placeholder = stringResource(R.string.food_notes_hint),
                imeAction = ImeAction.Default,
                multiline = true,
            )

            Text(stringResource(R.string.food_order_items), color = c.ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            SurfaceCard(padding = 14.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    cart.lines.forEach { line ->
                        Row(Modifier.fillMaxWidth()) {
                            Text("${line.quantity}×", color = c.muted, fontSize = 14.sp, modifier = Modifier.width(32.dp))
                            Column(Modifier.weight(1f)) {
                                Text(line.name, color = c.ink, fontSize = 14.sp)
                                val details = listOfNotNull(line.variantName) + line.optionNames
                                if (details.isNotEmpty()) Text(details.joinToString("، "), color = c.muted, fontSize = 12.sp)
                            }
                            Text(egp(line.totalCents), color = c.ink, fontSize = 14.sp)
                        }
                    }
                }
            }
            Totals(cart)
        }

        Column(
            Modifier.fillMaxWidth().background(c.surface).navigationBarsPadding().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ErrorBanner(state.error?.let { message -> listOfNotNull(message, retryAfterText(state.retryAfterSeconds)).joinToString(" ") })
            if (state.locked) Text(stringResource(R.string.food_locked_note), color = c.muted, fontSize = 12.sp)
            GoldButton(
                text = if (state.locked) stringResource(R.string.food_retry_order) else stringResource(R.string.food_place_order, egp(cart.totalCents)),
                onClick = vm::placeOrder,
                loading = state.placing,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** `Retry-After` (seconds) in words: minutes, or hours for the daily cap. */
@Composable
private fun retryAfterText(seconds: Long?): String? {
    if (seconds == null || seconds <= 0) return null
    val minutes = ((seconds + 59) / 60).toInt()
    return if (minutes > 90) stringResource(R.string.food_retry_after_hours, (minutes + 59) / 60)
    else stringResource(R.string.food_retry_after_minutes, minutes)
}

/**
 * The optional delivery pin: "my location", or a tap on a full-screen map (only with a Maps key).
 * The map opens in a dialog rather than inside the page because a map in a scrolling column fights
 * it for every vertical drag.
 */
@Composable
private fun DeliveryPin(lat: Double?, lng: Double?, enabled: Boolean, onPin: (Double, Double) -> Unit, onClear: () -> Unit) {
    val c = Aghour.colors
    val location = rememberCurrentLocation { la, ln -> if (enabled) onPin(la, ln) }
    var picking by rememberSaveable { mutableStateOf(false) }
    val hasPin = lat != null && lng != null

    SurfaceCard(padding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.LocationOn, contentDescription = null, tint = if (hasPin) c.brand else c.muted, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(if (hasPin) R.string.food_pin_set else R.string.food_pin),
                    color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold,
                )
                Text(stringResource(R.string.food_pin_note), color = c.muted, fontSize = 12.sp)
            }
            if (hasPin && enabled) TextButton(onClick = onClear) { Text(stringResource(R.string.food_pin_remove), color = c.bad) }
        }
        Spacer(Modifier.size(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = location.request, enabled = enabled && !location.fetching, modifier = Modifier.weight(1f)) {
                if (location.fetching) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = c.brand)
                else Icon(Icons.Outlined.MyLocation, contentDescription = null, tint = c.brand, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.food_my_location), color = c.ink, fontSize = 13.sp)
            }
            if (BuildConfig.MAPS_ENABLED) {
                OutlinedButton(onClick = { picking = true }, enabled = enabled, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Outlined.Map, contentDescription = null, tint = c.brand, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.food_pick_on_map), color = c.ink, fontSize = 13.sp)
                }
            }
        }
    }

    if (picking && BuildConfig.MAPS_ENABLED) {
        MapPinDialog(
            start = if (lat != null && lng != null) LatLng(lat, lng) else null,
            onDismiss = { picking = false },
            onConfirm = { picked ->
                picking = false
                onPin(picked.latitude, picked.longitude)
            },
        )
    }
}

@Composable
private fun MapPinDialog(start: LatLng?, onDismiss: () -> Unit, onConfirm: (LatLng) -> Unit) {
    val c = Aghour.colors
    var picked by rememberSaveable(stateSaver = latLngSaver) { mutableStateOf(start) }
    val camera = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(start ?: LatLng(AGHOUR_DEFAULT_LAT, AGHOUR_DEFAULT_LNG), if (start != null) 17f else 15f)
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(c.page)) {
            ScreenTitle(title = stringResource(R.string.food_pick_on_map), subtitle = stringResource(R.string.food_pin_tap_hint), onBack = onDismiss)
            Box(Modifier.weight(1f).fillMaxWidth()) {
                GoogleMap(
                    modifier = Modifier.fillMaxSize(),
                    cameraPositionState = camera,
                    uiSettings = MapUiSettings(zoomControlsEnabled = false, mapToolbarEnabled = false),
                    onMapClick = { picked = it },
                ) {
                    picked?.let { Marker(state = rememberUpdatedMarkerState(position = it)) }
                }
            }
            Box(Modifier.fillMaxWidth().background(c.surface).navigationBarsPadding().padding(16.dp)) {
                GoldButton(
                    text = stringResource(R.string.food_pin_confirm),
                    onClick = { picked?.let(onConfirm) },
                    enabled = picked != null,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

private val latLngSaver = androidx.compose.runtime.saveable.Saver<LatLng?, DoubleArray>(
    save = { it?.let { p -> doubleArrayOf(p.latitude, p.longitude) } },
    restore = { LatLng(it[0], it[1]) },
)
