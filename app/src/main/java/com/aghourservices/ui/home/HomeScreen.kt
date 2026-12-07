package com.aghourservices.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Handyman
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.LocalPharmacy
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.outlined.AddBusiness
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import com.aghourservices.R
import com.aghourservices.data.remote.ArticleDto
import com.aghourservices.data.remote.CategoryDto
import com.aghourservices.data.remote.EmergencyNumberDto
import com.aghourservices.data.remote.FirmDto
import com.aghourservices.data.remote.HomeArticleDto
import com.aghourservices.data.remote.HomeDto
import com.aghourservices.data.remote.HomeListingDto
import com.aghourservices.di.ExploreRequest
import com.aghourservices.ui.components.CategoryTile
import com.aghourservices.ui.components.FirmStatusLine
import com.aghourservices.ui.components.ListingCardSkeleton
import com.aghourservices.ui.components.MessageBox
import com.aghourservices.ui.components.ProfileAvatar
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
import com.aghourservices.ui.components.apiAssetUrl
import com.aghourservices.ui.components.appContainer
import com.aghourservices.ui.components.arabicDigits
import com.aghourservices.ui.components.arabicNumber
import com.aghourservices.ui.components.asHeading
import com.aghourservices.ui.components.categoryIconUrl
import com.aghourservices.ui.components.firstName
import com.aghourservices.ui.components.greeting
import com.aghourservices.ui.components.kindLabel
import com.aghourservices.ui.components.listingPrice
import com.aghourservices.ui.components.openDialer
import com.aghourservices.ui.components.relativeTime
import com.aghourservices.ui.components.shimmer
import com.aghourservices.ui.theme.AccentTone
import com.aghourservices.ui.theme.Aghour
import com.aghourservices.ui.theme.accent
import kotlinx.coroutines.launch

