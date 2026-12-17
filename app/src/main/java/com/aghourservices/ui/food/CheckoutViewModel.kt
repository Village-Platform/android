package com.aghourservices.ui.food

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aghourservices.R
import com.aghourservices.data.food.Cart
import com.aghourservices.data.food.CartStore
import com.aghourservices.data.food.CheckoutStore
import com.aghourservices.data.food.DeliveryAddress
import com.aghourservices.data.food.FoodOrderItemRequest
import com.aghourservices.data.food.FoodOrderRequest
import com.aghourservices.data.food.FoodRepository
import com.aghourservices.data.food.PendingOrder
import com.aghourservices.data.food.PlaceOrderResult
import com.aghourservices.data.remote.UserDto
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class CheckoutUiState(
    val cart: Cart? = null,
    val user: UserDto? = null,
    val address: String = "",
    val notes: String = "",
    val lat: Double? = null,
    val lng: Double? = null,
    @StringRes val addressError: Int? = null,
    val placing: Boolean = false,
    /** DorfSys's (or the backend's) message, shown as is. */
    val error: String? = null,
    /** "Try again in …", from `Retry-After`. */
    val retryAfterSeconds: Long? = null,
    /**
     * The last attempt had no clear answer, so an order may exist: the form is read-only and the
     * button resends the same body under the same key. See [PlaceOrderResult.Ambiguous].
     */
    val locked: Boolean = false,
    val event: CheckoutEvent? = null,
    /** Placed: the screen is on its way out, so the emptied cart is not shown on it. */
    val done: Boolean = false,
) {
    val hasPin: Boolean get() = lat != null && lng != null
}

sealed interface CheckoutEvent {
    data class Placed(val trackingToken: String, val restaurantName: String) : CheckoutEvent
    /** DorfSys refused some items: back to the cart, where their lines are marked. */
    data object BackToCart : CheckoutEvent
    /**
     * DorfSys refused the account's phone (not an Egyptian mobile): it comes from the Aghour profile,
     * so the user fixes it there. The error stays on checkout for when they come back.
     */
    data object EditPhone : CheckoutEvent
}

/**
 * Checkout: the address, an optional pin, notes, and placing the order.
 *
 * **One order, however many taps or retries.** Each checkout gets one Idempotency-Key. Before a
 * request leaves, the key and the exact body are written to [CheckoutStore] (write-ahead), and
 * removed once DorfSys answers clearly:
 * - placed: the cart is emptied and the order screen opens;
 * - refused (a 4xx, so no order exists): a new key, and the user may change anything;
 * - no clear answer (network, 5xx): the same key, and the form is locked so the retry sends the
 *   same body. A checkout opened later with the same body (after Back, after the app was killed)
 *   finds the record and reuses the key; DorfSys then answers with the first order.
 */
