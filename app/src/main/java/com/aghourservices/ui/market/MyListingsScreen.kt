package com.aghourservices.ui.market

import com.aghourservices.ui.components.displayTitle
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import com.aghourservices.R
import com.aghourservices.data.remote.DealType
import com.aghourservices.data.remote.ListingStatus
import com.aghourservices.data.remote.MyListingDto
import com.aghourservices.ui.components.FilterChipsRow
import com.aghourservices.ui.components.GoldButton
import com.aghourservices.ui.components.ListingGridSkeleton
import com.aghourservices.ui.components.MessageBox
import com.aghourservices.ui.components.StatusBarIcons
import com.aghourservices.ui.components.apiAssetUrl
import com.aghourservices.ui.components.appContainer
import com.aghourservices.ui.components.arabicNumber
import com.aghourservices.ui.components.asHeading
import com.aghourservices.ui.components.listingPrice
import com.aghourservices.ui.components.listingPriceSpoken
import com.aghourservices.ui.components.listingStatusLabel
import com.aghourservices.ui.components.relativeDays
import com.aghourservices.ui.theme.Aghour

/**
 * Status colours, from the design system's badge tones: active = ok, pending = gold, rejected =
 * bad, sold = brand (a green label that is not a success state), expired = muted.
 */
private data class StatusColors(val background: Color, val content: Color, val border: Color)

