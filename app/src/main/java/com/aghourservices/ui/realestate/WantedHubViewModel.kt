package com.aghourservices.ui.realestate

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aghourservices.data.remote.ApiResult
import com.aghourservices.data.remote.SavedSearchDto
import com.aghourservices.data.remote.WantedContactDto
import com.aghourservices.data.remote.WantedRequestDto
import com.aghourservices.data.repository.ListingFilters
import com.aghourservices.data.repository.MarketplaceRepository
import com.aghourservices.data.repository.RealEstateRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

enum class WantedHubTab { Wanted, Alerts }

/** The wanted tab lists everyone's open requests, or the user's own in any status. */
enum class WantedScope { Everyone, Mine }

data class WantedHubUiState(
    val tab: WantedHubTab = WantedHubTab.Wanted,
    val scope: WantedScope = WantedScope.Everyone,
    val wanted: List<WantedRequestDto> = emptyList(),
    val wantedLoading: Boolean = true,
    val wantedError: String? = null,
    val wantedPage: Int = 0,
    val wantedTotalPages: Int = 1,
    val wantedLoadingMore: Boolean = false,
    val alerts: List<SavedSearchDto> = emptyList(),
    val alertsLoading: Boolean = false,
    val alertsError: String? = null,
    /** The request or alert an action is running on. */
    val busyId: Long? = null,
    /** The requester's contact, ready to open in WhatsApp. */
    val contact: WantedContactDto? = null,
    val message: String? = null,
) {
    val canLoadMoreWanted: Boolean get() = wantedPage < wantedTotalPages && !wantedLoading && !wantedLoadingMore && wantedError == null
}

