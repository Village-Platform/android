package com.aghourservices.ui.realestate

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.aghourservices.R
import com.aghourservices.data.remote.ApiResult
import com.aghourservices.data.remote.ListingCategoryDto
import com.aghourservices.data.remote.WantedDeal
import com.aghourservices.data.repository.AreaUnit
import com.aghourservices.data.repository.MarketplaceRepository
import com.aghourservices.data.repository.RealEstateRepository
import com.aghourservices.data.repository.WantedDraft
import com.aghourservices.ui.components.GoldButton
import com.aghourservices.ui.components.MessageBox
import com.aghourservices.ui.components.ScreenTitle
import com.aghourservices.ui.components.SkeletonRows
import com.aghourservices.ui.components.appContainer
import com.aghourservices.ui.components.arabicNumber
import com.aghourservices.ui.market.FURNISHING
import com.aghourservices.ui.market.NumberField
import com.aghourservices.ui.market.furnishingLabel
import com.aghourservices.ui.market.parseDecimal
import com.aghourservices.ui.market.parsePrice
import com.aghourservices.ui.theme.Aghour
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TITLE_MAX = 80
private const val DETAILS_MAX = 1000

data class WantedFormUiState(
    val loading: Boolean = true,
    val loadError: String? = null,
    val subTypes: List<ListingCategoryDto> = emptyList(),
    val categoryId: Long? = null,
    val deal: WantedDeal = WantedDeal.RENT,
    val title: String = "",
    val details: String = "",
    val budget: String = "",
    val areaMin: String = "",
    val areaMax: String = "",
    val areaUnit: AreaUnit = AreaUnit.M2,
    val rooms: Int? = null,
    val furnishing: String? = null,
    val sending: Boolean = false,
    val error: String? = null,
    val fieldErrors: Map<String, String> = emptyMap(),
    val sent: Boolean = false,
) {
    val subTypeKey: String? get() = subTypes.firstOrNull { it.id == categoryId }?.key
    val isHome: Boolean get() = subTypeKey == "flat" || subTypeKey == "house"
    val isComplete: Boolean get() = categoryId != null && title.trim().length in 5..TITLE_MAX
}

class WantedFormViewModel(private val market: MarketplaceRepository, private val realEstate: RealEstateRepository) : ViewModel() {
    private val _state = MutableStateFlow(WantedFormUiState())
    val state: StateFlow<WantedFormUiState> = _state.asStateFlow()

    init { load() }

    fun load() {
        _state.update { it.copy(loading = true, loadError = null) }
        viewModelScope.launch {
            when (val r = market.categories()) {
                is ApiResult.Success -> _state.update { s ->
                    s.copy(loading = false, subTypes = r.data.firstOrNull { it.isRealEstate }?.subTypes.orEmpty())
                }
                is ApiResult.Failure -> _state.update { it.copy(loading = false, loadError = r.message) }
            }
        }
    }

    fun edit(transform: WantedFormUiState.() -> WantedFormUiState) =
        _state.update { it.transform().copy(error = null, fieldErrors = emptyMap()) }

    fun submit() {
        val s = _state.value
        if (s.sending || !s.isComplete) return
        _state.update { it.copy(sending = true) }
        val attributes = buildMap {
            if (s.isHome) {
                s.rooms?.let { put("rooms", it.toString()) }
                s.furnishing?.let { put("furnishing", it) }
            }
        }
        val draft = WantedDraft(
            categoryId = s.categoryId!!,
            deal = s.deal,
            title = s.title,
            details = s.details,
            budgetMax = parsePrice(s.budget)?.toLong(),
            areaMin = parseDecimal(s.areaMin),
            areaMax = parseDecimal(s.areaMax),
            areaUnit = s.areaUnit,
            attributes = attributes,
        )
        viewModelScope.launch {
            when (val r = realEstate.createWanted(draft)) {
                is ApiResult.Success -> _state.update { it.copy(sending = false, sent = true) }
                is ApiResult.Failure -> _state.update {
                    it.copy(sending = false, fieldErrors = r.fieldErrors, error = r.message)
                }
            }
        }
    }
}

