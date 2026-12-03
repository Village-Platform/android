package com.aghourservices.ui.owner

import com.aghourservices.data.analytics.AnalyticsEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.aghourservices.R
import com.aghourservices.data.remote.ApiResult
import com.aghourservices.data.remote.NotificationClickAction
import com.aghourservices.data.remote.NotificationDto
import com.aghourservices.data.remote.notificationAction
import com.aghourservices.data.repository.OwnerRepository
import com.aghourservices.ui.components.FilterChipsRow
import com.aghourservices.ui.components.MessageBox
import com.aghourservices.ui.components.ScreenTitle
import com.aghourservices.ui.components.SkeletonRows
import com.aghourservices.ui.components.appContainer
import com.aghourservices.ui.components.notificationIcon
import com.aghourservices.ui.components.relativeTime
import com.aghourservices.ui.theme.Aghour
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class NotificationsUiState(
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val loadingMore: Boolean = false,
    val items: List<NotificationDto> = emptyList(),
    val unreadOnly: Boolean = false,
    val page: Int = 0,
    val totalPages: Int = 1,
    val error: String? = null,
) {
    val unreadCount: Int get() = items.count { !it.read }
    val visible: List<NotificationDto> get() = if (unreadOnly) items.filter { !it.read } else items
    val canLoadMore: Boolean get() = page < totalPages && !loading && !loadingMore && !refreshing
}

class NotificationsViewModel(private val owner: OwnerRepository) : ViewModel() {
    private val _state = MutableStateFlow(NotificationsUiState())
    val state: StateFlow<NotificationsUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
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

    private suspend fun loadPage(page: Int) {
        when (val r = owner.notifications(page = page)) {
            is ApiResult.Success -> _state.update {
                it.copy(
                    loading = false,
                    refreshing = false,
                    loadingMore = false,
                    items = if (page == 1) r.data.data else it.items + r.data.data,
                    page = r.data.meta.page,
                    totalPages = r.data.meta.totalPages,
                )
            }
            is ApiResult.Failure -> _state.update {
                it.copy(loading = false, refreshing = false, loadingMore = false, error = r.message)
            }
        }
    }

    fun showUnreadOnly(unreadOnly: Boolean) = _state.update { it.copy(unreadOnly = unreadOnly) }

    /** Optimistic: mark as read on screen right away, then tell the server. */
    fun markRead(id: Long) {
        _state.update { s -> s.copy(items = s.items.map { if (it.id == id) it.copy(read = true) else it }) }
        viewModelScope.launch { owner.markRead(id) }
    }

    fun markAllRead() {
        _state.update { s -> s.copy(items = s.items.map { it.copy(read = true) }) }
        viewModelScope.launch { owner.markAllRead() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsScreen(
    onBack: () -> Unit,
    onOpenAction: (NotificationClickAction) -> Unit,
    /** Targets that can be opened now (plans and payments disappear while plans are switched off). */
    isAvailable: (NotificationClickAction) -> Boolean = { true },
) {
    val container = appContainer()
    val vm: NotificationsViewModel = viewModel { NotificationsViewModel(container.owner) }
    val state by vm.state.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val c = Aghour.colors

    val reachedEnd by remember {
        derivedStateOf {
            val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            last >= listState.layoutInfo.totalItemsCount - 3
        }
    }
    LaunchedEffect(reachedEnd, state.canLoadMore) { if (reachedEnd && state.canLoadMore) vm.loadMore() }

    Column(Modifier.fillMaxSize().background(c.page)) {
        ScreenTitle(stringResource(R.string.notifications), onBack = onBack, actions = {
            if (state.unreadCount > 0) {
                TextButton(onClick = {
                    container.analytics.log(AnalyticsEvent.MarkAllNotificationsRead)
                    vm.markAllRead()
                }) { Text(stringResource(R.string.mark_all_read), color = c.brand) }
            }
        })
        if (state.items.isNotEmpty()) {
            FilterChipsRow(
                options = listOf(
                    false to stringResource(R.string.all),
                    true to stringResource(R.string.unread_count, state.unreadCount),
                ),
                selected = state.unreadOnly,
                onSelect = vm::showUnreadOnly,
            )
            Spacer(Modifier.height(8.dp))
        }

        PullToRefreshBox(isRefreshing = state.refreshing, onRefresh = vm::refresh, modifier = Modifier.fillMaxSize()) {
            when {
                state.loading -> SkeletonRows(4, Modifier.padding(16.dp))
                state.error != null && state.items.isEmpty() -> MessageBox(state.error!!, onRetry = vm::load)
                state.visible.isEmpty() -> MessageBox(stringResource(R.string.no_notifications))
                else -> LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(state.visible, key = { it.id }) { n ->
                        val action = notificationAction(n)?.takeIf(isAvailable)
                        NotificationRow(n, onClick = {
                            container.analytics.log(AnalyticsEvent.OpenNotification(n.kind))
                            if (!n.read) vm.markRead(n.id)
                            action?.let(onOpenAction)
                        })
                    }
                    if (state.loadingMore) {
                        item {
                            Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(Modifier.size(28.dp), color = c.primary)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Unread rows are tinted gold with a dot, read rows are plain cards. */
@Composable
private fun NotificationRow(n: NotificationDto, onClick: () -> Unit) {
    val c = Aghour.colors
    val shape = RoundedCornerShape(14.dp)

    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (n.read) c.surface else c.highlight)
            .border(1.dp, if (n.read) c.line else c.gold.copy(alpha = 0.40f), shape)
            .clickable(onClick = onClick)
            .padding(12.dp),
    ) {
        Box(Modifier.size(38.dp).background(c.surface2, CircleShape), contentAlignment = Alignment.Center) {
            Icon(notificationIcon(n.kind), contentDescription = null, tint = c.ink, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(n.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = c.ink, modifier = Modifier.weight(1f))
                if (!n.read) Box(Modifier.size(8.dp).background(c.gold, CircleShape))
            }
            Text(n.body, style = MaterialTheme.typography.bodySmall, color = c.muted)
            Row(Modifier.fillMaxWidth().padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.weight(1f))
                Text(relativeTime(n.createdAt), style = MaterialTheme.typography.labelSmall, color = c.muted)
            }
        }
    }
}
