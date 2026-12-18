package com.aghourservices.ui.admin

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.aghourservices.R
import com.aghourservices.data.remote.ApiResult
import com.aghourservices.data.remote.CategoryDto
import com.aghourservices.data.remote.FirmDto
import com.aghourservices.data.repository.AdminRepository
import com.aghourservices.data.repository.CatalogRepository
import com.aghourservices.data.repository.FirmHoursDraft
import com.aghourservices.data.repository.FirmInput
import com.aghourservices.ui.components.AttachmentsDraft
import com.aghourservices.ui.components.AttachmentsEditor
import com.aghourservices.ui.components.FilterChipsRow
import com.aghourservices.ui.components.applyAttachments
import com.aghourservices.ui.components.FormField
import com.aghourservices.ui.components.LocationPicker
import com.aghourservices.ui.components.MutedText
import com.aghourservices.ui.components.SubmissionSentScreen
import com.aghourservices.ui.components.appContainer
import com.aghourservices.ui.components.categoryIconUrl
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class FirmFormUiState(
    val loading: Boolean = true,
    val loadError: String? = null,
    val categories: List<CategoryDto> = emptyList(),
    val categoryId: Long? = null,
    val name: String = "",
    val description: String = "",
    val phone: String = "",
    val whatsapp: String = "",
    val address: String = "",
    val latitude: String = "",
    val longitude: String = "",
    val workingHours: String = "",
    /** Weekly opening hours: the server derives the open / closed label from them. */
    val hours: FirmHoursDraft = FirmHoursDraft(),
    /** The loaded firm's status (edit only): picks the review note. Never sent; moderation is the dashboard's. */
    val status: String = "active",
    /** Images: sent after the firm itself is saved (one request each). */
    val attachments: AttachmentsDraft = AttachmentsDraft(),
    val imageError: Int? = null,
    val nameError: Int? = null,
    val categoryError: Int? = null,
    val coordinatesError: Int? = null,
    val submitting: Boolean = false,
    val error: String? = null,
    /** Set once saved; the screen then closes. */
    val savedId: Long? = null,
    /** The owner's edit sent an approved firm back for review (the server set it to pending). */
    val sentForReview: Boolean = false,
)

/** Create ([firmId] null) or edit the user's own firm. The server decides its status (review). */
class FirmFormViewModel(
    private val catalog: CatalogRepository,
    private val admin: AdminRepository,
    private val firmId: Long?,
) : ViewModel() {
    private val _state = MutableStateFlow(FirmFormUiState())
    val state: StateFlow<FirmFormUiState> = _state.asStateFlow()

    /** The firm on the server: set after a create, so a retry after a failed upload edits it instead. */
    private var savedFirmId: Long? = firmId

    init {
        load()
    }

    fun load() {
        _state.update { it.copy(loading = true, loadError = null) }
        viewModelScope.launch {
            val categories = when (val r = catalog.categories()) {
                is ApiResult.Success -> r.data
                is ApiResult.Failure -> return@launch _state.update { it.copy(loading = false, loadError = r.message) }
            }
            if (firmId == null) {
                _state.update { it.copy(loading = false, categories = categories) }
                return@launch
            }
            when (val r = catalog.firm(firmId)) {
                is ApiResult.Success -> _state.update { it.filledFrom(r.data).copy(loading = false, categories = categories) }
                is ApiResult.Failure -> _state.update { it.copy(loading = false, loadError = r.message) }
            }
        }
    }

    fun update(transform: FirmFormUiState.() -> FirmFormUiState) =
        _state.update { it.transform().copy(error = null, nameError = null, categoryError = null, coordinatesError = null, imageError = null) }

    fun onImagesUnreadable() = _state.update { it.copy(imageError = R.string.error_image_unreadable) }

    /** "Add another" on the sent screen: an empty form for a new firm. */
    fun startOver() {
        savedFirmId = null
        _state.update { FirmFormUiState(categories = it.categories) }
    }

    fun submit() {
        val s = _state.value
        if (s.submitting) return
        val latitude = s.latitude.trim().toDoubleOrNull()
        val longitude = s.longitude.trim().toDoubleOrNull()
        // Both empty, or both valid numbers.
        val coordinatesOk = (s.latitude.isBlank() && s.longitude.isBlank()) || (latitude != null && longitude != null)
        val nameError = if (s.name.isBlank()) R.string.error_required else null
        val categoryError = if (s.categoryId == null) R.string.error_category_required else null
        val coordinatesError = if (coordinatesOk) null else R.string.error_coordinates
        if (nameError != null || categoryError != null || coordinatesError != null || s.categoryId == null) {
            _state.update { it.copy(nameError = nameError, categoryError = categoryError, coordinatesError = coordinatesError) }
            return
        }
        val input = FirmInput(
            categoryId = s.categoryId,
            name = s.name,
            description = s.description,
            phone = s.phone,
            whatsapp = s.whatsapp,
            address = s.address,
            latitude = latitude,
            longitude = longitude,
            workingHours = s.workingHours,
            hours = s.hours,
        )
        _state.update { it.copy(submitting = true) }
        viewModelScope.launch {
            val id = savedFirmId
            val firm = when (val r = if (id == null) admin.createFirm(input) else admin.updateFirm(id, input)) {
                is ApiResult.Success -> r.data
                is ApiResult.Failure -> return@launch _state.update { it.copy(submitting = false, error = r.message) }
            }
            savedFirmId = firm.id
            // The firm is saved; now its images. An added image may send it back to review.
            val sync = applyAttachments(
                _state.value.attachments,
                remove = { admin.deleteFirmAttachment(firm.id, it) },
                add = { admin.addFirmAttachment(firm.id, it) },
                attachmentsOf = { it.attachments },
            )
            val latest = sync.last ?: firm
            _state.update {
                if (sync.error != null) {
                    it.copy(submitting = false, attachments = sync.draft, error = sync.error)
                } else {
                    it.copy(submitting = false, attachments = sync.draft, savedId = latest.id, sentForReview = latest.status == "pending")
                }
            }
        }
    }
}

