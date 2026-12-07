package com.aghourservices.ui.market

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.aghourservices.R
import com.aghourservices.data.remote.ListingCondition
import com.aghourservices.data.remote.PriceType
import com.aghourservices.ui.components.ErrorBanner
import com.aghourservices.ui.components.FormField
import com.aghourservices.ui.components.GhostButton
import com.aghourservices.ui.components.GoldButton
import com.aghourservices.ui.components.MessageBox
import com.aghourservices.ui.components.ScreenTitle
import com.aghourservices.ui.components.SkeletonRows
import com.aghourservices.ui.components.appContainer
import com.aghourservices.ui.components.arabicNumber
import com.aghourservices.ui.components.asHeading
import com.aghourservices.ui.components.conditionLabel
import com.aghourservices.ui.components.loadPhotoForUpload
import com.aghourservices.ui.components.priceTypeLabel
import com.aghourservices.ui.theme.Aghour
import kotlinx.coroutines.launch
import java.io.File

/** Long side of a listing photo before upload: the server's large size, so nothing is wasted. */
private const val LISTING_PHOTO_MAX_PX = 1280

/**
 * Add ([listingId] null) or edit a listing. New listings end on a "sent for review" screen; an edit
 * closes the form. Leaving with unsaved changes asks first.
 */
