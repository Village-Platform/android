package com.aghourservices.ui.market

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.aghourservices.R
import com.aghourservices.data.remote.ApiResult
import com.aghourservices.data.remote.ListingDto
import com.aghourservices.data.repository.MarketplaceRepository
import com.aghourservices.ui.components.ListingCard
import com.aghourservices.ui.components.ListingGridSkeleton
import com.aghourservices.ui.components.MessageBox
import com.aghourservices.ui.components.ScreenTitle
import com.aghourservices.ui.components.appContainer
import com.aghourservices.ui.theme.Aghour
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class FavoritesUiState(
    val listings: List<ListingDto> = emptyList(),
    val page: Int = 0,
    val totalPages: Int = 1,
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val loadingMore: Boolean = false,
    val error: String? = null,
) {
    val canLoadMore: Boolean get() = page < totalPages && !loading && !loadingMore && !refreshing
}

/** The listings the user saved that are still in the market, most recently saved first. */
class FavoritesViewModel(private val market: MarketplaceRepository) : ViewModel() {
    private val _state = MutableStateFlow(FavoritesUiState())
    val state: StateFlow<FavoritesUiState> = _state.asStateFlow()
    private var job: Job? = null

    init {
        reload()
    }

    private var shownBefore = false

    /** Each time the screen comes back (from a listing, an edit): reload, except the very first time. */
    fun onShown() {
        if (shownBefore) refresh() else shownBefore = true
    }

    fun reload() {
        job?.cancel()
        _state.update { it.copy(loading = true, error = null, listings = emptyList(), page = 0, totalPages = 1) }
        job = viewModelScope.launch { loadPage(1) }
    }

    fun refresh() {
        job?.cancel()
        _state.update { it.copy(refreshing = true, error = null) }
        job = viewModelScope.launch { loadPage(1) }
    }

    fun loadMore() {
        val current = _state.value
        if (!current.canLoadMore) return
        _state.update { it.copy(loadingMore = true) }
        job = viewModelScope.launch { loadPage(current.page + 1) }
    }

    private suspend fun loadPage(page: Int) {
        when (val result = market.favorites(page)) {
            is ApiResult.Success -> _state.update {
                it.copy(
                    listings = if (page == 1) result.data.data else (it.listings + result.data.data).distinctBy { l -> l.id },
                    page = result.data.meta.page,
                    totalPages = result.data.meta.totalPages,
                    loading = false,
                    refreshing = false,
                    loadingMore = false,
                )
            }
            is ApiResult.Failure -> _state.update { it.copy(error = result.message, loading = false, refreshing = false, loadingMore = false) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FavoritesScreen(onBack: () -> Unit, onListingClick: (ListingDto) -> Unit) {
    val container = appContainer()
    val vm: FavoritesViewModel = viewModel { FavoritesViewModel(container.marketplace) }
    val state by vm.state.collectAsStateWithLifecycle()

    // Back from a listing whose heart was toggled: show the list as it is now.
    // The flag lives in the ViewModel: navigating forward disposes this screen, so a remembered one
    // would start over and miss the return.
    LifecycleResumeEffect(Unit) {
        vm.onShown()
        onPauseOrDispose {}
    }

    Column(Modifier.fillMaxSize().background(Aghour.colors.page)) {
        ScreenTitle(stringResource(R.string.favorites_title), onBack = onBack)
        PullToRefreshBox(isRefreshing = state.refreshing, onRefresh = vm::refresh, modifier = Modifier.weight(1f).fillMaxWidth()) {
            when {
                state.loading -> ListingGridSkeleton(modifier = Modifier.padding(16.dp))
                state.error != null && state.listings.isEmpty() -> MessageBox(state.error!!, onRetry = vm::reload)
                state.listings.isEmpty() -> MessageBox(stringResource(R.string.favorites_empty))
                else -> {
                    val gridState = rememberLazyGridState()
                    val reachedEnd by remember(gridState) {
                        derivedStateOf {
                            val info = gridState.layoutInfo
                            val last = info.visibleItemsInfo.lastOrNull()?.index ?: return@derivedStateOf false
                            last >= info.totalItemsCount - 4
                        }
                    }
                    LaunchedEffect(reachedEnd, state.canLoadMore) { if (reachedEnd && state.canLoadMore) vm.loadMore() }
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        state = gridState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(state.listings, key = { it.id }) { listing -> ListingCard(listing, onClick = { onListingClick(listing) }) }
                        if (state.loadingMore) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator(Modifier.size(28.dp), color = Aghour.colors.primary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
