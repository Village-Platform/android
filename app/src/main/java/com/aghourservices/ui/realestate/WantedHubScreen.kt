package com.aghourservices.ui.realestate

import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.remember
import androidx.compose.runtime.derivedStateOf
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.aghourservices.R
import com.aghourservices.data.remote.SavedSearchDto
import com.aghourservices.data.remote.WantedDeal
import com.aghourservices.data.remote.WantedRequestDto
import com.aghourservices.data.remote.WantedStatus
import com.aghourservices.ui.components.Badge
import com.aghourservices.ui.components.BadgeTone
import com.aghourservices.ui.components.MessageBox
import com.aghourservices.ui.components.ScreenTitle
import com.aghourservices.ui.components.SkeletonRows
import com.aghourservices.ui.components.appContainer
import com.aghourservices.ui.components.arabicNumber
import com.aghourservices.ui.components.openLink
import com.aghourservices.ui.components.relativeTime
import com.aghourservices.ui.theme.Aghour

/** Room under the lists so the last card scrolls clear of the floating button. */
private val ButtonClearance = 110.dp

/**
 * Wanted requests and alerts (design 4): people's wanted requests with "I have it" and a floating "write
 * yours", and the user's saved searches with a switch each and a way to make one.
 * Beyond the design: "my requests" in the header (the user's own requests, to close them), and a long
 * press on an alert to delete it.
 */
