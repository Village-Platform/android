package com.aghourservices.ui.food

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Person
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import com.aghourservices.ui.components.MapPreview
import com.aghourservices.ui.components.arabicNumber
import com.aghourservices.ui.components.asHeading
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.aghourservices.R
import com.aghourservices.ui.components.ErrorBanner
import com.aghourservices.ui.components.FormField
import com.aghourservices.ui.components.GoldButton
import com.aghourservices.ui.components.MapPickerDialog
import com.aghourservices.ui.components.MessageBox
import com.aghourservices.ui.components.ScreenTitle
import com.aghourservices.ui.components.SurfaceCard
import com.aghourservices.ui.components.appContainer
import com.aghourservices.ui.components.egp
import com.aghourservices.ui.components.rememberCurrentLocation
import com.aghourservices.ui.theme.Aghour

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
            CheckoutEvent.EditPhone -> onEditProfile()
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
            // Where it goes first: the only thing the user must write.
            CheckoutSection(Icons.Outlined.LocationOn, stringResource(R.string.food_where_to))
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

            if (state.user != null) CheckoutSection(Icons.Outlined.Person, stringResource(R.string.food_your_details))
            state.user?.let { user ->
                SurfaceCard(padding = 14.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(user.name, color = c.ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            Text(user.phone, color = c.ink, fontSize = 14.sp, style = androidx.compose.ui.text.TextStyle(textDirection = TextDirection.Ltr))
                        }
                        TextButton(onClick = onEditProfile) { Text(stringResource(R.string.food_edit_profile), color = c.brand) }
                    }
                    Text(stringResource(R.string.food_details_note), color = c.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                }
            }

            CheckoutSection(Icons.Outlined.EditNote, stringResource(R.string.food_notes_title))
            FormField(
                label = stringResource(R.string.food_notes),
                value = state.notes,
                onChange = vm::setNotes,
                placeholder = stringResource(R.string.food_notes_hint),
                imeAction = ImeAction.Default,
                multiline = true,
            )

            CheckoutSection(
                Icons.AutoMirrored.Outlined.ReceiptLong,
                stringResource(R.string.food_order_summary, arabicNumber(cart.itemCount.toLong()), cart.restaurantName),
            )
            SurfaceCard(padding = 14.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    cart.lines.forEach { line ->
                        Row(Modifier.fillMaxWidth()) {
                            Text(
                                "${arabicNumber(line.quantity.toLong())}×",
                                color = c.brand,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.width(32.dp),
                            )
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.padding(end = 14.dp)) {
                    Text(stringResource(R.string.food_total), color = c.muted, fontSize = 12.sp)
                    Text(egp(cart.totalCents), color = c.ink, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                }
                GoldButton(
                    text = stringResource(if (state.locked) R.string.food_retry_order else R.string.food_confirm_order),
                    onClick = vm::placeOrder,
                    loading = state.placing,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/** A checkout part's title: an icon in a soft green circle, then the words. */
@Composable
private fun CheckoutSection(icon: ImageVector, title: String) {
    val c = Aghour.colors
    Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(28.dp).clip(CircleShape).background(c.primary.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = c.brand, modifier = Modifier.size(16.dp))
        }
        Spacer(Modifier.width(8.dp))
        Text(title, color = c.ink, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.asHeading())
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
 * The optional delivery pin: "my location", or the shared full-screen map picker
 * ([MapPickerDialog]), where the user drags the map or the pin to the door.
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
        // Once set, the pin is shown on a small map: a tap moves it.
        if (hasPin) {
            MapPreview(
                latitude = lat!!,
                longitude = lng!!,
                title = stringResource(R.string.food_pin_set),
                onOpen = { if (enabled) picking = true },
                height = 130.dp,
                actionLabel = stringResource(R.string.food_pin_change),
                actionIcon = Icons.Outlined.Map,
                showStyleButton = false,
            )
            Spacer(Modifier.size(10.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = location.request, enabled = enabled && !location.fetching, modifier = Modifier.weight(1f)) {
                if (location.fetching) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = c.brand)
                else Icon(Icons.Outlined.MyLocation, contentDescription = null, tint = c.brand, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.food_my_location), color = c.ink, fontSize = 13.sp)
            }
            OutlinedButton(onClick = { picking = true }, enabled = enabled, modifier = Modifier.weight(1f)) {
                Icon(Icons.Outlined.Map, contentDescription = null, tint = c.brand, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.food_pick_on_map), color = c.ink, fontSize = 13.sp)
            }
        }
    }

    if (picking) {
        MapPickerDialog(
            initialLatitude = lat,
            initialLongitude = lng,
            title = stringResource(R.string.food_pick_on_map),
            hint = stringResource(R.string.food_pin_tap_hint),
            confirmLabel = stringResource(R.string.food_pin_confirm),
            onDismiss = { picking = false },
            onConfirm = { la, ln ->
                picking = false
                onPin(la, ln)
            },
        )
    }
}
