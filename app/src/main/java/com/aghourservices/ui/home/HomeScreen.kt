package com.aghourservices.ui.home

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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.outlined.AddBusiness
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.aghourservices.R
import com.aghourservices.data.remote.ArticleDto
import com.aghourservices.data.remote.CategoryDto
import com.aghourservices.data.remote.FirmDto
import com.aghourservices.ui.components.Badge
import com.aghourservices.ui.components.Chevron
import com.aghourservices.ui.components.FirmTile
import com.aghourservices.ui.components.IconTile
import com.aghourservices.ui.components.MessageBox
import com.aghourservices.ui.components.PhotoOrMark
import com.aghourservices.ui.components.SurfaceCard
import com.aghourservices.ui.components.UserAvatar
import com.aghourservices.ui.components.apiAssetUrl
import com.aghourservices.ui.components.kindLabel
import com.aghourservices.ui.components.kindTone
import com.aghourservices.ui.components.relativeTime
import com.aghourservices.ui.components.SearchPill
import com.aghourservices.ui.components.SectionHeader
import com.aghourservices.ui.components.SkeletonRows
import com.aghourservices.ui.components.StatusBarIcons
import com.aghourservices.ui.components.appContainer
import com.aghourservices.ui.components.categoryIconUrl
import com.aghourservices.ui.components.greeting
import com.aghourservices.ui.components.shimmer
import com.aghourservices.ui.theme.Aghour

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onCategoryClick: (CategoryDto) -> Unit,
    onExplore: () -> Unit,
    onFirmClick: (FirmDto) -> Unit,
    onArticleClick: (ArticleDto) -> Unit,
    onBannerClick: (String?) -> Unit,
    onSeeAllNews: () -> Unit,
    /** Extra space under the content for the floating create button. */
    bottomClearance: androidx.compose.ui.unit.Dp = 0.dp,
    /** null while plans are switched off and the user cannot add firms: the card is hidden. */
    onAddFirm: (() -> Unit)?,
    onNotifications: () -> Unit,
    onProfile: () -> Unit,
) {
    val container = appContainer()
    val vm: HomeViewModel = viewModel { HomeViewModel(container.catalog, container.owner, container.admin.changes) }
    val state by vm.state.collectAsStateWithLifecycle()
    val user by container.auth.currentUser.collectAsStateWithLifecycle()
    val c = Aghour.colors
    StatusBarIcons()

    // Refresh the bell each time Home comes back (e.g. after reading notifications).
    LifecycleResumeEffect(Unit) {
        vm.loadUnread()
        onPauseOrDispose {}
    }

    PullToRefreshBox(
        isRefreshing = state.refreshing,
        onRefresh = { vm.refresh(); vm.loadUnread() },
        modifier = Modifier.fillMaxSize().background(c.page),
    ) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(bottom = 24.dp + bottomClearance),
        ) {
            // Greeting in large type, with the bell and the user's picture (opens the profile tab).
            Column(Modifier.padding(start = 20.dp, end = 16.dp, top = 12.dp)) {
                Row(verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f)) {
                        Text(greeting(), color = c.muted, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
                        Text(
                            user?.name?.substringBefore(' ') ?: stringResource(R.string.hey_guest),
                            color = c.ink,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 30.sp,
                            lineHeight = 40.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Place, contentDescription = null, tint = c.brand, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(3.dp))
                            Text(stringResource(R.string.village_name), color = c.brand, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    BellButton(state.unreadCount, onNotifications)
                    Spacer(Modifier.width(10.dp))
                    ProfileButton(user?.name, user?.avatarUrl, onProfile)
                }
                Spacer(Modifier.height(16.dp))
                SearchPill(stringResource(R.string.search_hint), onClick = onExplore)
            }

            // Two rows of categories; the rest are one tap away in Explore.
            Column(Modifier.padding(horizontal = 16.dp).padding(top = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionHeader(stringResource(R.string.section_categories), stringResource(R.string.see_all), onExplore)
                when {
                    state.loading -> CategoriesSkeleton()
                    state.error != null && state.categories.isEmpty() -> MessageBox(state.error!!, onRetry = { vm.load() })
                    else -> CategoryGrid(state.categories.take(CATEGORY_SLOTS), onCategoryClick)
                }
            }

            if (onAddFirm != null) {
                AddFirmCard(onAddFirm, Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp))
            }

            // Data-driven banners are hidden until a real banner source is connected.
            HomeBannersSection(
                banners = state.banners,
                onBannerClick = onBannerClick,
                modifier = Modifier.padding(horizontal = 16.dp),
            )

            // Advertisements have their own section and remain hidden until real ad data exists.
            HomeAdsSection(
                ads = state.ads,
                onFirmClick = onFirmClick,
                categories = state.categories,
                modifier = Modifier.padding(horizontal = 16.dp),
            )

            if (state.featuredFirms.isNotEmpty()) {
                Box(Modifier.padding(start = 16.dp, end = 16.dp, top = 22.dp, bottom = 10.dp)) {
                    SectionHeader(stringResource(R.string.featured_firms), stringResource(R.string.see_all), onExplore)
                }
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(state.featuredFirms, key = { it.id }) { firm ->
                        FirmTile(firm, onClick = { onFirmClick(firm) }, modifier = Modifier.width(224.dp))
                    }
                }
            }

            if (state.latestNews.isNotEmpty()) {
                Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 22.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(stringResource(R.string.section_latest_news), stringResource(R.string.see_all), onSeeAllNews)
                    state.latestNews.forEach { article -> NewsPreview(article, onClick = { onArticleClick(article) }) }
                }
            }

            if (state.loading) SkeletonRows(3, Modifier.padding(16.dp))
        }
    }
}

