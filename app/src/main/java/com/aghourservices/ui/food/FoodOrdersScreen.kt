package com.aghourservices.ui.food

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.aghourservices.R
import com.aghourservices.data.food.FoodOrderSummaryDto
import com.aghourservices.data.food.FoodRepository
import com.aghourservices.data.remote.ApiResult
import com.aghourservices.ui.components.Badge
import com.aghourservices.ui.components.Chevron
import com.aghourservices.ui.components.MessageBox
import com.aghourservices.ui.components.ScreenTitle
import com.aghourservices.ui.components.SkeletonRows
import com.aghourservices.ui.components.SurfaceCard
import com.aghourservices.ui.components.appContainer
import com.aghourservices.ui.components.egp
import com.aghourservices.ui.components.relativeTime
import com.aghourservices.ui.theme.Aghour
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class FoodOrdersUiState(
    val orders: List<FoodOrderSummaryDto> = emptyList(),
    /** The cursor for the next page (`next_before`); null on the last page. */
    val nextBefore: String? = null,
    val loading: Boolean = true,
    val loadingMore: Boolean = false,
    val refreshing: Boolean = false,
    val error: String? = null,
    val loadMoreError: String? = null,
) {
    /** Not after a failed page: that waits for the retry tap, or the scroll trigger would loop. */
    val canLoadMore: Boolean get() = nextBefore != null && !loading && !loadingMore && !refreshing && loadMoreError == null
}

/**
 * The user's orders, newest first. Pages by cursor (`before` = the last page's `next_before`), not by
 * page number: an order placed meanwhile cannot shift what the next page holds.
 */
class FoodOrdersViewModel(private val food: FoodRepository) : ViewModel() {
    private val _state = MutableStateFlow(FoodOrdersUiState())
    val state: StateFlow<FoodOrdersUiState> = _state.asStateFlow()

    init { load() }

    fun load() {
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch { loadFirstPage() }
    }

    fun refresh() {
        _state.update { it.copy(refreshing = true, error = null) }
        viewModelScope.launch { loadFirstPage() }
    }

    /** Back from an order whose status may have changed: reload the first page without a spinner. */
    fun refreshSilently() {
        val s = _state.value
        if (s.loading || s.refreshing || s.loadingMore || s.orders.isEmpty()) return
        viewModelScope.launch {
            val r = food.myOrders()
            if (r is ApiResult.Success) {
                _state.update { cur ->
                    // Keep the pages already loaded below the first one; only the newest 20 are replaced.
                    val fresh = r.data.orders
                    val freshTokens = fresh.map { it.trackingToken }.toSet()
                    val older = cur.orders.drop(fresh.size).filterNot { it.trackingToken in freshTokens }
                    cur.copy(orders = fresh + older, nextBefore = if (older.isEmpty()) r.data.nextBefore else cur.nextBefore)
                }
            }
        }
    }

    fun loadMore() {
        val current = _state.value
        val cursor = current.nextBefore
        if (!current.canLoadMore || cursor == null) return
        _state.update { it.copy(loadingMore = true, loadMoreError = null) }
        viewModelScope.launch {
            when (val r = food.myOrders(before = cursor)) {
                is ApiResult.Success -> _state.update {
                    val known = it.orders.map { o -> o.trackingToken }.toSet()
                    it.copy(
                        loadingMore = false,
                        orders = it.orders + r.data.orders.filterNot { o -> o.trackingToken in known },
                        nextBefore = r.data.nextBefore,
                    )
                }
                is ApiResult.Failure -> _state.update { it.copy(loadingMore = false, loadMoreError = r.message) }
            }
        }
    }

    private suspend fun loadFirstPage() {
        when (val r = food.myOrders()) {
            is ApiResult.Success -> _state.update {
                it.copy(loading = false, refreshing = false, orders = r.data.orders, nextBefore = r.data.nextBefore, loadMoreError = null)
            }
            is ApiResult.Failure -> _state.update { it.copy(loading = false, refreshing = false, error = r.message) }
        }
    }
}

/** "طلباتي": every food order of the account, each with its status; a tap opens the live status screen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FoodOrdersScreen(onBack: () -> Unit, onOrder: (FoodOrderSummaryDto) -> Unit) {
    val container = appContainer()
    val vm: FoodOrdersViewModel = viewModel { FoodOrdersViewModel(container.food) }
    val state by vm.state.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val c = Aghour.colors

    // Coming back from an order (or the app): its status may have moved, so the list updates quietly.
    // The first STARTED is skipped by refreshSilently itself: it does nothing while the first load runs.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(vm) { lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { vm.refreshSilently() } }

    val reachedEnd by remember {
        derivedStateOf {
            val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            last >= listState.layoutInfo.totalItemsCount - 3
        }
    }
    LaunchedEffect(reachedEnd, state.canLoadMore) { if (reachedEnd && state.canLoadMore) vm.loadMore() }

    Column(Modifier.fillMaxSize().background(c.page)) {
        ScreenTitle(stringResource(R.string.food_my_orders), onBack = onBack)
        PullToRefreshBox(isRefreshing = state.refreshing, onRefresh = vm::refresh, modifier = Modifier.fillMaxSize()) {
            when {
                state.loading -> SkeletonRows(4, Modifier.padding(16.dp))
                state.error != null && state.orders.isEmpty() -> MessageBox(state.error!!, onRetry = vm::load)
                state.orders.isEmpty() -> MessageBox(stringResource(R.string.food_orders_empty))
                else -> LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(state.orders, key = { it.trackingToken }) { order ->
                        SurfaceCard(onClick = { onOrder(order) }) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(order.restaurantName, color = c.ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                    Text(relativeTime(order.createdAt), color = c.muted, fontSize = 13.sp)
                                    Text(egp(order.totalCents), color = c.ink, fontSize = 14.sp)
                                }
                                Badge(stringResource(foodStatusLabel(order.status)), foodStatusTone(order.status))
                                Spacer(Modifier.width(8.dp))
                                Chevron()
                            }
                        }
                    }
                    if (state.loadingMore) {
                        item {
                            Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(Modifier.size(28.dp), color = c.primary)
                            }
                        }
                    }
                    state.loadMoreError?.let { message ->
                        item {
                            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(message, color = c.muted, fontSize = 13.sp)
                                TextButton(onClick = vm::loadMore) { Text(stringResource(R.string.retry), color = c.brand) }
                            }
                        }
                    }
                }
            }
        }
    }
}
