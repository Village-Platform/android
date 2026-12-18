package com.aghourservices.ui.firms

import com.aghourservices.data.repository.FirmHoursDraft
import com.aghourservices.ui.components.FirmWeekHours
import com.aghourservices.ui.components.FirmStatusLine
import com.aghourservices.ui.components.FirmVerifiedBadge
import com.aghourservices.ui.components.firmShareText
import com.aghourservices.ui.components.shareSignature
import com.aghourservices.ui.components.LinkifiedText
import com.aghourservices.data.repository.FavoriteKind
import com.aghourservices.ui.components.isFavoriteNow
import com.aghourservices.ui.components.rememberEngagementActions
import com.aghourservices.ui.components.VerifiedBadge
import androidx.compose.ui.text.style.TextOverflow
import com.aghourservices.data.analytics.AnalyticsEvent
import com.aghourservices.data.analytics.AnalyticsService
import android.widget.Toast
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Directions
import androidx.compose.material3.IconButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.sp
import com.aghourservices.ui.components.Badge
import com.aghourservices.ui.components.Chevron
import com.aghourservices.ui.components.MapMode
import com.aghourservices.ui.components.MapPreview
import com.aghourservices.ui.components.UserAvatar
import com.aghourservices.ui.components.BadgeTone
import com.aghourservices.ui.components.ErrorBanner
import com.aghourservices.ui.components.FavoriteButton
import com.aghourservices.ui.components.ImageViewer
import com.aghourservices.ui.components.PhotoOrMark
import com.aghourservices.ui.components.SectionHeader
import com.aghourservices.ui.components.StatusBarIcons
import com.aghourservices.ui.components.WhatsAppGreen
import com.aghourservices.ui.components.apiAssetUrl
import com.aghourservices.ui.components.copyToClipboard
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.aghourservices.R
import com.aghourservices.data.remote.ApiResult
import com.aghourservices.data.remote.FirmDto
import com.aghourservices.data.repository.AdminRepository
import com.aghourservices.data.repository.CatalogRepository
import com.aghourservices.ui.components.MessageBox
import com.aghourservices.ui.components.OverlayIconButton
import com.aghourservices.ui.components.ScreenTitle
import com.aghourservices.ui.components.SkeletonRows
import com.aghourservices.ui.components.SurfaceCard
import com.aghourservices.ui.components.ContentAccess
import com.aghourservices.ui.components.OwnerItemMenu
import com.aghourservices.ui.components.SubmissionStatusCard
import com.aghourservices.ui.components.appContainer
import com.aghourservices.ui.components.asHeading
import com.aghourservices.ui.components.firmStatusBadge
import com.aghourservices.ui.components.openDialer
import com.aghourservices.ui.components.openMap
import com.aghourservices.ui.components.openWhatsApp
import com.aghourservices.ui.components.shareText
import com.aghourservices.ui.theme.Aghour
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class FirmDetailUiState(
    val loading: Boolean = true,
    val firm: FirmDto? = null,
    val error: String? = null,
    /** Owner's delete: running / failed / finished. */
    val busy: Boolean = false,
    val actionError: String? = null,
    val deleted: Boolean = false,
)

class FirmDetailViewModel(
    private val catalog: CatalogRepository,
    private val admin: AdminRepository,
    private val analytics: AnalyticsService,
    private val firmId: Long,
) : ViewModel() {
    private val _state = MutableStateFlow(FirmDetailUiState())
    val state: StateFlow<FirmDetailUiState> = _state.asStateFlow()

    init {
        load()
        // Edited elsewhere (the form) -> show the new data. Not while deleting: the firm is gone.
        viewModelScope.launch {
            admin.changes.drop(1).collect { if (!_state.value.busy && !_state.value.deleted) load() }
        }
    }

    /** view_firm once per visit, not again when an edit reloads the page. */
    private var viewLogged = false

    fun load() {
        _state.value = FirmDetailUiState(loading = true)
        viewModelScope.launch {
            _state.value = when (val result = catalog.firm(firmId)) {
                is ApiResult.Success -> {
                    if (!viewLogged) analytics.log(AnalyticsEvent.ViewFirm(result.data))
                    viewLogged = true
                    FirmDetailUiState(loading = false, firm = result.data)
                }
                is ApiResult.Failure -> FirmDetailUiState(loading = false, error = result.message)
            }
        }
    }

    fun delete() {
        if (_state.value.busy) return
        _state.update { it.copy(busy = true, actionError = null) }
        viewModelScope.launch {
            when (val r = admin.deleteFirm(firmId)) {
                is ApiResult.Success -> _state.update { it.copy(busy = false, deleted = true) }
                is ApiResult.Failure -> _state.update { it.copy(busy = false, actionError = r.message) }
            }
        }
    }
}

