package com.aghourservices.ui.home

import com.aghourservices.data.analytics.AnalyticsEvent
import com.aghourservices.ui.support.SupportCard
import com.aghourservices.ui.components.displayTitle
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import com.aghourservices.ui.components.ListingCard
import com.aghourservices.ui.components.RealEstateCardInfo
import com.aghourservices.data.remote.DealType
import androidx.compose.material.icons.outlined.AddShoppingCart
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.VolunteerActivism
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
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
import com.aghourservices.data.remote.FirmDto
import com.aghourservices.data.remote.HomeArticleDto
import com.aghourservices.data.remote.AuthorDto
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.foundation.shape.CircleShape
import com.aghourservices.ui.components.PhotoOrMark
import com.aghourservices.ui.components.UserAvatar
import com.aghourservices.ui.components.VerifiedBadge
import com.aghourservices.ui.components.apiAssetUrl
import com.aghourservices.ui.components.arabicNumber
import com.aghourservices.data.remote.HomeListingDto
import com.aghourservices.di.ExploreRequest
import com.aghourservices.ui.components.CategoryTile
import com.aghourservices.ui.components.FirmStatusLine
import com.aghourservices.ui.components.ListingCardSkeleton
import com.aghourservices.ui.components.MessageBox
import com.aghourservices.ui.components.ProfileAvatar
import com.aghourservices.ui.components.Badge
import com.aghourservices.ui.components.BadgeTone
import com.aghourservices.ui.components.Chevron
import com.aghourservices.ui.components.FirmTile
import com.aghourservices.ui.components.IconTile
import com.aghourservices.ui.components.MessageBox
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
import com.aghourservices.ui.emergency.EmergencyContactIconView
import com.aghourservices.ui.components.relativeTime
import com.aghourservices.ui.components.shimmer
import com.aghourservices.ui.theme.Aghour
import com.aghourservices.ui.components.NewsRow
import com.aghourservices.ui.components.profileDescription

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
    onSell: () -> Unit,
    onFirmClick: (FirmDto) -> Unit,
    onAddFirm: () -> Unit,
    onEmergencyDirectory: () -> Unit,
    /** Opens the support screen; null while the dashboard offers no support (the card is hidden). */
    onSupport: (() -> Unit)? = null,
    /** A main banner was tapped: a link or one of the app's screens. */
    onBanner: (BannerTarget) -> Unit = {},
    /** Food delivery's card at the top; null while the dashboard has it off. */
    food: HomeFoodActions? = null,
) {
    val container = appContainer()
    val vm: HomeViewModel = viewModel { HomeViewModel(container.catalog, container.owner, container.admin.changes, container.marketplace.changes) }
    val state by vm.state.collectAsStateWithLifecycle()
    val user by container.auth.currentUser.collectAsStateWithLifecycle()
    val supportCardVisible by container.support.homeCardVisible.collectAsStateWithLifecycle()
    val scroll = rememberScrollState()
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
                // The Home payload is cached and outlives a sign-out, so its user only fills gaps while
                // someone is signed in; signed out, the header greets a guest.
                val homeUser = home?.user?.takeIf { user != null }
                val firstName = firstName(user?.name) ?: homeUser?.firstName?.takeIf { it.isNotEmpty() }
                Header(
                    name = user?.name,
                    firstName = firstName,
                    avatarUrl = user?.avatarUrl ?: homeUser?.avatarUrl,
                    unread = state.unreadCount,
                    onProfile = onProfile,
                    onNotifications = onNotifications,
                    onSupport = onSupport,
                )
                SearchPill(stringResource(R.string.home_search_hint), onClick = { onExplore(ExploreRequest(focusSearch = true)) })
            }

            // Food delivery (it has no tab) is the carousel's first page, framed like the ads; the
            // order on its way or the cart sits right under it.
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                HomeBannerCarousel(
                    state.banners,
                    onOpen = onBanner,
                    leading = food?.let { f -> { HomeFoodSlide(f.onOpen) } },
                )
                if (food != null) HomeFoodStrip(food, Modifier.padding(horizontal = 16.dp))
            }

            if (state.error != null && home == null) {
                MessageBox(state.error!!, onRetry = { vm.load() })
            }

            when {
                loading -> CategoriesSkeleton()
                !home?.categories.isNullOrEmpty() -> Categories(home.categories, onCategoryClick, onAll = { onExplore(ExploreRequest()) })
            }

            // Order: banners (food first), categories, add-business card, new in the market, featured firms, latest news,
            // the support card (until closed), emergency numbers.
            if (!loading) AddFirmCard(onAddFirm)

            when {
                loading -> MarketSkeleton()
                home != null -> NewInMarket(home.newInMarket, onListingClick, onSeeAllMarket, onSell)
            }

            if (!home?.featuredBusinesses.isNullOrEmpty()) {
                FeaturedFirms(home.featuredBusinesses, onFirmClick, onSeeAll = { onExplore(ExploreRequest()) })
            }

            when {
                loading -> SkeletonRows(3, Modifier.padding(horizontal = 16.dp))
                home?.latestNews?.featured != null -> LatestNews(home.latestNews.featured, home.latestNews.items, onArticleClick, onSeeAllNews)
            }

            if (!loading && onSupport != null && supportCardVisible) {
                SupportCard(
                    onOpen = {
                        container.analytics.log(AnalyticsEvent.SupportPrompt("home", "open"))
                        onSupport()
                    },
                    onClose = {
                        container.support.hideHomeCard()
                        container.analytics.log(AnalyticsEvent.SupportPrompt("home", "close"))
                    },
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }

            if (!loading) EmergencyContacts(onEmergencyDirectory)
        }
    }
}

