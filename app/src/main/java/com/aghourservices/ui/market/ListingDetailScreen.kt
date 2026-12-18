package com.aghourservices.ui.market

import com.aghourservices.ui.components.withSignature
import com.aghourservices.ui.components.shareSignature
import androidx.compose.material3.LocalTextStyle
import com.aghourservices.ui.components.LinkifiedText
import com.aghourservices.ui.components.displayTitle
import com.aghourservices.ui.components.VerifiedBadge
import androidx.compose.ui.text.style.TextOverflow
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Verified
import com.aghourservices.data.remote.AdvertiserType
import com.aghourservices.ui.components.dealLabel
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import com.aghourservices.R
import com.aghourservices.data.analytics.AnalyticsEvent
import com.aghourservices.data.remote.ListingDetailsDto
import com.aghourservices.data.remote.ListingReportReason
import com.aghourservices.data.remote.ListingStatus
import com.aghourservices.data.remote.PriceType
import com.aghourservices.ui.components.Badge
import com.aghourservices.ui.components.BadgeTone
import com.aghourservices.ui.components.ErrorBanner
import com.aghourservices.ui.components.FormField
import com.aghourservices.ui.components.GoldButton
import com.aghourservices.ui.components.LetterAvatar
import com.aghourservices.ui.components.MessageBox
import com.aghourservices.ui.components.OwnerItemMenu
import com.aghourservices.ui.components.PhotoViewer
import com.aghourservices.ui.components.ScreenTitle
import com.aghourservices.ui.components.SkeletonRows
import com.aghourservices.ui.components.StatusBarIcons
import com.aghourservices.ui.components.apiAssetUrl
import com.aghourservices.ui.components.appContainer
import com.aghourservices.ui.components.arabicNumber
import com.aghourservices.ui.components.asHeading
import com.aghourservices.ui.components.conditionLabel
import com.aghourservices.ui.components.formatMonthYear
import com.aghourservices.ui.components.listingCountLabel
import com.aghourservices.ui.components.listingPrice
import com.aghourservices.ui.components.listingPriceSpoken
import com.aghourservices.ui.components.listingStatusLabel
import com.aghourservices.ui.components.openDialer
import com.aghourservices.ui.components.openLink
import com.aghourservices.ui.components.relativeTime
import com.aghourservices.ui.components.reportReasonLabel
import com.aghourservices.ui.components.shareText
import com.aghourservices.ui.theme.Aghour

private val HeaderHeight = 290.dp

/**
 * One listing. A guest sees everything but the seller's phone: calling, WhatsApp, saving and
 * reporting send them to sign in. The owner gets a ⋮ menu (edit, delete) in the header, and
 * "manage" (mark sold, renew) instead of the contact buttons.
 */
