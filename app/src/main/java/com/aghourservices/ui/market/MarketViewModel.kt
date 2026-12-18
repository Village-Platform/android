package com.aghourservices.ui.market

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aghourservices.data.remote.ApiResult
import com.aghourservices.data.remote.ListingCategoryDto
import com.aghourservices.data.remote.ListingDto
import com.aghourservices.data.repository.ListingFilters
import com.aghourservices.data.remote.DealType
import com.aghourservices.data.repository.MarketplaceRepository
import com.aghourservices.data.repository.RealEstateRepository
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

data class MarketUiState(
    val query: String = "",
    val categoryId: Long? = null,
    val categories: List<ListingCategoryDto> = emptyList(),
    val listings: List<ListingDto> = emptyList(),
    val total: Int = 0,
    val page: Int = 0,
    val totalPages: Int = 1,
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val loadingMore: Boolean = false,
    val error: String? = null,
    /** No network: [listings] is the last page saved, shown under a banner. */
    val offline: Boolean = false,
    /** The real estate filters (deal, area, rooms…) and the price range; query and category live above. */
    val extra: ListingFilters = ListingFilters(),
    val savingSearch: Boolean = false,
    /** A result to show once: the search was saved, or why not. */
    val message: String? = null,
    val searchSaved: Boolean = false,
) {
    val canLoadMore: Boolean get() = !offline && page < totalPages && !loading && !loadingMore && !refreshing

    /** The real estate section, with its sub-types. */
    val realEstate: ListingCategoryDto? get() = categories.firstOrNull { it.isRealEstate }

    /** The section is picked, whole or one sub-type: its own filters show. */
    val inRealEstate: Boolean
        get() = realEstate?.let { re -> categoryId == re.id || re.subTypes.any { it.id == categoryId } } == true

    /** The top chip that is lit: a sub-type lights its section. */
    val selectedRoot: Long? get() = if (inRealEstate) realEstate?.id else categoryId

    /** The picked sub-type's key; null for the whole section or outside it. */
    val subTypeKey: String? get() = realEstate?.subTypes?.firstOrNull { it.id == categoryId }?.key

    val filters: ListingFilters get() = extra.copy(query = query.trim().ifEmpty { null }, categoryId = categoryId)

    /** How many of the sheet's filters are set, for the badge on its button. */
    val extraCount: Int get() = extra.sheetCount
}

/** Market tab: the newest listings, filtered by a category chip and a search box, paged like Explore. */
@OptIn(FlowPreview::class)
class MarketViewModel(private val market: MarketplaceRepository, private val realEstate: RealEstateRepository) : ViewModel() {

    private val _state = MutableStateFlow(MarketUiState())
    val state: StateFlow<MarketUiState> = _state.asStateFlow()
    private val queries = MutableStateFlow("")
    private var job: Job? = null

    init {
        viewModelScope.launch { loadCategories() }
        reload()
        // The user deleted one of their listings (from its page or their list).
        viewModelScope.launch { market.changes.drop(1).collect { refresh() } }
        // A saved search opened from the alerts tab or its push.
        viewModelScope.launch { realEstate.marketSearch.collect { if (it != null) applySearch() } }
        // Search while typing, after a short pause.
        viewModelScope.launch {
            queries.drop(1).debounce(400.milliseconds).distinctUntilChanged().collect { reload() }
        }
    }

    private suspend fun loadCategories() {
        (market.categories() as? ApiResult.Success)?.let { r -> _state.update { it.copy(categories = r.data) } }
    }

    fun onQueryChange(query: String) {
        _state.update { it.copy(query = query) }
        queries.value = query.trim()
    }

    fun selectCategory(id: Long?) {
        if (id == _state.value.categoryId) return
        _state.update {
            val next = it.copy(categoryId = id)
            // Leaving the section drops its filters; moving between its sub-types keeps those that apply.
            if (next.inRealEstate) next.copy(extra = next.extra.forSubType(next.subTypeKey)) else next.copy(extra = ListingFilters())
        }
        reload()
    }

    fun setDeal(deal: DealType?) = setExtra { copy(dealType = deal) }

    /** The filter sheet's answer, all at once. */
    fun setExtra(transform: ListingFilters.() -> ListingFilters) {
        _state.update { it.copy(extra = it.extra.transform()) }
        reload()
    }

    /** Saves the current section, sub-type and filters, named by the server. */
    fun saveSearch() {
        val s = _state.value
        if (s.savingSearch || !s.inRealEstate) return
        _state.update { it.copy(savingSearch = true) }
        viewModelScope.launch {
            when (val r = realEstate.saveSearch(s.filters)) {
                is ApiResult.Success -> _state.update { it.copy(savingSearch = false, searchSaved = true, message = r.data.label) }
                is ApiResult.Failure -> _state.update { it.copy(savingSearch = false, searchSaved = false, message = r.message) }
            }
        }
    }

    fun messageShown() = _state.update { it.copy(message = null, searchSaved = false) }

    private suspend fun applySearch() {
        if (_state.value.categories.isEmpty()) loadCategories()
        val filters = realEstate.takeMarketSearch() ?: return
        _state.update {
            it.copy(query = filters.query.orEmpty(), categoryId = filters.categoryId, extra = filters.copy(query = null, categoryId = null))
        }
        queries.value = filters.query.orEmpty()
        reload()
    }

    fun reload() {
        job?.cancel()
        _state.update { it.copy(loading = true, error = null, listings = emptyList(), page = 0, totalPages = 1) }
        job = viewModelScope.launch { loadPage(1) }
    }

    /** Pull to refresh: keeps the current cards visible, and retries the categories if they failed. */
    fun refresh() {
        job?.cancel()
        _state.update { it.copy(refreshing = true, error = null) }
        job = viewModelScope.launch {
            if (_state.value.categories.isEmpty()) loadCategories()
            loadPage(1)
        }
    }

    fun loadMore() {
        val current = _state.value
        if (!current.canLoadMore) return
        _state.update { it.copy(loadingMore = true) }
        job = viewModelScope.launch { loadPage(current.page + 1) }
    }

    private suspend fun loadPage(page: Int) {
        val s = _state.value
        // A blank search is no search, so the plain market matches ListingFilters() and is cached.
        val filters = s.filters
        when (val result = market.listings(filters, page)) {
            is ApiResult.Success -> _state.update {
                it.copy(
                    offline = false,
                    // Newest first with page numbers: a listing approved between two loads shifts the
                    // pages, so the next one can repeat a card. Repeated keys would crash the grid.
                    listings = if (page == 1) result.data.data else (it.listings + result.data.data).distinctBy { l -> l.id },
                    total = result.data.meta.total,
                    page = result.data.meta.page,
                    totalPages = result.data.meta.totalPages,
                    loading = false,
                    refreshing = false,
                    loadingMore = false,
                )
            }
            is ApiResult.Failure -> {
                // No answer at all (no network) on the first page: fall back to the last page saved.
                val noNetwork = result.httpStatus == null && result.code == null
                val saved = if (noNetwork && page == 1 && filters == ListingFilters() && _state.value.listings.isEmpty()) market.offlinePage() else null
                _state.update {
                    if (saved != null) it.copy(listings = saved.data, total = saved.meta.total, page = 1, totalPages = 1, offline = true, loading = false, refreshing = false, loadingMore = false)
                    else it.copy(error = result.message, loading = false, refreshing = false, loadingMore = false)
                }
            }
        }
    }
}