/**
 * Home header (design system): greeting, the first name (30 / 800) and the village with a place
 * icon; at the end the bell and the profile picture, which opens the profile.
 */
@Composable
private fun Header(
    name: String?,
    firstName: String?,
    avatarUrl: String?,
    unread: Int,
    onProfile: () -> Unit,
    onNotifications: () -> Unit,
    onSupport: (() -> Unit)?,
) {
    val c = Aghour.colors
    val place = rememberHomePlace()
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}) {
            Text(greeting(), color = c.muted, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
            Text(
                firstName ?: stringResource(R.string.home_hello_guest),
                color = c.ink,
                fontSize = 30.sp,
                lineHeight = 40.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.asHeading(),
            )
            // Where the phone is now; the village until the location is known (or allowed).
            // A tap asks for the permission, or looks again.
            Row(
                Modifier.clip(RoundedCornerShape(50)).clickable(onClick = place.request),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.Place, contentDescription = null, tint = c.brand, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    place.name ?: stringResource(R.string.village_name),
                    color = c.brand,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        if (onSupport != null) {
            SupportButton(onSupport)
            Spacer(Modifier.width(8.dp))
        }
        BellButton(unread, onNotifications)
        Spacer(Modifier.width(8.dp))
        ProfileAvatar(name, avatarUrl, size = 42.dp, description = profileDescription(name), onClick = onProfile)
    }
}

/** Support (42 circle on surface, like the bell): opens the support screen. */
@Composable
private fun SupportButton(onClick: () -> Unit) {
    val c = Aghour.colors
    val description = stringResource(R.string.support_menu)
    Box(
        Modifier
            .size(42.dp)
            .clip(CircleShape)
            .background(c.surface)
            .border(1.dp, c.line, CircleShape)
            .clickable(onClick = onClick)
            .semantics { contentDescription = description; role = Role.Button },
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Outlined.VolunteerActivism, contentDescription = null, tint = c.gold, modifier = Modifier.size(22.dp))
    }
}

/** Bell (42 circle on surface) with the unread count in a 20 gold circle, «9+» above nine. */
@Composable
private fun BellButton(unread: Int, onClick: () -> Unit) {
    val c = Aghour.colors
    val description = if (unread > 0) stringResource(R.string.notifications_unread_description, arabicNumber(unread.toLong()))
    else stringResource(R.string.notifications)
    Box {
        Box(
            Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(c.surface)
                .border(1.dp, c.line, CircleShape)
                .clickable(onClick = onClick)
                .semantics { contentDescription = description; role = Role.Button },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.Notifications, contentDescription = null, tint = c.ink, modifier = Modifier.size(22.dp))
        }
        if (unread > 0) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 4.dp, y = (-4).dp)
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(c.gold),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (unread > 9) "${arabicNumber(9)}+" else arabicNumber(unread.toLong()),
                    color = c.onGold,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun Categories(categories: List<CategoryDto>, onClick: (CategoryDto) -> Unit, onAll: () -> Unit) {
    val c = Aghour.colors
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.padding(horizontal = 16.dp)) {
            SectionHeader(stringResource(R.string.home_categories), stringResource(R.string.see_all), onAll)
        }
        // One row that scrolls sideways (every category), instead of a two-row grid.
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(categories, key = { it.id }) { category ->
                    Column(
                        Modifier
                            .width(76.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(role = Role.Button) { onClick(category) }
                            .padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        CategoryTile(categoryIconUrl(category.iconUrl), category.icon, size = 60.dp)
                        Text(
                            category.name,
                            color = c.ink,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
            }
        }
    }
}