@Composable
private fun statusColors(status: ListingStatus?): StatusColors {
    val c = Aghour.colors
    val tint = when (status) {
        ListingStatus.ACTIVE -> c.ok
        ListingStatus.PENDING -> c.goldInk
        ListingStatus.REJECTED -> c.bad
        ListingStatus.SOLD, ListingStatus.RENTED -> c.brand
        ListingStatus.EXPIRED, null -> c.muted
    }
    return StatusColors(background = tint.copy(alpha = 0.10f), content = tint, border = tint.copy(alpha = 0.35f))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyListingsScreen(
    onBack: () -> Unit,
    onNewListing: () -> Unit,
    onOpen: (Long) -> Unit,
    onEdit: (Long) -> Unit,
) {
    val container = appContainer()
    val vm: MyListingsViewModel = viewModel { MyListingsViewModel(container.marketplace, container.analytics) }
    val state by vm.state.collectAsStateWithLifecycle()
    val c = Aghour.colors
    val snackbar = remember { SnackbarHostState() }
    var confirmSold by rememberSaveable { mutableStateOf<Long?>(null) }
    var confirmDelete by rememberSaveable { mutableStateOf<Long?>(null) }
    StatusBarIcons()

    // Back from an edit or the details: show what changed there.
    // The flag lives in the ViewModel: navigating forward disposes this screen, so a remembered one
    // would start over and miss the return.
    LifecycleResumeEffect(Unit) {
        vm.onShown()
        onPauseOrDispose {}
    }
    // Cleared once the snackbar is gone: clearing it first would restart this effect and cancel the snackbar.
    val messageText = state.message?.let { it.text ?: it.res?.let { res -> stringResource(res) } }
    LaunchedEffect(state.message) {
        if (messageText == null) return@LaunchedEffect
        snackbar.showSnackbar(messageText)
        vm.messageShown()
    }

    Scaffold(
        containerColor = c.page,
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(bottom = padding.calculateBottomPadding())) {
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(start = 4.dp, end = 16.dp, top = 8.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back), tint = c.ink)
                }
                Text(
                    stringResource(R.string.market_my_listings),
                    color = c.ink,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.weight(1f).asHeading(),
                )
                Button(
                    onClick = onNewListing,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = c.onPrimary),
                    contentPadding = PaddingValues(horizontal = 14.dp),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.my_listings_new), fontWeight = FontWeight.ExtraBold)
                }
            }
            FilterChipsRow(
                options = listOf(
                    MyListingsFilter.ALL to stringResource(R.string.all),
                    MyListingsFilter.ACTIVE to listingStatusLabel(ListingStatus.ACTIVE),
                    MyListingsFilter.PENDING to listingStatusLabel(ListingStatus.PENDING),
                    MyListingsFilter.EXPIRED to listingStatusLabel(ListingStatus.EXPIRED),
                    MyListingsFilter.SOLD to listingStatusLabel(ListingStatus.SOLD),
                ),
                selected = state.filter,
                onSelect = vm::selectFilter,
                minTouchTarget = true,
            )

            PullToRefreshBox(isRefreshing = state.refreshing, onRefresh = vm::refresh, modifier = Modifier.weight(1f).fillMaxWidth()) {
                when {
                    state.loading -> ListingGridSkeleton(modifier = Modifier.padding(16.dp), columns = 1)
                    state.error != null && state.listings.isEmpty() -> MessageBox(state.error!!, onRetry = vm::reload)
                    state.listings.isEmpty() -> Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                        MessageBox(stringResource(R.string.my_listings_empty))
                        GoldButton(stringResource(R.string.my_listings_new), onNewListing, Modifier.padding(horizontal = 48.dp))
                    }
                    else -> ListingsList(
                        state = state,
                        onOpen = onOpen,
                        onEdit = onEdit,
                        onSold = { confirmSold = it },
                        onRenew = { id ->
                            if (state.listings.firstOrNull { it.id == id }?.statusEnum == ListingStatus.RENTED) vm.markAvailable(id) else vm.renew(id)
                        },
                        onDelete = { confirmDelete = it },
                        onLoadMore = vm::loadMore,
                    )
                }
            }
        }
    }

    confirmSold?.let { id ->
        val rent = state.listings.firstOrNull { it.id == id }?.dealTypeEnum == DealType.RENT
        AlertDialog(
            onDismissRequest = { confirmSold = null },
            title = { Text(stringResource(if (rent) R.string.my_listings_rented_title else R.string.my_listings_sold_title)) },
            text = { Text(stringResource(if (rent) R.string.my_listings_rented_body else R.string.my_listings_sold_body)) },
            confirmButton = {
                TextButton(onClick = { confirmSold = null; if (rent) vm.markRented(id) else vm.markSold(id) }) {
                    Text(stringResource(if (rent) R.string.my_listings_rented_confirm else R.string.my_listings_sold_confirm))
                }
            },
            dismissButton = { TextButton(onClick = { confirmSold = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    confirmDelete?.let { id ->
        val title = state.listings.firstOrNull { it.id == id }?.displayTitle.orEmpty()
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text(stringResource(R.string.my_listings_delete_title)) },
            text = { Text(stringResource(R.string.my_listings_delete_body, title)) },
            confirmButton = {
                TextButton(onClick = { confirmDelete = null; vm.delete(id) }) { Text(stringResource(R.string.delete), color = c.bad) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun ListingsList(
    state: MyListingsUiState,
    onOpen: (Long) -> Unit,
    onEdit: (Long) -> Unit,
    onSold: (Long) -> Unit,
    onRenew: (Long) -> Unit,
    onDelete: (Long) -> Unit,
    onLoadMore: () -> Unit,
) {
    val listState = rememberLazyListState()
    val reachedEnd by remember(listState) {
        derivedStateOf {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: return@derivedStateOf false
            last >= info.totalItemsCount - 3
        }
    }
    LaunchedEffect(reachedEnd, state.canLoadMore) { if (reachedEnd && state.canLoadMore) onLoadMore() }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(state.listings, key = { it.id }) { listing ->
            MyListingCard(
                listing = listing,
                busy = state.busyId == listing.id,
                onOpen = { onOpen(listing.id) },
                onEdit = { onEdit(listing.id) },
                onSold = { onSold(listing.id) },
                onRenew = { onRenew(listing.id) },
                onDelete = { onDelete(listing.id) },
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MyListingCard(
    listing: MyListingDto,
    busy: Boolean,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onSold: () -> Unit,
    onRenew: () -> Unit,
    onDelete: () -> Unit,
) {
    val c = Aghour.colors
    val status = listing.statusEnum
    val colors = statusColors(status)
    val shape = RoundedCornerShape(16.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(c.surface)
            .border(1.dp, c.line, shape)
            .clickable(role = Role.Button, onClick = onOpen)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                Modifier.size(76.dp).clip(RoundedCornerShape(12.dp)).background(c.surface2).alpha(if (status == ListingStatus.SOLD) 0.5f else 1f),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.Image, contentDescription = null, tint = c.muted, modifier = Modifier.size(28.dp))
                AsyncImage(model = apiAssetUrl(listing.coverThumbUrl), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(listing.displayTitle, color = c.ink, fontSize = 15.sp, fontWeight = FontWeight.Bold, lineHeight = 21.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                // Real estate: the server's text (per m², per qirat, a month's rent); price alone is the unit price.
                val estatePrice = listing.priceText?.takeIf { listing.isRealEstate }
                val spokenPrice = estatePrice ?: listingPriceSpoken(listing.price, listing.priceType)
                Text(
                    estatePrice ?: listingPrice(listing.price, listing.priceType),
                    color = c.brand,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    // "٧٬٠٠٠ ج · قابل للتفاوض" does not fit beside the photo on a narrow phone.
                    maxLines = 2,
                    lineHeight = 21.sp,
                    modifier = Modifier.semantics { contentDescription = spokenPrice },
                )
                // Wraps like the design: a long meta line moves under the badge instead of being cut.
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    if (status != null) {
                        Text(
                            listingStatusLabel(status),
                            color = colors.content,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(colors.background)
                                .border(1.dp, colors.border, RoundedCornerShape(50))
                                .padding(horizontal = 10.dp, vertical = 2.dp),
                        )
                    }
                    Text(metaLine(listing), color = c.muted, fontSize = 12.sp)
                }
            }
            OverflowMenu(onDelete = onDelete, enabled = !busy)
        }

        note(listing)?.let { text ->
            Text(
                text,
                color = colors.content,
                fontSize = 13.sp,
                lineHeight = 21.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.background)
                    .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            )
        }

        val primary: Pair<String, () -> Unit>? = when (status) {
            ListingStatus.ACTIVE -> stringResource(if (listing.dealTypeEnum == DealType.RENT) R.string.my_listings_mark_rented else R.string.my_listings_mark_sold) to onSold
            ListingStatus.RENTED -> stringResource(R.string.my_listings_available_again) to onRenew
            ListingStatus.EXPIRED -> stringResource(R.string.my_listings_renew) to onRenew
            else -> null
        }
        val canEdit = status == ListingStatus.ACTIVE || status == ListingStatus.EXPIRED || status == ListingStatus.REJECTED
        if (primary != null || canEdit) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (primary != null) {
                    Button(
                        onClick = primary.second,
                        enabled = !busy,
                        modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = c.onPrimary),
                    ) {
                        if (busy) CircularProgressIndicator(Modifier.size(20.dp), color = c.onPrimary, strokeWidth = 2.dp)
                        else Text(primary.first, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                    }
                }
                if (canEdit) {
                    OutlinedButton(
                        onClick = onEdit,
                        enabled = !busy,
                        modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, c.line),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = c.ink),
                    ) { Text(stringResource(R.string.edit), fontSize = 15.sp) }
                }
            }
        }
    }
}

@Composable
private fun OverflowMenu(onDelete: () -> Unit, enabled: Boolean) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }, enabled = enabled) {
            Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.my_listings_more), tint = Aghour.colors.muted)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, containerColor = Aghour.colors.surface) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.my_listings_delete), color = Aghour.colors.bad) },
                leadingIcon = { Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = Aghour.colors.bad) },
                onClick = { open = false; onDelete() },
            )
        }
    }
}