@Composable
fun ListingFormScreen(
    listingId: Long?,
    onBack: () -> Unit,
    onViewMyListings: () -> Unit,
    onSaved: () -> Unit,
) {
    val container = appContainer()
    val context = LocalContext.current
    val vm: ListingFormViewModel = viewModel(key = "listing-form-${listingId ?: "new"}") {
        ListingFormViewModel(createSavedStateHandle(), container.marketplace, listingId, File(context.cacheDir, "listing-photos"), container.json, container.analytics)
    }
    val state by vm.state.collectAsStateWithLifecycle()
    var confirmLeave by rememberSaveable { mutableStateOf(false) }
    var confirmReview by rememberSaveable { mutableStateOf(false) }

    val leave = {
        if (state.hasChanges && !state.sent && !state.submitting) confirmLeave = true else onBack()
    }
    BackHandler(enabled = state.hasChanges && !state.sent, onBack = leave)

    val savedText = stringResource(R.string.listing_form_saved)
    val sentBackText = stringResource(R.string.listing_form_sent_back)
    LaunchedEffect(state.saved) {
        val sentBack = state.saved ?: return@LaunchedEffect
        Toast.makeText(context, if (sentBack) sentBackText else savedText, Toast.LENGTH_LONG).show()
        onSaved()
    }

    if (state.sent) {
        SentScreen(onViewMyListings = onViewMyListings, onAddAnother = vm::startOver)
        return
    }

    Column(Modifier.fillMaxSize().background(Aghour.colors.page).imePadding()) {
        ScreenTitle(stringResource(if (state.isEdit) R.string.listing_form_edit_title else R.string.listing_form_new_title), onBack = leave)
        when {
            state.loading -> SkeletonRows(4, Modifier.padding(16.dp))
            state.loadError != null -> MessageBox(state.loadError!!, onRetry = vm::load)
            else -> {
                Column(
                    Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    FormFields(state, vm)
                }
                SubmitBar(state, onSubmit = { if (state.needsReviewWarning) confirmReview = true else vm.submit() })
            }
        }
    }

    if (confirmLeave) {
        AlertDialog(
            onDismissRequest = { confirmLeave = false },
            title = { Text(stringResource(R.string.listing_form_leave_title)) },
            text = { Text(stringResource(R.string.listing_form_leave_body)) },
            confirmButton = {
                TextButton(onClick = { confirmLeave = false; vm.discard(); onBack() }) {
                    Text(stringResource(R.string.listing_form_leave), color = Aghour.colors.bad)
                }
            },
            dismissButton = { TextButton(onClick = { confirmLeave = false }) { Text(stringResource(R.string.listing_form_stay)) } },
        )
    }
    if (confirmReview) {
        AlertDialog(
            onDismissRequest = { confirmReview = false },
            title = { Text(stringResource(R.string.listing_form_review_title)) },
            text = { Text(stringResource(R.string.listing_form_review_body)) },
            confirmButton = {
                TextButton(onClick = { confirmReview = false; vm.submit() }) { Text(stringResource(R.string.listing_form_review_confirm)) }
            },
            dismissButton = { TextButton(onClick = { confirmReview = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    state.limitError?.let { message ->
        AlertDialog(
            onDismissRequest = vm::dismissLimit,
            title = { Text(stringResource(R.string.listing_form_limit_title)) },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = vm::dismissLimit) { Text(stringResource(R.string.listing_form_ok)) } },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColumnScope.FormFields(state: ListingFormUiState, vm: ListingFormViewModel) {
    val c = Aghour.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val draft = state.draft
    val errors = state.fieldErrors

    // Photos: the system photo picker (backported below Android 13), or the camera writing into our cache.
    val handlePicked: (List<Uri>) -> Unit = { uris ->
        if (uris.isNotEmpty()) scope.launch {
            val images = uris.map { loadPhotoForUpload(context, it, LISTING_PHOTO_MAX_PX) }
            if (images.any { it == null }) vm.onPhotoUnreadable()
            vm.addPhotos(images.filterNotNull())
        }
    }
    val remaining = MAX_LISTING_PHOTOS - draft.photos.size
    val pickMany = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(MAX_LISTING_PHOTOS), handlePicked)
    val pickOne = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { handlePicked(listOfNotNull(it)) }
    var cameraPath by rememberSaveable { mutableStateOf<String?>(null) }
    val takePicture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { taken ->
        val file = cameraPath?.let(::File)
        if (taken && file != null) scope.launch {
            val bytes = loadPhotoForUpload(context, Uri.fromFile(file), LISTING_PHOTO_MAX_PX)
            file.delete()
            if (bytes == null) vm.onPhotoUnreadable() else vm.addPhotos(listOf(bytes))
        }
    }

    Section {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FieldTitle(stringResource(R.string.listing_form_photos))
            Spacer(Modifier.size(6.dp))
            Text(stringResource(R.string.listing_form_photos_hint), color = c.muted, fontSize = 13.sp)
        }
        ListingPhotosEditor(
            photos = draft.photoList,
            onPickGallery = {
                val request = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                if (remaining >= 2) pickMany.launch(request) else pickOne.launch(request)
            },
            onPickCamera = {
                val file = File(context.cacheDir, "camera").apply { mkdirs() }.resolve("capture-${System.currentTimeMillis()}.jpg")
                cameraPath = file.path
                takePicture.launch(FileProvider.getUriForFile(context, "${context.packageName}.photos", file))
            },
            onRemove = { vm.removePhoto(it.key) },
            onMove = vm::movePhoto,
        )
        if (draft.photos.size > 1) Text(stringResource(R.string.listing_form_reorder_hint), color = c.muted, fontSize = 12.sp)
        state.photoError?.let { FieldErrorText(stringResource(it)) }
        FieldErrorText(errors["images"])
    }

    FormField(
        label = stringResource(R.string.listing_form_title),
        value = draft.title,
        onChange = { v -> vm.edit { copy(title = v.take(LISTING_TITLE_MAX)) } },
        placeholder = stringResource(R.string.listing_form_title_placeholder),
    )
    FieldErrorText(errors["title"])

    Section {
        FieldTitle(stringResource(R.string.listing_form_category))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            state.categories.forEach { category ->
                Choice(category.name, selected = draft.categoryId == category.id) { vm.edit { copy(categoryId = category.id) } }
            }
        }
        FieldErrorText(errors["category"])
    }

    Section {
        FieldTitle(stringResource(R.string.listing_form_condition))
        SegmentedRow(
            options = ListingCondition.entries.map { it.key to conditionLabel(it) },
            selected = draft.condition,
            onSelect = { key -> vm.edit { copy(condition = key) } },
        )
        FieldErrorText(errors["condition"])
    }

    Section {
        FieldTitle(stringResource(R.string.listing_form_price))
        SegmentedRow(
            options = PriceType.entries.map { it.key to priceTypeLabel(it) },
            selected = draft.priceType,
            onSelect = { key -> vm.edit { copy(priceType = key) } },
        )
        if (draft.priceTypeEnum != PriceType.FREE) {
            OutlinedTextField(
                value = draft.price,
                onValueChange = { v -> vm.edit { copy(price = cleanPriceInput(v)) } },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(stringResource(R.string.listing_form_price_placeholder), color = c.muted) },
                suffix = { Text(stringResource(R.string.listing_form_pound), color = c.muted) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(14.dp),
                colors = fieldColors(),
            )
        }
        FieldErrorText(errors["price"] ?: errors["price_type"])
    }

    Column {
        FormField(
            label = stringResource(R.string.listing_form_description),
            value = draft.description,
            onChange = { v -> vm.edit { copy(description = v.take(LISTING_DESCRIPTION_MAX)) } },
            placeholder = stringResource(R.string.listing_form_description_placeholder),
            multiline = true,
        )
        Text(
            stringResource(R.string.listing_form_counter, arabicNumber(draft.description.length.toLong()), arabicNumber(LISTING_DESCRIPTION_MAX.toLong()).replace("٬", "")),
            color = c.muted,
            fontSize = 12.sp,
            textAlign = TextAlign.End,
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        )
        FieldErrorText(errors["description"])
    }

    FormField(
        label = stringResource(R.string.listing_form_location),
        value = draft.locationNote,
        onChange = { v -> vm.edit { copy(locationNote = v.take(LISTING_LOCATION_MAX)) } },
        placeholder = stringResource(R.string.listing_form_location_placeholder),
    )
    FieldErrorText(errors["location_note"])

    InfoBox(stringResource(R.string.listing_form_info))
    ErrorBanner(state.error)
}

@Composable
private fun SubmitBar(state: ListingFormUiState, onSubmit: () -> Unit) {
    val c = Aghour.colors
    val complete = state.draft.isComplete
    Column(Modifier.fillMaxWidth().background(c.page)) {
        HorizontalDivider(color = c.line)
        Column(Modifier.navigationBarsPadding().padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val progress = state.progress
            if (state.submitting && progress != null) {
                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth(), color = c.primary, trackColor = c.surface2)
                Text(
                    stringResource(R.string.listing_form_uploading, arabicNumber((progress * 100).toLong())),
                    color = c.muted,
                    fontSize = 13.sp,
                )
            }
            GoldButton(
                text = stringResource(
                    when {
                        !complete -> R.string.listing_form_incomplete
                        state.isEdit -> R.string.listing_form_save
                        else -> R.string.listing_form_submit
                    },
                ),
                onClick = onSubmit,
                enabled = complete,
                loading = state.submitting,
            )
        }
    }
}

/** Shown after a new listing is sent: it now waits for review. */
@Composable
private fun SentScreen(onViewMyListings: () -> Unit, onAddAnother: () -> Unit) {
    val c = Aghour.colors
    val pending = stringResource(R.string.listing_form_done_pending)
    val body = stringResource(R.string.listing_form_done_body, pending)
    Column(Modifier.fillMaxSize().background(c.page).navigationBarsPadding().padding(horizontal = 20.dp)) {
        Column(
            Modifier.weight(1f).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        ) {
            Box(Modifier.size(88.dp).clip(CircleShape).background(c.primary), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Check, contentDescription = null, tint = c.onPrimary, modifier = Modifier.size(48.dp))
            }
            Text(stringResource(R.string.listing_form_done_title), color = c.ink, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.asHeading())
            Text(
                buildAnnotatedString {
                    val start = body.indexOf(pending)
                    append(body)
                    if (start >= 0) addStyle(SpanStyle(color = c.goldInk, fontWeight = FontWeight.Bold), start, start + pending.length)
                },
                color = c.muted,
                fontSize = 15.sp,
                lineHeight = 27.sp,
                textAlign = TextAlign.Center,
            )
        }
        Column(Modifier.padding(top = 12.dp, bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            GoldButton(stringResource(R.string.listing_form_view_mine), onViewMyListings)
            GhostButton(stringResource(R.string.listing_form_add_another), onAddAnother, height = 50.dp)
        }
    }
}

@Composable
private fun Section(content: @Composable ColumnScope.() -> Unit) =
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), content = content)