/**
 * «آخر أخبار القرية»: the newest posts as cards, each with its author, the title when it has one, the
 * start of the text and the first photo. No kind label: the text says what it is.
 */
@Composable
private fun LatestNews(featured: ArticleDto, items: List<HomeArticleDto>, onClick: (Long) -> Unit, onSeeAll: () -> Unit) {
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionHeader(stringResource(R.string.home_latest_news), stringResource(R.string.home_all_news), onSeeAll)
        HomeNewsCard(
            author = featured.author,
            publishedAt = featured.publishedAt,
            title = featured.title,
            excerpt = featured.body,
            coverUrl = featured.attachments.firstOrNull()?.url,
            commentsCount = featured.commentsCount,
            onClick = { onClick(featured.id) },
        )
        items.forEach { item ->
            HomeNewsCard(
                author = item.author,
                publishedAt = item.publishedAt,
                title = item.title,
                excerpt = item.excerpt,
                coverUrl = item.coverUrl,
                commentsCount = item.commentsCount,
                onClick = { onClick(item.id) },
            )
        }
    }
}

@Composable
private fun HomeNewsCard(
    author: AuthorDto?,
    publishedAt: String?,
    title: String,
    excerpt: String?,
    coverUrl: String?,
    commentsCount: Int,
    onClick: () -> Unit,
) {
    val c = Aghour.colors
    val text = excerpt.orEmpty().replace(Regex("\\s+"), " ").trim()
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(c.surface)
            .border(1.dp, c.line, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (author != null) {
                Box(Modifier.size(32.dp).clip(CircleShape)) { UserAvatar(author.name, author.avatarUrl, size = 32.dp) }
                Spacer(Modifier.width(8.dp))
                Text(
                    author.name,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = c.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (author.verified) VerifiedBadge(Modifier.padding(start = 4.dp))
                Spacer(Modifier.width(6.dp))
            }
            Text(arabicDigits(relativeTime(publishedAt)), color = c.muted, style = MaterialTheme.typography.labelSmall)
            Spacer(Modifier.weight(1f))
            if (commentsCount > 0) {
                Icon(Icons.AutoMirrored.Outlined.Chat, contentDescription = null, tint = c.muted, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(3.dp))
                Text(arabicNumber(commentsCount.toLong()), color = c.muted, style = MaterialTheme.typography.labelSmall)
            }
        }
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                if (title.isNotBlank()) {
                    Text(title, style = MaterialTheme.typography.titleSmall, color = c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.asHeading())
                }
                if (text.isNotEmpty()) {
                    Text(
                        text,
                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
                        color = if (title.isNotBlank()) c.muted else c.ink,
                        maxLines = if (title.isNotBlank()) 2 else 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (coverUrl != null) {
                Spacer(Modifier.width(10.dp))
                PhotoOrMark(apiAssetUrl(coverUrl), Modifier.size(72.dp).clip(RoundedCornerShape(10.dp)), markFraction = 0.4f)
            }
        }
    }
}

/**
 * «جديد في السوق»: the newest listings in the market's own card, then a card that starts a new
 * listing. Shown even with no listings yet, so the market is found from Home.
 */
@Composable
private fun NewInMarket(listings: List<HomeListingDto>, onClick: (Long) -> Unit, onSeeAll: () -> Unit, onSell: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.padding(horizontal = 16.dp)) {
            SectionHeader(stringResource(R.string.market_new_in_market), stringResource(R.string.see_all), onSeeAll)
        }
        // A plain scrolling Row (at most seven cards): unlike LazyRow it can size the sell card to
        // the listing cards' height.
        Row(
            Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            listings.forEach { listing ->
                ListingCard(
                    title = listing.displayTitle,
                    coverThumbUrl = listing.coverThumbUrl,
                    price = listing.price,
                    priceType = listing.priceType,
                    condition = null,
                    createdAt = listing.createdAt,
                    onClick = { onClick(listing.id) },
                    realEstate = listing.dealType?.let { deal ->
                        RealEstateCardInfo(deal = DealType.fromKey(deal), priceText = listing.priceText.orEmpty(), facts = "", inspected = false)
                    },
                    modifier = Modifier.width(MARKET_CARD_WIDTH),
                )
            }
            SellCard(onSell, Modifier.width(MARKET_CARD_WIDTH).fillMaxHeight())
        }
    }
}