/** "N days left", "sent today", "ended two days ago", "sold yesterday"… */
@Composable
private fun metaLine(listing: MyListingDto): String = when (listing.statusEnum) {
    ListingStatus.ACTIVE -> listing.daysLeft?.let { days ->
        if (days <= 0) stringResource(R.string.my_listings_meta_last_day)
        else stringResource(R.string.my_listings_meta_days_left, arabicNumber(days.toLong()))
    }.orEmpty()
    ListingStatus.PENDING -> stringResource(R.string.my_listings_meta_sent, relativeDays(listing.updatedAt ?: listing.createdAt))
    ListingStatus.EXPIRED -> stringResource(R.string.my_listings_meta_expired, relativeDays(listing.expiresAt))
    ListingStatus.SOLD -> stringResource(R.string.my_listings_meta_sold, relativeDays(listing.soldAt))
    ListingStatus.RENTED -> stringResource(R.string.my_listings_meta_rented, relativeDays(listing.rentedAt))
    ListingStatus.REJECTED, null -> relativeDays(listing.updatedAt ?: listing.createdAt)
}

@Composable
private fun note(listing: MyListingDto): String? = when (listing.statusEnum) {
    ListingStatus.PENDING -> stringResource(R.string.my_listings_note_pending)
    ListingStatus.REJECTED -> stringResource(R.string.my_listings_note_rejected, listing.rejectionReason.orEmpty().trim().trimEnd('.'))
    ListingStatus.EXPIRED -> stringResource(R.string.my_listings_note_expired)
    else -> null
}
