package com.aghourservices.ui.account

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.AddBusiness
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.VerticalDivider
import androidx.compose.ui.graphics.Brush
import com.aghourservices.data.remote.ArticleDto
import com.aghourservices.ui.components.BrandMark
import com.aghourservices.ui.components.FirmTile
import com.aghourservices.ui.components.NewsRow
import com.aghourservices.ui.components.OverlayIconButton
import com.aghourservices.ui.components.firmStatusBadge
import com.aghourservices.ui.theme.Forest
import com.aghourservices.ui.theme.LogoGold
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.automirrored.outlined.Article
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.aghourservices.BuildConfig
import com.aghourservices.R
import com.aghourservices.ui.settings.ThemeDialog
import com.aghourservices.data.remote.ApiResult
import com.aghourservices.data.remote.FirmDto
import com.aghourservices.data.remote.UserDto
import com.aghourservices.data.repository.AuthRepository
import com.aghourservices.data.repository.OwnerRepository
import com.aghourservices.ui.components.Badge
import com.aghourservices.ui.components.BadgeTone
import com.aghourservices.ui.components.BrandLogo
import com.aghourservices.ui.components.CheckLine
import com.aghourservices.ui.components.Chevron
import com.aghourservices.ui.components.GhostButton
import com.aghourservices.ui.components.GoldButton
import com.aghourservices.ui.components.SingleImageViewer
import com.aghourservices.ui.components.UserAvatar
import com.aghourservices.ui.components.MutedText
import com.aghourservices.ui.components.ScreenTitle
import com.aghourservices.ui.components.StatusBarIcons
import com.aghourservices.ui.components.SurfaceCard
import com.aghourservices.ui.components.appContainer
import com.aghourservices.ui.components.relativeTime
import com.aghourservices.ui.theme.Aghour
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ProfileUiState(
    val firms: List<FirmDto> = emptyList(),
    val articles: List<ArticleDto> = emptyList(),
    /** Server totals (the lists above hold the first page only). */
    val firmsTotal: Int = 0,
    val articlesTotal: Int = 0,
    val current: com.aghourservices.data.remote.SubscriptionDto? = null,
    val pending: com.aghourservices.data.remote.SubscriptionDto? = null,
)

class ProfileViewModel(private val auth: AuthRepository, private val owner: OwnerRepository) : ViewModel() {
    private val _state = MutableStateFlow(ProfileUiState())
    val state: StateFlow<ProfileUiState> = _state.asStateFlow()

    init {
        refresh()
    }

    /** Called whenever the profile is shown while signed in (role/subscription may have changed). */
    fun refresh() {
        viewModelScope.launch {
            auth.refreshMe()
            val subs = async { owner.subscriptions(page = 1, perPage = 50) }
            val firms = async { owner.myFirms(page = 1, perPage = 50) }
            val articles = async { owner.myArticles(page = 1, perPage = 50) }
            val list = (subs.await() as? ApiResult.Success)?.data?.data.orEmpty()
            val firmsPage = (firms.await() as? ApiResult.Success)?.data
            val articlesPage = (articles.await() as? ApiResult.Success)?.data
            _state.value = ProfileUiState(
                firms = firmsPage?.data.orEmpty(),
                articles = articlesPage?.data.orEmpty(),
                firmsTotal = firmsPage?.meta?.total ?: 0,
                articlesTotal = articlesPage?.meta?.total ?: 0,
                current = list.firstOrNull { it.state == "current" },
                pending = list.firstOrNull { it.state == "pending" },
            )
        }
    }
}