@Composable
fun WantedHubScreen(
    startTab: WantedHubTab,
    startMine: Boolean = false,
    onBack: () -> Unit,
    onLogin: () -> Unit,
    onNewWanted: () -> Unit,
    onOpenSearch: () -> Unit,
) {
    val container = appContainer()
    val user by container.auth.currentUser.collectAsStateWithLifecycle()
    val signedIn = user != null
    val vm: WantedHubViewModel = viewModel {
        WantedHubViewModel(container.realEstate, container.marketplace, startTab, startMine && signedIn, signedIn)
    }
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val c = Aghour.colors

    LaunchedEffect(signedIn) { vm.onSignedIn(signedIn) }
    // Back from writing a request or from the market: show what changed.
    var resumedBefore by rememberSaveable { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        if (resumedBefore) { vm.loadWanted(); vm.loadAlerts() } else resumedBefore = true
        onPauseOrDispose {}
    }
    LaunchedEffect(state.message) {
        state.message?.let { Toast.makeText(context, it, Toast.LENGTH_LONG).show(); vm.messageShown() }
    }
    LaunchedEffect(state.contact) {
        state.contact?.let { context.openLink(it.whatsappLink); vm.contactOpened() }
    }
    val loginText = stringResource(R.string.wanted_login)
    fun requireLogin(action: () -> Unit) {
        if (signedIn) action() else { Toast.makeText(context, loginText, Toast.LENGTH_SHORT).show(); onLogin() }
    }

    Box(Modifier.fillMaxSize().background(c.page)) {
        Column(Modifier.fillMaxSize()) {
            ScreenTitle(stringResource(R.string.wanted_hub_title), onBack = onBack) {
                if (state.tab == WantedHubTab.Wanted) {
                    val mine = state.scope == WantedScope.Mine
                    TextButton(onClick = {
                        if (mine) vm.selectScope(WantedScope.Everyone) else requireLogin { vm.selectScope(WantedScope.Mine) }
                    }) {
                        Text(stringResource(if (mine) R.string.wanted_everyone else R.string.wanted_mine), color = c.brand, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Tabs(state.tab, vm::selectTab)
            Box(Modifier.weight(1f)) {
                when (state.tab) {
                    WantedHubTab.Wanted -> WantedTab(
                        state = state,
                        onRetry = vm::loadWanted,
                        onLoadMore = vm::loadMoreWanted,
                        onContact = { id -> requireLogin { vm.contact(id) } },
                        onClose = vm::close,
                    )
                    WantedHubTab.Alerts -> if (!signedIn) {
                        MessageBox(stringResource(R.string.alerts_login), onRetry = onLogin)
                    } else AlertsTab(
                        state = state,
                        onRetry = vm::loadAlerts,
                        onToggle = vm::setEnabled,
                        onDelete = vm::delete,
                        onOpen = { vm.open(it); onOpenSearch() },
                    )
                }
            }
        }
        FloatingAction(
            text = stringResource(if (state.tab == WantedHubTab.Wanted) R.string.wanted_write else R.string.alerts_from_search),
            withPlus = state.tab == WantedHubTab.Wanted,
            onClick = {
                if (state.tab == WantedHubTab.Wanted) requireLogin(onNewWanted)
                else requireLogin { vm.startSearch(onOpenSearch) }
            },
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}

/** The two-way switch under the title: the picked side filled green. */
@Composable
private fun Tabs(selected: WantedHubTab, onSelect: (WantedHubTab) -> Unit) {
    val c = Aghour.colors
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier
            .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 10.dp)
            .fillMaxWidth()
            .clip(shape)
            .background(c.surface)
            .border(1.dp, c.line, shape)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        WantedHubTab.entries.forEach { tab ->
            val on = tab == selected
            Box(
                Modifier
                    .weight(1f)
                    .height(42.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (on) c.primary else Color.Transparent)
                    .clickable(role = Role.Tab) { onSelect(tab) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    stringResource(if (tab == WantedHubTab.Wanted) R.string.wanted_tab else R.string.alerts_tab),
                    color = if (on) c.onPrimary else c.ink,
                    fontWeight = if (on) FontWeight.ExtraBold else FontWeight.Medium,
                    fontSize = 15.sp,
                )
            }
        }
    }
}

/** The 56dp green button floating over the end of the list, on a fade into the page. */
@Composable
private fun FloatingAction(text: String, withPlus: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = Aghour.colors
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(0f to c.page.copy(alpha = 0f), 0.45f to c.page))
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 40.dp, bottom = 16.dp),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(56.dp)
                .shadow(12.dp, shape)
                .clip(shape)
                .background(c.primary)
                .clickable(role = Role.Button, onClick = onClick),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (withPlus) {
                Icon(Icons.Filled.Add, contentDescription = null, tint = c.onPrimary, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(text, color = c.onPrimary, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
        }
    }
}

@Composable
private fun Intro(text: String) = Text(text, color = Aghour.colors.muted, fontSize = 14.sp, lineHeight = 22.sp)

@Composable
private fun WantedTab(
    state: WantedHubUiState,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    onContact: (Long) -> Unit,
    onClose: (Long) -> Unit,
) {
    var closing by rememberSaveable { mutableStateOf<Long?>(null) }
    val mine = state.scope == WantedScope.Mine
    val listState = rememberLazyListState()
    val reachedEnd by remember(listState) {
        derivedStateOf {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: return@derivedStateOf false
            last >= info.totalItemsCount - 3
        }
    }
    LaunchedEffect(reachedEnd, state.canLoadMoreWanted) { if (reachedEnd && state.canLoadMoreWanted) onLoadMore() }
    LazyColumn(
        Modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = ButtonClearance),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "intro") { Intro(stringResource(if (mine) R.string.wanted_mine_intro else R.string.wanted_intro)) }
        when {
            state.wantedLoading -> item(key = "loading") { SkeletonRows(3) }
            state.wantedError != null -> item(key = "error") { MessageBox(state.wantedError, onRetry = onRetry) }
            state.wanted.isEmpty() -> item(key = "empty") {
                MessageBox(stringResource(if (mine) R.string.wanted_mine_empty else R.string.wanted_empty))
            }
            else -> items(state.wanted, key = { it.id }) { request ->
                WantedCard(
                    request = request,
                    busy = state.busyId == request.id,
                    onContact = { onContact(request.id) },
                    onClose = { closing = request.id },
                )
            }
        }
        if (state.wantedLoadingMore) item(key = "more") {
            Box(Modifier.fillMaxWidth().padding(8.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(Modifier.size(24.dp), color = Aghour.colors.primary, strokeWidth = 2.dp)
            }
        }
    }
    closing?.let { id ->
        AlertDialog(
            onDismissRequest = { closing = null },
            title = { Text(stringResource(R.string.wanted_close_title)) },
            text = { Text(stringResource(R.string.wanted_close_body)) },
            confirmButton = { TextButton(onClick = { closing = null; onClose(id) }) { Text(stringResource(R.string.wanted_close)) } },
            dismissButton = { TextButton(onClick = { closing = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

/** The design's blue for the "wanted" tag; the theme has no blue, so it is fixed here like the favourite red. */
@Composable
private fun wantedTagColors(): Triple<Color, Color, Color> =
    if (Aghour.colors.isDark) Triple(Color(0xFF162436), Color(0xFF8AB4FF), Color(0xFF27405F))
    else Triple(Color(0xFFE8F0FE), Color(0xFF1A56C4), Color(0xFFBFD3F7))

@Composable
private fun Pill(text: String, background: Color, content: Color, border: Color? = null) {
    val shape = RoundedCornerShape(50)
    Text(
        text,
        color = content,
        fontSize = 12.sp,
        fontWeight = FontWeight.ExtraBold,
        modifier = Modifier
            .clip(shape)
            .background(background)
            .then(if (border != null) Modifier.border(1.dp, border, shape) else Modifier)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WantedCard(request: WantedRequestDto, busy: Boolean, onContact: () -> Unit, onClose: () -> Unit) {
    val c = Aghour.colors
    val shape = RoundedCornerShape(18.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape).background(c.surface).border(1.dp, c.line, shape).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val (tagBg, tagFg, tagLine) = wantedTagColors()
            Pill(stringResource(R.string.wanted_badge), tagBg, tagFg, tagLine)
            if (request.dealEnum == WantedDeal.BUY) Pill(stringResource(R.string.wanted_buy), c.primary, c.onPrimary)
            else Pill(stringResource(R.string.wanted_rent), c.gold, c.onGold)
            Spacer(Modifier.weight(1f))
            Text(relativeTime(request.approvedAt ?: request.createdAt), color = c.muted, fontSize = 12.sp)
        }
        Text(request.title, color = c.ink, fontSize = 17.sp, lineHeight = 25.sp, fontWeight = FontWeight.ExtraBold)
        if (request.facts.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                request.facts.forEach { fact ->
                    Text(
                        fact,
                        color = c.ink,
                        fontSize = 12.sp,
                        modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(c.surface2).padding(horizontal = 9.dp, vertical = 4.dp),
                    )
                }
            }
        }
        if (request.mine) {
            val status = request.statusEnum
            Row(verticalAlignment = Alignment.CenterVertically) {
                status?.let { Badge(wantedStatusLabel(it), wantedStatusTone(it)) }
                Spacer(Modifier.weight(1f))
                if (request.can?.close == true) {
                    TextButton(onClick = onClose, enabled = !busy) { Text(stringResource(R.string.wanted_close), color = c.bad) }
                }
            }
            if (status == WantedStatus.REJECTED && !request.rejectionReason.isNullOrBlank()) {
                Text(request.rejectionReason, color = c.bad, fontSize = 13.sp)
            }
        } else {
            val btnShape = RoundedCornerShape(12.dp)
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .clip(btnShape)
                    .background(c.primary.copy(alpha = 0.12f))
                    .border(1.dp, c.primary.copy(alpha = 0.4f), btnShape)
                    .clickable(role = Role.Button, enabled = !busy, onClick = onContact),
                contentAlignment = Alignment.Center,
            ) {
                if (busy) CircularProgressIndicator(Modifier.size(20.dp), color = c.primary, strokeWidth = 2.dp)
                else Text(stringResource(R.string.wanted_have_it), color = c.brand, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}

@Composable
private fun wantedStatusLabel(status: WantedStatus): String = stringResource(
    when (status) {
        WantedStatus.PENDING -> R.string.listing_status_pending
        WantedStatus.ACTIVE -> R.string.wanted_status_active
        WantedStatus.REJECTED -> R.string.listing_status_rejected
        WantedStatus.CLOSED -> R.string.wanted_status_closed
        WantedStatus.EXPIRED -> R.string.listing_status_expired
    },
)

private fun wantedStatusTone(status: WantedStatus): BadgeTone = when (status) {
    WantedStatus.ACTIVE -> BadgeTone.Green
    WantedStatus.PENDING -> BadgeTone.Gold
    WantedStatus.REJECTED -> BadgeTone.Red
    WantedStatus.CLOSED, WantedStatus.EXPIRED -> BadgeTone.Gray
}

@Composable
private fun AlertsTab(
    state: WantedHubUiState,
    onRetry: () -> Unit,
    onToggle: (Long, Boolean) -> Unit,
    onDelete: (Long) -> Unit,
    onOpen: (SavedSearchDto) -> Unit,
) {
    val c = Aghour.colors
    var deleting by rememberSaveable { mutableStateOf<Long?>(null) }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = ButtonClearance),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "intro") { Intro(stringResource(R.string.alerts_intro)) }
        when {
            state.alertsLoading -> item(key = "loading") { SkeletonRows(3) }
            state.alertsError != null -> item(key = "error") { MessageBox(state.alertsError, onRetry = onRetry) }
            state.alerts.isEmpty() -> item(key = "empty") { MessageBox(stringResource(R.string.alerts_empty)) }
            else -> items(state.alerts, key = { it.id }) { search ->
                AlertCard(search, onToggle = { onToggle(search.id, it) }, onDelete = { deleting = search.id }, onOpen = { onOpen(search) })
            }
        }
    }
    deleting?.let { id ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(stringResource(R.string.alerts_delete_title)) },
            confirmButton = { TextButton(onClick = { deleting = null; onDelete(id) }) { Text(stringResource(R.string.alerts_delete), color = c.bad) } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

/** The new-matches link text, by count. */
@Composable
private fun newMatchesText(count: Int): String = when (count) {
    1 -> stringResource(R.string.alerts_new_one)
    2 -> stringResource(R.string.alerts_new_two)
    else -> stringResource(R.string.alerts_new_many, arabicNumber(count.toLong()))
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AlertCard(search: SavedSearchDto, onToggle: (Boolean) -> Unit, onDelete: () -> Unit, onOpen: () -> Unit) {
    val c = Aghour.colors
    val shape = RoundedCornerShape(18.dp)
    val on = search.isEnabled
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(c.surface)
            .border(1.dp, c.line, shape)
            .combinedClickable(role = Role.Button, onClick = onOpen, onLongClick = onDelete)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier.size(46.dp).clip(RoundedCornerShape(14.dp)).background(if (on) c.primary.copy(alpha = 0.14f) else c.surface2),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.Notifications, contentDescription = null, tint = if (on) c.brand else c.muted, modifier = Modifier.size(22.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(search.label, color = c.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            if (search.summary.isNotBlank()) Text(search.summary, color = c.muted, fontSize = 13.sp)
            if (on && search.newMatchesCount > 0) {
                Text(newMatchesText(search.newMatchesCount), color = c.brand, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
            }
        }
        AlertSwitch(on, search.label, onToggle)
    }
}

/** The design's switch: a green track with the knob at the start when on, grey with it at the end when off. */
@Composable
private fun AlertSwitch(on: Boolean, label: String, onToggle: (Boolean) -> Unit) {
    val c = Aghour.colors
    val description = stringResource(if (on) R.string.alerts_turn_off else R.string.alerts_turn_on, label)
    val state = stringResource(if (on) R.string.alerts_on else R.string.alerts_off)
    Box(
        Modifier
            .size(width = 52.dp, height = 30.dp)
            .clip(RoundedCornerShape(15.dp))
            .background(if (on) c.primary else c.line)
            .clickable(role = Role.Switch) { onToggle(!on) }
            .semantics { contentDescription = description; stateDescription = state }
            .padding(3.dp),
        contentAlignment = if (on) Alignment.CenterStart else Alignment.CenterEnd,
    ) {
        Box(Modifier.size(24.dp).clip(CircleShape).background(if (on) c.onPrimary else c.muted))
    }
}
