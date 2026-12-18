package com.aghourservices.ui.food

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.DeliveryDining
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material3.Icon
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.graphicsLayer
import com.aghourservices.ui.components.Badge
import com.aghourservices.ui.components.BadgeTone
import com.aghourservices.ui.components.arabicNumber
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import com.aghourservices.R
import com.aghourservices.data.food.CartStore
import com.aghourservices.data.food.FoodItemDto
import com.aghourservices.data.food.FoodMenuDto
import com.aghourservices.data.food.FoodRestaurantDto
import com.aghourservices.ui.components.FilterChipsRow
import com.aghourservices.ui.components.MessageBox
import com.aghourservices.ui.components.ScreenTitle
import com.aghourservices.ui.components.SkeletonRows
import com.aghourservices.ui.components.appContainer
import com.aghourservices.ui.components.asHeading
import com.aghourservices.ui.components.egp
import com.aghourservices.ui.theme.Aghour
import kotlinx.coroutines.launch

/**
 * One restaurant's menu, from DorfSys. Categories are chips that jump to their section. A tap on
 * an item adds it, or opens [ItemSheet] when it has sizes or extras. A closed restaurant shows the
 * same menu with nothing to add.
 *
 * [onCart] is null when this user may browse but not order yet (`food_ordering` is off for them):
 * no cart, nothing to add, and a note that ordering is coming.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MenuScreen(slug: String, onBack: () -> Unit, onCart: (() -> Unit)?) {
    val container = appContainer()
    val vm: MenuViewModel = viewModel(key = "menu-$slug") { MenuViewModel(slug, container.food, container.cart) }
    val state by vm.state.collectAsStateWithLifecycle()
    val cart by container.cart.cart.collectAsStateWithLifecycle()
    val c = Aghour.colors
    val snackbar = remember { SnackbarHostState() }

    val added = stringResource(R.string.food_added)
    val full = stringResource(R.string.food_cart_full, CartStore.MAX_ITEMS)
    LaunchedEffect(state.notice) {
        val notice = state.notice ?: return@LaunchedEffect
        vm.noticeShown()
        snackbar.showSnackbar(if (notice == MenuNotice.Added) added else full)
    }

    // How many of each item this restaurant's cart holds, for the «في السلة» marks on the menu.
    val inCart = remember(cart, slug) {
        cart?.takeIf { it.restaurantSlug == slug }?.lines.orEmpty()
            .groupBy { it.menuItemId }.mapValues { (_, lines) -> lines.sumOf { it.quantity } }
    }

    Box(Modifier.fillMaxSize().background(c.page)) {
        Column(Modifier.fillMaxSize()) {
            ScreenTitle(
                title = state.restaurant?.displayName ?: "",
                onBack = onBack,
                actions = { onCart?.let { CartButton(count = cart?.itemCount ?: 0, onClick = it) } },
            )
            PullToRefreshBox(
                isRefreshing = state.refreshing,
                onRefresh = vm::refresh,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) {
                val restaurant = state.restaurant
                val menu = state.menu
                when {
                    state.loading -> SkeletonRows(modifier = Modifier.padding(16.dp))
                    restaurant == null || menu == null -> MessageBox(state.error ?: "", onRetry = vm::reload)
                    else -> MenuContent(
                        restaurant, menu, state.offline,
                        ordering = onCart != null,
                        canOrder = state.canOrder && onCart != null,
                        inCart = inCart,
                        onItem = vm::onItem,
                    )
                }
            }
            // This restaurant's cart, one tap away: slides up with the first item.
            if (onCart != null) {
                val ours = cart?.takeIf { it.restaurantSlug == slug && it.lines.isNotEmpty() }
                AnimatedVisibility(
                    visible = ours != null,
                    enter = slideInVertically { it } + fadeIn(),
                    exit = slideOutVertically { it } + fadeOut(),
                ) {
                    // Keeps the last numbers while it slides away.
                    val shown = remember { mutableStateOf(ours) }
                    if (ours != null) shown.value = ours
                    shown.value?.let { CartBar(count = it.itemCount, totalCents = it.subtotalCents, onClick = onCart) }
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 80.dp))
    }

    state.choosing?.let { choice ->
        ItemSheet(
            choice = choice,
            onChange = vm::updateChoice,
            onAdd = vm::addChoice,
            onDismiss = vm::dismissChoice,
        )
    }
    state.confirmReplace?.let { (otherName, _) ->
        AlertDialog(
            onDismissRequest = vm::dismissReplace,
            title = { Text(stringResource(R.string.food_other_restaurant_title)) },
            text = { Text(stringResource(R.string.food_other_restaurant_body, otherName)) },
            confirmButton = {
                TextButton(onClick = vm::confirmReplace) { Text(stringResource(R.string.food_other_restaurant_confirm), color = c.brand) }
            },
            dismissButton = { TextButton(onClick = vm::dismissReplace) { Text(stringResource(R.string.cancel), color = c.ink) } },
            containerColor = c.surface,
            titleContentColor = c.ink,
            textContentColor = c.ink,
        )
    }
}

@Composable
private fun MenuContent(
    restaurant: FoodRestaurantDto,
    menu: FoodMenuDto,
    offline: Boolean,
    ordering: Boolean,
    canOrder: Boolean,
    inCart: Map<Long, Int>,
    onItem: (FoodItemDto) -> Unit,
) {
    val c = Aghour.colors
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val categories = menu.categories.filter { it.items.isNotEmpty() }
    // Header rows before the first category: the restaurant card, and the offline / closed / soon notes.
    // Browsing only: "ordering soon" in place of "closed", which would promise an order later today.
    val note = when {
        !ordering -> R.string.food_ordering_soon_note
        !restaurant.canOrder -> R.string.food_closed_note
        else -> null
    }
    val leading = 1 + (if (offline) 1 else 0) + (if (note != null) 1 else 0)
    // Where each category's header sits in the list, to jump there from its chip.
    val headerIndex = remember(categories, leading) {
        var index = leading
        categories.associate { category -> (category.id to index).also { index += 1 + category.items.size } }
    }
    val current by remember(headerIndex) {
        derivedStateOf {
            val first = list.firstVisibleItemIndex
            headerIndex.entries.lastOrNull { it.value <= first }?.key ?: categories.firstOrNull()?.id
        }
    }

    Column(Modifier.fillMaxSize()) {
        if (categories.size > 1) {
            FilterChipsRow(
                options = categories.map { it.id to it.name },
                selected = current,
                onSelect = { id -> headerIndex[id]?.let { scope.launch { list.animateScrollToItem(it) } } },
                minTouchTarget = true,
            )
        }
        if (categories.isEmpty()) {
            MessageBox(stringResource(R.string.food_menu_empty))
            return
        }
        LazyColumn(
            Modifier.fillMaxSize(),
            state = list,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "restaurant") { RestaurantHeader(restaurant) }
            if (offline) item(key = "offline") { OfflineBanner() }
            note?.let { item(key = "note") { MenuNote(it) } }
            categories.forEach { category ->
                item(key = "category-${category.id}") {
                    Text(
                        category.name,
                        color = c.ink,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(top = 12.dp, bottom = 2.dp).asHeading(),
                    )
                }
                category.items.forEach { item ->
                    item(key = "item-${category.id}-${item.id}") { MenuItemRow(item, canOrder, inCart[item.id] ?: 0) { onItem(item) } }
                }
            }
        }
    }
}

/** The restaurant as a card: logo, name, address, and whether it takes orders and what delivery costs. */
@Composable
private fun RestaurantHeader(restaurant: FoodRestaurantDto) {
    val c = Aghour.colors
    val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(c.surface).border(1.dp, c.line, shape).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RestaurantLogo(restaurant.logoUrl, 68.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(restaurant.displayName, color = c.ink, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            restaurant.address?.takeIf { it.isNotBlank() }?.let {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Place, contentDescription = null, tint = c.muted, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(3.dp))
                    Text(it, color = c.muted, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OpenBadge(restaurant.canOrder)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.DeliveryDining, contentDescription = null, tint = c.brand, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(3.dp))
                    Text(deliveryFeeText(restaurant.deliveryFeeCents), color = c.ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun MenuNote(@StringRes text: Int) {
    val c = Aghour.colors
    Text(
        stringResource(text),
        color = c.ink,
        fontSize = 13.sp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(c.highlight)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    )
}

/**
 * Name, description, price ("من …" when sizes differ) and photo, with a round + to add. An item
 * already in the cart is framed in green with how many («٢ في السلة»), so a second tap is a choice,
 * not a surprise. Tappable only while the restaurant takes orders.
 */
@Composable
private fun MenuItemRow(item: FoodItemDto, canOrder: Boolean, inCart: Int, onClick: () -> Unit) {
    val c = Aghour.colors
    val price = if (item.variants.map { it.priceCents }.distinct().size > 1) stringResource(R.string.food_from_price, egp(item.priceCents)) else egp(item.priceCents)
    val shape = RoundedCornerShape(16.dp)
    val photo = item.photoUrl?.takeIf { it.isNotBlank() }
    val addLabel = stringResource(R.string.food_add_item, item.name)
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 88.dp)
            .clip(shape)
            .background(c.surface)
            .border(if (inCart > 0) 1.5.dp else 1.dp, if (inCart > 0) c.primary else c.line, shape)
            .then(if (canOrder) Modifier.clickable(role = Role.Button, onClickLabel = addLabel, onClick = onClick) else Modifier)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(item.name, color = c.ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            if (item.description.isNotBlank()) {
                Text(item.description, color = c.muted, fontSize = 13.sp, lineHeight = 18.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(price, color = c.ink, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                if (inCart > 0) Badge(stringResource(R.string.food_in_cart, arabicNumber(inCart.toLong())), BadgeTone.Green)
            }
        }
        if (photo != null) {
            Spacer(Modifier.width(12.dp))
            Box {
                AsyncImage(
                    model = photo,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(92.dp).clip(RoundedCornerShape(14.dp)).background(c.surface2),
                )
                if (canOrder) AddCircle(Modifier.align(Alignment.BottomEnd).offset(x = 6.dp, y = 6.dp))
            }
        } else if (canOrder) {
            Spacer(Modifier.width(12.dp))
            AddCircle()
        }
    }
}

/** The round green + on a menu item (the whole row is the button; this only shows it). */
@Composable
private fun AddCircle(modifier: Modifier = Modifier) {
    val c = Aghour.colors
    Box(
        modifier.size(34.dp).clip(CircleShape).background(c.primary).border(2.dp, c.surface, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Filled.Add, contentDescription = null, tint = c.onPrimary, modifier = Modifier.size(20.dp))
    }
}

/** "شوف السلة": the item count and the items' total, over the bottom of the menu. */
@Composable
private fun CartBar(count: Int, totalCents: Int, onClick: () -> Unit) {
    val c = Aghour.colors
    Row(
        Modifier
            .fillMaxWidth()
            .background(c.page)
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(c.primary)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The count pops when an item is added: the feedback is where the eye goes next.
        val bump = remember { Animatable(1f) }
        LaunchedEffect(count) {
            bump.snapTo(1.25f)
            bump.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
        }
        Box(
            Modifier
                .graphicsLayer { scaleX = bump.value; scaleY = bump.value }
                .size(28.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(c.onPrimary.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center,
        ) { Text(arabicNumber(count.toLong()), color = c.onPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp) }
        Spacer(Modifier.width(12.dp))
        Text(stringResource(R.string.food_view_cart), color = c.onPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f))
        Text(egp(totalCents), color = c.onPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
    }
}