/** The row's last card: a quiet green prompt to list something, sized like a listing card. */
@Composable
private fun SellCard(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = Aghour.colors
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier
            .clip(shape)
            .background(c.primary.copy(alpha = 0.06f))
            .border(1.dp, c.primary.copy(alpha = 0.25f), shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(48.dp).clip(CircleShape).background(c.primary), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.AddShoppingCart, contentDescription = null, tint = c.onPrimary, modifier = Modifier.size(24.dp))
        }
        Text(
            stringResource(R.string.add_option_sell),
            color = c.ink,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(R.string.add_option_sell_hint),
            color = c.muted,
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center,
        )
    }
}

private val MARKET_CARD_WIDTH = 160.dp

@Composable
private fun FeaturedFirms(firms: List<FirmDto>, onClick: (FirmDto) -> Unit, onSeeAll: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.padding(horizontal = 16.dp)) {
            SectionHeader(stringResource(R.string.featured_firms), stringResource(R.string.see_all), onSeeAll)
        }
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(firms, key = { it.id }) { firm ->
                FirmTile(firm, onClick = { onClick(firm) }, modifier = Modifier.width(224.dp))
            }
        }
    }
}

@Composable
private fun EmergencyContacts(
    onDirectory: () -> Unit,
) {
    val repository = appContainer().emergency
    val directory by repository.directory.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { repository.refresh() }
    val shortcuts = directory.homeShortcuts.take(HOME_EMERGENCY_SHORTCUTS)
    val c = Aghour.colors
    val shape = RoundedCornerShape(14.dp)
    Column(
        Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .clip(shape)
            .background(c.surface)
            .border(1.dp, c.line, shape)
            .clickable(role = Role.Button, onClick = onDirectory)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.emergency_numbers),
                color = c.ink,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f).asHeading(),
            )
            Text(
                stringResource(R.string.emergency_contacts_all),
                color = c.brand,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            shortcuts.forEach { contact ->
                Column(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(c.surface2)
                        .padding(horizontal = 6.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 66.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .padding(horizontal = 2.dp, vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        EmergencyContactIconView(contact.icon, contentDescription = null, modifier = Modifier.size(22.dp))
                        Text(contact.homeLabel, color = c.ink, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, maxLines = 2)
                        Text(
                            contact.phoneNumber,
                            color = c.brand,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.titleMedium.copy(textDirection = TextDirection.Ltr),
                        )
                    }
                }
            }
        }
    }
}

/** Add-business card (design system): icon tile, title over a hint, chevron; the whole card is the target. */
@Composable
private fun AddFirmCard(onAddFirm: () -> Unit) {
    val c = Aghour.colors
    SurfaceCard(modifier = Modifier.padding(horizontal = 16.dp), onClick = onAddFirm, padding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(c.primary.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.AddBusiness, contentDescription = null, tint = c.brand, modifier = Modifier.size(24.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(R.string.home_banner_action), color = c.ink, style = MaterialTheme.typography.titleSmall)
                Text(stringResource(R.string.home_banner_body), color = c.muted, style = MaterialTheme.typography.bodySmall)
            }
            Chevron()
        }
    }
}

// ---- Skeletons, shaped like each section ----

@Composable
private fun CategoriesSkeleton() {
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.width(90.dp).height(18.dp).clip(RoundedCornerShape(6.dp)).shimmer())
        repeat(1) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(4) {
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        SkeletonBox(60.dp, 60.dp, 19.dp)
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
    }
}

@Composable
private fun SkeletonBox(width: Dp, height: Dp, corner: Dp) {
    Box(Modifier.width(width).height(height).clip(RoundedCornerShape(corner)).shimmer())
}

/** The Home strip has room for three; the dashboard decides which (show on Home). */
private const val HOME_EMERGENCY_SHORTCUTS = 3