/** Write a request: what the resident is looking for. Goes to review before anyone sees it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WantedFormScreen(onBack: () -> Unit, onSent: () -> Unit) {
    val container = appContainer()
    val vm: WantedFormViewModel = viewModel { WantedFormViewModel(container.marketplace, container.realEstate) }
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val c = Aghour.colors
    val sentText = stringResource(R.string.wanted_sent)
    LaunchedEffect(state.sent) {
        if (state.sent) { Toast.makeText(context, sentText, Toast.LENGTH_LONG).show(); onSent() }
    }

    Column(Modifier.fillMaxSize().background(c.page).imePadding()) {
        ScreenTitle(stringResource(R.string.wanted_write), onBack = onBack)
        when {
            state.loading -> SkeletonRows(4, Modifier.padding(16.dp))
            state.loadError != null -> MessageBox(state.loadError!!, onRetry = vm::load)
            else -> {
                Column(
                    Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    Section(stringResource(R.string.wanted_form_type)) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            state.subTypes.forEach { type ->
                                Choice(type.name, state.categoryId == type.id) { vm.edit { copy(categoryId = type.id) } }
                            }
                        }
                        FieldError(state.fieldErrors["category"])
                    }
                    Section(stringResource(R.string.wanted_form_deal)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            WantedDeal.entries.forEach { deal ->
                                Choice(stringResource(if (deal == WantedDeal.BUY) R.string.wanted_buy else R.string.wanted_rent), state.deal == deal) {
                                    vm.edit { copy(deal = deal) }
                                }
                            }
                        }
                    }
                    Section(stringResource(R.string.wanted_form_title)) {
                        TextInput(state.title, stringResource(R.string.wanted_form_title_hint)) { v -> vm.edit { copy(title = v.take(TITLE_MAX)) } }
                        FieldError(state.fieldErrors["title"])
                    }
                    Section(stringResource(R.string.wanted_form_details)) {
                        TextInput(state.details, stringResource(R.string.wanted_form_details_hint), multiline = true) { v -> vm.edit { copy(details = v.take(DETAILS_MAX)) } }
                    }
                    Section(stringResource(if (state.deal == WantedDeal.RENT) R.string.wanted_form_budget_rent else R.string.wanted_form_budget)) {
                        NumberField(state.budget, stringResource(R.string.wanted_form_optional), stringResource(R.string.listing_form_pound), { v -> vm.edit { copy(budget = v) } }, Modifier.fillMaxWidth())
                        FieldError(state.fieldErrors["budget_max"])
                    }
                    Section(stringResource(R.string.real_estate_area)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AreaUnit.entries.forEach { unit ->
                                Choice(stringResource(if (unit == AreaUnit.QIRAT) R.string.real_estate_unit_qirat else R.string.real_estate_unit_m2), state.areaUnit == unit) {
                                    vm.edit { copy(areaUnit = unit) }
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            NumberField(state.areaMin, stringResource(R.string.real_estate_from), null, { v -> vm.edit { copy(areaMin = v) } }, Modifier.weight(1f), decimal = true)
                            NumberField(state.areaMax, stringResource(R.string.real_estate_to), null, { v -> vm.edit { copy(areaMax = v) } }, Modifier.weight(1f), decimal = true)
                        }
                        FieldError(state.fieldErrors["area_min_m2"] ?: state.fieldErrors["area_max_m2"])
                    }
                    if (state.isHome) {
                        Section(stringResource(R.string.real_estate_rooms)) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                (1..5).forEach { n ->
                                    Choice(arabicNumber(n.toLong()), state.rooms == n) { vm.edit { copy(rooms = if (rooms == n) null else n) } }
                                }
                            }
                        }
                        Section(stringResource(R.string.real_estate_furnishing)) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                FURNISHING.forEach { key ->
                                    Choice(furnishingLabel(key), state.furnishing == key) { vm.edit { copy(furnishing = if (furnishing == key) null else key) } }
                                }
                            }
                        }
                    }
                    if (state.error != null) Text(state.error!!, color = c.bad, fontSize = 14.sp)
                    Text(stringResource(R.string.wanted_form_review_note), color = c.muted, fontSize = 13.sp, lineHeight = 21.sp)
                }
                Box(Modifier.navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp)) {
                    GoldButton(
                        stringResource(if (state.isComplete) R.string.wanted_form_send else R.string.listing_form_incomplete),
                        onClick = vm::submit,
                        enabled = state.isComplete,
                        loading = state.sending,
                    )
                }
            }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, color = Aghour.colors.ink, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        content()
    }
}

@Composable
private fun FieldError(text: String?) {
    if (!text.isNullOrBlank()) Text(text, color = Aghour.colors.bad, fontSize = 13.sp)
}

@Composable
private fun Choice(label: String, selected: Boolean, onClick: () -> Unit) {
    val c = Aghour.colors
    val shape = RoundedCornerShape(50)
    Text(
        label,
        color = if (selected) c.onPrimary else c.ink,
        fontSize = 14.sp,
        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(shape)
            .background(if (selected) c.primary else c.surface)
            .border(1.dp, if (selected) c.primary else c.line, shape)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    )
}

@Composable
private fun TextInput(value: String, hint: String, multiline: Boolean = false, onChange: (String) -> Unit) {
    val c = Aghour.colors
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth(),
        placeholder = { Text(hint, color = c.muted) },
        singleLine = !multiline,
        minLines = if (multiline) 3 else 1,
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