/** Eight tiles = two rows of four. */
private const val CATEGORY_SLOTS = 8
private const val CATEGORY_COLUMNS = 4

@Composable
private fun CategoryGrid(categories: List<CategoryDto>, onClick: (CategoryDto) -> Unit) {
    val c = Aghour.colors
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        categories.chunked(CATEGORY_COLUMNS).forEach { row ->
            Row(Modifier.fillMaxWidth()) {
                row.forEach { category ->
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable { onClick(category) }.padding(vertical = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        IconTile(categoryIconUrl(category.iconUrl), size = 60.dp)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            category.name,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = c.ink,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                // Keep the last row's tiles in their columns.
                repeat(CATEGORY_COLUMNS - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** Plans / add-firm entry: a plain card now that the static banner is gone. */
@Composable
private fun AddFirmCard(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = Aghour.colors
    SurfaceCard(modifier, onClick = onClick, padding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(c.primary.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.AddBusiness, contentDescription = null, tint = c.brand, modifier = Modifier.size(24.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.add_your_firm), style = MaterialTheme.typography.titleSmall, color = c.ink)
                Text(stringResource(R.string.add_your_firm_body), style = MaterialTheme.typography.bodySmall, color = c.muted)
            }
            Chevron()
        }
    }
}

/** Latest news on Home: first photo (or the mark), title, kind and time. */
@Composable
private fun NewsPreview(article: ArticleDto, onClick: () -> Unit) {
    val c = Aghour.colors
    SurfaceCard(onClick = onClick, padding = 12.dp) {
        Row {
            PhotoOrMark(
                article.attachments.firstOrNull()?.let { apiAssetUrl(it.url) },
                Modifier.size(76.dp).clip(RoundedCornerShape(12.dp)),
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(article.title, style = MaterialTheme.typography.titleSmall, color = c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Badge(kindLabel(article.kind), kindTone(article.kind))
                    Spacer(Modifier.width(6.dp))
                    Text(relativeTime(article.publishedAt), style = MaterialTheme.typography.labelSmall, color = c.muted)
                }
            }
        }
    }
}

/** The signed-in user's picture (or letter), or a person icon for guests. Opens the profile tab. */
@Composable
private fun ProfileButton(name: String?, avatarUrl: String?, onClick: () -> Unit) {
    val c = Aghour.colors
    Box(Modifier.size(42.dp).clip(CircleShape).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        if (name != null) {
            UserAvatar(name, avatarUrl, size = 42.dp)
        } else {
            Box(Modifier.fillMaxSize().background(c.surface2), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Person, contentDescription = stringResource(R.string.profile), tint = c.ink, modifier = Modifier.size(22.dp))
            }
        }
    }
}

/** Bell tile with a clean, round unread counter badge. */
@Composable
private fun BellButton(unread: Int, onClick: () -> Unit) {
    val c = Aghour.colors
    Box {
        Box(
            Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(c.surface)
                .border(1.dp, c.line, CircleShape)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Notifications, contentDescription = stringResource(R.string.notifications), tint = c.ink, modifier = Modifier.size(22.dp))
        }
        if (unread > 0) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 6.dp, y = (-6).dp)
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(c.gold)
                    .border(1.5.dp, c.surface, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (unread > 9) "9+" else "$unread",
                    color = c.onGold,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun CategoriesSkeleton() {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        repeat(2) {
            Row(Modifier.fillMaxWidth()) {
                repeat(CATEGORY_COLUMNS) {
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        Box(Modifier.size(60.dp).clip(RoundedCornerShape(19.dp)).shimmer())
                    }
                }
            }
        }
    }
}
