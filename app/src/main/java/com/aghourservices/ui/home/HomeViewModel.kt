package com.aghourservices.ui.home

import com.aghourservices.data.remote.HomeBannerDto
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aghourservices.data.remote.ApiResult
import com.aghourservices.data.remote.HomeDto
import com.aghourservices.data.repository.CatalogRepository
import com.aghourservices.data.repository.OwnerRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HomeUiState(
    /** The last home screen: from GET /home, or the copy saved on the phone until it answers. */
    val home: HomeDto? = null,
    /** Nothing to show yet: the sections draw skeletons. */
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    /** Shown only when there is nothing at all to show. */
    val error: String? = null,
    /** Unread notifications for the bell. */
    val unreadCount: Int = 0,
    /** «الإعلانات الرئيسية»; empty while loading, offline or when the dashboard has none. */
    val banners: List<HomeBannerDto> = emptyList(),
)

/** One call, GET /home, for every section. The saved copy is shown first so the screen never starts empty. */
class HomeViewModel(
    private val catalog: CatalogRepository,
    private val owner: OwnerRepository,
    adminChanges: StateFlow<Int>,
    /** MarketplaceRepository.changes: one of the user's listings was deleted. */
    marketChanges: StateFlow<Int>,
) : ViewModel() {

    private val _state = MutableStateFlow(HomeUiState())
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            catalog.savedHome()?.let { saved ->
                _state.update { if (it.home == null) it.copy(home = saved, loading = false) else it }
            }
        }
        load()
        // A firm or article was written from this app.
        viewModelScope.launch { adminChanges.drop(1).collect { refresh() } }
        viewModelScope.launch { marketChanges.drop(1).collect { refresh() } }
    }

    fun load(refresh: Boolean = false) {
        _state.update { it.copy(loading = it.home == null, refreshing = refresh, error = null) }
        // Separate from GET /home, so a banner problem never holds the rest of the screen back.
        viewModelScope.launch {
            (catalog.homeBanners() as? ApiResult.Success)?.let { result -> _state.update { it.copy(banners = result.data) } }
        }
        viewModelScope.launch {
            when (val result = catalog.home()) {
                is ApiResult.Success -> _state.update {
                    it.copy(
                        home = result.data,
                        loading = false,
                        refreshing = false,
                        unreadCount = result.data.user?.unreadNotificationsCount ?: it.unreadCount,
                    )
                }
                is ApiResult.Failure -> _state.update {
                    it.copy(loading = false, refreshing = false, error = result.message.takeIf { _ -> it.home == null })
                }
            }
        }
    }

    fun refresh() = load(refresh = true)

    /** Called each time Home is shown (notifications may have been read elsewhere). */
    fun loadUnread() {
        viewModelScope.launch {
            (owner.notifications(page = 1, perPage = 1) as? ApiResult.Success)?.let { r ->
                _state.update { it.copy(unreadCount = r.data.meta.unreadCount) }
            }
        }
    }
}
