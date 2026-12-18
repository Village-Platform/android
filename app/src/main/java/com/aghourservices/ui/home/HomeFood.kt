package com.aghourservices.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.fillMaxSize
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
 * Food delivery as the first page of «الإعلانات الرئيسية»: the same frame as the dashboard's banners,
 * drawn by the app (green, a gold delivery mark, «توصيل أكل», a line and «اطلب»). A tap opens the
 * restaurants. Fills the page [HomeBannerCarousel] gives it.
 */
@Composable
fun HomeFoodSlide(onOpen: () -> Unit) {
    val c = Aghour.colors
    val title = stringResource(R.string.food_title)
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.linearGradient(listOf(c.primary, c.primary.copy(alpha = 0.78f))))
            .clickable(role = Role.Button, onClickLabel = title, onClick = onOpen),
    ) {
        // A large faint mark in the empty corner above «اطلب»: the slide's picture, in the brand's colours.
        Icon(
            Icons.Outlined.DeliveryDining,
            contentDescription = null,
            tint = c.onPrimary.copy(alpha = 0.12f),
            modifier = Modifier.align(Alignment.TopEnd).offset(x = (-8).dp, y = (-14).dp).size(130.dp),
        )
        Row(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.size(46.dp).clip(CircleShape).background(c.gold), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.DeliveryDining, contentDescription = null, tint = c.onGold, modifier = Modifier.size(28.dp))
                }
                Text(title, color = c.onPrimary, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                Text(
                    stringResource(R.string.food_home_subtitle),
                    color = c.onPrimary.copy(alpha = 0.88f),
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(10.dp))
            Row(
                Modifier
                    .align(Alignment.Bottom)
                    .clip(RoundedCornerShape(50))
                    .background(c.onPrimary)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.food_home_order), color = c.primary, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(4.dp))
                Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null, tint = c.primary, modifier = Modifier.size(16.dp))
            }
        }
    }
}

/**
 * Under the carousel, while it matters: the order on its way (people come back to check it), else
 * the cart waiting to be ordered. Nothing otherwise.
 */
@Composable
fun HomeFoodStrip(actions: HomeFoodActions, modifier: Modifier = Modifier) {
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
    val currentCart = cart
    val shape = RoundedCornerShape(14.dp)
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
            modifier = modifier.clip(shape),
        )
        currentCart != null && currentCart.itemCount > 0 && actions.onCart != null -> FoodStrip(
            icon = Icons.Outlined.ShoppingCart,
            text = stringResource(R.string.food_home_cart, arabicNumber(currentCart.itemCount.toLong()), currentCart.restaurantName),
            action = stringResource(R.string.food_home_open_cart),
            onClick = actions.onCart,
            modifier = modifier.clip(shape),
        )
    }
}

/** One line under the carousel: an icon, what is waiting, and the action in green. */
@Composable
private fun FoodStrip(icon: ImageVector, text: String, action: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = Aghour.colors
    Row(
        modifier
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
