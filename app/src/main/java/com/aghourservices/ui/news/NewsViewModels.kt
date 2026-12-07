package com.aghourservices.ui.news

import com.aghourservices.data.analytics.AnalyticsEvent
import com.aghourservices.data.analytics.AnalyticsService
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aghourservices.data.remote.ApiResult
import com.aghourservices.data.remote.ArticleDto
import com.aghourservices.data.repository.AdminRepository
import com.aghourservices.data.repository.CatalogRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class NewsUiState(
    val kind: String? = null,
    val articles: List<ArticleDto> = emptyList(),
    val page: Int = 0,
    val totalPages: Int = 1,
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val loadingMore: Boolean = false,
    val error: String? = null,
    /** The post being deleted from its card; its menu is disabled meanwhile. */
    val deletingId: Long? = null,
    /** Why the last delete failed, for a toast; cleared once shown. */
    val actionError: String? = null,
) {
    val canLoadMore: Boolean get() = page < totalPages && !loading && !loadingMore && !refreshing
}

class NewsViewModel(
    private val catalog: CatalogRepository,
    private val admin: AdminRepository,
    adminChanges: StateFlow<Int>,
    private val analytics: AnalyticsService,
) : ViewModel() {
    private val _state = MutableStateFlow(NewsUiState())
    val state: StateFlow<NewsUiState> = _state.asStateFlow()

    init {
        reload()
        // An article was submitted from this app.
        viewModelScope.launch { adminChanges.drop(1).collect { refresh() } }
    }

    /** null = all kinds; "news" or "deaths". */
    fun selectKind(kind: String?) {
        if (kind == _state.value.kind) return
        analytics.log(AnalyticsEvent.FilterNews(kind))
        _state.value = NewsUiState(kind = kind, loading = true)
        viewModelScope.launch { loadPage(1) }
    }

    fun reload() {
        _state.value = NewsUiState(kind = _state.value.kind, loading = true)
        viewModelScope.launch { loadPage(1) }
    }

    fun refresh() {
        _state.update { it.copy(refreshing = true, error = null) }
        viewModelScope.launch { loadPage(1) }
    }

    fun loadMore() {
        val current = _state.value
        if (!current.canLoadMore) return
        _state.update { it.copy(loadingMore = true) }
        viewModelScope.launch { loadPage(current.page + 1) }
    }

    /** Deletes a post from the feed (its author or a super admin); the server checks the rights. */
    fun delete(id: Long) {
        if (_state.value.deletingId != null) return
        _state.update { it.copy(deletingId = id, actionError = null) }
        viewModelScope.launch {
            when (val r = admin.deleteArticle(id)) {
                is ApiResult.Success -> _state.update { s -> s.copy(deletingId = null, articles = s.articles.filterNot { it.id == id }) }
                is ApiResult.Failure -> _state.update { it.copy(deletingId = null, actionError = r.message) }
            }
        }
    }

    fun actionErrorShown() = _state.update { it.copy(actionError = null) }

    private suspend fun loadPage(page: Int) {
        when (val result = catalog.articles(page, kind = _state.value.kind)) {
            is ApiResult.Success -> _state.update {
                it.copy(
                    articles = if (page == 1) result.data.data else it.articles + result.data.data,
                    page = result.data.meta.page,
                    totalPages = result.data.meta.totalPages,
                    loading = false,
                    refreshing = false,
                    loadingMore = false,
                )
            }
            is ApiResult.Failure -> _state.update {
                it.copy(error = result.message, loading = false, refreshing = false, loadingMore = false)
            }
        }
    }
}

data class ArticleUiState(
    val loading: Boolean = true,
    val article: ArticleDto? = null,
    val error: String? = null,
    /** The author's delete: running / failed / finished. */
    val busy: Boolean = false,
    val actionError: String? = null,
    val deleted: Boolean = false,
)

class ArticleViewModel(
    private val catalog: CatalogRepository,
    private val admin: AdminRepository,
    private val articleId: Long,
    private val analytics: AnalyticsService,
) : ViewModel() {
    private val _state = MutableStateFlow(ArticleUiState())
    val state: StateFlow<ArticleUiState> = _state.asStateFlow()

    init {
        load()
        // Edited from the form -> show the new text and review state. Not while deleting: it is gone.
        viewModelScope.launch {
            admin.changes.drop(1).collect { if (!_state.value.busy && !_state.value.deleted) load() }
        }
    }

    /** view_article once per visit, not again when an edit reloads the page. */
    private var viewLogged = false

    fun load() {
        _state.value = ArticleUiState(loading = true)
        viewModelScope.launch {
            _state.value = when (val result = catalog.article(articleId)) {
                is ApiResult.Success -> {
                    if (!viewLogged) analytics.log(AnalyticsEvent.ViewArticle(result.data))
                    viewLogged = true
                    ArticleUiState(loading = false, article = result.data)
                }
                is ApiResult.Failure -> ArticleUiState(loading = false, error = result.message)
            }
        }
    }

    fun delete() {
        if (_state.value.busy) return
        _state.update { it.copy(busy = true, actionError = null) }
        viewModelScope.launch {
            when (val r = admin.deleteArticle(articleId)) {
                is ApiResult.Success -> _state.update { it.copy(busy = false, deleted = true) }
                is ApiResult.Failure -> _state.update { it.copy(busy = false, actionError = r.message) }
            }
        }
    }
}
