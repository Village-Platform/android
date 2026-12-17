package com.aghourservices.ui.food

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aghourservices.data.food.AddToCartResult
import com.aghourservices.data.food.CartLine
import com.aghourservices.data.food.CartStore
import com.aghourservices.data.food.FoodItemDto
import com.aghourservices.data.food.FoodMenuDto
import com.aghourservices.data.food.FoodRepository
import com.aghourservices.data.food.FoodRestaurantDto
import com.aghourservices.data.remote.ApiResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// ---- The tab: restaurants listed in Aghour ----

data class FoodUiState(
    val restaurants: List<FoodRestaurantDto> = emptyList(),
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val error: String? = null,
    /** No network: [restaurants] is the last list saved, shown under a banner. */
    val offline: Boolean = false,
)

class FoodViewModel(private val food: FoodRepository) : ViewModel() {

    private val _state = MutableStateFlow(FoodUiState())
    val state: StateFlow<FoodUiState> = _state.asStateFlow()
    private var job: Job? = null

    init {
        reload()
    }

    fun reload() {
        _state.update { it.copy(loading = true, error = null) }
        load(fresh = false)
    }

    /** Pull to refresh: keeps the list on screen and asks DorfSys past its 60 s cache. */
    fun refresh() {
        _state.update { it.copy(refreshing = true, error = null) }
        load(fresh = true)
    }

    private fun load(fresh: Boolean) {
        job?.cancel()
        job = viewModelScope.launch {
            when (val result = food.restaurants(fresh)) {
                is ApiResult.Success -> _state.update {
                    it.copy(restaurants = result.data.data, offline = result.data.offline, loading = false, refreshing = false)
                }
                is ApiResult.Failure -> _state.update { it.copy(error = result.message, loading = false, refreshing = false) }
            }
        }
    }
}

// ---- A restaurant's menu, and the choices for one item ----

data class MenuUiState(
    val restaurant: FoodRestaurantDto? = null,
    val menu: FoodMenuDto? = null,
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val error: String? = null,
    val offline: Boolean = false,
    /** The item whose sizes and extras are being chosen (the item sheet), if any. */
    val choosing: ItemChoice? = null,
    /** Asks before emptying a cart from another restaurant: its name, and the line waiting to go in. */
    val confirmReplace: Pair<String, CartLine>? = null,
    /** A one-off message (added, cart full), shown in a snackbar and then cleared. */
    val notice: MenuNotice? = null,
) {
    /** Closed or offline: the menu is shown but nothing can be added. */
    val canOrder: Boolean get() = restaurant?.canOrder == true && !offline
}

sealed interface MenuNotice {
    data object Added : MenuNotice
    data object CartFull : MenuNotice
}

/**
 * The size and extras picked for [item]. The rules are DorfSys's (#42, #187): an item with sizes
 * needs one; a required group needs a pick; a group takes at most `max_choices`, and with 1 it is a
 * radio (picking another replaces the pick).
 */
data class ItemChoice(
    val item: FoodItemDto,
    val variantId: Long? = item.variants.singleOrNull()?.id,
    /** Option ids picked, by group id. */
    val picked: Map<Long, List<Long>> = emptyMap(),
    val quantity: Int = 1,
) {
    val variant get() = item.variants.firstOrNull { it.id == variantId }

    val unitPriceCents: Int
        get() {
            val base = variant?.priceCents ?: item.priceCents
            val extras = item.optionGroups.flatMap { g -> g.options.filter { it.id in picked[g.id].orEmpty() } }.sumOf { it.priceDeltaCents }
            return base + extras
        }

    val totalCents: Int get() = unitPriceCents * quantity

    /** Every rule met: a size when there are sizes, and every required group filled. */
    val complete: Boolean
        get() = (item.variants.isEmpty() || variant != null) &&
            item.optionGroups.all { g -> !g.required || picked[g.id].orEmpty().isNotEmpty() }

    fun toggle(groupId: Long, optionId: Long): ItemChoice {
        val group = item.optionGroups.firstOrNull { it.id == groupId } ?: return this
        val current = picked[groupId].orEmpty()
        val next = when {
            optionId in current -> if (group.required && group.maxChoices == 1) current else current - optionId
            group.maxChoices <= 1 -> listOf(optionId)
            current.size >= group.maxChoices -> current // capped: untick one first
            else -> current + optionId
        }
        return copy(picked = picked + (groupId to next))
    }

    fun toLine(): CartLine {
        val options = item.optionGroups.flatMap { g -> g.options.filter { it.id in picked[g.id].orEmpty() } }
        return CartLine(
            menuItemId = item.id,
            name = item.name,
            variantId = variant?.id,
            variantName = variant?.displayName,
            optionIds = options.map { it.id },
            optionNames = options.map { it.name },
            unitPriceCents = unitPriceCents,
            quantity = quantity,
        )
    }
}

