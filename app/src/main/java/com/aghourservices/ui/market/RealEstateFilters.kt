package com.aghourservices.ui.market

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import com.aghourservices.ui.components.Chevron
import androidx.compose.material.icons.outlined.NotificationAdd
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aghourservices.R
import com.aghourservices.data.remote.AdvertiserType
import com.aghourservices.data.remote.DealType
import com.aghourservices.data.remote.ListingCategoryDto
import com.aghourservices.data.repository.AreaUnit
import com.aghourservices.data.repository.ListingFilters
import com.aghourservices.ui.components.FilterChipsRow
import com.aghourservices.ui.components.GoldButton
import com.aghourservices.ui.components.arabicNumber
import com.aghourservices.ui.components.dealLabel
import com.aghourservices.ui.theme.Aghour

/** The bar's side padding: 16dp on its own, 0 inside the grid, which pads its items already. */
val LocalBarInset = androidx.compose.runtime.staticCompositionLocalOf { 16.dp }

/** Sub-types whose listings have rooms and furnishing. */

/** Furnishing values, as the server's options for flats and houses. */
val FURNISHING = listOf("empty", "furnished", "super_lux", "semi_finished")

@Composable
fun furnishingLabel(key: String): String = stringResource(
    when (key) {
        "empty" -> R.string.real_estate_furnishing_empty
        "furnished" -> R.string.real_estate_furnishing_furnished
        "super_lux" -> R.string.real_estate_furnishing_super_lux
        else -> R.string.real_estate_furnishing_semi_finished
    },
)

@Composable
fun advertiserLabel(type: AdvertiserType): String =
    stringResource(if (type == AdvertiserType.BROKER) R.string.real_estate_broker else R.string.real_estate_owner)

/**
 * Under the category chips while real estate (or one of its sub-types) is picked: the sub-types;
 * the deal, the filter sheet and save-search on one line; and the way to wanted requests and alerts.
 */
@Composable
fun RealEstateBar(
    section: ListingCategoryDto,
    state: MarketUiState,
    onSelectCategory: (Long?) -> Unit,
    onDeal: (DealType?) -> Unit,
    onOpenFilters: () -> Unit,
    onSaveSearch: () -> Unit,
    onWanted: () -> Unit,
) {
    val c = Aghour.colors
    val inset = LocalBarInset.current
    Column(Modifier.padding(top = 10.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        FilterChipsRow(
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = inset),
            options = listOf(section.id to stringResource(R.string.real_estate_all_types)) + section.subTypes.map { it.id to it.name },
            selected = state.categoryId ?: section.id,
            onSelect = onSelectCategory,
        )
        Row(
            Modifier.fillMaxWidth().padding(horizontal = inset),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DealSwitch(state.extra.dealType, onDeal, Modifier.weight(1f))
            SquareButton(
                onClick = onOpenFilters,
                description = stringResource(R.string.real_estate_filters),
                highlighted = state.extraCount > 0,
                badge = state.extraCount.takeIf { it > 0 },
            ) { Icon(Icons.Outlined.Tune, contentDescription = null, tint = if (state.extraCount > 0) c.brand else c.ink, modifier = Modifier.size(20.dp)) }
            SquareButton(onClick = onSaveSearch, description = stringResource(R.string.real_estate_notify_me), enabled = !state.savingSearch) {
                if (state.savingSearch) CircularProgressIndicator(Modifier.size(18.dp), color = c.primary, strokeWidth = 2.dp)
                else Icon(Icons.Outlined.NotificationAdd, contentDescription = null, tint = c.brand, modifier = Modifier.size(20.dp))
            }
        }
        WantedBanner(onWanted, Modifier.padding(horizontal = inset))
    }
}

/** All / sale / rent as one segmented control. */
@Composable
private fun DealSwitch(selected: DealType?, onSelect: (DealType?) -> Unit, modifier: Modifier = Modifier) {
    val c = Aghour.colors
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier.height(44.dp).clip(shape).background(c.surface).border(1.dp, c.line, shape).padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        val options = listOf<Pair<DealType?, String>>(
            null to stringResource(R.string.all),
            DealType.SALE to stringResource(R.string.real_estate_sale_short),
            DealType.RENT to stringResource(R.string.real_estate_rent_short),
        )
        options.forEach { (deal, label) ->
            val on = deal == selected
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (on) c.primary else Color.Transparent)
                    .clickable(role = Role.RadioButton) { onSelect(deal) },
                contentAlignment = Alignment.Center,
            ) {
                Text(label, color = if (on) c.onPrimary else c.ink, fontSize = 14.sp, fontWeight = if (on) FontWeight.ExtraBold else FontWeight.Medium, maxLines = 1)
            }
        }
    }
}