/** [access] (built in AppNavigation) decides whether the edit / delete controls show. */
@Composable
fun FirmDetailScreen(
    firmId: Long,
    onBack: () -> Unit,
    access: ContentAccess = ContentAccess.Guest,
    onEdit: () -> Unit = {},
    onDeleted: () -> Unit = onBack,
    onOpenProfile: (Long) -> Unit = {},
    onLogin: () -> Unit = {},
) {
    val container = appContainer()
    val vm: FirmDetailViewModel = viewModel { FirmDetailViewModel(container.catalog, container.admin, container.analytics, firmId) }
    val state by vm.state.collectAsStateWithLifecycle()
    val firm = state.firm
    val context = LocalContext.current
    val deletedMessage = stringResource(R.string.firm_deleted)

    LaunchedEffect(state.deleted) {
        if (state.deleted) {
            Toast.makeText(context, deletedMessage, Toast.LENGTH_SHORT).show()
            onDeleted()
        }
    }

    if (firm != null) {
        FirmDetailContent(
            firm,
            onBack,
            onOpenProfile,
            onLogin = onLogin,
            // The owner's edit / delete, in a ⋮ beside share and favorite (like a market listing).
            ownerMenu = {
                OwnerItemMenu(
                    description = stringResource(R.string.manage_firm),
                    deleteTitle = stringResource(R.string.delete_firm_title),
                    deleteBody = stringResource(R.string.delete_firm_body, firm.name),
                    onEdit = if (access.canEdit(firm)) onEdit else null,
                    onDelete = if (access.canDelete(firm)) vm::delete else null,
                    enabled = !state.busy,
                    overPhoto = true,
                )
            },
        ) {
            ErrorBanner(state.actionError)
        }
    } else {
        Column(Modifier.fillMaxSize().background(Aghour.colors.page)) {
            ScreenTitle(title = "", onBack = onBack)
            if (state.loading) SkeletonRows(3, Modifier.padding(16.dp)) else MessageBox(state.error ?: "", onRetry = vm::load)
        }
    }
}

