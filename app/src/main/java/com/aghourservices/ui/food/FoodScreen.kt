package com.aghourservices.ui.food

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import com.aghourservices.R
import com.aghourservices.data.food.FoodRestaurantDto
import com.aghourservices.ui.components.Badge
import com.aghourservices.ui.components.BadgeTone
import com.aghourservices.ui.components.BrandMark
import com.aghourservices.ui.components.MessageBox
import com.aghourservices.ui.components.SkeletonRows
import com.aghourservices.ui.components.StatusBarIcons
import com.aghourservices.ui.components.SurfaceCard
import com.aghourservices.ui.components.appContainer
import com.aghourservices.ui.components.asHeading
import com.aghourservices.ui.components.egp
import com.aghourservices.ui.theme.Aghour

/** The Food Delivery tab: the DorfSys restaurants listed in Aghour, open ones first. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FoodScreen(onRestaurant: (FoodRestaurantDto) -> Unit, onCart: (() -> Unit)?, onBack: () -> Unit) {
    val container = appContainer()
    val vm: FoodViewModel = viewModel { FoodViewModel(container.food) }
    val state by vm.state.collectAsStateWithLifecycle()
    val cart by container.cart.cart.collectAsStateWithLifecycle()
    val c = Aghour.colors
    StatusBarIcons()

    Column(Modifier.fillMaxSize().background(c.page)) {
        Row(
            Modifier.statusBarsPadding().padding(start = 4.dp, end = 12.dp, top = 12.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Opened from Home or Explore (no longer a tab): a way back.
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.back), tint = c.ink)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    stringResource(R.string.food_title),
                    color = c.ink,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.asHeading(),
                )
                Text(stringResource(R.string.food_subtitle), color = c.muted, fontSize = 13.sp)
            }
            onCart?.let { CartButton(count = cart?.itemCount ?: 0, onClick = it) }
        }
        PullToRefreshBox(
            isRefreshing = state.refreshing,
            onRefresh = vm::refresh,
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) {
            when {
                state.loading -> SkeletonRows(modifier = Modifier.padding(16.dp))
                state.error != null && state.restaurants.isEmpty() -> MessageBox(state.error!!, onRetry = vm::reload)
                state.restaurants.isEmpty() -> MessageBox(stringResource(R.string.food_empty))
                else -> LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (state.offline) item(key = "offline") { OfflineBanner() }
                    items(state.restaurants, key = { it.slug }) { restaurant ->
                        RestaurantRow(restaurant) { onRestaurant(restaurant) }
                    }
                }
            }
        }
    }
}

@Composable
private fun RestaurantRow(restaurant: FoodRestaurantDto, onClick: () -> Unit) {
    val c = Aghour.colors
    SurfaceCard(onClick = onClick, padding = 12.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RestaurantLogo(restaurant.logoUrl, 56.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    restaurant.displayName,
                    color = c.ink,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                restaurant.address?.takeIf { it.isNotBlank() }?.let {
                    Text(it, color = c.muted, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OpenBadge(restaurant.canOrder)
                    Text(deliveryFeeText(restaurant.deliveryFeeCents), color = c.muted, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
internal fun OpenBadge(open: Boolean) {
    if (open) Badge(stringResource(R.string.food_open), BadgeTone.Green)
    else Badge(stringResource(R.string.food_closed), BadgeTone.Gray)
}

@Composable
internal fun deliveryFeeText(cents: Int): String =
    if (cents == 0) stringResource(R.string.food_free_delivery) else stringResource(R.string.food_delivery_fee, egp(cents))

/** The restaurant's logo from DorfSys (an absolute URL), or the app's mark when it has none. */
@Composable
internal fun RestaurantLogo(url: String?, size: Dp) {
    val c = Aghour.colors
    Box(
        Modifier.size(size).clip(RoundedCornerShape(size * 0.28f)).background(c.surface2),
        contentAlignment = Alignment.Center,
    ) {
        if (url.isNullOrBlank()) {
            BrandMark(Modifier.size(size * 0.6f), alpha = 0.4f)
        } else {
            AsyncImage(model = url, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
    }
}

/** The cart icon with the number of items on it; the number is hidden while the cart is empty. */
@Composable
internal fun CartButton(count: Int, onClick: () -> Unit) {
    val c = Aghour.colors
    val description = stringResource(R.string.food_cart_description, count)
    Box(
        Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Outlined.ShoppingCart, contentDescription = null, tint = c.ink, modifier = Modifier.size(24.dp))
        if (count > 0) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = (-4).dp, y = 6.dp)
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(c.primary)
                    .clearAndSetSemantics {},
                contentAlignment = Alignment.Center,
            ) {
                Text(count.toString(), color = c.onPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
internal fun OfflineBanner() {
    val c = Aghour.colors
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(c.surface2)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(Icons.Outlined.CloudOff, contentDescription = null, tint = c.muted, modifier = Modifier.size(20.dp))
        Text(stringResource(R.string.food_offline), color = c.ink, fontSize = 13.sp)
    }
}
