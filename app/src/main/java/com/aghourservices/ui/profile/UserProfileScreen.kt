package com.aghourservices.ui.profile

import com.aghourservices.ui.components.VerifiedBadge
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Article
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.aghourservices.R
import com.aghourservices.data.remote.ApiResult
import com.aghourservices.data.remote.ArticleDto
import com.aghourservices.data.remote.FirmDto
import com.aghourservices.data.remote.PublicUserDto
import com.aghourservices.data.repository.CatalogRepository
import com.aghourservices.ui.components.BrandMark
import com.aghourservices.ui.components.FirmTile
import com.aghourservices.ui.components.MessageBox
import com.aghourservices.ui.components.MutedText
import com.aghourservices.ui.components.NewsRow
import com.aghourservices.ui.components.OverlayIconButton
import com.aghourservices.ui.components.ScreenTitle
import com.aghourservices.ui.components.SkeletonRows
import com.aghourservices.ui.components.StatusBarIcons
import com.aghourservices.ui.components.SurfaceCard
import com.aghourservices.ui.components.UserAvatar
import com.aghourservices.ui.components.appContainer
import com.aghourservices.ui.components.formatDate
import com.aghourservices.ui.theme.Aghour
import com.aghourservices.ui.theme.Forest
import com.aghourservices.ui.theme.LogoGold
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class PublicTab { Firms, Posts }

data class UserProfileUiState(
    val loading: Boolean = true,
    val profile: PublicUserDto? = null,
    val error: String? = null,
    val tab: PublicTab = PublicTab.Firms,
    val firms: List<FirmDto> = emptyList(),
    val firmsPage: Int = 0,
    val firmsCanLoadMore: Boolean = false,
    val articles: List<ArticleDto> = emptyList(),
    val articlesPage: Int = 0,
    val articlesCanLoadMore: Boolean = false,
    val loadingMore: Boolean = false,
)

/** Someone's public profile: their card, then their live firms and published posts, paged. */
class UserProfileViewModel(private val catalog: CatalogRepository, private val userId: Long) : ViewModel() {
    private val _state = MutableStateFlow(UserProfileUiState())
    val state: StateFlow<UserProfileUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        _state.value = UserProfileUiState(loading = true)
        viewModelScope.launch {
            when (val result = catalog.userProfile(userId)) {
                is ApiResult.Success -> {
                    _state.update { it.copy(loading = false, profile = result.data) }
                    loadFirms()
                    loadArticles()
                }
                is ApiResult.Failure -> _state.update { it.copy(loading = false, error = result.message) }
            }
        }
    }

    fun selectTab(tab: PublicTab) = _state.update { it.copy(tab = tab) }

    fun loadMore() {
        val s = _state.value
        if (s.loadingMore) return
        when (s.tab) {
            PublicTab.Firms -> if (s.firmsCanLoadMore) viewModelScope.launch { loadFirms() }
            PublicTab.Posts -> if (s.articlesCanLoadMore) viewModelScope.launch { loadArticles() }
        }
    }

    private suspend fun loadFirms() {
        val page = _state.value.firmsPage + 1
        _state.update { it.copy(loadingMore = page > 1) }
        (catalog.ownerFirms(userId, page) as? ApiResult.Success)?.data?.let { r ->
            // A server that predates owner_id ignores it and lists everyone's firms: keep only this
            // user's, so an old backend can never show strangers' firms on this profile.
            val mine = r.data.filter { it.ownerId == userId }
            _state.update { it.copy(firms = it.firms + mine, firmsPage = page, firmsCanLoadMore = page < r.meta.totalPages && mine.isNotEmpty()) }
        }
        _state.update { it.copy(loadingMore = false) }
    }

    private suspend fun loadArticles() {
        val page = _state.value.articlesPage + 1
        _state.update { it.copy(loadingMore = page > 1) }
        (catalog.authorArticles(userId, page) as? ApiResult.Success)?.data?.let { r ->
            val mine = r.data.filter { it.author.id == userId } // same guard as loadFirms
            _state.update { it.copy(articles = it.articles + mine, articlesPage = page, articlesCanLoadMore = page < r.meta.totalPages && mine.isNotEmpty()) }
        }
        _state.update { it.copy(loadingMore = false) }
    }
}

