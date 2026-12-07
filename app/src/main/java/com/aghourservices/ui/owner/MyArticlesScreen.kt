package com.aghourservices.ui.owner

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.aghourservices.R
import com.aghourservices.data.remote.ApiResult
import com.aghourservices.data.remote.ArticleDto
import com.aghourservices.data.repository.AdminRepository
import com.aghourservices.data.repository.OwnerRepository
import com.aghourservices.ui.components.Badge
import com.aghourservices.ui.components.ErrorBanner
import com.aghourservices.ui.components.MessageBox
import com.aghourservices.ui.components.NewsRow
import com.aghourservices.ui.components.OwnerItemMenu
import com.aghourservices.ui.components.ScreenTitle
import com.aghourservices.ui.components.SkeletonRows
import com.aghourservices.ui.components.appContainer
import com.aghourservices.ui.components.articleStatusBadge
import com.aghourservices.ui.theme.Aghour
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MyArticlesUiState(
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val loadingMore: Boolean = false,
    val articles: List<ArticleDto> = emptyList(),
    val page: Int = 0,
    val totalPages: Int = 1,
    val error: String? = null,
    /** The article being deleted from its row; its menu is disabled meanwhile. */
    val deletingId: Long? = null,
    /** Why the last delete failed, shown above the list. */
    val actionError: String? = null,
) {
    val canLoadMore: Boolean get() = page < totalPages && !loading && !loadingMore && !refreshing
}

class MyArticlesViewModel(
    private val owner: OwnerRepository,
    private val admin: AdminRepository,
    changes: StateFlow<Int>,
) : ViewModel() {
    private val _state = MutableStateFlow(MyArticlesUiState())
    val state: StateFlow<MyArticlesUiState> = _state.asStateFlow()

    init {
        reload()
        // An article was added, edited or deleted (AdminRepository.changes).
        viewModelScope.launch { changes.drop(1).collect { reload() } }
    }

    fun reload() {
        _state.update { it.copy(loading = true, error = null, page = 0, totalPages = 1) }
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

    /** Deletes one of the user's articles from the list; the server checks they wrote it. */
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

    private suspend fun loadPage(page: Int) {
        when (val r = owner.myArticles(page = page)) {
            is ApiResult.Success -> _state.update {
                it.copy(
                    loading = false,
                    refreshing = false,
                    loadingMore = false,
                    articles = if (page == 1) r.data.data else it.articles + r.data.data,
                    page = r.data.meta.page,
                    totalPages = r.data.meta.totalPages,
                )
            }
            is ApiResult.Failure -> _state.update {
                it.copy(loading = false, refreshing = false, loadingMore = false, error = r.message)
            }
        }
    }
}

/** The user's own articles in every state (pending, rejected, draft, scheduled, published), each with a badge. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyArticlesScreen(
    onBack: () -> Unit,
    onArticleClick: (ArticleDto) -> Unit,
    onEditArticle: (ArticleDto) -> Unit,
    onAddArticle: () -> Unit,
) {
    val container = appContainer()
    val vm: MyArticlesViewModel = viewModel { MyArticlesViewModel(container.owner, container.admin, container.admin.changes) }
    val state by vm.state.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()

    val reachedEnd by remember {
        derivedStateOf {
            val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            last >= listState.layoutInfo.totalItemsCount - 3
        }
    }
    LaunchedEffect(reachedEnd, state.canLoadMore) { if (reachedEnd && state.canLoadMore) vm.loadMore() }

    Column(Modifier.fillMaxSize().background(Aghour.colors.page)) {
        ScreenTitle(stringResource(R.string.my_articles), onBack = onBack) {
            IconButton(onClick = onAddArticle) { Icon(Icons.Filled.Add, stringResource(R.string.add_article), tint = Aghour.colors.brand) }
        }
        PullToRefreshBox(isRefreshing = state.refreshing, onRefresh = vm::refresh, modifier = Modifier.fillMaxSize()) {
            when {
                state.loading -> SkeletonRows(3, Modifier.padding(16.dp))
                state.error != null && state.articles.isEmpty() -> MessageBox(state.error!!, onRetry = vm::reload)
                state.articles.isEmpty() -> MessageBox(stringResource(R.string.no_my_articles))
                else -> LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (state.actionError != null) item(key = "error") { ErrorBanner(state.actionError) }
                    items(state.articles, key = { it.id }) { article ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                val (label, tone) = articleStatusBadge(article)
                                Badge(label, tone)
                                Spacer(Modifier.weight(1f))
                                if (state.deletingId == article.id) {
                                    CircularProgressIndicator(Modifier.padding(12.dp).size(20.dp), color = Aghour.colors.primary, strokeWidth = 2.dp)
                                } else {
                                    OwnerItemMenu(
                                        description = stringResource(R.string.my_article_more),
                                        deleteTitle = stringResource(R.string.delete_article_title),
                                        deleteBody = stringResource(R.string.delete_article_body, article.title),
                                        // The server's `can` narrows it; an older API without it means "yours".
                                        onEdit = if (article.can?.update != false) ({ onEditArticle(article) }) else null,
                                        onDelete = if (article.can?.destroy != false) ({ vm.delete(article.id) }) else null,
                                    )
                                }
                            }
                            NewsRow(article, onClick = { onArticleClick(article) })
                        }
                    }
                    if (state.loadingMore) {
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