@Composable
private fun FirmDetailContent(
    firm: FirmDto,
    onBack: () -> Unit,
    onOpenProfile: (Long) -> Unit,
    onLogin: () -> Unit = {},
    ownerMenu: @Composable () -> Unit = {},
    ownerControls: @Composable ColumnScope.() -> Unit = {},
) {
    val context = LocalContext.current
    val signature = shareSignature()
    val container = appContainer()
    val analytics = container.analytics
    val actions = rememberEngagementActions(onLogin)
    val saved = isFavoriteNow(firm)
    val c = Aghour.colors
    val photos = firm.attachments
    val pager = rememberPagerState { photos.size.coerceAtLeast(1) }
    val scope = rememberCoroutineScope()
    var viewerStart by rememberSaveable { mutableStateOf<Int?>(null) }
    val copiedMessage = stringResource(R.string.copied)
    // Light icons over a photo; with no photo the header is the soft mark background.
    StatusBarIcons(overPhoto = photos.isNotEmpty())

    val scroll = rememberScrollState()
    val galleryPx = with(LocalDensity.current) { GALLERY_HEIGHT.toPx() }
    // Read the scroll offset in a derived state: only crossing the gallery edge recomposes.
    val pastGallery by remember(galleryPx) { derivedStateOf { scroll.value > galleryPx } }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().background(c.page).verticalScroll(scroll)) {
            // ---- Gallery: up to five photos, swiped; the app mark when there are none.
            Box(Modifier.fillMaxWidth().height(GALLERY_HEIGHT)) {
                if (photos.isEmpty()) {
                    PhotoOrMark(null, Modifier.fillMaxSize(), markFraction = 0.4f)
                } else {
                    HorizontalPager(pager, Modifier.fillMaxSize(), key = { photos[it].id }) { page ->
                        PhotoOrMark(apiAssetUrl(photos[page].url), Modifier.fillMaxSize().clickable { viewerStart = page })
                    }
                }
                Row(
                    Modifier.fillMaxWidth().statusBarsPadding().padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OverlayIconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back), tint = Color.White) }
                    Spacer(Modifier.weight(1f))
                    OverlayIconButton({
                        analytics.log(AnalyticsEvent.Share("firm", firm.id))
                        context.shareText(firmShareText(firm.name, firm.category.name, firm.address, firm.phone, firm.latitude, firm.longitude, signature))
                    }) {
                        Icon(Icons.Filled.Share, stringResource(R.string.share), tint = Color.White)
                    }
                    FavoriteButton(saved, { actions.toggleFavorite(FavoriteKind.Firm, firm.id, saved) }, overPhoto = true)
                    ownerMenu()
                }
                if (photos.size > 1) {
                    Row(
                        Modifier.align(Alignment.BottomCenter).padding(bottom = 32.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        repeat(photos.size) { i ->
                            val on = i == pager.currentPage
                            Box(Modifier.height(6.dp).width(if (on) 18.dp else 6.dp).clip(CircleShape).background(Color.White.copy(alpha = if (on) 1f else 0.55f)))
                        }
                    }
                    Text(
                        stringResource(R.string.image_counter, pager.currentPage + 1, photos.size),
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = 14.dp, bottom = 28.dp)
                            .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 9.dp, vertical = 2.dp),
                    )
                }
            }

            // ---- Sheet over the gallery
            Column(
                Modifier
                    .fillMaxWidth()
                    .offset(y = (-20).dp)
                    .background(c.page, RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                    .padding(top = 18.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (photos.size > 1) {
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        itemsIndexed(photos, key = { _, a -> a.id }) { index, photo ->
                            val selected = index == pager.currentPage
                            PhotoOrMark(
                                apiAssetUrl(photo.url),
                                Modifier
                                    .size(58.dp)
                                    .border(if (selected) 2.5.dp else 0.dp, if (selected) c.primary else Color.Transparent, RoundedCornerShape(12.dp))
                                    .padding(if (selected) 3.dp else 0.dp)
                                    .clip(RoundedCornerShape(if (selected) 9.dp else 12.dp))
                                    .clickable { scope.launch { pager.animateScrollToPage(index) } },
                                markFraction = 0.5f,
                            )
                        }
                    }
                }

                Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    // Only its owner can open a pending / rejected / suspended firm here: say where it stands.
                    if (firm.status != "active") {
                        SubmissionStatusCard(firmStatusBadge(firm), pending = firm.status == "pending", rejectionReason = firm.rejectionReason)
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(firm.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = c.ink, modifier = Modifier.weight(1f, fill = false).asHeading())
                            if (firm.verified) FirmVerifiedBadge(size = 22.dp)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Badge(firm.category.name, BadgeTone.Gray)
                            // «مفتوح · يقفل ١٢ بالليل» from the owner's hours (the server decides).
                            FirmStatusLine(firm)
                        }
                    }

                    val phone = firm.phone?.takeIf { it.isNotBlank() }
                    val whatsappNumber = firm.whatsapp?.takeIf { it.isNotBlank() } ?: phone
                    val lat = firm.latitude
                    val lng = firm.longitude
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ContactButton(
                            label = stringResource(R.string.call),
                            icon = rememberVectorPainter(Icons.Filled.Call),
                            primary = true,
                            enabled = phone != null,
                            modifier = Modifier.weight(1.4f),
                        ) {
                            phone?.let {
                                analytics.log(AnalyticsEvent.ContactFirm(firm, AnalyticsEvent.ContactChannel.Call))
                                context.openDialer(it)
                            }
                        }
                        ContactButton(
                            label = stringResource(R.string.whatsapp),
                            icon = painterResource(R.drawable.ic_whatsapp),
                            tint = WhatsAppGreen,
                            enabled = whatsappNumber != null,
                            modifier = Modifier.weight(1f),
                        ) {
                            whatsappNumber?.let {
                                analytics.log(AnalyticsEvent.ContactFirm(firm, AnalyticsEvent.ContactChannel.WhatsApp))
                                context.openWhatsApp(it)
                            }
                        }
                        ContactButton(
                            label = stringResource(R.string.directions),
                            icon = rememberVectorPainter(Icons.Outlined.Directions),
                            enabled = lat != null && lng != null,
                            modifier = Modifier.weight(1f),
                        ) {
                            if (lat != null && lng != null) {
                                analytics.log(AnalyticsEvent.ContactFirm(firm, AnalyticsEvent.ContactChannel.Map))
                                context.openMap(lat, lng, firm.name, MapMode.Directions)
                            }
                        }
                    }

                    // Address and phone are left out when missing; hours say so, since people ask.
                    SurfaceCard(padding = 0.dp) {
                        val copy: (String) -> Unit = { text ->
                            context.copyToClipboard(firm.name, text)
                            Toast.makeText(context, copiedMessage, Toast.LENGTH_SHORT).show()
                        }
                        var first = true
                        firm.address?.takeIf { it.isNotBlank() }?.let {
                            InfoItem(Icons.Outlined.Place, stringResource(R.string.address), it, onCopy = { copy(it) })
                            first = false
                        }
                        if (!first) HorizontalDivider(color = c.line)
                        // Structured hours (FirmHour) first: the week, today highlighted. Otherwise the
                        // old free-text hours.
                        val structured = firm.is24h || firm.hours.isNotEmpty()
                        val hours = firm.statusText?.takeIf { structured && it.isNotBlank() }
                            ?: firm.workingHours?.takeIf { it.isNotBlank() }
                        InfoItem(Icons.Outlined.Schedule, stringResource(R.string.working_hours), hours ?: stringResource(R.string.no_working_hours), muted = hours == null)
                        if (!firm.is24h && firm.hours.isNotEmpty()) {
                            val week = remember(firm.hours) { FirmHoursDraft.weekFrom(firm.hours) }
                            FirmWeekHours(week, Modifier.padding(start = 48.dp, end = 14.dp, bottom = 12.dp))
                        }
                        phone?.let {
                            HorizontalDivider(color = c.line)
                            InfoItem(Icons.Outlined.PhoneAndroid, stringResource(R.string.phone), "\u2066$it\u2069", onCopy = { copy(it) })
                        }
                    }

                    firm.description?.takeIf { it.isNotBlank() }?.let { desc ->
                        SectionHeader(stringResource(R.string.about_firm))
                        SurfaceCard {
                            LinkifiedText(desc, style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 24.sp), color = c.ink)
                        }
                    }

                    if (lat != null && lng != null) {
                        SectionHeader(stringResource(R.string.location))
                        MapPreview(lat, lng, firm.name, onOpen = {
                            analytics.log(AnalyticsEvent.ContactFirm(firm, AnalyticsEvent.ContactChannel.Map))
                            context.openMap(lat, lng, firm.name)
                        })
                    }

                    firm.owner?.let { owner ->
                        SectionHeader(stringResource(R.string.owner_section))
                        SurfaceCard(onClick = { onOpenProfile(owner.id) }, padding = 12.dp) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(46.dp).clip(CircleShape)) { UserAvatar(owner.name, owner.avatarUrl, size = 46.dp) }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(owner.name, style = MaterialTheme.typography.titleSmall, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                                        if (owner.verified) VerifiedBadge()
                                    }
                                    Text(stringResource(R.string.view_profile), style = MaterialTheme.typography.labelMedium, color = c.brand)
                                }
                                Chevron()
                            }
                        }
                    }

                    ownerControls()
                }
            }
        }
        // Once the gallery has scrolled away, a page-coloured strip keeps the title from running
        // under the status bar icons.
        if (pastGallery) {
            Box(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).background(c.page))
            StatusBarIcons()
        }
    }
    viewerStart?.let { start -> ImageViewer(photos, start) { viewerStart = null } }
}

