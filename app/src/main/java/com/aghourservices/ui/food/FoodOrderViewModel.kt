package com.aghourservices.ui.food

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aghourservices.data.food.CODE_NOT_CANCELLABLE
import com.aghourservices.data.food.CODE_NOT_FOUND
import com.aghourservices.data.food.FoodOrderDto
import com.aghourservices.data.food.FoodOrderStatus
import com.aghourservices.data.food.FoodPositionDto
import com.aghourservices.data.food.FoodTrackingDto
import com.aghourservices.data.food.FoodRepository
import com.aghourservices.data.remote.ApiResult
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class FoodOrderUiState(
    val order: FoodOrderDto? = null,
    /** From the route: the title until the order has loaded. */
    val restaurantName: String? = null,
    val loading: Boolean = true,
    val error: String? = null,
    val notFound: Boolean = false,
    val cancelling: Boolean = false,
    val confirmCancel: Boolean = false,
    /** Why the last cancel did not go through, shown over the order. */
    val message: String? = null,
    /** The last tracking answer while the order is out for delivery; null before the first one. */
    val tracking: FoodTrackingDto? = null,
    /** The driver's last known spot: kept, greyed, when a later answer has no position. */
    val driverPosition: FoodPositionDto? = null,
) {
    /** The driver's spot on screen is older than the last answer (no fix in the last 5 minutes). */
    val driverStale: Boolean get() = tracking != null && tracking.position == null
}

/**
 * One order's status. While the screen is visible [watch] polls every [POLL_MS] and also refreshes at
 * once when a push names this order ([updates]). Polling stops at a final status.
 * While the order is out for delivery it also asks for the driver every [TRACK_MS].
 */
class FoodOrderViewModel(
    private val trackingToken: String,
    initialName: String?,
    private val food: FoodRepository,
    private val updates: Flow<String>,
    private val notCancellableText: String,
) : ViewModel() {
    private val _state = MutableStateFlow(FoodOrderUiState(restaurantName = initialName))
    val state: StateFlow<FoodOrderUiState> = _state.asStateFlow()

    /** A push and a poll can coincide: one request at a time. */
    private val refreshLock = Mutex()

    fun refresh() {
        viewModelScope.launch { fetch() }
    }

    /**
     * [wait] false (polls, retries): skip when a request is already out. A push waits its turn
     * instead: the request in flight may have left before the change it reports.
     */
    private suspend fun fetch(wait: Boolean = false) {
        if (wait) refreshLock.lock() else if (!refreshLock.tryLock()) return
        try {
            when (val r = food.order(trackingToken)) {
                is ApiResult.Success -> _state.update { it.copy(order = r.data, loading = false, error = null, notFound = false) }
                is ApiResult.Failure -> _state.update {
                    when {
                        r.code == CODE_NOT_FOUND -> it.copy(loading = false, notFound = true)
                        // A poll that fails must not flash an error over an order already on screen.
                        it.order == null -> it.copy(loading = false, error = r.message)
                        else -> it.copy(loading = false)
                    }
                }
            }
        } finally {
            refreshLock.unlock()
        }
    }

    /**
     * Runs while the screen is STARTED (the composable cancels it in the background). Loads once, then
     * polls until the order is final; a push for this order refreshes it at once, final or not.
     */
    suspend fun watch() = coroutineScope {
        launch { updates.filter { it == trackingToken }.collect { fetch(wait = true) } }
        launch {
            _state.map { it.order?.status == FoodOrderStatus.OUT_FOR_DELIVERY }.distinctUntilChanged().collectLatest { out ->
                if (!out) {
                    _state.update { it.copy(tracking = null, driverPosition = null) }
                    return@collectLatest
                }
                while (true) {
                    fetchTracking()
                    delay(TRACK_MS)
                }
            }
        }
        fetch()
        while (!_state.value.notFound && _state.value.order?.isFinal != true) {
            delay(POLL_MS)
            fetch()
        }
    }

    /**
     * A 404 means the order is no longer out for delivery (delivered or cancelled): refresh the order,
     * whose new status ends the tracking loop. Other failures keep the last pin on screen.
     */
    private suspend fun fetchTracking() {
        when (val r = food.tracking(trackingToken)) {
            is ApiResult.Success -> _state.update {
                it.copy(tracking = r.data, driverPosition = r.data.position ?: it.driverPosition)
            }
            is ApiResult.Failure -> if (r.code == CODE_NOT_FOUND) fetch(wait = true)
        }
    }

    fun askCancel() = _state.update { it.copy(confirmCancel = true, message = null) }

    fun dismissCancel() = _state.update { it.copy(confirmCancel = false) }

    fun dismissMessage() = _state.update { it.copy(message = null) }

    fun cancel() {
        if (_state.value.cancelling) return
        _state.update { it.copy(confirmCancel = false, cancelling = true, message = null) }
        viewModelScope.launch {
            when (val r = food.cancelOrder(trackingToken)) {
                is ApiResult.Success -> _state.update { it.copy(cancelling = false, order = r.data) }
                is ApiResult.Failure -> {
                    _state.update {
                        it.copy(cancelling = false, message = if (r.code == CODE_NOT_CANCELLABLE) notCancellableText else r.message)
                    }
                    // The restaurant got there first: show where the order really is.
                    if (r.code == CODE_NOT_CANCELLABLE) fetch()
                }
            }
        }
    }

    private companion object {
        const val POLL_MS = 20_000L
        const val TRACK_MS = 15_000L
    }
}
