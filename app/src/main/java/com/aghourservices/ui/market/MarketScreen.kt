package com.aghourservices.ui.market

import androidx.compose.foundation.background
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.aghourservices.R
import com.aghourservices.data.analytics.AnalyticsEvent
import com.aghourservices.data.remote.ListingDto
import com.aghourservices.ui.components.FilterChipsRow
import com.aghourservices.ui.components.ListingCard
import com.aghourservices.ui.components.ListingGridSkeleton
import com.aghourservices.ui.components.MessageBox
import com.aghourservices.ui.components.StatusBarIcons
import com.aghourservices.ui.components.appContainer
import com.aghourservices.ui.components.arabicNumber
import com.aghourservices.ui.components.asHeading
import com.aghourservices.ui.theme.Aghour

/** Space under the grid so the last cards scroll clear of the "sell something" button. */
private val FabClearance = 132.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MarketScreen(
    onListingClick: (ListingDto) -> Unit,
    onMyListings: () -> Unit,
    onFavorites: () -> Unit,
    onSell: () -> Unit,
) {
    val container = appContainer()
    val vm: MarketViewModel = viewModel { MarketViewModel(container.marketplace) }
    val state by vm.state.collectAsStateWithLifecycle()
    val focus = LocalFocusManager.current
    val c = Aghour.colors
    StatusBarIcons()
    // Each time the tab comes on screen (switching back to it re-enters the composition).
    LaunchedEffect(Unit) { container.analytics.log(AnalyticsEvent.MarketOpened) }

    Box(Modifier.fillMaxSize().background(c.page)) {
        Column(Modifier.fillMaxSize()) {
            Column(
                Modifier.statusBarsPadding().padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            stringResource(R.string.market_title),
                            color = c.ink,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.asHeading(),
                        )
                        Text(stringResource(R.string.market_subtitle), color = c.muted, fontSize = 13.sp)
                    }
                    MarketMenu(onFavorites)
                    Spacer(Modifier.width(8.dp))
                    MyListingsButton(onMyListings)
                }
                OutlinedTextField(
                    value = state.query,
                    onValueChange = vm::onQueryChange,
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text(stringResource(R.string.market_search_hint), color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis) },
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
            }
            FilterChipsRow(
                options = listOf<Pair<Long?, String>>(null to stringResource(R.string.all)) + state.categories.map { it.id to it.name },
                selected = state.categoryId,
                onSelect = vm::selectCategory,
                minTouchTarget = true,
            )

            PullToRefreshBox(
                isRefreshing = state.refreshing,
                onRefresh = vm::refresh,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) {
                when {
                    state.loading -> ListingGridSkeleton(modifier = Modifier.padding(16.dp))
                    state.error != null && state.listings.isEmpty() -> MessageBox(state.error!!, onRetry = vm::reload)
                    state.listings.isEmpty() -> MessageBox(stringResource(R.string.market_empty))
                    else -> ListingGrid(state, onListingClick, onLoadMore = vm::loadMore)
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = onSell,
            text = { Text(stringResource(R.string.market_sell_something), fontWeight = FontWeight.ExtraBold, fontSize = 16.sp) },
            icon = { Icon(Icons.Filled.Add, contentDescription = null) },
            containerColor = c.primary,
            contentColor = c.onPrimary,
            shape = RoundedCornerShape(26.dp),
            // Lifted clear of the bottom bar's raised + button, which rises above the bar.
            modifier = Modifier.align(Alignment.BottomEnd).padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 16.dp + RaisedAddButton),
        )
    }
}

/** How far the bottom bar's + button rises above the bar (see MainBottomBar). */
private val RaisedAddButton = 36.dp

@Composable
private fun ListingGrid(state: MarketUiState, onListingClick: (ListingDto) -> Unit, onLoadMore: () -> Unit) {
    val c = Aghour.colors
    val gridState = rememberLazyGridState()
    val reachedEnd by remember(gridState) {
        derivedStateOf {
            val info = gridState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: return@derivedStateOf false
            last >= info.totalItemsCount - 4
        }
    }
    LaunchedEffect(reachedEnd, state.canLoadMore) { if (reachedEnd && state.canLoadMore) onLoadMore() }

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        state = gridState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = FabClearance),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (state.offline) {
            item(key = "offline", span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(c.surface2)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Outlined.CloudOff, contentDescription = null, tint = c.muted, modifier = Modifier.size(20.dp))
                    Text(stringResource(R.string.market_offline), color = c.ink, fontSize = 13.sp)
                }
            }
        }
        item(key = "count", span = { GridItemSpan(maxLineSpan) }) {
            Row(Modifier.padding(horizontal = 2.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.market_count, arabicNumber(state.total.toLong())),
                    color = c.ink,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                Text(stringResource(R.string.market_newest_first), color = c.muted, fontSize = 13.sp)
            }
        }
        items(state.listings, key = { it.id }) { listing ->
            ListingCard(listing, onClick = { onListingClick(listing) })
        }
        if (state.loadingMore) {
            item(key = "more", span = { GridItemSpan(maxLineSpan) }) {
                Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.size(28.dp), color = c.primary)
                }
            }
        }
    }
}

/** The header's overflow: favorites (more entries can join it later). */
@Composable
private fun MarketMenu(onFavorites: () -> Unit) {
    val c = Aghour.colors
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.market_more), tint = c.ink)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, containerColor = c.surface) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.favorites_title), color = c.ink) },
                leadingIcon = { Icon(Icons.Outlined.FavoriteBorder, contentDescription = null, tint = c.brand) },
                onClick = { open = false; onFavorites() },
            )
        }
    }
}

/** The bag in the header: the user's own listings. 48dp so it is easy to hit. */
@Composable
private fun MyListingsButton(onClick: () -> Unit) {
    val c = Aghour.colors
    val shape = RoundedCornerShape(14.dp)
    Box(
        Modifier
            .size(48.dp)
            .clip(shape)
            .background(c.surface)
            .border(1.dp, c.line, shape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Outlined.ShoppingBag, contentDescription = stringResource(R.string.market_my_listings), tint = c.ink, modifier = Modifier.size(22.dp))
    }
}