/** How many categories the home grid shows (4 × 2); "الكل" opens the rest in Explore. */
private const val GRID_CATEGORIES = 8

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onProfile: () -> Unit,
    onNotifications: () -> Unit,
    /** Opens Explore with these filters (search box, quick actions, categories, "see all"). */
    onExplore: (ExploreRequest) -> Unit,
    onCategoryClick: (CategoryDto) -> Unit,
    onArticleClick: (Long) -> Unit,
    onSeeAllNews: () -> Unit,
    onListingClick: (Long) -> Unit,
    onSeeAllMarket: () -> Unit,
    onFirmClick: (FirmDto) -> Unit,
    onAddFirm: () -> Unit,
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
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    var emergencyY by remember { mutableFloatStateOf(-1f) }
    val c = Aghour.colors
    StatusBarIcons()

    // Refresh the bell each time Home comes back (e.g. after reading notifications).
    LifecycleResumeEffect(Unit) {
        vm.loadUnread()
        onPauseOrDispose {}
    }

    val home = state.home
    val loading = state.loading && home == null
    PullToRefreshBox(
        isRefreshing = state.refreshing,
        onRefresh = { vm.refresh(); vm.loadUnread() },
        modifier = Modifier.fillMaxSize().background(c.page),
    ) {
        Column(
            Modifier.fillMaxSize().verticalScroll(scroll).statusBarsPadding().padding(top = 12.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                val firstName = firstName(user?.name) ?: home?.user?.firstName?.takeIf { it.isNotEmpty() }
                Header(
                    name = user?.name,
                    firstName = firstName,
                    avatarUrl = user?.avatarUrl ?: home?.user?.avatarUrl,
                    unread = state.unreadCount,
                    onProfile = onProfile,
                    onNotifications = onNotifications,
                )
                SearchBox(onClick = { onExplore(ExploreRequest(focusSearch = true)) })
                QuickActions(
                    onPharmacy = { onExplore(ExploreRequest(categoryId = home?.categoryId("pharmacy"), openNow = true)) },
                    onCraftsman = { onExplore(ExploreRequest(categoryId = home?.categoryId("craft"))) },
                    onEmergency = if (home?.emergencyNumbers.isNullOrEmpty()) null else ({
                        if (emergencyY >= 0) scope.launch { scroll.animateScrollTo(emergencyY.toInt()) }
                    }),
                )
            }

            if (state.error != null && home == null) {
                MessageBox(state.error!!, onRetry = { vm.load() })
            }

            when {
                loading -> CategoriesSkeleton()
                !home?.categories.isNullOrEmpty() -> Categories(home.categories, onCategoryClick, onAll = { onExplore(ExploreRequest()) })
            }

            when {
                loading -> SkeletonRows(3, Modifier.padding(horizontal = 16.dp))
                home?.latestNews?.featured != null -> LatestNews(home.latestNews.featured, home.latestNews.items, onArticleClick, onSeeAllNews)
            }

            when {
                loading -> MarketSkeleton()
                !home?.newInMarket.isNullOrEmpty() -> NewInMarket(home.newInMarket, onListingClick, onSeeAllMarket)
            }

            if (!home?.featuredBusinesses.isNullOrEmpty()) {
                FeaturedFirms(home.featuredBusinesses, onFirmClick, onSeeAll = { onExplore(ExploreRequest()) })
            }

            if (!home?.emergencyNumbers.isNullOrEmpty()) {
                EmergencyNumbers(home.emergencyNumbers, Modifier.onGloballyPositioned { emergencyY = it.positionInParent().y })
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

            if (!loading) AddFirmBanner(onAddFirm)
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

private fun HomeDto.categoryId(iconKey: String): Long? = categories.firstOrNull { it.icon == iconKey }?.id

/** Avatar, greeting and name (one button to the profile), and the bell. */
@Composable
private fun Header(
    name: String?,
    firstName: String?,
    avatarUrl: String?,
    unread: Int,
    onProfile: () -> Unit,
    onNotifications: () -> Unit,
) {
    val c = Aghour.colors
    val hello = if (firstName != null) stringResource(R.string.home_hello, firstName) else stringResource(R.string.home_hello_guest)
    val link = stringResource(if (name != null) R.string.home_profile_link else R.string.home_guest_link)
    val description = "${greeting()}، $hello، $link"
    Row(verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier
                .weight(1f)
                .heightIn(min = 52.dp)
                .clip(RoundedCornerShape(16.dp))
                .clickable(onClick = onProfile)
                .clearAndSetSemantics {
                    contentDescription = description
                    role = Role.Button
                },
            verticalAlignment = Alignment.CenterVertically,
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
            ProfileAvatar(name, avatarUrl, size = 52.dp, description = description, onClick = onProfile, clickable = false)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(greeting(), color = c.muted, style = MaterialTheme.typography.bodySmall)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        hello,
                        color = c.ink,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = null, tint = c.muted, modifier = Modifier.size(20.dp))
                }
                Text(link, color = c.brand, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.width(8.dp))
        BellButton(unread, onNotifications)
    }
}

/** Bell tile with a round unread counter. */
@Composable
private fun BellButton(unread: Int, onClick: () -> Unit) {
    val c = Aghour.colors
    val description = if (unread > 0) stringResource(R.string.notifications_unread_description, arabicNumber(unread.toLong()))
    else stringResource(R.string.notifications)
    Box(
        Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(c.surface)
            .border(1.dp, c.line, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .semantics { contentDescription = description; role = Role.Button },
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Outlined.Notifications, contentDescription = null, tint = c.ink, modifier = Modifier.size(22.dp))
        if (unread > 0) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = (-5).dp, y = 5.dp)
                    .heightIn(min = 18.dp)
                    .clip(CircleShape)
                    .background(c.gold)
                    .padding(horizontal = 5.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (unread > 9) "+${arabicNumber(9)}" else arabicNumber(unread.toLong()),
                    color = c.onGold,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                )
            }
        }
    }
}