@Composable
fun ListingDetailScreen(
    listingId: Long,
    onBack: () -> Unit,
    onLogin: () -> Unit,
    onManage: (Long) -> Unit,
    onEdit: (Long) -> Unit,
    onDeleted: () -> Unit = onBack,
) {
    val container = appContainer()
    val vm: ListingDetailViewModel = viewModel(key = "listing-$listingId") { ListingDetailViewModel(container.marketplace, container.engagement, container.analytics, listingId) }
    val state by vm.state.collectAsStateWithLifecycle()
    val user by container.auth.currentUser.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // Signing in from here (to call, save or report) changes what the server sends: the seller's
    // contact and the saved state. Reload once the listing has been shown at least once.
    LaunchedEffect(user?.id) {
        if (state.listing != null) vm.load()
    }

    val deletedMessage = stringResource(R.string.listing_deleted)
    LaunchedEffect(state.deleted) {
        if (state.deleted) {
            Toast.makeText(context, deletedMessage, Toast.LENGTH_SHORT).show()
            onDeleted()
        }
    }

    LaunchedEffect(state.message) {
        state.message?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            vm.messageShown()
        }
    }

    val listing = state.listing
    if (listing == null) {
        Column(Modifier.fillMaxSize().background(Aghour.colors.page)) {
            ScreenTitle(title = "", onBack = onBack)
            if (state.loading) SkeletonRows(3, Modifier.padding(16.dp)) else MessageBox(state.error.orEmpty(), onRetry = vm::load)
        }
        return
    }

    val signedIn = user != null
    // Read while composing, so they follow the current configuration.
    val loginToSave = stringResource(R.string.listing_login_to_save)
    val loginToReport = stringResource(R.string.listing_login_to_report)
    val loginToContact = stringResource(R.string.listing_login_to_contact)
    val shareText = withSignature(stringResource(R.string.listing_share_text, listing.displayTitle, listingPrice(listing.price, listing.priceType)), shareSignature())
    val whatsappMessage = stringResource(R.string.listing_whatsapp_message, listing.displayTitle)
    // A guest is sent to sign in, with a word on why.
    fun requireLogin(message: String, action: () -> Unit) {
        if (signedIn) action() else {
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            onLogin()
        }
    }
    var reporting by rememberSaveable { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(Aghour.colors.page)) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            PhotoHeader(
                listing = listing,
                isFavorite = state.isFavorite,
                // Guests see it too (they are asked to sign in); never on your own listing.
                showFavorite = !listing.mine,
                onBack = onBack,
                onShare = { context.shareText(shareText) },
                onFavorite = { requireLogin(loginToSave, vm::toggleFavorite) },
                ownerMenu = {
                    if (listing.can?.update == true || listing.can?.destroy == true) {
                        // Editing follows «إعلاناتي»: not while it waits for review or once sold.
                        val editable = listing.statusEnum in setOf(ListingStatus.ACTIVE, ListingStatus.EXPIRED, ListingStatus.REJECTED)
                        OwnerItemMenu(
                            description = stringResource(R.string.my_listings_more),
                            deleteTitle = stringResource(R.string.my_listings_delete_title),
                            deleteBody = stringResource(R.string.my_listings_delete_body, listing.displayTitle),
                            onEdit = if (editable && listing.can?.update == true) ({ onEdit(listing.id) }) else null,
                            onDelete = if (listing.can?.destroy == true) vm::delete else null,
                            enabled = !state.deleting,
                            overPhoto = true,
                        )
                    }
                },
            )
            // Guests get the report button too (they are asked to sign in); the owner never does.
            Details(listing, onReport = if (listing.mine || (signedIn && listing.can?.report != true)) null else ({ requireLogin(loginToReport) { reporting = true } }))
        }
        BottomBar(
            listing = listing,
            onManage = { onManage(listing.id) },
            onCall = {
                requireLogin(loginToContact) {
                    listing.contact?.let {
                        container.analytics.log(AnalyticsEvent.ListingContact(listing.id, listing.category.id, AnalyticsEvent.ContactChannel.Call))
                        context.openDialer(it.phone)
                    }
                }
            },
            onWhatsApp = {
                requireLogin(loginToContact) {
                    listing.contact?.let {
                        container.analytics.log(AnalyticsEvent.ListingContact(listing.id, listing.category.id, AnalyticsEvent.ContactChannel.WhatsApp))
                        context.openLink("${it.whatsappLink}?text=${Uri.encode(whatsappMessage)}")
                    }
                }
            },
        )
    }

    if (reporting) {
        ReportSheet(
            sending = state.reportSending,
            error = state.reportError,
            sent = state.reportSent,
            onSend = vm::report,
            onDismiss = {
                reporting = false
                vm.resetReport()
            },
        )
    }
}

@Composable
private fun PhotoHeader(
    listing: ListingDetailsDto,
    isFavorite: Boolean,
    showFavorite: Boolean,
    onBack: () -> Unit,
    onShare: () -> Unit,
    onFavorite: () -> Unit,
    ownerMenu: @Composable () -> Unit = {},
) {
    StatusBarIcons(overPhoto = true)
    val c = Aghour.colors
    val urls = listing.images.mapNotNull { apiAssetUrl(it.url) }
    val pager = rememberPagerState { urls.size }
    var opened by rememberSaveable { mutableStateOf<Int?>(null) }

    Box(Modifier.fillMaxWidth().height(HeaderHeight).background(c.surface2)) {
        Icon(
            Icons.Outlined.Image,
            contentDescription = if (urls.isEmpty()) stringResource(R.string.listing_no_photo) else null,
            tint = c.muted,
            modifier = Modifier.align(Alignment.Center).size(48.dp),
        )
        if (urls.isNotEmpty()) {
            HorizontalPager(pager, Modifier.fillMaxSize()) { page ->
                val description = stringResource(R.string.listing_photo, arabicNumber(page + 1L), arabicNumber(urls.size.toLong()))
                AsyncImage(
                    model = urls[page],
                    contentDescription = description,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().clickable(role = Role.Image) { opened = page },
                )
            }
            if (urls.size > 1) PageDots(urls.size, pager.currentPage, Modifier.align(Alignment.BottomCenter).padding(bottom = 14.dp))
        }

        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PhotoButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.listing_back_to_market), tint = Color.White) }
            Spacer(Modifier.weight(1f))
            PhotoButton(onShare) { Icon(Icons.Filled.Share, stringResource(R.string.share), tint = Color.White) }
            if (showFavorite) {
                Spacer(Modifier.width(8.dp))
                PhotoButton(onFavorite) {
                    Icon(
                        if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = stringResource(if (isFavorite) R.string.listing_favorite_remove else R.string.listing_favorite_add),
                        tint = if (isFavorite) FavoriteRed else Color.White,
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            ownerMenu()
        }
    }
    opened?.let { start -> PhotoViewer(urls, start) { opened = null } }
}