/** A 44dp square button beside the deal switch, with an optional count in its corner. */
@Composable
private fun SquareButton(
    onClick: () -> Unit,
    description: String,
    highlighted: Boolean = false,
    enabled: Boolean = true,
    badge: Int? = null,
    content: @Composable () -> Unit,
) {
    val c = Aghour.colors
    val shape = RoundedCornerShape(12.dp)
    Box {
        Box(
            Modifier
                .size(44.dp)
                .clip(shape)
                .background(if (highlighted) c.primary.copy(alpha = 0.14f) else c.surface)
                .border(1.dp, if (highlighted) c.primary else c.line, shape)
                .clickable(role = Role.Button, enabled = enabled, onClick = onClick)
                .semantics { contentDescription = description },
            contentAlignment = Alignment.Center,
        ) { content() }
        if (badge != null) {
            Text(
                arabicNumber(badge.toLong()),
                color = c.onPrimary,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 4.dp, y = (-4).dp)
                    .size(18.dp)
                    .background(c.primary, CircleShape)
                    .wrapContentSize(),
            )
        }
    }
}

/** A slim row into wanted requests and alerts, in the "waiting for you" gold. */
@Composable
private fun WantedBanner(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = Aghour.colors
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(c.highlight)
            .border(1.dp, c.gold.copy(alpha = 0.35f), shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(Icons.Outlined.Campaign, contentDescription = null, tint = c.goldInk, modifier = Modifier.size(22.dp))
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.wanted_hub_title), color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
            Text(stringResource(R.string.real_estate_wanted_banner), color = c.muted, fontSize = 12.sp, maxLines = 1)
        }
        Chevron()
    }
}

@Composable
private fun ToggleChip(text: String, selected: Boolean, onClick: () -> Unit) {
    val c = Aghour.colors
    val shape = RoundedCornerShape(50)
    Text(
        text,
        color = if (selected) c.brand else c.ink,
        fontSize = 13.sp,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        maxLines = 1,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(shape)
            .background(if (selected) c.primary.copy(alpha = 0.14f) else c.surface)
            .border(1.dp, if (selected) c.primary else c.line, shape)
            .clickable(role = Role.Checkbox, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    )
}

/** Price, area, rooms, furnishing and advertiser; applied together with "show results". */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RealEstateFiltersSheet(
    filters: ListingFilters,
    subTypeKey: String?,
    onApply: (ListingFilters) -> Unit,
    onDismiss: () -> Unit,
) {
    val c = Aghour.colors
    var draft by remember { mutableStateOf(filters) }
    // The area as typed: a number cannot hold "2." while the user is still typing "2.5".
    var minArea by remember { mutableStateOf(filters.minArea?.let(::plainNumber).orEmpty()) }
    var maxArea by remember { mutableStateOf(filters.maxArea?.let(::plainNumber).orEmpty()) }
    val homes = subTypeKey == null || subTypeKey in ListingFilters.HOME_SUB_TYPES
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = c.page) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.real_estate_filters), color = c.ink, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
                TextButton(onClick = {
                    draft = draft.withoutSheetFilters()
                    minArea = ""
                    maxArea = ""
                }) { Text(stringResource(R.string.real_estate_clear), color = c.bad) }
            }

            SheetSection(stringResource(R.string.real_estate_total_price)) {
                RangeFields(
                    min = draft.minPrice?.toString().orEmpty(),
                    max = draft.maxPrice?.toString().orEmpty(),
                    suffix = stringResource(R.string.listing_form_pound),
                    onMin = { draft = draft.copy(minPrice = parsePrice(it)) },
                    onMax = { draft = draft.copy(maxPrice = parsePrice(it)) },
                )
            }

            SheetSection(stringResource(R.string.real_estate_area)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AreaUnit.entries.forEach { unit ->
                        ToggleChip(stringResource(if (unit == AreaUnit.QIRAT) R.string.real_estate_unit_qirat else R.string.real_estate_unit_m2), draft.areaUnit == unit) {
                            draft = draft.copy(areaUnit = unit)
                        }
                    }
                }
                RangeFields(
                    min = minArea,
                    max = maxArea,
                    suffix = stringResource(if (draft.areaUnit == AreaUnit.QIRAT) R.string.real_estate_unit_qirat else R.string.real_estate_unit_m2),
                    onMin = { minArea = it; draft = draft.copy(minArea = parseDecimal(it)) },
                    onMax = { maxArea = it; draft = draft.copy(maxArea = parseDecimal(it)) },
                    decimal = true,
                )
            }

            if (homes) {
                SheetSection(stringResource(R.string.real_estate_rooms)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        (1..5).forEach { n ->
                            ToggleChip(arabicNumber(n.toLong()), n in draft.rooms) {
                                draft = draft.copy(rooms = if (n in draft.rooms) draft.rooms - n else draft.rooms + n)
                            }
                        }
                    }
                }
                SheetSection(stringResource(R.string.real_estate_furnishing)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FURNISHING.forEach { key ->
                            ToggleChip(furnishingLabel(key), key in draft.furnishing) {
                                draft = draft.copy(furnishing = if (key in draft.furnishing) draft.furnishing - key else draft.furnishing + key)
                            }
                        }
                    }
                }
            }

            if (subTypeKey == null || subTypeKey == ListingFilters.FARM_LAND) {
                OptionSection(stringResource(R.string.real_estate_irrigation), IRRIGATION, draft.irrigation) { draft = draft.copy(irrigation = it) }
            }
            if (subTypeKey == null || subTypeKey == ListingFilters.BUILDING_PLOT) {
                OptionSection(stringResource(R.string.real_estate_inside_kordon), INSIDE_KORDON, draft.insideKordon) { draft = draft.copy(insideKordon = it) }
            }

            SheetSection(stringResource(R.string.real_estate_advertiser)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ToggleChip(stringResource(R.string.all), draft.advertiserType == null) { draft = draft.copy(advertiserType = null) }
                    AdvertiserType.entries.forEach { type ->
                        ToggleChip(advertiserLabel(type), draft.advertiserType == type) { draft = draft.copy(advertiserType = type) }
                    }
                }
            }

            SheetSection(stringResource(R.string.real_estate_inspected)) {
                ToggleChip(stringResource(R.string.real_estate_inspected_only), draft.inspectedOnly) { draft = draft.copy(inspectedOnly = !draft.inspectedOnly) }
            }

            GoldButton(stringResource(R.string.real_estate_show_results), onClick = { onApply(draft) })
            Spacer(Modifier.size(8.dp))
        }
    }
}

