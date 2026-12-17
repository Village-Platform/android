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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import com.aghourservices.data.remote.ArticleDto
import com.aghourservices.data.remote.FirmDto
import com.aghourservices.data.remote.ListResponse
import com.aghourservices.data.repository.FavoriteKind
import com.aghourservices.ui.components.FilterChipsRow
import com.aghourservices.ui.components.FirmCard
import com.aghourservices.ui.components.NewsRow
import com.aghourservices.ui.components.SkeletonRows
import com.aghourservices.ui.components.isFavoriteNow
import com.aghourservices.ui.components.openDialer
import com.aghourservices.ui.components.openMap
import com.aghourservices.ui.components.openWhatsApp
import com.aghourservices.ui.components.rememberEngagementActions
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

/** The Favorites screen's tabs, in the order of the server's Favorite::FAVORITABLE_TYPES. */
enum class FavoritesTab { Firms, Articles, Listings }

/** A user's saved firms or articles, newest saved first, paged (the listings tab has its own VM). */
class SavedItemsViewModel<T>(private val load: suspend (page: Int) -> ApiResult<ListResponse<T>>, private val id: (T) -> Long) : ViewModel() {
    data class State<T>(
        val items: List<T> = emptyList(),
        val page: Int = 0,
        val totalPages: Int = 1,
        val loading: Boolean = true,
        val refreshing: Boolean = false,
        val loadingMore: Boolean = false,
        val error: String? = null,
    ) {
        val canLoadMore: Boolean get() = page < totalPages && !loading && !loadingMore && !refreshing
    }

    private val _state = MutableStateFlow(State<T>())
    val state: StateFlow<State<T>> = _state.asStateFlow()
    private var job: Job? = null

    init { reload() }

    fun reload() {
        job?.cancel()
        _state.update { State(loading = true) }
        job = viewModelScope.launch { fetch(1) }
    }

    fun refresh() {
        job?.cancel()
        _state.update { it.copy(refreshing = true, error = null) }
        job = viewModelScope.launch { fetch(1) }
    }

    fun loadMore() {
        val s = _state.value
        if (!s.canLoadMore) return
        _state.update { it.copy(loadingMore = true) }
        job = viewModelScope.launch { fetch(s.page + 1) }
    }

    private suspend fun fetch(page: Int) {
        when (val r = load(page)) {
            is ApiResult.Success -> _state.update {
                it.copy(
                    items = if (page == 1) r.data.data else (it.items + r.data.data).distinctBy(id),
                    page = r.data.meta.page,
                    totalPages = r.data.meta.totalPages,
                    loading = false, refreshing = false, loadingMore = false, error = null,
                )
            }
            is ApiResult.Failure -> _state.update { it.copy(error = r.message, loading = false, refreshing = false, loadingMore = false) }
        }
    }
}