/** The favorite heart over a photo, light on the dark button in both themes. */
/** Design system fixed colour «Favourite»: the filled heart, the same as on firms. */
private val FavoriteRed = Color(0xFFE0455A)

/** Dark rounded button over the photo, 48dp. */
@Composable
private fun PhotoButton(onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color.Black.copy(alpha = 0.55f))
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
private fun PageDots(count: Int, current: Int, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(count) { index ->
            val selected = index == current
            Box(
                Modifier
                    .height(6.dp)
                    .width(if (selected) 18.dp else 6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(Color.White.copy(alpha = if (selected) 1f else 0.4f)),
            )
        }
    }
}

@Composable
private fun Details(listing: ListingDetailsDto, onReport: (() -> Unit)?) {
    val c = Aghour.colors
    Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Chip(listing.category.name, highlighted = true)
                listing.conditionEnum?.let { Chip(conditionLabel(it), highlighted = false) }
                listing.dealTypeEnum?.let { Chip(dealLabel(it), highlighted = false) }
                if (listing.isInspected) Badge(stringResource(R.string.real_estate_inspected), BadgeTone.Green, icon = Icons.Filled.Verified)
                val status = listing.statusEnum
                if (listing.mine && status != null && status != ListingStatus.ACTIVE) Badge(listingStatusLabel(status), BadgeTone.Gold)
            }
            Text(
                listing.displayTitle,
                color = c.ink,
                fontSize = 22.sp,
                lineHeight = 31.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.asHeading(),
            )
            if (listing.isRealEstate) {
                Text(listing.priceText.orEmpty(), color = c.brand, fontSize = 22.sp, lineHeight = 30.sp, fontWeight = FontWeight.ExtraBold)
            } else PlainPrice(listing)
            val meta = listOfNotNull(
                relativeTime(listing.createdAt).ifEmpty { null },
                listing.locationArea?.takeIf { it.isNotBlank() },
                listing.locationNote?.takeIf { it.isNotBlank() },
                listing.advertiserType?.let { AdvertiserType.fromKey(it) }?.let { advertiserLabel(it) },
            )
            if (meta.isNotEmpty()) Text(meta.joinToString(" · "), color = c.muted, fontSize = 13.sp)
        }

        if (listing.isRealEstate) RealEstateFacts(listing)

        DescriptionAndRest(listing, onReport)
    }
}

@Composable
private fun PlainPrice(listing: ListingDetailsDto) {
    val c = Aghour.colors
    run {
            val spokenPrice = listingPriceSpoken(listing.price, listing.priceType)
            Row(
                Modifier.clearAndSetSemantics { contentDescription = spokenPrice },
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    listingPrice(listing.price, listing.priceType, withNegotiableNote = false).ifEmpty { stringResource(R.string.price_type_negotiable) },
                    color = c.brand,
                    fontSize = 26.sp,
                    lineHeight = 32.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                if (listing.priceTypeEnum == PriceType.NEGOTIABLE && listing.price != null) {
                    Text(stringResource(R.string.price_type_negotiable), color = c.muted, fontSize = 13.sp, modifier = Modifier.padding(bottom = 4.dp))
                }
            }
    }
}

/** The area in every unit, then the sub-type's fields as label / value rows. */
@Composable
private fun RealEstateFacts(listing: ListingDetailsDto) {
    val c = Aghour.colors
    val shape = RoundedCornerShape(16.dp)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (listing.areaDisplay.isNotEmpty()) {
            Text(listing.areaDisplay.joinToString(" · "), color = c.ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }
        if (listing.attributeRows.isNotEmpty()) {
            Column(
                Modifier.fillMaxWidth().clip(shape).background(c.surface).border(1.dp, c.line, shape).padding(horizontal = 14.dp, vertical = 6.dp),
            ) {
                listing.attributeRows.forEachIndexed { index, row ->
                    if (index > 0) HorizontalDivider(color = c.line)
                    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.Top) {
                        Text(row.label, color = c.muted, fontSize = 14.sp, modifier = Modifier.weight(0.4f))
                        Text(row.text, color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.6f))
                    }
                }
            }
        }
    }
}

@Composable
private fun DescriptionAndRest(listing: ListingDetailsDto, onReport: (() -> Unit)?) {
    val c = Aghour.colors
    run {
        listing.description?.takeIf { it.isNotBlank() }?.let { description ->
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(R.string.listing_description), color = c.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.asHeading())
                LinkifiedText(description, color = c.ink, style = LocalTextStyle.current.copy(fontSize = 15.sp, lineHeight = 27.sp))
            }
        }

        listing.seller?.let { seller -> SellerCard(seller.firstName.orEmpty(), seller.memberSince, seller.activeListingsCount, seller.verified) }

        SafetyNote()

        if (onReport != null) {
            Row(
                Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(role = Role.Button, onClick = onReport)
                    .padding(horizontal = 2.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Outlined.Flag, contentDescription = null, tint = c.bad, modifier = Modifier.size(18.dp))
                Text(stringResource(R.string.listing_report), color = c.bad, fontSize = 14.sp)
            }
        }
    }
}