/** Looks like a search field; opens Explore with the keyboard up. */
@Composable
private fun SearchBox(onClick: () -> Unit) {
    val c = Aghour.colors
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(c.surface)
            .border(1.dp, c.line, RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Search, contentDescription = null, tint = c.muted, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Text(stringResource(R.string.home_search_hint), color = c.muted, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun QuickActions(onPharmacy: () -> Unit, onCraftsman: () -> Unit, onEmergency: (() -> Unit)?) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        QuickAction(Icons.Outlined.LocalPharmacy, stringResource(R.string.quick_open_pharmacy), AccentTone.Green, onPharmacy)
        QuickAction(Icons.Outlined.Handyman, stringResource(R.string.quick_craftsman), AccentTone.Orange, onCraftsman)
        if (onEmergency != null) QuickAction(Icons.Outlined.Call, stringResource(R.string.emergency_numbers), AccentTone.Red, onEmergency)
    }
}

@Composable
private fun RowScope.QuickAction(icon: ImageVector, label: String, tone: AccentTone, onClick: () -> Unit) {
    val a = accent(tone)
    val c = Aghour.colors
    Column(
        Modifier
            .weight(1f)
            .clip(RoundedCornerShape(16.dp))
            .background(a.bg)
            .border(1.dp, a.line, RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(icon, contentDescription = null, tint = a.fg, modifier = Modifier.size(24.dp))
        // Two lines for every card, so the three line up whatever the label length.
        Text(label, color = c.ink, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, lineHeight = 18.sp, minLines = 2)
    }
}

@Composable
private fun Categories(categories: List<CategoryDto>, onClick: (CategoryDto) -> Unit, onAll: () -> Unit) {
    val c = Aghour.colors
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionHeader(stringResource(R.string.home_categories), stringResource(R.string.all), onAll)
        categories.take(GRID_CATEGORIES).chunked(4).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { category ->
                    Column(
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(role = Role.Button) { onClick(category) }
                            .padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        CategoryTile(categoryIconUrl(category.iconUrl), category.icon, size = 58.dp)
                        Text(
                            category.name,
                            color = c.ink,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun LatestNews(featured: ArticleDto, items: List<HomeArticleDto>, onClick: (Long) -> Unit, onSeeAll: () -> Unit) {
    val c = Aghour.colors
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionHeader(stringResource(R.string.home_latest_news), stringResource(R.string.home_all_news), onSeeAll)
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(c.surface)
                .border(1.dp, c.line, RoundedCornerShape(18.dp))
                .clickable { onClick(featured.id) },
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(130.dp)
                    .background(Brush.linearGradient(listOf(c.primary.copy(alpha = 0.55f), c.primary.copy(alpha = 0.15f)))),
                contentAlignment = Alignment.BottomStart,
            ) {
                featured.attachments.firstOrNull()?.let { cover ->
                    AsyncImage(
                        model = apiAssetUrl(cover.url),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Text(
                    stringResource(R.string.home_newest),
                    color = c.onPrimary,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(12.dp).background(c.primary, RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 2.dp),
                )
            }
            Column(Modifier.padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(featured.title, color = c.ink, style = MaterialTheme.typography.titleMedium, maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.asHeading())
                Text(
                    listOf(featured.typeLabel ?: kindLabel(featured.kind), arabicDigits(relativeTime(featured.publishedAt))).filter { it.isNotEmpty() }.joinToString(" · "),
                    color = c.muted,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        if (items.isNotEmpty()) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(c.surface)
                    .border(1.dp, c.line, RoundedCornerShape(16.dp)),
            ) {
                items.forEachIndexed { index, item ->
                    if (index > 0) HorizontalDivider(color = c.line)
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable { onClick(item.id) }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TypeBadge(item.typeLabel ?: kindLabel(item.kind), item.kind)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            item.title,
                            color = c.ink,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(arabicDigits(relativeTime(item.publishedAt)), color = c.muted, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

/** خبر / إعلان / مقال / وفاة, each with its own soft colour; a death notice stays neutral. */
@Composable
private fun TypeBadge(label: String, kind: String) {
    val c = Aghour.colors
    val (fg, bg, line) = when (kind) {
        "announcement" -> accent(AccentTone.Blue).let { Triple(it.fg, it.bg, it.line) }
        "article" -> accent(AccentTone.Purple).let { Triple(it.fg, it.bg, it.line) }
        "deaths" -> Triple(c.muted, c.surface2, c.line)
        else -> accent(AccentTone.Green).let { Triple(it.fg, it.bg, it.line) }
    }
    Text(
        label,
        color = fg,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        modifier = Modifier
            .background(bg, RoundedCornerShape(50))
            .border(1.dp, line, RoundedCornerShape(50))
            .padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

@Composable
private fun NewInMarket(listings: List<HomeListingDto>, onClick: (Long) -> Unit, onSeeAll: () -> Unit) {
    val c = Aghour.colors
    val tile = accent(AccentTone.Purple)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.padding(horizontal = 16.dp)) {
            SectionHeader(stringResource(R.string.market_new_in_market), stringResource(R.string.see_all), onSeeAll)
        }
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(listings, key = { it.id }) { listing ->
                Column(
                    Modifier
                        .width(146.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(c.surface)
                        .border(1.dp, c.line, RoundedCornerShape(16.dp))
                        .clickable { onClick(listing.id) },
                ) {
                    Box(Modifier.fillMaxWidth().height(96.dp).background(tile.bg), contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.Image, contentDescription = null, tint = tile.fg, modifier = Modifier.size(28.dp))
                        apiAssetUrl(listing.coverThumbUrl)?.let { url ->
                            AsyncImage(model = url, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        }
                    }
                    Column(Modifier.padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            listing.title,
                            color = c.ink,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            minLines = 2,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            listing.priceText ?: listingPrice(listing.price, listing.priceType),
                            color = c.brand,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FeaturedFirms(firms: List<FirmDto>, onClick: (FirmDto) -> Unit, onSeeAll: () -> Unit) {
    val c = Aghour.colors
    val context = LocalContext.current
    val green = accent(AccentTone.Green)
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionHeader(stringResource(R.string.featured_firms), stringResource(R.string.see_all), onSeeAll)
        firms.forEach { firm ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(c.surface)
                    .border(1.dp, c.line, RoundedCornerShape(16.dp))
                    .clickable { onClick(firm) }
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CategoryTile(categoryIconUrl(firm.category.iconUrl), firm.category.icon, size = 48.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(firm.name, color = c.ink, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.asHeading())
                    Text(firm.category.name, color = c.muted, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                    FirmStatusLine(firm)
                }
                firm.phone?.takeIf { it.isNotBlank() }?.let { phone ->
                    Spacer(Modifier.width(8.dp))
                    val description = stringResource(R.string.call_firm_description, firm.name)
                    Box(
                        Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(green.bg)
                            .clickable { context.openDialer(phone) }
                            .semantics { contentDescription = description; role = Role.Button },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Filled.Call, contentDescription = null, tint = green.fg, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}

/** The emergency strip: each number opens the dialer with it typed in (never calls by itself). */
@Composable
private fun EmergencyNumbers(numbers: List<EmergencyNumberDto>, modifier: Modifier = Modifier) {
    val red = accent(AccentTone.Red)
    val context = LocalContext.current
    Column(
        modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(red.bg)
            .border(1.dp, red.line, RoundedCornerShape(18.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(stringResource(R.string.emergency_numbers), color = red.fg, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, modifier = Modifier.asHeading())
        numbers.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { number ->
                    val description = stringResource(R.string.emergency_call_description, number.name, number.number)
                    Column(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(red.line.copy(alpha = 0.45f))
                            .clickable { context.openDialer(number.number) }
                            .clearAndSetSemantics { contentDescription = description; role = Role.Button }
                            .padding(horizontal = 4.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
                    ) {
                        Text(arabicDigits(number.number), color = red.fg, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                        Text(number.name, color = red.fg, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
                    }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun AddFirmBanner(onAddFirm: () -> Unit) {
    val c = Aghour.colors
    val green = accent(AccentTone.Green)
    Row(
        Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(green.bg)
            .border(1.dp, green.line, RoundedCornerShape(18.dp))
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.home_banner_title), color = c.ink, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
            Text(stringResource(R.string.home_banner_body), color = c.muted, style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.width(12.dp))
        Button(
            onClick = onAddFirm,
            modifier = Modifier.heightIn(min = 48.dp),
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = c.onPrimary),
        ) {
            Text(stringResource(R.string.home_banner_action), fontWeight = FontWeight.ExtraBold, maxLines = 1)
        }
    }
}

// ---- Skeletons, shaped like each section ----

@Composable
private fun CategoriesSkeleton() {
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.width(90.dp).height(18.dp).clip(RoundedCornerShape(6.dp)).shimmer())
        repeat(2) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(4) {
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        SkeletonBox(58.dp, 58.dp, 18.dp)
                        Spacer(Modifier.height(6.dp))
                        SkeletonBox(44.dp, 10.dp, 5.dp)
                    }
                }
            }
        }
    }
}

@Composable
private fun MarketSkeleton() {
    Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        repeat(3) { ListingCardSkeleton(width = 146.dp) }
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

@Composable
private fun SkeletonBox(width: Dp, height: Dp, corner: Dp) {
    Box(Modifier.width(width).height(height).clip(RoundedCornerShape(corner)).shimmer())
}