@Composable
fun AccountScreen(
    onBack: () -> Unit,
    onLogin: () -> Unit,
    onRegister: () -> Unit,
    /** Both null while plans are switched off: the subscription card and these rows are hidden. */
    onPlans: (() -> Unit)?,
    onPayments: (() -> Unit)?,
    onNotifications: () -> Unit,
    onEditProfile: () -> Unit,
    onChangePassword: () -> Unit,
    onMyFirms: () -> Unit,
    onMyArticles: () -> Unit,
    onMyListings: () -> Unit,
    onFavorites: () -> Unit,
    onDeleteAccount: () -> Unit,
    onFirmClick: (FirmDto) -> Unit,
    onArticleClick: (ArticleDto) -> Unit,
    onAddFirm: () -> Unit,
) {
    val container = appContainer()
    val user by container.auth.currentUser.collectAsStateWithLifecycle()
    val vm: ProfileViewModel = viewModel { ProfileViewModel(container.auth, container.owner) }
    val state by vm.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val c = Aghour.colors
    var confirmLogout by rememberSaveable { mutableStateOf(false) }
    var showAbout by rememberSaveable { mutableStateOf(false) }
    var showTheme by rememberSaveable { mutableStateOf(false) }
    var showFullAvatar by rememberSaveable { mutableStateOf(false) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    val favorites by container.favorites.firms.collectAsStateWithLifecycle()
    StatusBarIcons()

    LaunchedEffect(user?.id) { if (user != null) vm.refresh() }

    val current = user
    // Opened from the avatar on Home and Explore (no longer a tab), so it has a back button.
    Column(Modifier.fillMaxSize().background(c.page)) {
        ScreenTitle(stringResource(R.string.tab_account), onBack = onBack)
        if (current == null) {
            GuestProfile(onLogin, onRegister, onAppearance = { showTheme = true }, onNotifications = onNotifications, onAbout = { showAbout = true })
        } else {
            // Adding a firm or an article lives on the main + button and in My firms / My articles, and
            // the subscription card opens the plans, so none of those repeat here as rows.
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                ProfileHeader(
                    user = current,
                    onEdit = onEditProfile,
                    onAvatarClick = if (current.avatarUrl != null) { { showFullAvatar = true } } else null,
                )
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (onPlans != null) SubscriptionCard(state, onPlans)
                    MenuGroup(R.string.section_my_content) {
                        MenuRow(Icons.Outlined.Storefront, stringResource(R.string.my_firms), "${state.firms.size}", onMyFirms)
                        MenuDivider()
                        MenuRow(Icons.Outlined.ShoppingBag, stringResource(R.string.market_my_listings), null, onMyListings)
                        MenuDivider()
                        MenuRow(Icons.Outlined.FavoriteBorder, stringResource(R.string.favorites_title), null, onFavorites)
                        MenuDivider()
                        MenuRow(Icons.AutoMirrored.Outlined.Article, stringResource(R.string.my_articles), null, onMyArticles)
                    }
                    MenuGroup(R.string.section_account) {
                        MenuRow(Icons.Outlined.Lock, stringResource(R.string.change_password), null, onChangePassword)
                        if (onPayments != null) {
                            MenuDivider()
                            MenuRow(Icons.Outlined.Payments, stringResource(R.string.payments_history), null, onPayments)
                        }
                    }
                    MenuGroup(R.string.section_app) {
                        MenuRow(Icons.Outlined.Notifications, stringResource(R.string.notifications), null, onNotifications)
                        MenuDivider()
                        MenuRow(Icons.Outlined.Palette, stringResource(R.string.appearance_menu), null) { showTheme = true }
                        MenuDivider()
                        MenuRow(Icons.Outlined.Info, stringResource(R.string.about_app), null) { showAbout = true }
                    }
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { confirmLogout = true },
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = c.bad.copy(alpha = 0.10f), contentColor = c.bad),
                    ) { Text(stringResource(R.string.logout), fontWeight = FontWeight.Bold) }
                    // Rare and irreversible: a quiet link under logout, not a row among everyday actions.
                    TextButton(onClick = onDeleteAccount, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                        Text(stringResource(R.string.delete_account), color = c.bad, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    if (current == null) {
        GuestProfile(onLogin, onRegister, onAppearance = { showTheme = true }, onNotifications = onNotifications, onAbout = { showAbout = true })
    } else {
        SocialProfile(
            user = current,
            state = state,
            favorites = favorites,
            onSettings = { showSettings = true },
            onEditProfile = onEditProfile,
            onAvatarClick = if (current.avatarUrl != null) { { showFullAvatar = true } } else null,
            onPlans = onPlans,
            onAddFirm = onAddFirm,
            onMyFirms = onMyFirms,
            onMyArticles = onMyArticles,
            onFirmClick = onFirmClick,
            onArticleClick = onArticleClick,
        )
    }

    if (showSettings && current != null) {
        SettingsSheet(
            onDismiss = { showSettings = false },
            onNotifications = { showSettings = false; onNotifications() },
            onAppearance = { showSettings = false; showTheme = true },
            onChangePassword = { showSettings = false; onChangePassword() },
            onPayments = onPayments?.let { open -> { showSettings = false; open() } },
            onAbout = { showSettings = false; showAbout = true },
            onLogout = { showSettings = false; confirmLogout = true },
            onDeleteAccount = { showSettings = false; onDeleteAccount() },
        )
    }

    if (confirmLogout) {
        AlertDialog(
            onDismissRequest = { confirmLogout = false },
            title = { Text(stringResource(R.string.logout_confirm_title), fontWeight = FontWeight.Bold, color = c.ink) },
            text = { Text(stringResource(R.string.logout_confirm_body), color = c.muted) },
            confirmButton = {
                TextButton(onClick = {
                    confirmLogout = false
                    scope.launch { container.auth.logout() }
                }) { Text(stringResource(R.string.logout), color = c.bad) }
            },
            dismissButton = { TextButton(onClick = { confirmLogout = false }) { Text(stringResource(R.string.cancel), color = c.ink) } },
        )
    }
    if (showTheme) ThemeDialog(onDismiss = { showTheme = false })
    if (showAbout) {
        AlertDialog(
            onDismissRequest = { showAbout = false },
            icon = { BrandLogo(Modifier.size(110.dp)) },
            text = { Text(stringResource(R.string.about_app_body, BuildConfig.VERSION_NAME), textAlign = TextAlign.Center) },
            confirmButton = { TextButton(onClick = { showAbout = false }) { Text(stringResource(R.string.ok), color = c.brand) } },
        )
    }
    val avatarUrl = current?.avatarUrl
    if (showFullAvatar && avatarUrl != null) {
        SingleImageViewer(imageUrl = avatarUrl, onClose = { showFullAvatar = false })
    }
}

private enum class ProfileTab(val label: Int, val icon: ImageVector) {
    Firms(R.string.tab_my_firms, Icons.Outlined.Storefront),
    Favorites(R.string.tab_favorites, Icons.Outlined.FavoriteBorder),
    Posts(R.string.tab_my_posts, Icons.AutoMirrored.Outlined.Article),
}

/**
 * Social-style profile: cover, picture, name, counts, then tabs for the user's firms, the firms they
 * saved and their posts. Settings live behind the gear (a bottom sheet) instead of a long list here.
 */
@Composable
private fun SocialProfile(
    user: UserDto,
    state: ProfileUiState,
    favorites: List<FirmDto>,
    onSettings: () -> Unit,
    onEditProfile: () -> Unit,
    onAvatarClick: (() -> Unit)?,
    onPlans: (() -> Unit)?,
    onAddFirm: () -> Unit,
    onMyFirms: () -> Unit,
    onMyArticles: () -> Unit,
    onFirmClick: (FirmDto) -> Unit,
    onArticleClick: (ArticleDto) -> Unit,
) {
    val c = Aghour.colors
    Column {
        Row(
    var tab by rememberSaveable { mutableStateOf(ProfileTab.Firms) }
    StatusBarIcons(overPhoto = true)
    Column(Modifier.fillMaxSize().background(c.page).verticalScroll(rememberScrollState())) {
        // Cover: brand artwork colours (fixed, like the welcome art), with the settings gear.
        Box(
            Modifier
                .fillMaxWidth()
                .height(COVER_HEIGHT)
                .background(Brush.linearGradient(listOf(Forest, Color(0xFF1D5B3F), LogoGold.copy(alpha = 0.85f)))),
        ) {
            BrandMark(Modifier.align(Alignment.CenterStart).padding(start = 24.dp).size(96.dp), alpha = 0.10f)
            Box(Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(12.dp)) {
                OverlayIconButton(onSettings) { Icon(Icons.Outlined.Settings, stringResource(R.string.settings), tint = Color.White) }
            }
        }

        Column(Modifier.padding(horizontal = 16.dp).offset(y = -(AVATAR_SIZE / 2))) {
            Box {
                Box(Modifier.size(AVATAR_SIZE).clip(CircleShape).background(c.page).padding(4.dp).clip(CircleShape)) {
                    UserAvatar(user.name, user.avatarUrl, size = AVATAR_SIZE - 8.dp, onClick = onAvatarClick ?: onEditProfile)
                }
                Box(
                    Modifier
                        .align(Alignment.BottomEnd)
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(c.surface)
                        .border(1.dp, c.line, CircleShape)
                        .clickable(onClick = onEditProfile),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.PhotoCamera, stringResource(R.string.change_photo), tint = c.ink, modifier = Modifier.size(16.dp))
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(user.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = c.ink)
            Text("\u2066${user.phone}\u2069", style = MaterialTheme.typography.bodyMedium, color = c.muted)
        }

        Column(
            Modifier.padding(horizontal = 16.dp).offset(y = -(AVATAR_SIZE / 2) + 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SurfaceCard(padding = 0.dp) {
                Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Stat(state.firmsTotal, R.string.stat_firms, Modifier.weight(1f)) { tab = ProfileTab.Firms }
                    VerticalDivider(Modifier.height(32.dp), color = c.line)
                    Stat(favorites.size, R.string.stat_favorites, Modifier.weight(1f)) { tab = ProfileTab.Favorites }
                    VerticalDivider(Modifier.height(32.dp), color = c.line)
                    Stat(state.articlesTotal, R.string.stat_posts, Modifier.weight(1f)) { tab = ProfileTab.Posts }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PillButton(stringResource(R.string.edit_profile), Icons.Outlined.Edit, primary = true, modifier = Modifier.weight(1.2f), onClick = onEditProfile)
                PillButton(stringResource(R.string.add_your_firm), Icons.Outlined.AddBusiness, modifier = Modifier.weight(1f), onClick = onAddFirm)
            }
            if (onPlans != null) SubscriptionCard(state, onPlans)

            // Tabs
            Column {
                Row(Modifier.fillMaxWidth()) {
                    ProfileTab.entries.forEach { entry ->
                        val selected = entry == tab
                        Column(
                            Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).clickable { tab = entry }.padding(top = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(entry.icon, contentDescription = null, tint = if (selected) c.brand else c.muted, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    stringResource(entry.label),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) c.brand else c.muted,
                                    maxLines = 1,
                                )
                            }
                            Spacer(Modifier.height(9.dp))
                            Box(Modifier.fillMaxWidth().height(3.dp).background(if (selected) c.primary else Color.Transparent, RoundedCornerShape(50)))
                        }
                    }
                }
                HorizontalDivider(color = c.line)
            }

            when (tab) {
                ProfileTab.Firms -> {
                    if (state.firms.isEmpty()) EmptyTab(R.string.empty_my_firms) else ManageLink(onMyFirms)
                    FirmGrid(
                        firms = state.firms.take(PROFILE_PREVIEW),
                        onFirmClick = onFirmClick,
                        badge = { firm -> firmStatusBadge(firm).let { (text, tone) -> Badge(text, tone) } },
                        trailing = { AddTile(onAddFirm, it) },
                    )
                }
                ProfileTab.Favorites -> {
                    if (favorites.isEmpty()) EmptyTab(R.string.empty_favorites)
                    else FirmGrid(favorites, onFirmClick, badge = { Badge(it.category.name, BadgeTone.Gray) })
                }
                ProfileTab.Posts -> {
                    if (state.articles.isEmpty()) {
                        EmptyTab(R.string.empty_my_posts)
                    } else {
                        ManageLink(onMyArticles)
                        state.articles.take(PROFILE_PREVIEW).forEach { article -> NewsRow(article, onClick = { onArticleClick(article) }) }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

private val COVER_HEIGHT = 170.dp

/** The tabs preview the newest items; "manage" opens the full, paged list. */
private const val PROFILE_PREVIEW = 10
private val AVATAR_SIZE = 100.dp

@Composable
private fun Stat(count: Int, label: Int, modifier: Modifier, onClick: () -> Unit) {
    val c = Aghour.colors
    Column(modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick).padding(vertical = 2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("$count", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = c.ink)
        Text(stringResource(label), style = MaterialTheme.typography.labelMedium, color = c.muted)
    }
}

@Composable
private fun PillButton(text: String, icon: ImageVector, modifier: Modifier = Modifier, primary: Boolean = false, onClick: () -> Unit) {
    val c = Aghour.colors
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier
            .height(44.dp)
            .clip(shape)
            .background(if (primary) c.primary else c.surface)
            .then(if (primary) Modifier else Modifier.border(1.dp, c.line, shape))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = if (primary) c.onPrimary else c.brand, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = if (primary) c.onPrimary else c.ink, maxLines = 1)
    }
}

/** Two-column grid of firm tiles; [trailing] adds one more cell (the "add" tile) at the end. */
@Composable
private fun FirmGrid(
    firms: List<FirmDto>,
    onFirmClick: (FirmDto) -> Unit,
    badge: @Composable (FirmDto) -> Unit,
    trailing: (@Composable (Modifier) -> Unit)? = null,
) {
    val cells: List<FirmDto?> = firms + if (trailing != null) listOf(null) else emptyList()
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        cells.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { firm ->
                    val cell = Modifier.weight(1f)
                    if (firm != null) FirmTile(firm, onClick = { onFirmClick(firm) }, modifier = cell, imageHeight = 104.dp, badge = { badge(firm) })
                    else trailing?.invoke(cell.height(166.dp))
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun AddTile(onClick: () -> Unit, modifier: Modifier) {
    val c = Aghour.colors
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier.clip(shape).border(1.5.dp, c.line, shape).clickable(onClick = onClick),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Icons.Outlined.AddCircleOutline, contentDescription = null, tint = c.brand, modifier = Modifier.size(30.dp))
        Spacer(Modifier.height(4.dp))
        Text(stringResource(R.string.add_your_firm), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = c.brand)
    }
}

@Composable
private fun ManageLink(onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        Text(
            stringResource(R.string.manage),
            color = Aghour.colors.brand,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick).padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun EmptyTab(message: Int) {
    MutedText(stringResource(message), Modifier.fillMaxWidth().padding(vertical = 28.dp).wrapContentWidth(Alignment.CenterHorizontally))
}

/** Everything that used to be the profile's menu, grouped: account, app, then leaving. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsSheet(
    onDismiss: () -> Unit,
    onNotifications: () -> Unit,
    onAppearance: () -> Unit,
    onChangePassword: () -> Unit,
    onPayments: (() -> Unit)?,
    onAbout: () -> Unit,
    onLogout: () -> Unit,
    onDeleteAccount: () -> Unit,
) {
    val c = Aghour.colors
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = c.surface) {
        Column(Modifier.padding(bottom = 16.dp)) {
            Text(stringResource(R.string.settings), style = MaterialTheme.typography.titleMedium, color = c.ink, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
            MenuRow(Icons.Outlined.Notifications, stringResource(R.string.notifications), null, onNotifications)
            MenuRow(Icons.Outlined.Palette, stringResource(R.string.appearance_menu), null, onAppearance)
            MenuRow(Icons.Outlined.Lock, stringResource(R.string.change_password), null, onChangePassword)
            if (onPayments != null) MenuRow(Icons.Outlined.Payments, stringResource(R.string.payments_history), null, onPayments)
            HorizontalDivider(color = c.line, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
            MenuRow(Icons.Outlined.Info, stringResource(R.string.about_app), null, onAbout)
            MenuRow(Icons.AutoMirrored.Outlined.Logout, stringResource(R.string.logout), null, onLogout, tint = c.bad)
            // Rare and irreversible: quieter than logout, but Play requires it to be reachable.
            TextButton(onClick = onDeleteAccount, modifier = Modifier.padding(horizontal = 8.dp)) {
                Text(stringResource(R.string.delete_account), color = c.bad, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

/** Current plan with days left and a progress bar, a pending request, or a call to subscribe. */
@Composable
private fun SubscriptionCard(state: ProfileUiState, onPlans: () -> Unit) {
    val c = Aghour.colors
    SurfaceCard(padding = 16.dp, onClick = onPlans) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.subscription_and_plans),
                style = MaterialTheme.typography.titleSmall,
                color = c.ink,
                modifier = Modifier.weight(1f),
            )
            when {
                state.current != null -> Badge("موثّق", icon = Icons.Outlined.Verified)
                state.pending != null -> Badge("تحت المراجعة", BadgeTone.Gold)
            }
        }
        Spacer(Modifier.height(10.dp))
        val current = state.current
        if (current != null) {
            val total = current.plan.durationDays.coerceAtLeast(1)
            val left = (current.daysLeft ?: 0).coerceIn(0, total)
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(c.primary.copy(alpha = 0.10f)).padding(12.dp)) {
                Row {
                    Text("باقة ${current.plan.name}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = c.ink, modifier = Modifier.weight(1f))
                    Text(stringResource(R.string.days_left, left), style = MaterialTheme.typography.labelMedium, color = c.ink)
                }
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { left.toFloat() / total },
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)),
                    color = c.primary,
                    trackColor = c.line,
                    strokeCap = StrokeCap.Round,
                    drawStopIndicator = {},
                )
            }
        } else if (state.pending == null) {
            MutedText(stringResource(R.string.no_subscription))
            Spacer(Modifier.height(10.dp))
            GoldButton(stringResource(R.string.subscribe_now), onPlans)
        } else {
            MutedText(stringResource(R.string.payment_sent_body))
        }
    }
}

@Composable
private fun GuestProfile(onLogin: () -> Unit, onRegister: () -> Unit, onAppearance: () -> Unit, onNotifications: () -> Unit, onAbout: () -> Unit) {
    val c = Aghour.colors
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        BrandLogo(Modifier.height(112.dp).align(Alignment.CenterHorizontally))
        Text(stringResource(R.string.guest_profile_title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black, color = c.ink)
        MutedText(stringResource(R.string.guest_profile_body))
        listOf(R.string.benefit_firms, R.string.benefit_notifications, R.string.benefit_free).forEach { res ->
            CheckLine(stringResource(res), color = c.ink)
        }
        GoldButton(stringResource(R.string.login), onLogin)
        GhostButton(stringResource(R.string.register), onRegister, height = 50.dp)
        MenuGroup(R.string.section_app) {
            MenuRow(Icons.Outlined.Notifications, stringResource(R.string.notifications), null, onNotifications)
            MenuDivider()
            MenuRow(Icons.Outlined.Palette, stringResource(R.string.appearance_menu), null, onAppearance)
            MenuDivider()
            MenuRow(Icons.Outlined.Info, stringResource(R.string.about_app), null, onAbout)
        }
    }
}

/** A short label over a card of rows, so a long menu reads as a few small lists. */
@Composable
private fun MenuGroup(label: Int, rows: @Composable () -> Unit) {
    val c = Aghour.colors
    Text(
        stringResource(label),
        color = c.muted,
        style = MaterialTheme.typography.labelMedium,
        modifier = Modifier.padding(start = 4.dp, top = 8.dp),
    )
    SurfaceCard(padding = 0.dp) { rows() }
}

@Composable
private fun MenuRow(icon: ImageVector, title: String, trailing: String?, onClick: () -> Unit, tint: Color? = null) {
    val c = Aghour.colors
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = tint ?: c.brand, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Text(title, style = MaterialTheme.typography.titleSmall, color = tint ?: c.ink, modifier = Modifier.weight(1f))
        if (trailing != null) {
            Text(trailing, style = MaterialTheme.typography.bodyMedium, color = c.muted)
            Spacer(Modifier.width(8.dp))
        }
        if (tint == null) Chevron()
    }
}

@Composable
private fun MenuDivider() {
    val c = Aghour.colors
    HorizontalDivider(color = c.line, modifier = Modifier.padding(start = 48.dp))
}