@Composable
private fun Chip(text: String, highlighted: Boolean) {
    val c = Aghour.colors
    val shape = RoundedCornerShape(50)
    Text(
        text,
        color = if (highlighted) c.brand else c.ink,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        modifier = Modifier
            .clip(shape)
            .background(if (highlighted) c.primary.copy(alpha = 0.12f) else c.surface2)
            .border(1.dp, if (highlighted) c.primary.copy(alpha = 0.35f) else c.line, shape)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

@Composable
private fun SellerCard(firstName: String, memberSince: String?, activeListings: Int, verified: Boolean) {
    val c = Aghour.colors
    val shape = RoundedCornerShape(16.dp)
    val since = formatMonthYear(memberSince)
    val details = listOfNotNull(
        since.takeIf { it.isNotEmpty() }?.let { stringResource(R.string.listing_member_since, it) },
        listingCountLabel(activeListings),
    ).joinToString(" · ")
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(c.surface)
            .border(1.dp, c.line, shape)
            .padding(12.dp)
            .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        LetterAvatar(firstName.ifBlank { "؟" }, size = 44.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(firstName, color = c.ink, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                if (verified) VerifiedBadge()
            }
            Text(details, color = c.muted, fontSize = 12.sp)
        }
    }
}

@Composable
private fun SafetyNote() {
    val c = Aghour.colors
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(c.primary.copy(alpha = 0.10f))
            .border(1.dp, c.primary.copy(alpha = 0.35f), shape)
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(Icons.Outlined.Shield, contentDescription = null, tint = c.brand, modifier = Modifier.size(20.dp))
        Text(stringResource(R.string.listing_safety_note), color = c.ink, fontSize = 13.sp, lineHeight = 22.sp)
    }
}

@Composable
private fun BottomBar(listing: ListingDetailsDto, onManage: () -> Unit, onCall: () -> Unit, onWhatsApp: () -> Unit) {
    val c = Aghour.colors
    Column(Modifier.fillMaxWidth().background(c.page)) {
        HorizontalDivider(color = c.line)
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (listing.mine) {
                GoldButton(stringResource(R.string.listing_manage), onManage)
            } else {
                val shape = RoundedCornerShape(14.dp)
                Button(
                    onClick = onCall,
                    modifier = Modifier.weight(1f).heightIn(min = 54.dp),
                    shape = shape,
                    colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = c.onPrimary),
                ) {
                    Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.call), fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
                }
                OutlinedButton(
                    onClick = onWhatsApp,
                    modifier = Modifier.weight(1f).heightIn(min = 54.dp),
                    shape = shape,
                    border = BorderStroke(1.5.dp, c.primary),
                    colors = ButtonDefaults.outlinedButtonColors(containerColor = c.primary.copy(alpha = 0.10f), contentColor = c.brand),
                ) {
                    Icon(painterResource(R.drawable.ic_whatsapp), contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.whatsapp), fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReportSheet(
    sending: Boolean,
    error: String?,
    sent: Boolean,
    onSend: (ListingReportReason, String) -> Unit,
    onDismiss: () -> Unit,
) {
    val c = Aghour.colors
    val context = LocalContext.current
    val thanks = stringResource(R.string.listing_report_thanks)
    LaunchedEffect(sent) {
        if (sent) {
            Toast.makeText(context, thanks, Toast.LENGTH_SHORT).show()
            onDismiss()
        }
    }
    var reason by rememberSaveable { mutableStateOf<ListingReportReason?>(null) }
    var note by rememberSaveable { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = c.surface,
    ) {
        SheetBody {
            Text(stringResource(R.string.listing_report_title), color = c.ink, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.asHeading())
            Column(Modifier.selectableGroup()) {
                ListingReportReason.entries.forEach { option ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .selectable(selected = reason == option, role = Role.RadioButton, onClick = { reason = option }),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = reason == option,
                            onClick = null,
                            colors = RadioButtonDefaults.colors(selectedColor = c.primary, unselectedColor = c.muted),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(reportReasonLabel(option), color = c.ink, fontSize = 15.sp)
                    }
                }
            }
            FormField(label = stringResource(R.string.listing_report_note), value = note, onChange = { note = it.take(500) }, multiline = true)
            ErrorBanner(error)
            GoldButton(
                stringResource(R.string.listing_report_send),
                onClick = { reason?.let { onSend(it, note) } },
                enabled = reason != null,
                loading = sending,
            )
        }
    }
}

@Composable
private fun SheetBody(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .imePadding()
            .padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )
}