@Composable
private fun FieldTitle(text: String) = Text(text, color = Aghour.colors.ink, fontSize = 14.sp, fontWeight = FontWeight.Medium)

@Composable
private fun FieldErrorText(text: String?) {
    if (!text.isNullOrBlank()) Text(text, color = Aghour.colors.bad, fontSize = 13.sp)
}

/** A category chip: filled green when picked, 48dp to touch. */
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

/** Equal-width segments across the row (condition, price type): the picked one filled green. */
@Composable
private fun SegmentedRow(options: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit) {
    val c = Aghour.colors
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(c.surface)
            .border(1.dp, c.line, RoundedCornerShape(12.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEach { (key, label) ->
            val isSelected = key == selected
            Box(
                Modifier
                    .weight(1f)
                    .heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isSelected) c.primary else c.surface)
                    .clickable(role = Role.RadioButton) { onSelect(key) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    color = if (isSelected) c.onPrimary else c.ink,
                    fontSize = 14.sp,
                    fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun InfoBox(text: String) {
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
        Icon(Icons.Outlined.Info, contentDescription = null, tint = c.brand, modifier = Modifier.size(20.dp))
        Text(text, color = c.ink, fontSize = 13.sp, lineHeight = 22.sp)
    }
}

@Composable
private fun fieldColors() = Aghour.colors.let { c ->
    OutlinedTextFieldDefaults.colors(
        focusedContainerColor = c.surface2,
        unfocusedContainerColor = c.surface2,
        focusedTextColor = c.ink,
        unfocusedTextColor = c.ink,
        focusedBorderColor = c.primary,
        unfocusedBorderColor = c.line,
        cursorColor = c.primary,
    )
}