@Composable
fun UserProfileScreen(
    userId: Long,
    onBack: () -> Unit,
    onFirmClick: (FirmDto) -> Unit,
    onArticleClick: (ArticleDto) -> Unit,
) {
    val container = appContainer()
    val vm: UserProfileViewModel = viewModel(key = "profile-$userId") { UserProfileViewModel(container.catalog, userId) }
    val state by vm.state.collectAsStateWithLifecycle()
    val c = Aghour.colors
    val profile = state.profile

    if (profile == null) {
        Column(Modifier.fillMaxSize().background(c.page)) {
            ScreenTitle(title = "", onBack = onBack)
            when {
                state.loading -> SkeletonRows(3, Modifier.padding(16.dp))
                else -> MessageBox(state.error ?: stringResource(R.string.profile_unavailable), onRetry = vm::load)
            }
        }
        return
    }

    StatusBarIcons(overPhoto = true)
    val listState = rememberLazyListState()
    val reachedEnd by remember {
        derivedStateOf {
            val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            last >= listState.layoutInfo.totalItemsCount - 3
        }
    }
    LaunchedEffect(reachedEnd, state.tab) { if (reachedEnd) vm.loadMore() }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().background(c.page),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        item(key = "header") { ProfileHeader(profile, onBack) }
        item(key = "tabs") {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                TabCell(PublicTab.Firms, Icons.Outlined.Storefront, R.string.stat_firms, state.tab, vm::selectTab, Modifier.weight(1f))
                TabCell(PublicTab.Posts, Icons.AutoMirrored.Outlined.Article, R.string.stat_posts, state.tab, vm::selectTab, Modifier.weight(1f))
            }
            HorizontalDivider(color = c.line, modifier = Modifier.padding(horizontal = 16.dp))
            Spacer(Modifier.height(12.dp))
        }
        when (state.tab) {
            PublicTab.Firms -> {
                if (state.firms.isEmpty() && !state.loadingMore) {
                    item(key = "no-firms") { EmptyLine(R.string.no_public_firms) }
                }
                items(state.firms.chunked(2), key = { row -> "f-" + row.first().id }) { row ->
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { firm ->
                            FirmTile(firm, onClick = { onFirmClick(firm) }, modifier = Modifier.weight(1f), imageHeight = 104.dp)
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
            PublicTab.Posts -> {
                if (state.articles.isEmpty() && !state.loadingMore) {
                    item(key = "no-posts") { EmptyLine(R.string.no_public_posts) }
                }
                items(state.articles, key = { "a-" + it.id }) { article ->
                    NewsRow(article, onClick = { onArticleClick(article) }, modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp))
                }
            }
        }
        if (state.loadingMore) {
            item(key = "more") {
                Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.size(28.dp), color = c.primary)
                }
            }
        }
    }
}

@Composable
private fun ProfileHeader(profile: PublicUserDto, onBack: () -> Unit) {
    val c = Aghour.colors
    val avatar = 96.dp
    Column {
        Box(Modifier.fillMaxWidth().height(150.dp).background(Brush.linearGradient(listOf(Forest, Color(0xFF1D5B3F), LogoGold.copy(alpha = 0.85f))))) {
            BrandMark(Modifier.align(Alignment.CenterStart).padding(start = 24.dp).size(90.dp), alpha = 0.10f)
            Box(Modifier.align(Alignment.TopStart).statusBarsPadding().padding(12.dp)) {
                OverlayIconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back), tint = Color.White) }
            }
        }
        Column(Modifier.padding(horizontal = 16.dp).pullUp(avatar / 2)) {
            Box(Modifier.size(avatar).clip(CircleShape).background(c.page).padding(4.dp).clip(CircleShape)) {
                UserAvatar(profile.name, profile.avatarUrl, size = avatar - 8.dp)
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(profile.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                if (profile.verified) VerifiedBadge(size = 22.dp)
            }
            profile.joinedAt?.let { Text(stringResource(R.string.joined_on, formatDate(it)), style = MaterialTheme.typography.bodyMedium, color = c.muted) }
            Spacer(Modifier.height(12.dp))
            SurfaceCard(padding = 0.dp) {
                Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Stat(profile.firmsCount ?: 0, R.string.stat_firms, Modifier.weight(1f))
                    VerticalDivider(Modifier.height(32.dp), color = c.line)
                    Stat(profile.articlesCount ?: 0, R.string.stat_posts, Modifier.weight(1f))
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

/** Draws the content [by] higher (over the cover) and gives that space back to the layout. */
private fun Modifier.pullUp(by: Dp): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val dy = by.roundToPx()
    layout(placeable.width, (placeable.height - dy).coerceAtLeast(0)) { placeable.place(0, -dy) }
}

@Composable
private fun Stat(count: Int, label: Int, modifier: Modifier) {
    val c = Aghour.colors
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text("$count", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = c.ink)
        Text(stringResource(label), style = MaterialTheme.typography.labelMedium, color = c.muted)
    }
}

@Composable
private fun TabCell(tab: PublicTab, icon: ImageVector, label: Int, selected: PublicTab, onSelect: (PublicTab) -> Unit, modifier: Modifier) {
    val c = Aghour.colors
    val on = tab == selected
    Column(modifier.clip(RoundedCornerShape(8.dp)).clickable { onSelect(tab) }.padding(top = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = if (on) c.brand else c.muted, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(5.dp))
            Text(stringResource(label), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = if (on) c.brand else c.muted)
        }
        Spacer(Modifier.height(9.dp))
        Box(Modifier.fillMaxWidth().height(3.dp).background(if (on) c.primary else Color.Transparent, RoundedCornerShape(50)))
    }
}

@Composable
private fun EmptyLine(message: Int) {
    Box(Modifier.fillMaxWidth().padding(vertical = 28.dp), contentAlignment = Alignment.Center) {
        MutedText(stringResource(message))
    }
}
