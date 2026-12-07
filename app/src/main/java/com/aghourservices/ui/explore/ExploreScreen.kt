package com.aghourservices.ui.explore

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.aghourservices.R
import com.aghourservices.data.remote.FirmDto
import com.aghourservices.ui.components.CategoryTile
import com.aghourservices.ui.components.FirmStatusLine
import com.aghourservices.ui.components.FilterChipsRow
import com.aghourservices.ui.components.FirmCard
import com.aghourservices.ui.components.asHeading
import com.aghourservices.ui.components.openDialer
import com.aghourservices.ui.components.openMap
import com.aghourservices.ui.components.openWhatsApp
import com.aghourservices.data.analytics.AnalyticsEvent
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import com.aghourservices.ui.components.MessageBox
import com.aghourservices.ui.components.ProfileAvatar
import com.aghourservices.ui.components.SkeletonRows
import com.aghourservices.ui.components.StatusBarIcons
import com.aghourservices.ui.components.appContainer
import com.aghourservices.ui.components.arabicNumber
import com.aghourservices.ui.components.asHeading
import com.aghourservices.ui.components.categoryIconUrl
import com.aghourservices.ui.components.categoryLine
import com.aghourservices.ui.components.openDialer
import com.aghourservices.ui.components.openDirections
import com.aghourservices.ui.components.openWhatsApp
import com.aghourservices.ui.components.profileDescription
import com.aghourservices.ui.theme.AccentTone
import com.aghourservices.ui.theme.Aghour
import com.aghourservices.ui.theme.accent

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExploreScreen(onFirmClick: (FirmDto) -> Unit, onProfile: () -> Unit) {
    val container = appContainer()
    val vm: ExploreViewModel = viewModel { ExploreViewModel(container.catalog, container.exploreRequest, container.admin.changes, container.analytics) }
    val state by vm.state.collectAsStateWithLifecycle()
    val user by container.auth.currentUser.collectAsStateWithLifecycle()
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val searchFocus = remember { FocusRequester() }
    val context = LocalContext.current
    val favoriteIds by container.favorites.ids.collectAsStateWithLifecycle()
    val c = Aghour.colors
    StatusBarIcons()

    // Home's search box: cursor in the field and the keyboard up, once.
    LaunchedEffect(state.focusSearch) {
        if (state.focusSearch) {
            searchFocus.requestFocus()
            keyboard?.show()
            vm.searchFocused()
        }
    }

    // On a short screen (landscape, large text) the header scrolls away with the list, or it would
    // leave no room for results; otherwise it stays put above the list, as in the design.
    val compact = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() } < COMPACT_HEIGHT
    val header: @Composable () -> Unit = {
        Column(
            Modifier.statusBarsPadding().padding(top = 12.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                ProfileAvatar(
                    name = user?.name,
                    avatarUrl = user?.avatarUrl,
                    size = 48.dp,
                    description = profileDescription(user?.name),
                    onClick = onProfile,
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    stringResource(R.string.tab_explore),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Black,
                    color = c.ink,
                    modifier = Modifier.asHeading(),
                )
            }

            val searchLabel = stringResource(R.string.explore_search_label)
    Column(Modifier.fillMaxSize().background(c.page)) {
        Column(Modifier.statusBarsPadding().padding(top = 12.dp, bottom = 8.dp)) {
            Text(
                stringResource(R.string.explore_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold,
                color = c.ink,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 10.dp).asHeading(),
            )
            OutlinedTextField(
                value = state.query,
                onValueChange = vm::onQueryChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .focusRequester(searchFocus)
                    .semantics { contentDescription = searchLabel },
                placeholder = { Text(stringResource(R.string.explore_search_hint), color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = c.muted) },
                trailingIcon = {
                    if (state.query.isNotEmpty()) {
                        IconButton(onClick = { vm.onQueryChange("") }) {
                            Icon(Icons.Filled.Clear, contentDescription = stringResource(R.string.clear_search), tint = c.muted)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                shape = RoundedCornerShape(50),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = c.surface,
                    unfocusedContainerColor = c.surface,
                    focusedTextColor = c.ink,
                    unfocusedTextColor = c.ink,
                    focusedBorderColor = c.primary,
                    unfocusedBorderColor = c.line,
                    cursorColor = c.primary,
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focus.clearFocus(); vm.reload() }),
            )

            FilterRow(
                openNow = state.openNow,
                onToggleOpenNow = vm::toggleOpenNow,
                options = listOf<Pair<Long?, String>>(null to stringResource(R.string.all)) + state.categories.map { it.id to it.name },
                selected = state.categoryId,
                onSelect = vm::selectCategory,
            )
        }
    }

    val listState = rememberLazyListState()
    val reachedEnd by remember(listState) {
        derivedStateOf {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: return@derivedStateOf false
            last >= info.totalItemsCount - 3
        }
    }
    LaunchedEffect(reachedEnd, state.canLoadMore) { if (reachedEnd && state.canLoadMore) vm.loadMore() }

    Column(Modifier.fillMaxSize().background(c.page)) {
        if (!compact) header()
        PullToRefreshBox(isRefreshing = state.refreshing, onRefresh = vm::refresh, modifier = Modifier.fillMaxSize()) {
            // One list for every state, so pull-to-refresh works on an empty or failed result too.
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (compact) item(key = "header") { header() }
                when {
                    state.loading -> item(key = "loading") { SkeletonRows(modifier = Modifier.padding(horizontal = 16.dp)) }
                    state.error != null && state.firms.isEmpty() -> item(key = "error") { MessageBox(state.error!!, onRetry = vm::reload) }
                    state.firms.isEmpty() -> item(key = "empty") { EmptyResults() }
                    else -> {
                        item(key = "count") {
                            val count = arabicNumber(state.total.toLong())
                            Text(
                                if (state.openNow) stringResource(R.string.explore_count_open, count) else stringResource(R.string.explore_count, count),
                                color = c.muted,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(horizontal = 18.dp),
                            )
                        }
                        items(state.firms, key = { it.id }) { firm ->
                            DiscoverFirmCard(firm, onClick = { onFirmClick(firm) }, modifier = Modifier.padding(horizontal = 16.dp))
                            FirmCard(
                                firm = firm,
                                isFavorite = firm.id in favoriteIds,
                                onToggleFavorite = { container.favorites.toggle(firm) },
                                onClick = { onFirmClick(firm) },
                                onCall = { phone ->
                                    container.analytics.log(AnalyticsEvent.ContactFirm(firm, AnalyticsEvent.ContactChannel.Call))
                                    context.openDialer(phone)
                                },
                                onWhatsApp = { number ->
                                    container.analytics.log(AnalyticsEvent.ContactFirm(firm, AnalyticsEvent.ContactChannel.WhatsApp))
                                    context.openWhatsApp(number)
                                },
                                onMap = {
                                    val lat = firm.latitude
                                    val lng = firm.longitude
                                    if (lat != null && lng != null) {
                                        container.analytics.log(AnalyticsEvent.ContactFirm(firm, AnalyticsEvent.ContactChannel.Map))
                                        context.openMap(lat, lng, firm.name)
                                    }
                                },
                            )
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
            }
        }
    }
}

/** Below this window height the Explore header scrolls with the list. */
private val COMPACT_HEIGHT = 480.dp

/** "Open now" first, then "all" and the categories; one of those is always selected. */
@Composable
private fun FilterRow(
    openNow: Boolean,
    onToggleOpenNow: () -> Unit,
    options: List<Pair<Long?, String>>,
    selected: Long?,
    onSelect: (Long?) -> Unit,
) {
    val c = Aghour.colors
    val listState = rememberLazyListState()
    // Bring a category picked on Home into view; index + 1 for the "open now" chip.
    val selectedIndex = options.indexOfFirst { it.first == selected } + 1
    LaunchedEffect(selectedIndex, options.size) {
        val info = listState.layoutInfo
        val visible = info.visibleItemsInfo.firstOrNull { it.index == selectedIndex }
        val fullyVisible = visible != null && visible.offset >= info.viewportStartOffset && visible.offset + visible.size <= info.viewportEndOffset
        if (selectedIndex > 0 && !fullyVisible) listState.animateScrollToItem((selectedIndex - 1).coerceAtLeast(0))
    }
    LazyRow(
        state = listState,
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "open") {
            FilterChip(stringResource(R.string.explore_open_now), openNow, onToggleOpenNow) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(if (openNow) c.onPrimary else c.ok))
                Spacer(Modifier.width(6.dp))
            }
        }
        items(options, key = { it.first ?: -1L }) { (id, label) ->
            FilterChip(label, id == selected, onClick = { onSelect(id) })
        }
    }
}

@Composable
private fun FilterChip(label: String, selected: Boolean, onClick: () -> Unit, leading: @Composable RowScope.() -> Unit = {}) {
    val c = Aghour.colors
    val shape = RoundedCornerShape(50)
    Box(
        Modifier
            .minimumInteractiveComponentSize()
            .clip(shape)
            .clickable(role = Role.Tab, onClick = onClick)
            .semantics { this.selected = selected },
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier
                .heightIn(min = 38.dp)
                .background(if (selected) c.primary else c.surface, shape)
                .border(1.dp, if (selected) c.primary else c.line, shape)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            leading()
            Text(
                label,
                color = if (selected) c.onPrimary else c.ink,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun EmptyResults() {
    Text(
        stringResource(R.string.explore_empty),
        color = Aghour.colors.muted,
        style = MaterialTheme.typography.bodyLarge,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 40.dp),
    )
}

/** A firm with its open / closed line and call, WhatsApp and directions; each button only when it can work. */
@Composable
private fun DiscoverFirmCard(firm: FirmDto, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val c = Aghour.colors
    val green = accent(AccentTone.Green)
    val phone = firm.phone?.takeIf { it.isNotBlank() }
    val whatsapp = firm.whatsapp?.takeIf { it.isNotBlank() }
    val lat = firm.latitude
    val lng = firm.longitude
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(c.surface)
            .border(1.dp, c.line, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            CategoryTile(categoryIconUrl(firm.category.iconUrl), firm.category.icon, size = 48.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    firm.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = c.ink,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.asHeading(),
                )
                Text(
                    categoryLine(firm.category.name, firm.address),
                    style = MaterialTheme.typography.bodySmall,
                    color = c.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                FirmStatusLine(firm)
            }
        }
        if (phone != null || whatsapp != null || (lat != null && lng != null)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (phone != null) {
                    CardButton(stringResource(R.string.call), c.primary, c.onPrimary, null) { context.openDialer(phone) }
                }
                if (whatsapp != null) {
                    CardButton(stringResource(R.string.whatsapp), green.bg, green.fg, BorderStroke(1.dp, green.line)) { context.openWhatsApp(whatsapp) }
                }
                if (lat != null && lng != null) {
                    CardButton(stringResource(R.string.directions), Color.Transparent, c.ink, BorderStroke(1.dp, c.line)) { context.openDirections(lat, lng) }
                }
            }
        }
    }
}

@Composable
private fun RowScope.CardButton(text: String, container: Color, content: Color, border: BorderStroke?, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
        shape = RoundedCornerShape(12.dp),
        border = border,
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
        colors = ButtonDefaults.buttonColors(containerColor = container, contentColor = content),
    ) {
        Text(text, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
