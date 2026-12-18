package com.aghourservices.ui.explore

import com.aghourservices.data.repository.FavoriteKind
import com.aghourservices.ui.components.isFavoriteNow
import com.aghourservices.ui.components.rememberEngagementActions
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Restaurant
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.aghourservices.R
import com.aghourservices.data.analytics.AnalyticsEvent
import com.aghourservices.data.remote.FirmDto
import com.aghourservices.ui.components.FirmCard
import com.aghourservices.ui.components.MessageBox
import com.aghourservices.ui.components.ProfileAvatar
import com.aghourservices.ui.components.SkeletonRows
import com.aghourservices.ui.components.StatusBarIcons
import com.aghourservices.ui.components.appContainer
import com.aghourservices.ui.components.arabicNumber
import com.aghourservices.ui.components.arabicPluralResource
import com.aghourservices.ui.components.asHeading
import com.aghourservices.ui.components.openDialer
import com.aghourservices.ui.components.openMap
import com.aghourservices.ui.components.openWhatsApp
import com.aghourservices.ui.components.profileDescription
import com.aghourservices.ui.theme.Aghour
import com.aghourservices.ui.components.SearchField
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.sp
import com.aghourservices.data.remote.CategoryDto
import com.aghourservices.ui.components.CategoryImage
import com.aghourservices.ui.components.GoldButton
import com.aghourservices.ui.components.categoryIconUrl

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExploreScreen(
    onFirmClick: (FirmDto) -> Unit,
    onProfile: () -> Unit,
    onLogin: () -> Unit = onProfile,
    /** Food delivery's pinned tile in the categories; null while the dashboard has it off. */
    onFood: (() -> Unit)? = null,
) {
    val container = appContainer()
    val vm: ExploreViewModel = viewModel { ExploreViewModel(container.catalog, container.exploreRequest, container.admin.changes, container.analytics) }
    val state by vm.state.collectAsStateWithLifecycle()
    val user by container.auth.currentUser.collectAsStateWithLifecycle()
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val searchFocus = remember { FocusRequester() }
    val context = LocalContext.current
    val actions = rememberEngagementActions(onLogin)
    var showFilters by rememberSaveable { mutableStateOf(false) }
    val c = Aghour.colors
    StatusBarIcons()
    if (showFilters) {
        FilterSheet(
            categories = state.categories,
            selected = state.categoryIds,
            onDismiss = { showFilters = false },
            onApply = { ids -> showFilters = false; vm.setCategories(ids) },
        )
    }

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
                    size = 42.dp,
                    description = profileDescription(user?.name),
                    onClick = onProfile,
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    stringResource(R.string.tab_explore),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = c.ink,
                    modifier = Modifier.asHeading(),
                )
            }

            val searchLabel = stringResource(R.string.explore_search_label)
            Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            SearchField(
                value = state.query,
                onValueChange = vm::onQueryChange,
                hint = stringResource(R.string.explore_search_hint),
                label = searchLabel,
                modifier = Modifier.weight(1f).focusRequester(searchFocus),
                onSearch = { focus.clearFocus(); vm.reload() },
            )
            Spacer(Modifier.width(8.dp))
            FilterButton(count = state.categoryIds.size, onClick = { showFilters = true })
            }

            CategoryRow(
                categories = state.categories,
                selected = state.categoryIds,
                onSelect = vm::selectCategory,
                onFood = onFood,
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
                                arabicPluralResource(R.plurals.explore_count, state.total, count),
                                color = c.muted,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(horizontal = 18.dp),
                            )
                        }
                        items(state.firms, key = { it.id }) { firm ->
                            val saved = isFavoriteNow(firm)
                            FirmCard(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                firm = firm,
                                isFavorite = saved,
                                onToggleFavorite = { actions.toggleFavorite(FavoriteKind.Firm, firm.id, saved) },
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

/**
 * «الكل» and every category with its icon (the image from the API, the app mark without one). A chip
 * shows that one category; the filter sheet picks several, and they all show as selected here.
 */
@Composable
private fun CategoryRow(categories: List<CategoryDto>, selected: Set<Long>, onSelect: (Long?) -> Unit, onFood: (() -> Unit)?) {
    val c = Aghour.colors
    val listState = rememberLazyListState()
    // Bring a category picked on Home (or the first picked in the sheet) into view.
    val leading = if (onFood != null) 2 else 1 // «الكل» and the food tile come before the categories
    val selectedIndex = categories.indexOfFirst { it.id in selected }.let { if (it < 0) 0 else it + leading }
    LaunchedEffect(selectedIndex, categories.size) {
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
        item(key = "all") {
            val isSelected = selected.isEmpty()
            // «الكل» leads with a grid icon (design system, filter chips).
            FilterChip(stringResource(R.string.all), isSelected, onClick = { onSelect(null) }) {
                Icon(Icons.Outlined.GridView, contentDescription = null, tint = if (isSelected) c.onPrimary else c.muted, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
            }
        }
        if (onFood != null) item(key = "food") { FoodTile(onFood) }
        items(categories, key = { it.id }) { category ->
            FilterChip(category.name, category.id in selected, onClick = { onSelect(category.id) }) {
                CategoryImage(categoryIconUrl(category.iconUrl), 22.dp, Modifier.clip(RoundedCornerShape(6.dp)))
                Spacer(Modifier.width(6.dp))
            }
        }
    }
}

/**
 * «توصيل أكل» pinned after «الكل»: not a filter but a way into food delivery, so it is drawn as a
 * link (green outline and icon) and never looks selected.
 */
@Composable
private fun FoodTile(onClick: () -> Unit) {
    val c = Aghour.colors
    val shape = RoundedCornerShape(50)
    Row(
        Modifier
            .minimumInteractiveComponentSize()
            .clip(shape)
            .clickable(role = Role.Button, onClick = onClick)
            .border(1.dp, c.primary, shape)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Restaurant, contentDescription = null, tint = c.brand, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(stringResource(R.string.food_title), color = c.brand, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

/** The search field's filter button, with how many filters are on. */
@Composable
private fun FilterButton(count: Int, onClick: () -> Unit) {
    val c = Aghour.colors
    val active = count > 0
    val label = stringResource(R.string.explore_filters)
    Box(
        Modifier
            .size(52.dp)
            .clip(RoundedCornerShape(50))
            .background(if (active) c.primary else c.surface)
            .border(1.dp, if (active) c.primary else c.line, RoundedCornerShape(50))
            .clickable(role = Role.Button, onClickLabel = label, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Outlined.Tune, contentDescription = null, tint = if (active) c.onPrimary else c.ink, modifier = Modifier.size(22.dp))
        if (active) {
            Box(
                Modifier.align(Alignment.TopEnd).padding(4.dp).size(18.dp).clip(CircleShape).background(c.gold),
                contentAlignment = Alignment.Center,
            ) {
                Text(arabicNumber(count.toLong()), color = c.onGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/**
 * Filters for the firm list: any number of categories (`f[category_id_in][]`). Applied together with
 * «عرض النتايج»; «مسح» clears them. New filters join this sheet as the API allows them.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FilterSheet(categories: List<CategoryDto>, selected: Set<Long>, onDismiss: () -> Unit, onApply: (Set<Long>) -> Unit) {
    val c = Aghour.colors
    var picked by rememberSaveable { mutableStateOf(selected.toList()) }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = c.surface, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).navigationBarsPadding()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.explore_filters),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = c.ink,
                    modifier = Modifier.weight(1f).asHeading(),
                )
                TextButton(onClick = { picked = emptyList() }, enabled = picked.isNotEmpty()) {
                    Text(stringResource(R.string.explore_filters_clear), color = if (picked.isNotEmpty()) c.brand else c.muted, fontWeight = FontWeight.Bold)
                }
            }
            Text(stringResource(R.string.explore_filter_categories), style = MaterialTheme.typography.titleSmall, color = c.muted, modifier = Modifier.padding(top = 4.dp, bottom = 6.dp))
            LazyColumn(Modifier.weight(1f, fill = false).heightIn(max = 420.dp)) {
                items(categories, key = { it.id }) { category ->
                    val checked = category.id in picked
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .toggleable(checked, role = Role.Checkbox) { on -> picked = if (on) picked + category.id else picked - category.id }
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CategoryImage(categoryIconUrl(category.iconUrl), 32.dp, Modifier.clip(RoundedCornerShape(8.dp)))
                        Spacer(Modifier.width(12.dp))
                        Text(category.name, style = MaterialTheme.typography.bodyLarge, color = c.ink, modifier = Modifier.weight(1f))
                        Checkbox(
                            checked = checked,
                            onCheckedChange = null,
                            colors = CheckboxDefaults.colors(checkedColor = c.primary, uncheckedColor = c.muted, checkmarkColor = c.onPrimary),
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            GoldButton(stringResource(R.string.explore_filters_apply), onClick = { onApply(picked.toSet()) })
            Spacer(Modifier.height(16.dp))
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
                // Design system chip: pill, 14 x 8, primary when selected, surface2 when idle.
                .background(if (selected) c.primary else c.surface2, shape)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            leading()
            Text(
                label,
                color = if (selected) c.onPrimary else c.muted,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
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