private val IRRIGATION = listOf("canal" to R.string.real_estate_irrigation_canal, "pump" to R.string.real_estate_irrigation_pump, "artesian" to R.string.real_estate_irrigation_artesian)
private val INSIDE_KORDON = listOf("yes" to R.string.yes, "no" to R.string.no, "unsure" to R.string.real_estate_kordon_unsure)

/** Option chips for a spec filter; any number may be picked. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OptionSection(title: String, options: List<Pair<String, Int>>, picked: Set<String>, onChange: (Set<String>) -> Unit) {
    SheetSection(title) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { (key, label) ->
                ToggleChip(stringResource(label), key in picked) { onChange(if (key in picked) picked - key else picked + key) }
            }
        }
    }
}

@Composable
private fun SheetSection(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, color = Aghour.colors.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        content()
    }
}

@Composable
private fun RangeFields(min: String, max: String, suffix: String, onMin: (String) -> Unit, onMax: (String) -> Unit, decimal: Boolean = false) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        NumberField(min, stringResource(R.string.real_estate_from), suffix, onMin, Modifier.weight(1f), decimal)
        NumberField(max, stringResource(R.string.real_estate_to), suffix, onMax, Modifier.weight(1f), decimal)
    }
}

@Composable
fun NumberField(value: String, placeholder: String, suffix: String?, onChange: (String) -> Unit, modifier: Modifier = Modifier, decimal: Boolean = false) {
    val c = Aghour.colors
    OutlinedTextField(
        value = value,
        onValueChange = { onChange(if (decimal) cleanDecimalInput(it) else cleanPriceInput(it)) },
        modifier = modifier,
        placeholder = { Text(placeholder, color = c.muted) },
        suffix = suffix?.let { { Text(it, color = c.muted) } },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number),
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = c.surface2,
            unfocusedContainerColor = c.surface2,
            focusedTextColor = c.ink,
            unfocusedTextColor = c.ink,
            focusedBorderColor = c.primary,
            unfocusedBorderColor = c.line,
            cursorColor = c.primary,
        ),
    )
}

/** 12.0 -> "12". */
private fun plainNumber(value: Double): String = if (value % 1.0 == 0.0) value.toLong().toString() else value.toString()
