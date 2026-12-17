package com.aghourservices.ui.explore

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aghourservices.data.analytics.AnalyticsEvent
import com.aghourservices.data.analytics.AnalyticsService
import com.aghourservices.data.remote.ApiResult
import com.aghourservices.data.remote.CategoryDto
import com.aghourservices.data.remote.FirmDto
import com.aghourservices.data.repository.CatalogRepository
import com.aghourservices.di.ExploreRequest
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

data class ExploreUiState(
    val query: String = "",
    /** The categories the list is filtered to (the chips and the filter sheet); empty = all. */
    val categoryIds: Set<Long> = emptySet(),
    val categories: List<CategoryDto> = emptyList(),
    val firms: List<FirmDto> = emptyList(),
    val total: Int = 0,
    val page: Int = 0,
    val totalPages: Int = 1,
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val loadingMore: Boolean = false,
    val error: String? = null,
    /** Home's search box was tapped: the screen focuses the field, then calls [ExploreViewModel.searchFocused]. */
    val focusSearch: Boolean = false,
) {
    val canLoadMore: Boolean get() = page < totalPages && !loading && !loadingMore && !refreshing
}

/**
 * Explore tab: every visible firm, filtered by a search box and any number of categories
 * (`f[category_id_in][]` on the server). They combine. A category can also come from Home or a
 * notification through [requests].
 */
@OptIn(FlowPreview::class)
class ExploreViewModel(
    private val catalog: CatalogRepository,
    private val requests: MutableStateFlow<ExploreRequest?>,
    /** AdminRepository.changes: a firm was added, edited or deleted from this app. */
    adminChanges: StateFlow<Int>,
    private val analytics: AnalyticsService,
) : ViewModel() {

    private val _state = MutableStateFlow(ExploreUiState())
    val state: StateFlow<ExploreUiState> = _state.asStateFlow()
    private val queries = MutableStateFlow("")
    private var job: Job? = null
    /** Last search sent to analytics: typing pauses, Search key and pull-to-refresh count once. */
    private var loggedSearch: Pair<String, Long?>? = null

    init {
        viewModelScope.launch { loadCategories() }
        requests.value?.let { request ->
            requests.value = null
            apply(request)
        }
        reload()
        viewModelScope.launch {
            requests.filterNotNull().collect { request ->
                requests.value = null
                if (apply(request)) reload()
            }
        }
        // Search while typing, after a short pause
        viewModelScope.launch {
            queries.drop(1).debounce(400.milliseconds).distinctUntilChanged().collect { reload() }
        }
        viewModelScope.launch {
            adminChanges.drop(1).collect {
                loadCategories()
                refresh()
            }
        }
    }

    /** Applies a request from elsewhere; true when the filters changed and the list must reload. */
    private fun apply(request: ExploreRequest): Boolean {
        if (request.focusSearch) {
            _state.update { it.copy(focusSearch = true) }
            return false
        }
        val current = _state.value
        val ids = setOfNotNull(request.categoryId)
        if (current.categoryIds == ids && current.query.isEmpty()) return false
        _state.update { it.copy(categoryIds = ids, query = "") }
        queries.value = ""
        return true
    }

    private suspend fun loadCategories() {
        (catalog.categories() as? ApiResult.Success)?.let { r -> _state.update { it.copy(categories = r.data) } }
    }

    fun searchFocused() = _state.update { it.copy(focusSearch = false) }

    fun onQueryChange(query: String) {
        _state.update { it.copy(query = query) }
        queries.value = query.trim()
    }

    /** A chip: that one category alone, or every category for null («الكل»). */
    fun selectCategory(id: Long?) = setCategories(setOfNotNull(id))

    /** The filter sheet's choice (any number of categories). */
    fun setCategories(ids: Set<Long>) {
        if (ids == _state.value.categoryIds) return
        (ids - _state.value.categoryIds).forEach { id ->
            val name = _state.value.categories.firstOrNull { it.id == id }?.name
            analytics.log(AnalyticsEvent.SelectCategory(id, name, AnalyticsEvent.Source.Explore))
        }
        _state.update { it.copy(categoryIds = ids) }
        reload()
    }

    fun reload() {
        job?.cancel()
        _state.update { it.copy(loading = true, error = null, firms = emptyList(), page = 0, totalPages = 1) }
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
        val s = _state.value
        when (val result = catalog.firms(s.query, categoryId = null, page = page, categoryIds = s.categoryIds)) {
            is ApiResult.Success -> {
                if (page == 1) logSearch(s.query, s.categoryIds.singleOrNull(), result.data.meta.total)
                _state.update {
                    it.copy(
                        // Offset paging: a firm added or re-sorted on the server between two pages comes
                        // back twice, and a repeated LazyColumn key crashes the list. Keep the first copy.
                        firms = if (page == 1) result.data.data else (it.firms + result.data.data).distinctBy { f -> f.id },
                        total = result.data.meta.total,
                        page = result.data.meta.page,
                        totalPages = result.data.meta.totalPages,
                        loading = false,
                        refreshing = false,
                        loadingMore = false,
                    )
                }
            }
            is ApiResult.Failure -> _state.update {
                it.copy(error = result.message, loading = false, refreshing = false, loadingMore = false)
            }
        }
    }

    private fun logSearch(query: String, categoryId: Long?, total: Int) {
        val term = query.trim()
        if (term.isEmpty() || loggedSearch == term to categoryId) return
        loggedSearch = term to categoryId
        analytics.log(AnalyticsEvent.Search(term, categoryId, total))
    }
}
