package com.aghourservices.data.food

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

private val Context.cartDataStore by preferencesDataStore(name = "food_cart")

/**
 * One line of the cart: an item with the size and extras picked. Names and prices are a copy of
 * the menu at the time it was added, for showing the cart; the ids are what an order sends
 * (DorfSys `items[]`: `menu_item_id`, `variant_id`, `option_ids`, `quantity`), and DorfSys prices
 * the order itself, so a total here is only an estimate.
 */
@Serializable
data class CartLine(
    val menuItemId: Long,
    val name: String,
    val variantId: Long? = null,
    val variantName: String? = null,
    val optionIds: List<Long> = emptyList(),
    val optionNames: List<String> = emptyList(),
    /** The size's price (or the item's) plus the extras, for one. */
    val unitPriceCents: Int,
    val quantity: Int,
) {
    /** The same item with the same choices is one line: adding it again raises the quantity. */
    val key: String get() = "$menuItemId:${variantId ?: ""}:${optionIds.sorted().joinToString(",")}"
    val totalCents: Int get() = unitPriceCents * quantity
}

/** The cart: one restaurant at a time. Fees are the restaurant's when it was last opened. */
@Serializable
data class Cart(
    val restaurantSlug: String,
    val restaurantName: String,
    val deliveryFeeCents: Int = 0,
    val serviceFeeCents: Int = 0,
    val lines: List<CartLine> = emptyList(),
) {
    val itemCount: Int get() = lines.sumOf { it.quantity }
    val subtotalCents: Int get() = lines.sumOf { it.totalCents }
    val totalCents: Int get() = subtotalCents + deliveryFeeCents + serviceFeeCents
}

sealed interface AddToCartResult {
    data object Added : AddToCartResult
    /** The cart holds another restaurant's items: ask, then [CartStore.add] with replace = true. */
    data class OtherRestaurant(val restaurantName: String) : AddToCartResult
    /** DorfSys takes at most [CartStore.MAX_ITEMS] items in one order. */
    data object Full : AddToCartResult
}

/**
 * The food cart, kept on disk so it is still there after the app is closed. It is not tied to the
 * signed-in user: a guest fills it, then signs in to order, and finds it still there.
 */
class CartStore(context: Context, private val json: Json, scope: CoroutineScope) {

    private val store = context.applicationContext.cartDataStore

    /** null when empty (or while it loads from disk). */
    val cart: StateFlow<Cart?> = store.data
        .map { prefs -> prefs[CART]?.let { saved -> runCatching { json.decodeFromString<Cart>(saved) }.getOrNull() } }
        .stateIn(scope, SharingStarted.Eagerly, null)

    private val _flagged = MutableStateFlow<Set<Long>>(emptySet())

    /**
     * Menu items DorfSys refused at checkout (`item_unavailable` / `invalid_options`): the cart marks
     * their lines until they are removed. In memory only: after a restart the next attempt says again.
     */
    val flagged: StateFlow<Set<Long>> = _flagged.asStateFlow()

    fun flag(menuItemIds: Set<Long>) {
        _flagged.value = menuItemIds
    }

    /** Keeps the flags of items still in the cart: removing a line is how the user fixes it. */
    private fun pruneFlags(lines: List<CartLine>) {
        val left = lines.mapTo(HashSet()) { it.menuItemId }
        _flagged.update { flags -> flags.filterTo(HashSet()) { it in left } }
    }

    /**
     * Adds [line] for [restaurant]. A cart from another restaurant is kept and [AddToCartResult.OtherRestaurant]
     * returned, unless [replace] says the user agreed to empty it.
     */
    suspend fun add(restaurant: FoodRestaurantDto, line: CartLine, replace: Boolean = false): AddToCartResult {
        var result: AddToCartResult = AddToCartResult.Added
        store.edit { prefs ->
            val current = read(prefs[CART])
            if (current != null && current.restaurantSlug != restaurant.slug && current.lines.isNotEmpty() && !replace) {
                result = AddToCartResult.OtherRestaurant(current.restaurantName)
                return@edit
            }
            val base = current?.takeIf { it.restaurantSlug == restaurant.slug }?.lines.orEmpty()
            if (base.isEmpty()) _flagged.value = emptySet()
            if (base.sumOf { it.quantity } + line.quantity > MAX_ITEMS) {
                result = AddToCartResult.Full
                return@edit
            }
            val existing = base.firstOrNull { it.key == line.key }
            val lines = if (existing == null) base + line
            else base.map { if (it.key == line.key) it.copy(quantity = it.quantity + line.quantity, unitPriceCents = line.unitPriceCents) else it }
            write(prefs, restaurant.toCart(lines))
        }
        return result
    }

    /** New fees or name from the restaurant just opened, if it is the cart's. */
    suspend fun updateRestaurant(restaurant: FoodRestaurantDto) {
        store.edit { prefs ->
            val current = read(prefs[CART]) ?: return@edit
            if (current.restaurantSlug == restaurant.slug) write(prefs, restaurant.toCart(current.lines))
        }
    }

    /** Sets a line's quantity; 0 removes it, and the last line removed empties the cart. */
    suspend fun setQuantity(key: String, quantity: Int) {
        store.edit { prefs ->
            val current = read(prefs[CART]) ?: return@edit
            val others = current.lines.filter { it.key != key }.sumOf { it.quantity }
            val capped = quantity.coerceIn(0, MAX_ITEMS - others)
            val lines = current.lines.mapNotNull { if (it.key != key) it else if (capped == 0) null else it.copy(quantity = capped) }
            if (lines.isEmpty()) prefs.remove(CART) else write(prefs, current.copy(lines = lines))
            pruneFlags(lines)
        }
    }

    suspend fun clear() {
        store.edit { it.remove(CART) }
        _flagged.value = emptySet()
    }

    private fun read(saved: String?): Cart? = saved?.let { runCatching { json.decodeFromString<Cart>(it) }.getOrNull() }

    private fun write(prefs: androidx.datastore.preferences.core.MutablePreferences, cart: Cart) {
        prefs[CART] = json.encodeToString(Cart.serializer(), cart)
    }

    private fun FoodRestaurantDto.toCart(lines: List<CartLine>) = Cart(
        restaurantSlug = slug,
        restaurantName = displayName,
        deliveryFeeCents = deliveryFeeCents,
        serviceFeeCents = serviceFeeCents,
        lines = lines,
    )

    companion object {
        /** DorfSys's cap on the items in one online order (MaxOnlineOrderItems). */
        const val MAX_ITEMS = 30
        private val CART = stringPreferencesKey("cart_json")
    }
}