/** The hub: wanted requests (everyone's or mine) and the user's saved searches. */
class WantedHubViewModel(
    private val realEstate: RealEstateRepository,
    private val market: MarketplaceRepository,
    startTab: WantedHubTab,
    startMine: Boolean,
    signedIn: Boolean,
) : ViewModel() {

    private val _state = MutableStateFlow(WantedHubUiState(tab = startTab, scope = if (startMine) WantedScope.Mine else WantedScope.Everyone))
    val state: StateFlow<WantedHubUiState> = _state.asStateFlow()
    private var signedIn = signedIn

    init {
        loadWanted()
        if (startTab == WantedHubTab.Alerts) loadAlerts()
    }

    fun onSignedIn(value: Boolean) {
        if (value == signedIn) return
        signedIn = value
        loadWanted()
        loadAlerts()
    }

    fun selectTab(tab: WantedHubTab) {
        _state.update { it.copy(tab = tab) }
        if (tab == WantedHubTab.Alerts && _state.value.alerts.isEmpty()) loadAlerts()
    }

    fun selectScope(scope: WantedScope) {
        if (scope == _state.value.scope) return
        _state.update { it.copy(scope = scope) }
        loadWanted()
    }

    private var wantedJob: Job? = null

    fun loadWanted() {
        val scope = _state.value.scope
        wantedJob?.cancel()
        _state.update { it.copy(wantedLoading = true, wantedLoadingMore = false, wantedError = null) }
        wantedJob = viewModelScope.launch {
            if (scope == WantedScope.Mine && !signedIn) {
                return@launch _state.update { it.copy(wantedLoading = false, wanted = emptyList(), wantedPage = 0, wantedTotalPages = 1) }
            }
            when (val result = wantedPage(scope, 1)) {
                is ApiResult.Success -> _state.update {
                    it.copy(wantedLoading = false, wanted = result.data.data, wantedPage = 1, wantedTotalPages = result.data.meta.totalPages)
                }
                is ApiResult.Failure -> _state.update { it.copy(wantedLoading = false, wantedError = result.message) }
            }
        }
    }

    /** The next page, when the list is scrolled near its end; a failure leaves the list as it is. */
    fun loadMoreWanted() {
        val s = _state.value
        if (!s.canLoadMoreWanted) return
        val next = s.wantedPage + 1
        _state.update { it.copy(wantedLoadingMore = true) }
        wantedJob = viewModelScope.launch {
            when (val result = wantedPage(s.scope, next)) {
                is ApiResult.Success -> _state.update { st ->
                    val known = st.wanted.map { it.id }.toSet()
                    st.copy(
                        wantedLoadingMore = false,
                        wanted = st.wanted + result.data.data.filterNot { it.id in known },
                        wantedPage = next,
                        wantedTotalPages = result.data.meta.totalPages,
                    )
                }
                is ApiResult.Failure -> _state.update { it.copy(wantedLoadingMore = false) }
            }
        }
    }

    private suspend fun wantedPage(scope: WantedScope, page: Int) =
        if (scope == WantedScope.Mine) realEstate.myWanted(page = page) else realEstate.wantedRequests(page = page)

    fun loadAlerts() {
        if (!signedIn) return _state.update { it.copy(alerts = emptyList(), alertsLoading = false) }
        _state.update { it.copy(alertsLoading = true, alertsError = null) }
        viewModelScope.launch {
            when (val r = realEstate.savedSearches()) {
                is ApiResult.Success -> _state.update { it.copy(alertsLoading = false, alerts = r.data.data) }
                is ApiResult.Failure -> _state.update { it.copy(alertsLoading = false, alertsError = r.message) }
            }
        }
    }

    /** "I have it": fetch the requester's contact. */
    fun contact(id: Long) = busy(id) {
        when (val r = realEstate.wantedContact(id)) {
            is ApiResult.Success -> _state.update { it.copy(contact = r.data) }
            is ApiResult.Failure -> _state.update { it.copy(message = r.message) }
        }
    }

    fun contactOpened() = _state.update { it.copy(contact = null) }

    fun close(id: Long) = busy(id) {
        when (val r = realEstate.closeWanted(id)) {
            is ApiResult.Success -> _state.update { s -> s.copy(wanted = s.wanted.map { if (it.id == id) r.data else it }) }
            is ApiResult.Failure -> _state.update { it.copy(message = r.message) }
        }
    }

    fun setEnabled(id: Long, enabled: Boolean) {
        // Flip it at once; put it back if the server says no.
        _state.update { s -> s.copy(alerts = s.alerts.map { if (it.id == id) it.copy(isEnabled = enabled) else it }) }
        viewModelScope.launch {
            if (realEstate.setSavedSearchEnabled(id, enabled) is ApiResult.Failure) {
                _state.update { s -> s.copy(alerts = s.alerts.map { if (it.id == id) it.copy(isEnabled = !enabled) else it }) }
            }
        }
    }

    fun delete(id: Long) = busy(id) {
        when (val r = realEstate.deleteSavedSearch(id)) {
            is ApiResult.Success -> _state.update { s -> s.copy(alerts = s.alerts.filterNot { it.id == id }) }
            is ApiResult.Failure -> _state.update { it.copy(message = r.message) }
        }
    }

    /** Shows the alert's results in the market and clears its "new" count. */
    fun open(search: SavedSearchDto) {
        realEstate.showInMarket(ListingFilters.fromSaved(search.category.id, search.filters))
        _state.update { s -> s.copy(alerts = s.alerts.map { if (it.id == search.id) it.copy(newMatchesCount = 0) else it }) }
        viewModelScope.launch { realEstate.openSavedSearch(search.id) }
    }

    /** "Make an alert from a search": the market opens on real estate, where the bar saves the search. */
    fun startSearch(onReady: () -> Unit) {
        viewModelScope.launch {
            val section = (market.categories() as? ApiResult.Success)?.data?.firstOrNull { it.isRealEstate }
            if (section != null) realEstate.showInMarket(ListingFilters(categoryId = section.id))
            onReady()
        }
    }

    fun messageShown() = _state.update { it.copy(message = null) }

    private fun busy(id: Long, action: suspend () -> Unit) {
        if (_state.value.busyId != null) return
        _state.update { it.copy(busyId = id) }
        viewModelScope.launch {
            action()
            _state.update { it.copy(busyId = null) }
        }
    }
}