/**
 * Everything the user saved, on the server: places, news and market listings, one tab each.
 * Coming back to the screen reloads the open tab, so a heart removed elsewhere is gone here too.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FavoritesScreen(
    onBack: () -> Unit,
    onListingClick: (ListingDto) -> Unit,
    onFirmClick: (FirmDto) -> Unit = {},
    onArticleClick: (ArticleDto) -> Unit = {},
    initialTab: FavoritesTab = FavoritesTab.Firms,
) {
    var tab by rememberSaveable { mutableStateOf(initialTab) }
    Column(Modifier.fillMaxSize().background(Aghour.colors.page)) {
        ScreenTitle(stringResource(R.string.favorites_title), onBack = onBack)
        FilterChipsRow(
            options = listOf(
                FavoritesTab.Firms to stringResource(R.string.favorites_tab_firms),
                FavoritesTab.Articles to stringResource(R.string.favorites_tab_articles),
                FavoritesTab.Listings to stringResource(R.string.favorites_tab_listings),
            ),
            selected = tab,
            onSelect = { tab = it },
        )
        Spacer(Modifier.height(8.dp))
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (tab) {
                FavoritesTab.Firms -> SavedFirms(onFirmClick)
                FavoritesTab.Articles -> SavedArticles(onArticleClick)
                FavoritesTab.Listings -> SavedListings(onListingClick)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SavedFirms(onFirmClick: (FirmDto) -> Unit) {
    val container = appContainer()
    val context = LocalContext.current
    val vm: SavedItemsViewModel<FirmDto> = viewModel(key = "saved-firms") {
        SavedItemsViewModel({ page -> container.engagement.favoriteFirms(page) }, { it.id })
    }
    val state by vm.state.collectAsStateWithLifecycle()
    val actions = rememberEngagementActions(onLogin = {})
    ReloadOnReturn(vm::refresh)
    SavedList(
        state.loading, state.refreshing, state.error, state.items.isEmpty(), state.canLoadMore, state.loadingMore,
        emptyText = R.string.favorites_empty_firms, onRefresh = vm::refresh, onRetry = vm::reload, onLoadMore = vm::loadMore,
    ) {
        items(state.items, key = { it.id }) { firm ->
            val saved = isFavoriteNow(firm)
            FirmCard(
                firm = firm,
                isFavorite = saved,
                onToggleFavorite = { actions.toggleFavorite(FavoriteKind.Firm, firm.id, saved) },
                onClick = { onFirmClick(firm) },
                modifier = Modifier.padding(horizontal = 16.dp),
                onCall = { context.openDialer(it) },
                onWhatsApp = { context.openWhatsApp(it) },
                onMap = { if (firm.latitude != null && firm.longitude != null) context.openMap(firm.latitude, firm.longitude, firm.name) },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SavedArticles(onArticleClick: (ArticleDto) -> Unit) {
    val container = appContainer()
    val vm: SavedItemsViewModel<ArticleDto> = viewModel(key = "saved-articles") {
        SavedItemsViewModel({ page -> container.engagement.favoriteArticles(page) }, { it.id })
    }
    val state by vm.state.collectAsStateWithLifecycle()
    ReloadOnReturn(vm::refresh)
    SavedList(
        state.loading, state.refreshing, state.error, state.items.isEmpty(), state.canLoadMore, state.loadingMore,
        emptyText = R.string.favorites_empty_articles, onRefresh = vm::refresh, onRetry = vm::reload, onLoadMore = vm::loadMore,
    ) {
        items(state.items, key = { it.id }) { article ->
            NewsRow(article, onClick = { onArticleClick(article) }, modifier = Modifier.padding(horizontal = 16.dp), showDescription = true)
        }
    }
}

/** Reloads when the screen comes back (from an item whose heart may have changed), not the first time. */
@Composable
private fun ReloadOnReturn(reload: () -> Unit) {
    var shown by rememberSaveable { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        if (shown) reload() else shown = true
        onPauseOrDispose {}
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SavedList(
    loading: Boolean,
    refreshing: Boolean,
    error: String?,
    empty: Boolean,
    canLoadMore: Boolean,
    loadingMore: Boolean,
    emptyText: Int,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    content: LazyListScope.() -> Unit,
) {
    PullToRefreshBox(isRefreshing = refreshing, onRefresh = onRefresh, modifier = Modifier.fillMaxSize()) {
        when {
            loading -> SkeletonRows(modifier = Modifier.padding(16.dp))
            error != null && empty -> MessageBox(error, onRetry = onRetry)
            empty -> MessageBox(stringResource(emptyText))
            else -> {
                val listState = rememberLazyListState()
                val reachedEnd by remember(listState) {
                    derivedStateOf {
                        val info = listState.layoutInfo
                        (info.visibleItemsInfo.lastOrNull()?.index ?: 0) >= info.totalItemsCount - 3
                    }
                }
                LaunchedEffect(reachedEnd, canLoadMore) { if (reachedEnd && canLoadMore) onLoadMore() }
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    content()
                    if (loadingMore) {
                        item {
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SavedListings(onListingClick: (ListingDto) -> Unit) {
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

    Column(Modifier.fillMaxSize()) {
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