private val GALLERY_HEIGHT = 300.dp

/** Call (filled, the main action), WhatsApp and directions (outlined). Greyed when unavailable. */
@Composable
private fun ContactButton(
    label: String,
    icon: Painter,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    tint: Color = Aghour.colors.brand,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val c = Aghour.colors
    val shape = RoundedCornerShape(14.dp)
    val bg = if (primary && enabled) c.primary else c.surface
    val fg = when {
        !enabled -> c.muted
        primary -> c.onPrimary
        else -> c.ink
    }
    Row(
        modifier
            .height(50.dp)
            .clip(shape)
            .background(bg)
            .then(if (primary && enabled) Modifier else Modifier.border(1.dp, c.line, shape))
            .clickable(enabled = enabled, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = if (!enabled) c.line else if (primary) c.onPrimary else tint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = fg, maxLines = 1)
    }
}

@Composable
private fun InfoItem(icon: ImageVector, label: String, value: String, muted: Boolean = false, onCopy: (() -> Unit)? = null) {
    val c = Aghour.colors
    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.Top) {
        Icon(icon, contentDescription = null, tint = c.brand, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = c.muted)
            Text(value, style = MaterialTheme.typography.bodyMedium, color = if (muted) c.muted else c.ink)
        }
        if (onCopy != null) {
            IconButton(onClick = onCopy, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Outlined.ContentCopy, stringResource(R.string.copy), tint = c.muted, modifier = Modifier.size(18.dp))
            }
        }
    }
}
