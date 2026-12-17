package com.aghourservices.ui.owner

import com.aghourservices.ui.components.FirmVerifiedBadge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import com.aghourservices.data.remote.CategoryDto
import com.aghourservices.data.remote.FirmDto
import com.aghourservices.data.repository.AdminRepository
import com.aghourservices.data.repository.CatalogRepository
import com.aghourservices.data.repository.OwnerRepository
import com.aghourservices.ui.components.Badge
import com.aghourservices.ui.components.ErrorBanner
import com.aghourservices.ui.components.IconTile
import com.aghourservices.ui.components.MessageBox
import com.aghourservices.ui.components.OwnerItemMenu
import com.aghourservices.ui.components.ScreenTitle
import com.aghourservices.ui.components.SkeletonRows
import com.aghourservices.ui.components.SurfaceCard
import com.aghourservices.ui.components.appContainer
import com.aghourservices.ui.components.firmIconUrl
import com.aghourservices.ui.components.firmStatusBadge
import com.aghourservices.ui.theme.Aghour
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MyFirmsUiState(
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val loadingMore: Boolean = false,
    val firms: List<FirmDto> = emptyList(),
    val categories: List<CategoryDto> = emptyList(),
    val page: Int = 0,
    val totalPages: Int = 1,
    val error: String? = null,
    /** The firm being deleted from its row; its menu is disabled meanwhile. */
    val deletingId: Long? = null,
    /** Why the last delete failed, shown above the list. */
    val actionError: String? = null,
) {
    val canLoadMore: Boolean get() = page < totalPages && !loading && !loadingMore && !refreshing
}

class MyFirmsViewModel(
    private val owner: OwnerRepository,
    private val catalog: CatalogRepository,
    private val admin: AdminRepository,
    changes: StateFlow<Int>,
) : ViewModel() {
    private val _state = MutableStateFlow(MyFirmsUiState())
    val state: StateFlow<MyFirmsUiState> = _state.asStateFlow()

    init {
        reload()
        // A firm was added, edited or deleted (AdminRepository.changes).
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

    /** Deletes one of the owner's firms from the list; the server checks it is theirs. */
    fun delete(id: Long) {
        if (_state.value.deletingId != null) return
        _state.update { it.copy(deletingId = id, actionError = null) }
        viewModelScope.launch {
            when (val r = admin.deleteFirm(id)) {
                is ApiResult.Success -> _state.update { s -> s.copy(deletingId = null, firms = s.firms.filterNot { it.id == id }) }
                is ApiResult.Failure -> _state.update { it.copy(deletingId = null, actionError = r.message) }
            }
        }
    }

    private suspend fun loadPage(page: Int) {
        val categories = (catalog.categories() as? ApiResult.Success)?.data.orEmpty()
        when (val r = owner.myFirms(page = page)) {
            is ApiResult.Success -> _state.update {
                it.copy(
                    loading = false,
                    refreshing = false,
                    loadingMore = false,
                    firms = if (page == 1) r.data.data else it.firms + r.data.data,
                    categories = categories,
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

/**
 * The owner's own firms, including pending / rejected / suspended ones (with a status badge).
 * [onAddFirm] is null for users who cannot add firms (decided in AppNavigation).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyFirmsScreen(
    onBack: () -> Unit,
    onFirmClick: (FirmDto) -> Unit,
    onEditFirm: (FirmDto) -> Unit,
    onAddFirm: (() -> Unit)? = null,
) {
    val container = appContainer()
    val vm: MyFirmsViewModel = viewModel { MyFirmsViewModel(container.owner, container.catalog, container.admin, container.admin.changes) }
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
        ScreenTitle(stringResource(R.string.my_firms), onBack = onBack) {
            if (onAddFirm != null) {
                IconButton(onClick = onAddFirm) { Icon(Icons.Filled.Add, stringResource(R.string.add_firm), tint = Aghour.colors.brand) }
            }
        }
        PullToRefreshBox(isRefreshing = state.refreshing, onRefresh = vm::refresh, modifier = Modifier.fillMaxSize()) {
            when {
                state.loading -> SkeletonRows(3, Modifier.padding(16.dp))
                state.error != null && state.firms.isEmpty() -> MessageBox(state.error!!, onRetry = vm::reload)
                state.firms.isEmpty() -> MessageBox(stringResource(R.string.no_my_firms))
                else -> LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (state.actionError != null) item(key = "error") { ErrorBanner(state.actionError) }
                    items(state.firms, key = { it.id }) { firm ->
                        MyFirmCard(
                            firm,
                            firmIconUrl(firm, state.categories),
                            busy = state.deletingId == firm.id,
                            onClick = { onFirmClick(firm) },
                            // The server's `can` narrows it; an older API without it means "yours".
                            onEdit = if (firm.can?.update == true) ({ onEditFirm(firm) }) else null,
                            onDelete = if (firm.can?.destroy == true) ({ vm.delete(firm.id) }) else null,
                        )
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

/**
 * One of the owner's firms, as in the designs: icon, name and category with the status badge at the
 * end, then a short note on what the status means for them (red when the firm was rejected).
 */
@Composable
private fun MyFirmCard(
    firm: FirmDto,
    iconUrl: String?,
    busy: Boolean,
    onClick: () -> Unit,
    onEdit: (() -> Unit)?,
    onDelete: (() -> Unit)?,
) {
    val c = Aghour.colors
    val (label, tone) = firmStatusBadge(firm)
    val note = when {
        firm.isRejected -> stringResource(R.string.rejection_reason, firm.rejectionReason.orEmpty())
        firm.status == "pending" -> stringResource(R.string.firm_review_note)
        firm.status == "suspended" -> stringResource(R.string.my_firm_note_suspended)
        else -> stringResource(R.string.my_firm_note_active)
    }
    SurfaceCard(onClick = onClick, padding = 12.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(iconUrl, size = 42.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(firm.name, style = MaterialTheme.typography.titleSmall, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    if (firm.verified) FirmVerifiedBadge(Modifier.padding(start = 4.dp), size = 14.dp)
                }
                Text(firm.category.name, style = MaterialTheme.typography.bodySmall, color = c.muted, maxLines = 1)
            }
            Spacer(Modifier.width(8.dp))
            Badge(label, tone)
            if (busy) {
                CircularProgressIndicator(Modifier.padding(start = 12.dp).size(20.dp), color = c.primary, strokeWidth = 2.dp)
            } else {
                OwnerItemMenu(
                    description = stringResource(R.string.my_firm_more),
                    deleteTitle = stringResource(R.string.delete_firm_title),
                    deleteBody = stringResource(R.string.delete_firm_body, firm.name),
                    onEdit = onEdit,
                    onDelete = onDelete,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            note,
            style = MaterialTheme.typography.bodySmall,
            color = if (firm.isRejected) c.bad else c.muted,
            modifier = Modifier
                .fillMaxWidth()
                .background(if (firm.isRejected) c.bad.copy(alpha = 0.10f) else c.surface2, RoundedCornerShape(10.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp),
        )
    }
}
