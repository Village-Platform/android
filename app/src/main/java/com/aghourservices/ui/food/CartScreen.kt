package com.aghourservices.ui.food

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import com.aghourservices.ui.components.arabicNumber
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.aghourservices.R
import com.aghourservices.data.food.Cart
import com.aghourservices.data.food.CartLine
import com.aghourservices.data.food.CartStore
import com.aghourservices.ui.components.ErrorBanner
import com.aghourservices.ui.components.GhostButton
import com.aghourservices.ui.components.GoldButton
import com.aghourservices.ui.components.ScreenTitle
import com.aghourservices.ui.components.SurfaceCard
import com.aghourservices.ui.components.appContainer
import com.aghourservices.ui.components.egp
import com.aghourservices.ui.theme.Aghour

/**
 * The cart: its lines with quantities, the fees and an estimated total (DorfSys prices the order).
 * [onCheckout] goes to checkout, or for a guest to sign in first (the navigation decides). Lines
 * DorfSys refused at checkout are marked until removed.
 */
@Composable
fun CartScreen(onBack: () -> Unit, onMenu: (slug: String) -> Unit, onCheckout: () -> Unit) {
    val container = appContainer()
    val vm: CartViewModel = viewModel { CartViewModel(container.cart) }
    val cart by vm.state.collectAsStateWithLifecycle()
    val flagged by vm.flagged.collectAsStateWithLifecycle()
    val user by container.auth.currentUser.collectAsStateWithLifecycle()
    val c = Aghour.colors
    var confirmClear by rememberSaveable { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(c.page)) {
        ScreenTitle(
            title = stringResource(R.string.food_cart),
            subtitle = cart?.let { stringResource(R.string.food_cart_from, it.restaurantName) },
            onBack = onBack,
            actions = {
                // Quiet: emptying the cart is rare, and it asks first.
                if (cart != null) IconButton(onClick = { confirmClear = true }) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = stringResource(R.string.food_clear_cart), tint = c.muted)
                }
            },
        )
        val current = cart
        if (current == null || current.lines.isEmpty()) {
            EmptyCart(onBrowse = { if (current != null) onMenu(current.restaurantSlug) else onBack() })
            return@Column
        }
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (current.lines.any { it.menuItemId in flagged }) {
                item(key = "refused") { ErrorBanner(stringResource(R.string.food_items_refused)) }
            }
            items(current.lines, key = { it.key }) { line ->
                CartLineRow(
                    line = line,
                    onQuantity = { vm.setQuantity(line.key, it) },
                    maxQuantity = CartStore.MAX_ITEMS - (current.itemCount - line.quantity),
                    unavailable = line.menuItemId in flagged,
                    modifier = Modifier.animateItem(),
                )
            }
            item(key = "menu") { AddMoreRow(onClick = { onMenu(current.restaurantSlug) }) }
            item(key = "totals") { Totals(current) }
        }
        // The total stays in sight next to the button, whatever the scroll.
        Row(
            Modifier.fillMaxWidth().background(c.surface).navigationBarsPadding().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.padding(end = 14.dp)) {
                Text(stringResource(R.string.food_total), color = c.muted, fontSize = 12.sp)
                Text(egp(current.totalCents), color = c.ink, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
            }
            GoldButton(
                text = stringResource(if (user == null) R.string.food_sign_in_to_order else R.string.food_go_to_checkout),
                onClick = onCheckout,
                // Refused items go first: DorfSys would refuse the order again.
                enabled = current.lines.none { it.menuItemId in flagged },
                modifier = Modifier.weight(1f),
            )
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(stringResource(R.string.food_clear_cart)) },
            confirmButton = {
                TextButton(onClick = { confirmClear = false; vm.clear() }) { Text(stringResource(R.string.food_clear_cart), color = c.bad) }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text(stringResource(R.string.cancel), color = c.ink) } },
            containerColor = c.surface,
            titleContentColor = c.ink,
        )
    }
}

@Composable
private fun CartLineRow(line: CartLine, onQuantity: (Int) -> Unit, maxQuantity: Int, unavailable: Boolean, modifier: Modifier = Modifier) {
    val c = Aghour.colors
    SurfaceCard(modifier, padding = 12.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(line.name, color = c.ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                val details = listOfNotNull(line.variantName) + line.optionNames
                if (details.isNotEmpty()) Text(details.joinToString("، "), color = c.muted, fontSize = 13.sp)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(egp(line.totalCents), color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    // "٥٠ ج.م × ٢": how the line's total is made, once there is more than one.
                    if (line.quantity > 1) {
                        Text(
                            stringResource(R.string.food_unit_times, egp(line.unitPriceCents), arabicNumber(line.quantity.toLong())),
                            color = c.muted,
                            fontSize = 12.sp,
                        )
                    }
                }
                if (unavailable) Text(stringResource(R.string.food_line_unavailable), color = c.bad, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(8.dp))
            // Down to 0 here: the last one removes the line.
            QuantityStepper(quantity = line.quantity, onChange = onQuantity, max = maxQuantity, min = 0)
        }
    }
}

/** «زوّد من المنيو»: back to this restaurant's menu, right under the items. */
@Composable
private fun AddMoreRow(onClick: () -> Unit) {
    val c = Aghour.colors
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(28.dp).clip(CircleShape).background(c.primary.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Add, contentDescription = null, tint = c.brand, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(10.dp))
        Text(stringResource(R.string.food_add_more), color = c.brand, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
}

/** An empty cart: a picture, one line, and the way back to the restaurants (or the menu). */
@Composable
private fun EmptyCart(onBrowse: () -> Unit) {
    val c = Aghour.colors
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(Modifier.size(88.dp).clip(CircleShape).background(c.surface2), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.ShoppingCart, contentDescription = null, tint = c.muted, modifier = Modifier.size(40.dp))
        }
        Text(stringResource(R.string.food_cart_empty), color = c.ink, fontSize = 15.sp, textAlign = TextAlign.Center)
        GhostButton(stringResource(R.string.food_browse_restaurants), onClick = onBrowse)
    }
}

@Composable
internal fun Totals(cart: Cart) {
    val c = Aghour.colors
    SurfaceCard(padding = 14.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TotalRow(stringResource(R.string.food_subtotal), egp(cart.subtotalCents))
            TotalRow(stringResource(R.string.food_delivery), if (cart.deliveryFeeCents == 0) stringResource(R.string.food_free_delivery) else egp(cart.deliveryFeeCents))
            if (cart.serviceFeeCents > 0) TotalRow(stringResource(R.string.food_service), egp(cart.serviceFeeCents))
            HorizontalDivider(color = c.line)
            TotalRow(stringResource(R.string.food_total), egp(cart.totalCents), bold = true)
            Text(stringResource(R.string.food_total_note), color = c.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
        }
    }
}

@Composable
private fun TotalRow(label: String, value: String, bold: Boolean = false) {
    val c = Aghour.colors
    val weight = if (bold) FontWeight.ExtraBold else FontWeight.Normal
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = c.ink, fontSize = if (bold) 16.sp else 14.sp, fontWeight = weight, modifier = Modifier.weight(1f))
        Text(value, color = c.ink, fontSize = if (bold) 16.sp else 14.sp, fontWeight = weight)
    }
}
