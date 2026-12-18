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
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.HomeWork
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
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
import android.widget.Toast
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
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
import com.aghourservices.ui.components.SearchField

/** Space under the grid so the last cards scroll clear of the "sell something" button. */
/** Room under the last row of the grid. */
private val FabClearance = 24.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MarketScreen(
    onListingClick: (ListingDto) -> Unit,
    onMyListings: () -> Unit,
    onFavorites: () -> Unit,
    onWanted: () -> Unit,
    onLogin: () -> Unit,
) {
    val container = appContainer()
    val vm: MarketViewModel = viewModel { MarketViewModel(container.marketplace, container.realEstate) }
    val state by vm.state.collectAsStateWithLifecycle()
    val user by container.auth.currentUser.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var filtersOpen by rememberSaveable { mutableStateOf(false) }
    val savedPrefix = stringResource(R.string.real_estate_search_saved)
    val loginToSave = stringResource(R.string.real_estate_login_to_notify)
    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        Toast.makeText(context, if (state.searchSaved) "$savedPrefix: $message" else message, Toast.LENGTH_LONG).show()
        vm.messageShown()
    }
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
                SearchField(
                    value = state.query,
                    onValueChange = vm::onQueryChange,
                    hint = stringResource(R.string.market_search_hint),
                    onSearch = { focus.clearFocus(); vm.reload() },
                )
            }
            // Real estate goes right after "all", with its own icon: it is a section, not one more category.
            val roots = state.categories.sortedByDescending { it.isRealEstate }
            FilterChipsRow(
                options = listOf<Pair<Long?, String>>(null to stringResource(R.string.all)) + roots.map { it.id to it.name },
                selected = state.selectedRoot,
                onSelect = vm::selectCategory,
                icons = state.realEstate?.let { mapOf<Long?, androidx.compose.ui.graphics.vector.ImageVector?>(it.id to Icons.Outlined.HomeWork) }.orEmpty(),
                minTouchTarget = true,
            )
            val section = state.realEstate
            val header: (@Composable () -> Unit)? = if (state.inRealEstate && section != null) {
                { RealEstateBar(
                    section = section,
                    state = state,
                    onSelectCategory = vm::selectCategory,
                    onDeal = vm::setDeal,
                    onOpenFilters = { filtersOpen = true },
                    onSaveSearch = {
                        if (user == null) {
                            Toast.makeText(context, loginToSave, Toast.LENGTH_SHORT).show()
                            onLogin()
                        } else vm.saveSearch()
                    },
                    onWanted = onWanted,
                ) }
            } else null
            if (section != null && filtersOpen) {
                run {
                    RealEstateFiltersSheet(
                        filters = state.extra,
                        subTypeKey = section.subTypes.firstOrNull { it.id == state.categoryId }?.key,
                        onApply = { picked -> filtersOpen = false; vm.setExtra { picked } },
                        onDismiss = { filtersOpen = false },
                    )
                }
            }

            PullToRefreshBox(
                isRefreshing = state.refreshing,
                onRefresh = vm::refresh,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) {
                // The real estate bar scrolls with the cards, so the grid keeps the screen.
                val withHeader: @Composable (@Composable () -> Unit) -> Unit = { body ->
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                        header?.invoke()
                        body()
                    }
                }
                when {
                    state.loading -> withHeader { ListingGridSkeleton(modifier = Modifier.padding(16.dp)) }
                    state.error != null && state.listings.isEmpty() -> withHeader { MessageBox(state.error!!, onRetry = vm::reload) }
                    state.listings.isEmpty() -> withHeader {
                        MessageBox(stringResource(if (header != null) R.string.real_estate_empty else R.string.market_empty))
                    }
                    else -> ListingGrid(state, onListingClick, onLoadMore = vm::loadMore, header = header)
                }
            }
        }
    }
}

@Composable
private fun ListingGrid(state: MarketUiState, onListingClick: (ListingDto) -> Unit, onLoadMore: () -> Unit, header: (@Composable () -> Unit)? = null) {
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
        if (header != null) item(key = "real-estate", span = { GridItemSpan(maxLineSpan) }) { CompositionLocalProvider(LocalBarInset provides 0.dp) { header() } }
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

/** The bag in the header: the user's own listings. A round icon button, like the bell on Home. */
@Composable
private fun MyListingsButton(onClick: () -> Unit) {
    val c = Aghour.colors
    val shape = CircleShape
    Box(
        Modifier
            .minimumInteractiveComponentSize()
            .size(42.dp)
            .clip(shape)
            .background(c.surface)
            .border(1.dp, c.line, shape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Outlined.ShoppingBag, contentDescription = stringResource(R.string.market_my_listings), tint = c.ink, modifier = Modifier.size(22.dp))
    }
}
