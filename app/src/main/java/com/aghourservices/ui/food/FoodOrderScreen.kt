package com.aghourservices.ui.food

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.DeliveryDining
import androidx.compose.material.icons.outlined.HourglassTop
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.aghourservices.R
import com.aghourservices.data.food.FoodOrderDto
import com.aghourservices.data.food.FoodOrderLineDto
import com.aghourservices.data.food.FoodOrderStatus
import com.aghourservices.ui.components.ErrorBanner
import com.aghourservices.ui.components.GhostButton
import com.aghourservices.ui.components.GoldButton
import com.aghourservices.ui.components.MessageBox
import com.aghourservices.ui.components.ScreenTitle
import com.aghourservices.ui.components.SkeletonRows
import com.aghourservices.ui.components.SurfaceCard
import com.aghourservices.ui.components.appContainer
import com.aghourservices.ui.components.egp
import com.aghourservices.ui.components.formatClock
import com.aghourservices.ui.components.openDialer
import com.aghourservices.ui.theme.Aghour

/**
 * One order's live status: what it is now, the timeline of steps reached, the items and totals, a
 * call button, and cancel while it is still `pending`. The screen refreshes itself only while
 * visible ([FoodOrderViewModel.watch] runs inside `repeatOnLifecycle(STARTED)`), and a push for the
 * order refreshes it at once. DorfSys sends no delivery address here, so none is shown.
 */
@Composable
fun FoodOrderScreen(trackingToken: String, restaurantName: String?, onBack: () -> Unit) {
    val container = appContainer()
    val notCancellable = stringResource(R.string.food_order_not_cancellable)
    val vm: FoodOrderViewModel = viewModel(key = trackingToken) {
        FoodOrderViewModel(trackingToken, restaurantName, container.food, container.foodOrderUpdates, notCancellable)
    }
    val state by vm.state.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(vm) { lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { vm.watch() } }

    val c = Aghour.colors
    val order = state.order
    Column(Modifier.fillMaxSize().background(c.page)) {
        ScreenTitle(
            title = order?.restaurantName?.takeIf { it.isNotBlank() } ?: state.restaurantName ?: stringResource(R.string.food_order_title),
            onBack = onBack,
        )
        when {
            order != null -> OrderBody(order, state, vm)
            state.notFound -> MessageBox(stringResource(R.string.food_order_not_found))
            state.error != null -> MessageBox(state.error!!, onRetry = vm::refresh)
            else -> SkeletonRows(3, Modifier.padding(16.dp))
        }
    }

    if (state.confirmCancel) {
        AlertDialog(
            onDismissRequest = vm::dismissCancel,
            containerColor = c.surface,
            title = { Text(stringResource(R.string.food_order_cancel_title), color = c.ink) },
            text = { Text(stringResource(R.string.food_order_cancel_body), color = c.muted) },
            confirmButton = { TextButton(onClick = vm::cancel) { Text(stringResource(R.string.food_order_cancel_yes), color = c.brand) } },
            dismissButton = { TextButton(onClick = vm::dismissCancel) { Text(stringResource(R.string.food_order_cancel_no), color = c.muted) } },
        )
    }
}

@Composable
private fun OrderBody(order: FoodOrderDto, state: FoodOrderUiState, vm: FoodOrderViewModel) {
    val c = Aghour.colors
    val context = LocalContext.current
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ErrorBanner(state.message)
        StatusCard(order)
        if (order.status == FoodOrderStatus.OUT_FOR_DELIVERY) {
            DriverMapCard(state.tracking, state.driverPosition, state.driverStale, order.deliveryLat, order.deliveryLng)
        }
        SurfaceCard(padding = 16.dp) {
            Text(stringResource(R.string.food_order_timeline), color = c.ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            OrderTimeline(order)
        }
        order.deliveryAddress?.takeIf { it.isNotBlank() }?.let { AddressCard(it) }
        ItemsCard(order)
        order.restaurantPhone?.takeIf { it.isNotBlank() }?.let { phone ->
            GhostButton(stringResource(R.string.food_order_call), onClick = { context.openDialer(phone) }, height = 50.dp)
        }
        if (order.status == FoodOrderStatus.PENDING) {
            GoldButton(
                stringResource(R.string.food_order_cancel),
                onClick = vm::askCancel,
                loading = state.cancelling,
                // Cancelling is not an error, but it is the destructive choice: ghost colours, bad text.
                containerColor = c.surface2,
                contentColor = c.bad,
            )
        }
    }
}

@Composable
private fun StatusCard(order: FoodOrderDto) {
    val c = Aghour.colors
    val (icon, tint) = statusIcon(order.status)
    val hint = if (order.status == FoodOrderStatus.CANCELLED) foodCancelReason(order.cancelReason) else foodStatusHint(order.status)
    SurfaceCard(padding = 20.dp) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(40.dp))
            Text(stringResource(foodStatusLabel(order.status)), color = c.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            hint?.let { Text(stringResource(it), color = c.muted, fontSize = 14.sp, textAlign = TextAlign.Center) }
        }
    }
}

