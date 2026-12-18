package com.aghourservices.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.DeliveryDining
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.aghourservices.R
import com.aghourservices.data.food.FoodOrderSummaryDto
import com.aghourservices.data.food.FoodRepository
import com.aghourservices.data.remote.ApiResult
import com.aghourservices.ui.components.appContainer
import com.aghourservices.ui.components.arabicNumber
import com.aghourservices.ui.food.foodStatusLabel
import com.aghourservices.ui.theme.Aghour
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Food delivery's entry points on Home, when the dashboard turns it on. [onOpen] opens the
 * restaurants; [onCart] (ordering on) and [onOrder] (ordering on and signed in) light up the strip
 * under the card. Null callbacks hide what they would open.
 */
class HomeFoodActions(
    val onOpen: () -> Unit,
    val onCart: (() -> Unit)?,
    val onOrder: ((trackingToken: String, restaurantName: String) -> Unit)?,
)

/** The newest order still on its way, from DorfSys «طلباتي»; null when there is none (or offline). */
class ActiveFoodOrderViewModel(private val food: FoodRepository) : ViewModel() {
    private val _order = MutableStateFlow<FoodOrderSummaryDto?>(null)
    val order: StateFlow<FoodOrderSummaryDto?> = _order.asStateFlow()

    private var loading = false

    /** One request per Home visit; a failure keeps what was shown (the order screen is the source of truth). */
    fun load() {
        if (loading) return
        loading = true
        viewModelScope.launch {
            (food.myOrders() as? ApiResult.Success)?.let { r -> _order.value = r.data.orders.firstOrNull { !it.isFinal } }
            loading = false
        }
    }
}

/**
 * The food card at the top of Home: green (an action), a gold delivery mark, «توصيل أكل» and a short
 * line. Under it, one strip at most: the order on its way (most useful: people come back to check it),
 * else the cart waiting to be ordered.
 */
@Composable
fun HomeFoodCard(actions: HomeFoodActions, modifier: Modifier = Modifier) {
    val c = Aghour.colors
    val container = appContainer()
    val cart by container.cart.cart.collectAsStateWithLifecycle()
    val orderVm: ActiveFoodOrderViewModel? = actions.onOrder?.let { viewModel { ActiveFoodOrderViewModel(container.food) } }
    val activeOrder = orderVm?.order?.collectAsStateWithLifecycle()?.value
    if (orderVm != null) {
        LifecycleResumeEffect(orderVm) {
            orderVm.load()
            onPauseOrDispose {}
        }
    }
    val shape = RoundedCornerShape(20.dp)

    Column(modifier.fillMaxWidth().clip(shape).border(1.dp, c.line, shape).background(c.surface)) {
        Row(
            Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(listOf(c.primary, c.primary.copy(alpha = 0.82f))))
                .clickable(role = Role.Button, onClick = actions.onOpen)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(52.dp).clip(CircleShape).background(c.gold), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.DeliveryDining, contentDescription = null, tint = c.onGold, modifier = Modifier.size(30.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(R.string.food_title), color = c.onPrimary, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
                Text(
                    stringResource(R.string.food_home_subtitle),
                    color = c.onPrimary.copy(alpha = 0.85f),
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            Row(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(c.onPrimary)
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.food_home_order), color = c.primary, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(4.dp))
                Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null, tint = c.primary, modifier = Modifier.size(16.dp))
            }
        }

        val currentCart = cart
        when {
            activeOrder != null && actions.onOrder != null -> FoodStrip(
                icon = Icons.Outlined.Restaurant,
                text = stringResource(
                    R.string.food_home_active_order,
                    activeOrder.restaurantName,
                    stringResource(foodStatusLabel(activeOrder.status)),
                ),
                action = stringResource(R.string.food_home_track),
                onClick = { actions.onOrder.invoke(activeOrder.trackingToken, activeOrder.restaurantName) },
            )
            currentCart != null && currentCart.itemCount > 0 && actions.onCart != null -> FoodStrip(
                icon = Icons.Outlined.ShoppingCart,
                text = stringResource(R.string.food_home_cart, arabicNumber(currentCart.itemCount.toLong()), currentCart.restaurantName),
                action = stringResource(R.string.food_home_open_cart),
                onClick = actions.onCart,
            )
        }
    }
}

/** A line under the card: an icon, what is waiting, and the action in green. */
@Composable
private fun FoodStrip(icon: ImageVector, text: String, action: String, onClick: () -> Unit) {
    val c = Aghour.colors
    Row(
        Modifier
            .fillMaxWidth()
            .background(c.highlight)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = c.goldInk, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, color = c.ink, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(8.dp))
        Text(action, color = c.brand, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
    }
}
