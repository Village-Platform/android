package com.aghourservices.ui.market

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aghourservices.R
import com.aghourservices.data.analytics.AnalyticsEvent
import com.aghourservices.data.analytics.AnalyticsService
import com.aghourservices.data.remote.ApiResult
import com.aghourservices.data.remote.ListingStatus
import com.aghourservices.data.remote.MyListingDto
import com.aghourservices.data.repository.MarketplaceRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The filter chips. "Expired" also shows rejected listings: both are out of the market until the owner acts. */
enum class MyListingsFilter(val statuses: Set<ListingStatus>) {
    ALL(emptySet()),
    ACTIVE(setOf(ListingStatus.ACTIVE)),
    PENDING(setOf(ListingStatus.PENDING)),
    EXPIRED(setOf(ListingStatus.EXPIRED, ListingStatus.REJECTED)),
    SOLD(setOf(ListingStatus.SOLD, ListingStatus.RENTED)),
    ;

    fun shows(listing: MyListingDto): Boolean = statuses.isEmpty() || listing.statusEnum in statuses
}

/** A short message for the snackbar: a string resource, or the server's own text. */
data class SnackMessage(val text: String? = null, val res: Int? = null)

data class MyListingsUiState(
    val filter: MyListingsFilter = MyListingsFilter.ALL,
    val listings: List<MyListingDto> = emptyList(),
    val page: Int = 0,
    val totalPages: Int = 1,
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val loadingMore: Boolean = false,
    val error: String? = null,
    /** The listing an action is running on; its buttons are disabled meanwhile. */
    val busyId: Long? = null,
    val message: SnackMessage? = null,
) {
    val canLoadMore: Boolean get() = page < totalPages && !loading && !loadingMore && !refreshing
}

class MyListingsViewModel(private val market: MarketplaceRepository, private val analytics: AnalyticsService) : ViewModel() {

    private val _state = MutableStateFlow(MyListingsUiState())
    val state: StateFlow<MyListingsUiState> = _state.asStateFlow()
    private var job: Job? = null

    init {
        reload()
    }

    private var shownBefore = false

    /** Each time the screen comes back (from a listing, an edit): reload, except the very first time. */
    fun onShown() {
        if (shownBefore) refresh() else shownBefore = true
    }

    fun selectFilter(filter: MyListingsFilter) {
        if (filter == _state.value.filter) return
        _state.update { it.copy(filter = filter) }
        reload()
    }

    fun reload() {
        job?.cancel()
        _state.update { it.copy(loading = true, error = null, listings = emptyList(), page = 0, totalPages = 1) }
        job = viewModelScope.launch { loadPage(1) }
    }

    /** Pull to refresh, and coming back from an edit: keeps the cards on screen while it loads. */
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
        when (val result = market.myListings(_state.value.filter.statuses, page)) {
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

    fun markSold(id: Long) = act(id, R.string.my_listings_done_sold) {
        market.markSold(id).also { r ->
            if (r is ApiResult.Success) analytics.log(AnalyticsEvent.ListingSold(r.data.id, r.data.category.id))
        }
    }

    fun renew(id: Long) = act(id, R.string.my_listings_done_renewed) { market.renew(id) }

    fun markRented(id: Long) = act(id, R.string.my_listings_done_rented) { market.markRented(id) }

    fun markAvailable(id: Long) = act(id, R.string.my_listings_done_available) { market.markAvailable(id) }

    fun delete(id: Long) {
        if (_state.value.busyId != null) return
        _state.update { it.copy(busyId = id) }
        viewModelScope.launch {
            when (val result = market.delete(id)) {
                is ApiResult.Success -> _state.update {
                    it.copy(busyId = null, listings = it.listings.filterNot { l -> l.id == id }, message = SnackMessage(res = R.string.my_listings_done_deleted))
                }
                is ApiResult.Failure -> _state.update { it.copy(busyId = null, message = SnackMessage(text = result.message)) }
            }
        }
    }

    /** Runs an action and puts the listing the server returns in place (or drops it when the filter no longer shows it). */
    private fun act(id: Long, done: Int, call: suspend () -> ApiResult<MyListingDto>) {
        if (_state.value.busyId != null) return
        _state.update { it.copy(busyId = id) }
        viewModelScope.launch {
            when (val result = call()) {
                is ApiResult.Success -> _state.update {
                    val updated = result.data
                    val listings = if (it.filter.shows(updated)) it.listings.map { l -> if (l.id == id) updated else l }
                    else it.listings.filterNot { l -> l.id == id }
                    it.copy(busyId = null, listings = listings, message = SnackMessage(res = done))
                }
                // A limit (renewing past five open listings) or a stale status: say why.
                is ApiResult.Failure -> _state.update { it.copy(busyId = null, message = SnackMessage(text = result.message)) }
            }
        }
    }

    fun messageShown() = _state.update { it.copy(message = null) }
}