class MenuViewModel(
    private val slug: String,
    private val food: FoodRepository,
    private val cart: CartStore,
) : ViewModel() {

    private val _state = MutableStateFlow(MenuUiState())
    val state: StateFlow<MenuUiState> = _state.asStateFlow()
    private var job: Job? = null

    init {
        reload()
    }

    fun reload() {
        _state.update { it.copy(loading = true, error = null) }
        load(fresh = false)
    }

    fun refresh() {
        _state.update { it.copy(refreshing = true, error = null) }
        load(fresh = true)
    }

    /** The restaurant (open now? fees) and its menu, side by side. */
    private fun load(fresh: Boolean) {
        job?.cancel()
        job = viewModelScope.launch {
            val restaurant = async { food.restaurant(slug, fresh) }
            val menu = async { food.menu(slug, fresh) }
            val r = restaurant.await()
            val m = menu.await()
            when {
                r is ApiResult.Failure -> _state.update { it.copy(error = r.message, loading = false, refreshing = false) }
                m is ApiResult.Failure -> _state.update { it.copy(error = m.message, loading = false, refreshing = false) }
                r is ApiResult.Success && m is ApiResult.Success -> {
                    _state.update {
                        it.copy(
                            restaurant = r.data.data,
                            menu = m.data.data,
                            offline = r.data.offline || m.data.offline,
                            loading = false,
                            refreshing = false,
                        )
                    }
                    // The cart shows this restaurant's current fees.
                    if (!r.data.offline) cart.updateRestaurant(r.data.data)
                }
            }
        }
    }

    /** A tap on an item: straight into the cart when there is nothing to choose, else the item sheet. */
    fun onItem(item: FoodItemDto) {
        if (!_state.value.canOrder) return
        if (item.isSimple) add(ItemChoice(item).toLine()) else _state.update { it.copy(choosing = ItemChoice(item)) }
    }

    fun updateChoice(change: (ItemChoice) -> ItemChoice) {
        _state.update { s -> s.copy(choosing = s.choosing?.let(change)) }
    }

    fun dismissChoice() {
        _state.update { it.copy(choosing = null) }
    }

    fun addChoice() {
        val choice = _state.value.choosing ?: return
        if (!choice.complete) return
        add(choice.toLine())
    }

    /** The user agreed to empty the other restaurant's cart. */
    fun confirmReplace() {
        val (_, line) = _state.value.confirmReplace ?: return
        _state.update { it.copy(confirmReplace = null) }
        add(line, replace = true)
    }

    fun dismissReplace() {
        _state.update { it.copy(confirmReplace = null) }
    }

    fun noticeShown() {
        _state.update { it.copy(notice = null) }
    }

    private fun add(line: CartLine, replace: Boolean = false) {
        val restaurant = _state.value.restaurant ?: return
        viewModelScope.launch {
            when (val result = cart.add(restaurant, line, replace)) {
                AddToCartResult.Added -> _state.update { it.copy(choosing = null, notice = MenuNotice.Added) }
                AddToCartResult.Full -> _state.update { it.copy(notice = MenuNotice.CartFull) }
                is AddToCartResult.OtherRestaurant -> _state.update { it.copy(confirmReplace = result.restaurantName to line) }
            }
        }
    }
}

// ---- The cart ----

class CartViewModel(private val cart: CartStore) : ViewModel() {
    val state = cart.cart
    /** Menu items DorfSys refused at checkout. */
    val flagged = cart.flagged

    fun setQuantity(key: String, quantity: Int) {
        viewModelScope.launch { cart.setQuantity(key, quantity) }
    }

    fun clear() {
        viewModelScope.launch { cart.clear() }
    }
}
