package com.aghourservices.ui.market

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aghourservices.data.analytics.AnalyticsEvent
import com.aghourservices.data.analytics.AnalyticsService
import com.aghourservices.data.remote.ApiResult
import com.aghourservices.data.remote.ListingDetailsDto
import com.aghourservices.data.remote.ListingReportReason
import com.aghourservices.data.repository.MarketplaceRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ListingDetailUiState(
    val loading: Boolean = true,
    val listing: ListingDetailsDto? = null,
    val error: String? = null,
    /** Shown at once on tap and put back if the server refuses (optimistic). */
    val isFavorite: Boolean = false,
    val reportSending: Boolean = false,
    val reportError: String? = null,
    val reportSent: Boolean = false,
    /** A one-off message for a toast (a failed favorite or delete); cleared once shown. */
    val message: String? = null,
    /** The owner is deleting it; the ⋮ menu is disabled meanwhile. */
    val deleting: Boolean = false,
    /** Deleted: the screen says so and closes. */
    val deleted: Boolean = false,
)

class ListingDetailViewModel(
    private val market: MarketplaceRepository,
    /** Favorites go through it, so the change shows in the market's lists too. */
    private val engagement: com.aghourservices.data.repository.EngagementRepository,
    private val analytics: AnalyticsService,
    private val listingId: Long,
) : ViewModel() {

    /** listing_viewed once per visit, not again when the page reloads after sign-in. */
    private var viewLogged = false

    private val _state = MutableStateFlow(ListingDetailUiState())
    val state: StateFlow<ListingDetailUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            when (val result = market.listing(listingId)) {
                is ApiResult.Success -> {
                    if (!viewLogged) analytics.log(AnalyticsEvent.ListingViewed(result.data.id, result.data.category.id))
                    viewLogged = true
                    _state.update { it.copy(loading = false, listing = result.data, isFavorite = result.data.isFavorite) }
                }
                is ApiResult.Failure -> _state.update { it.copy(loading = false, error = result.message) }
            }
        }
    }

    fun toggleFavorite() {
        val wanted = !_state.value.isFavorite
        _state.update { it.copy(isFavorite = wanted) }
        viewModelScope.launch {
            when (val result = engagement.setFavorite(com.aghourservices.data.repository.FavoriteKind.Listing, listingId, wanted)) {
                is ApiResult.Success -> _state.update { it.copy(isFavorite = result.data) }
                is ApiResult.Failure -> _state.update { it.copy(isFavorite = !wanted, message = result.message) }
            }
        }
    }

    fun report(reason: ListingReportReason, note: String) {
        if (_state.value.reportSending) return
        _state.update { it.copy(reportSending = true, reportError = null) }
        viewModelScope.launch {
            when (val result = market.report(listingId, reason, note)) {
                is ApiResult.Success -> _state.update { it.copy(reportSending = false, reportSent = true) }
                is ApiResult.Failure -> _state.update { it.copy(reportSending = false, reportError = result.message) }
            }
        }
    }

    /** The owner deletes their listing from its page; the server checks it is theirs. */
    fun delete() {
        if (_state.value.deleting) return
        _state.update { it.copy(deleting = true) }
        viewModelScope.launch {
            when (val result = market.delete(listingId)) {
                is ApiResult.Success -> _state.update { it.copy(deleting = false, deleted = true) }
                is ApiResult.Failure -> _state.update { it.copy(deleting = false, message = result.message) }
            }
        }
    }

    /** The sheet was closed: a later report starts clean. */
    fun resetReport() = _state.update { it.copy(reportError = null, reportSent = false) }

    fun messageShown() = _state.update { it.copy(message = null) }
}