private fun FirmFormUiState.filledFrom(firm: FirmDto) = copy(
    categoryId = firm.category.id,
    name = firm.name,
    description = firm.description.orEmpty(),
    phone = firm.phone.orEmpty(),
    whatsapp = firm.whatsapp.orEmpty(),
    address = firm.address.orEmpty(),
    latitude = firm.latitude?.toString().orEmpty(),
    longitude = firm.longitude?.toString().orEmpty(),
    workingHours = firm.workingHours.orEmpty(),
    hours = FirmHoursDraft.from(firm),
    status = firm.status,
    attachments = AttachmentsDraft(existing = firm.attachments),
)

@Composable
fun FirmFormScreen(firmId: Long?, onBack: () -> Unit, onSaved: (Long) -> Unit, onHome: () -> Unit = onBack) {
    val container = appContainer()
    val vm: FirmFormViewModel = viewModel { FirmFormViewModel(container.catalog, container.admin, firmId) }
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val saved = stringResource(R.string.firm_saved)
    val sentForReview = stringResource(R.string.firm_sent_for_review)

    // A new firm that waits for review gets the sent screen, so the user sees what happened.
    // Otherwise (an edit, or an owner who publishes directly) open the firm with a toast.
    val showSent = firmId == null && state.sentForReview
    LaunchedEffect(state.savedId) {
        val id = state.savedId ?: return@LaunchedEffect
        if (showSent) return@LaunchedEffect
        Toast.makeText(context, if (state.sentForReview) sentForReview else saved, Toast.LENGTH_LONG).show()
        onSaved(id)
    }
    val sentId = state.savedId
    if (showSent && sentId != null) {
        val pending = stringResource(R.string.listing_form_done_pending)
        SubmissionSentScreen(
            title = stringResource(R.string.firm_sent_title),
            body = stringResource(R.string.firm_sent_body, pending),
            highlight = pending,
            primaryLabel = stringResource(R.string.firm_sent_view),
            onPrimary = { onSaved(sentId) },
            secondaryLabel = stringResource(R.string.firm_sent_add_another),
            onSecondary = vm::startOver,
            onHome = onHome,
            onClose = onBack,
        )
        return
    }

    AdminFormScaffold(
        title = stringResource(if (firmId == null) R.string.add_firm else R.string.edit_firm),
        onBack = onBack,
        loading = state.loading,
        loadError = state.loadError,
        onRetry = vm::load,
        error = state.error,
        submitting = state.submitting,
        onSave = vm::submit,
    ) {
        FormField(
            label = stringResource(R.string.firm_name),
            value = state.name,
            onChange = { v -> vm.update { copy(name = v) } },
            error = state.nameError,
        )

        FieldLabel(stringResource(R.string.firm_category))
        FilterChipsRow(
            options = state.categories.map { it.id to it.name },
            selected = state.categoryId,
            onSelect = { id -> vm.update { copy(categoryId = id) } },
            contentPadding = PaddingValues(0.dp),
            imageUrls = state.categories.mapNotNull { cat -> categoryIconUrl(cat.iconUrl)?.let { cat.id to it } }.toMap(),
        )
        FieldError(state.categoryError)

        if (firmId == null) {
            // A new firm waits for review in the dashboard.
            MutedText(stringResource(R.string.firm_review_note))
        } else if (state.status == "active") {
            // The server sends an edited approved firm back for review (Firms::Update).
            MutedText(stringResource(R.string.firm_edit_review_note))
        }

        FormField(
            label = stringResource(R.string.phone),
            value = state.phone,
            onChange = { v -> vm.update { copy(phone = v) } },
            keyboardType = KeyboardType.Phone,
            ltr = true,
        )
        FormField(
            label = stringResource(R.string.whatsapp),
            value = state.whatsapp,
            onChange = { v -> vm.update { copy(whatsapp = v) } },
            keyboardType = KeyboardType.Phone,
            ltr = true,
        )
        FormField(
            label = stringResource(R.string.address),
            value = state.address,
            onChange = { v -> vm.update { copy(address = v) } },
        )
        FirmHoursEditor(
            draft = state.hours,
            onChange = { draft -> vm.update { copy(hours = draft) } },
        )
        // The old free-text hours: still read by older app versions, and a fallback when no hours are set.
        if (!state.hours.enabled) {
            FormField(
                label = stringResource(R.string.working_hours),
                value = state.workingHours,
                onChange = { v -> vm.update { copy(workingHours = v) } },
            )
        }
        LocationPicker(
            latitude = state.latitude,
            longitude = state.longitude,
            onCoordinatesChanged = { lat, lng ->
                vm.update { copy(latitude = lat, longitude = lng) }
            },
            error = state.coordinatesError,
        )
        FormField(
            label = stringResource(R.string.description),
            value = state.description,
            onChange = { v -> vm.update { copy(description = v) } },
            imeAction = ImeAction.Default,
            multiline = true,
        )
        AttachmentsEditor(
            draft = state.attachments,
            onAdd = { images -> vm.update { copy(attachments = attachments.add(images)) } },
            onUnreadable = vm::onImagesUnreadable,
            onRemoveExisting = { id -> vm.update { copy(attachments = attachments.removeExisting(id)) } },
            onRemoveAdded = { i -> vm.update { copy(attachments = attachments.removeAdded(i)) } },
        )
        FieldError(state.imageError)
    }
}