/** Where the order goes, as typed at checkout. Shown only when DorfSys sends it. */
@Composable
private fun AddressCard(address: String) {
    val c = Aghour.colors
    SurfaceCard(padding = 16.dp) {
        Text(stringResource(R.string.food_address), color = c.ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Outlined.Place, contentDescription = null, tint = c.muted, modifier = Modifier.size(20.dp))
            Text(address, color = c.ink, fontSize = 14.sp)
        }
    }
}

/** Gold while waiting on the restaurant, green on its way, ok when delivered, muted when cancelled (never red). */
@Composable
private fun statusIcon(status: String): Pair<ImageVector, Color> {
    val c = Aghour.colors
    return when (status) {
        FoodOrderStatus.PENDING -> Icons.Outlined.HourglassTop to c.gold
        FoodOrderStatus.OUT_FOR_DELIVERY -> Icons.Outlined.DeliveryDining to c.brand
        FoodOrderStatus.DELIVERED -> Icons.Outlined.CheckCircle to c.ok
        FoodOrderStatus.CANCELLED -> Icons.Outlined.Cancel to c.muted
        else -> Icons.Outlined.Restaurant to c.brand
    }
}

/** A dot per step with a line to the next: filled once the order reached it, with the time. */
@Composable
private fun OrderTimeline(order: FoodOrderDto) {
    val c = Aghour.colors
    val cancelled = order.status == FoodOrderStatus.CANCELLED
    // A cancelled order keeps only the steps it reached, then ends in "cancelled".
    val steps = if (cancelled) FoodOrderStatus.STEPS.filter { order.steps[it] != null } else FoodOrderStatus.STEPS
    val rows = steps + if (cancelled) listOf(FoodOrderStatus.CANCELLED) else emptyList()
    Column {
        rows.forEachIndexed { index, step ->
            val time = order.steps[step]
            val reached = time != null || (step == order.status)
            val isCurrent = step == order.status
            val last = index == rows.lastIndex
            val nextReached = !last && rows[index + 1].let { order.steps[it] != null || it == order.status }
            val dotColor = if (step == FoodOrderStatus.CANCELLED) c.muted else c.primary
            Row(Modifier.fillMaxWidth().height(40.dp), verticalAlignment = Alignment.Top) {
                Column(Modifier.width(16.dp).fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier.padding(top = 4.dp).size(12.dp).clip(CircleShape)
                            .then(if (reached) Modifier.background(dotColor) else Modifier.border(2.dp, c.line, CircleShape)),
                    )
                    if (!last) {
                        Box(Modifier.width(2.dp).weight(1f).background(if (reached && nextReached) c.primary else c.line))
                    }
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    stringResource(foodStatusLabel(step)),
                    color = if (reached) c.ink else c.muted,
                    fontSize = 14.sp,
                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                    modifier = Modifier.weight(1f),
                )
                if (time != null) Text(formatClock(time), color = c.muted, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun ItemsCard(order: FoodOrderDto) {
    val c = Aghour.colors
    SurfaceCard(padding = 16.dp) {
        Text(stringResource(R.string.food_order_items), color = c.ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            order.items.forEach { LineRow(it) }
        }
        Spacer(Modifier.height(10.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(c.line))
        Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            AmountRow(stringResource(R.string.food_subtotal), order.subtotalCents)
            if (order.deliveryFeeCents > 0) AmountRow(stringResource(R.string.food_delivery), order.deliveryFeeCents)
            if (order.serviceFeeCents > 0) AmountRow(stringResource(R.string.food_service), order.serviceFeeCents)
            AmountRow(stringResource(R.string.food_total), order.totalCents, bold = true)
        }
    }
}

@Composable
private fun LineRow(line: FoodOrderLineDto) {
    val c = Aghour.colors
    val extras = listOfNotNull(line.variant?.displayName?.takeIf { it.isNotBlank() }) + line.options.map { it.name }.filter { it.isNotBlank() }
    Row(verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f)) {
            Text("${line.quantity}× ${line.name}", color = c.ink, fontSize = 14.sp)
            if (extras.isNotEmpty()) Text(extras.joinToString("، "), color = c.muted, fontSize = 12.sp)
        }
        Text(egp(line.unitPriceCents * line.quantity), color = c.ink, fontSize = 14.sp)
    }
}

@Composable
private fun AmountRow(label: String, cents: Int, bold: Boolean = false) {
    val c = Aghour.colors
    val weight = if (bold) FontWeight.Bold else FontWeight.Normal
    Row {
        Text(label, color = if (bold) c.ink else c.muted, fontSize = 14.sp, fontWeight = weight, modifier = Modifier.weight(1f))
        Text(egp(cents), color = c.ink, fontSize = 14.sp, fontWeight = weight)
    }
}