class CheckoutViewModel(
    private val food: FoodRepository,
    private val cartStore: CartStore,
    private val checkout: CheckoutStore,
    user: StateFlow<UserDto?>,
) : ViewModel() {

    private val _state = MutableStateFlow(CheckoutUiState(cart = cartStore.cart.value, user = user.value))
    val state: StateFlow<CheckoutUiState> = _state.asStateFlow()

    private var idempotencyKey: String = newKey()

    init {
        viewModelScope.launch { cartStore.cart.collect { cart -> _state.update { if (it.done) it else it.copy(cart = cart) } } }
        viewModelScope.launch { user.collect { u -> _state.update { it.copy(user = u) } } }
        user.value?.id?.let { userId ->
            viewModelScope.launch {
                val last = checkout.lastAddress(userId) ?: return@launch
                // Only if the user hasn't started typing meanwhile.
                _state.update { s -> if (s.address.isEmpty()) s.copy(address = last.address, lat = last.lat, lng = last.lng) else s }
            }
        }
    }

    fun setAddress(value: String) = edit { copy(address = value, addressError = null) }

    fun setNotes(value: String) = edit { copy(notes = value) }

    fun setPin(lat: Double, lng: Double) = edit { copy(lat = lat, lng = lng) }

    fun clearPin() = edit { copy(lat = null, lng = null) }

    fun eventHandled() = _state.update { it.copy(event = null) }

    private fun edit(change: CheckoutUiState.() -> CheckoutUiState) {
        _state.update { s -> if (s.locked || s.placing) s else s.change() }
    }

    fun placeOrder() {
        val s = _state.value
        if (s.placing) return // a second tap while the first is on its way
        val user = s.user ?: return
        val cart = s.cart?.takeIf { it.lines.isNotEmpty() } ?: return
        val address = s.address.trim()
        val addressError = when {
            address.isEmpty() -> R.string.food_address_required
            address.length > MAX_ADDRESS_LENGTH -> R.string.food_address_too_long
            else -> null
        }
        if (addressError != null) {
            _state.update { it.copy(addressError = addressError) }
            return
        }
        val body = FoodOrderRequest(
            deliveryAddress = address,
            deliveryLat = s.lat,
            deliveryLng = s.lng,
            notes = s.notes.trim(),
            items = cart.lines.map { FoodOrderItemRequest(it.menuItemId, it.quantity, it.variantId, it.optionIds.sorted()) },
        )
        _state.update { it.copy(placing = true, error = null, retryAfterSeconds = null) }
        viewModelScope.launch {
            // The same order already sent without an answer: same key, so DorfSys can't make it twice.
            checkout.pending(user.id)
                ?.takeIf { it.slug == cart.restaurantSlug && it.body == body }
                ?.let { idempotencyKey = it.idempotencyKey }
            checkout.savePending(PendingOrder(user.id, cart.restaurantSlug, idempotencyKey, body))

            when (val result = food.placeOrder(cart.restaurantSlug, body, idempotencyKey)) {
                is PlaceOrderResult.Placed -> {
                    _state.update {
                        it.copy(placing = false, locked = false, done = true, event = CheckoutEvent.Placed(result.trackingToken, cart.restaurantName))
                    }
                    checkout.clearPending()
                    checkout.save(user.id, DeliveryAddress(address, s.lat, s.lng))
                    cartStore.clear()
                }
                // Keeps the key and the lock as they were: an earlier attempt may still be out there.
                is PlaceOrderResult.NotSent -> _state.update { it.copy(placing = false, error = result.message) }
                is PlaceOrderResult.Ambiguous -> _state.update { it.copy(placing = false, locked = true, error = result.message) }
                is PlaceOrderResult.Rejected -> onRejected(result)
            }
        }
    }

    private suspend fun onRejected(result: PlaceOrderResult.Rejected) {
        if (IDEMPOTENCY_KEY_FIELD in result.fields) {
            // DorfSys already holds an order under this key with another body: one exists. Keep the
            // key (a new one would place a second) and say what DorfSys says.
            _state.update { it.copy(placing = false, locked = true, error = result.message) }
            return
        }
        // No order was made: the next attempt is a new one.
        checkout.clearPending()
        idempotencyKey = newKey()
        val toCart = result.code == "item_unavailable" || result.code == "invalid_options"
        val badPhone = result.code == "invalid_request" && PHONE_FIELD in result.fields
        if (toCart) cartStore.flag(result.itemIds)
        _state.update {
            it.copy(
                placing = false,
                locked = false,
                // Shown as is, a refused address or account phone included (DorfSys names the field).
                error = if (toCart) null else result.message,
                retryAfterSeconds = result.retryAfterSeconds.takeIf { result.code == "rate_limited" },
                event = when {
                    toCart -> CheckoutEvent.BackToCart
                    badPhone -> CheckoutEvent.EditPhone
                    else -> null
                },
            )
        }
    }

    private companion object {
        /** DorfSys's MaxDeliveryAddressLen, checked here to save a round trip. */
        const val MAX_ADDRESS_LENGTH = 500
        const val IDEMPOTENCY_KEY_FIELD = "Idempotency-Key"
        const val PHONE_FIELD = "phone"

        /** DorfSys accepts 16–128 letters, digits, dashes or underscores; a UUID is 36. */
        fun newKey(): String = UUID.randomUUID().toString()
    }
}
