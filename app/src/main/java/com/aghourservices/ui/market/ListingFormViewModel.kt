package com.aghourservices.ui.market

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aghourservices.R
import com.aghourservices.data.analytics.AnalyticsEvent
import com.aghourservices.data.analytics.AnalyticsService
import com.aghourservices.data.remote.AdvertiserType
import com.aghourservices.data.remote.ApiResult
import com.aghourservices.data.remote.CategoryFormDto
import com.aghourservices.data.remote.DealType
import com.aghourservices.data.remote.PriceUnit
import com.aghourservices.data.remote.RentPeriod
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import com.aghourservices.data.remote.ListingCategoryDto
import com.aghourservices.data.remote.ListingCondition
import com.aghourservices.data.remote.ListingDetailsDto
import com.aghourservices.data.remote.ListingStatus
import com.aghourservices.data.remote.PriceType
import com.aghourservices.data.repository.ListingDraft
import com.aghourservices.data.repository.ListingPhoto
import com.aghourservices.data.repository.MarketplaceRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

const val MAX_LISTING_PHOTOS = 5
/** A real estate listing takes up to 10 (the category's max_images). */
const val REAL_ESTATE_MAX_PHOTOS = 10
const val LISTING_TITLE_MAX = 80
const val LISTING_DESCRIPTION_MAX = 1000
const val LISTING_LOCATION_MAX = 100

/** A photo on the form: one the listing already has (edit), or one picked or taken now, kept in a file. */
sealed interface FormPhoto {
    val key: String

    data class Existing(val id: Long, val url: String) : FormPhoto {
        override val key get() = "e:$id:$url"
    }

    data class Picked(val path: String) : FormPhoto {
        override val key get() = "p:$path"
    }

    companion object {
        fun decode(key: String): FormPhoto? = when {
            key.startsWith("e:") -> key.removePrefix("e:").split(":", limit = 2).let { (id, url) -> id.toLongOrNull()?.let { Existing(it, url) } }
            key.startsWith("p:") -> Picked(key.removePrefix("p:"))
            else -> null
        }
    }
}

/**
 * What the user typed and picked. Saved whole in the SavedStateHandle on every change, so the form
 * survives rotation and the app being killed. Photos are kept as [FormPhoto] keys (new ones are
 * files in the cache), because their bytes would not fit in saved state.
 */
@Serializable
data class ListingFormDraft(
    val title: String = "",
    val categoryId: Long? = null,
    val condition: String = ListingCondition.USED.key,
    val priceType: String = PriceType.FIXED.key,
    val price: String = "",
    val description: String = "",
    val locationNote: String = "",
    val photos: List<String> = emptyList(),
    // Real estate only (a real estate sub-type); see ListingDraft.
    val dealType: String? = null,
    val rentPeriod: String? = null,
    val advertiserType: String = AdvertiserType.OWNER.key,
    val priceUnit: String? = null,
    val locationArea: String = "",
    /** The sub-type's fields by key, as text ("120", "furnished", "electricity,water", "true"). */
    val attributes: Map<String, String> = emptyMap(),
) {
    val photoList: List<FormPhoto> get() = photos.mapNotNull(FormPhoto::decode)
    val conditionEnum: ListingCondition get() = ListingCondition.fromKey(condition) ?: ListingCondition.USED
    val priceTypeEnum: PriceType get() = PriceType.fromKey(priceType) ?: PriceType.FIXED
    val priceValue: Int? get() = parsePrice(price)

    /**
     * What the submit button waits for: a photo, a category, a valid price, and a title (3–80
     * letters) or a description: the title is optional, but the listing must say what it is.
     */
    val isComplete: Boolean
        get() = photos.isNotEmpty() &&
            (title.isBlank() || title.trim().length in 3..LISTING_TITLE_MAX) &&
            (title.isNotBlank() || description.isNotBlank()) &&
            categoryId != null &&
            (priceTypeEnum == PriceType.FREE || (priceValue ?: 0) > 0) &&
            description.length <= LISTING_DESCRIPTION_MAX &&
            locationNote.length <= LISTING_LOCATION_MAX

    /**
     * The edits the server reviews again on a live listing: title, price or price type, a new photo,
     * and for real estate the deal, rent period, price unit or any attribute (Listings::Update).
     */
    fun changesReviewedFields(original: ListingFormDraft): Boolean =
        title.trim() != original.title.trim() ||
            priceType != original.priceType ||
            (priceTypeEnum != PriceType.FREE && priceValue != original.priceValue) ||
            photoList.any { it is FormPhoto.Picked } ||
            dealType != original.dealType ||
            rentPeriod != original.rentPeriod ||
            priceUnit != original.priceUnit ||
            filledAttributes() != original.filledAttributes()

    /** Attributes with a value, trimmed: an emptied field and one never filled are the same. */
    private fun filledAttributes(): Map<String, String> =
        attributes.mapValues { it.value.trim() }.filterValues { it.isNotEmpty() }

    fun toListingDraft(realEstate: Boolean = false): ListingDraft = ListingDraft(
        title = title,
        categoryId = requireNotNull(categoryId),
        condition = if (realEstate) null else conditionEnum,
        priceType = priceTypeEnum,
        price = priceValue,
        description = description,
        locationNote = locationNote,
        dealType = if (realEstate) DealType.fromKey(dealType) else null,
        rentPeriod = if (realEstate) RentPeriod.fromKey(rentPeriod) else null,
        advertiserType = if (realEstate) AdvertiserType.fromKey(advertiserType) else null,
        priceUnit = if (realEstate) PriceUnit.fromKey(priceUnit) else null,
        locationArea = if (realEstate) locationArea else null,
        attributes = if (realEstate) attributes else null,
    )

    /** The real estate part is filled in: deal, unit, the period a total rent needs, and every required field. */
    fun realEstateComplete(form: CategoryFormDto): Boolean {
        val deal = DealType.fromKey(dealType) ?: return false
        if (priceUnit == null || priceTypeEnum == PriceType.FREE) return false
        if (deal == DealType.RENT && priceUnit == PriceUnit.TOTAL.key && rentPeriod == null) return false
        return form.attributes.filter { it.required && it.appliesTo(deal) }.all { !attributes[it.key].isNullOrBlank() }
    }

    companion object {
        fun from(listing: ListingDetailsDto) = ListingFormDraft(
            title = listing.title,
            categoryId = listing.category.id,
            condition = listing.condition ?: ListingCondition.USED.key,
            priceType = listing.priceType,
            price = listing.price?.toString().orEmpty(),
            description = listing.description.orEmpty(),
            locationNote = listing.locationNote.orEmpty(),
            photos = listing.images.sortedBy { it.position }.map { FormPhoto.Existing(it.id, it.url).key },
            dealType = listing.dealType,
            rentPeriod = listing.rentPeriod,
            advertiserType = listing.advertiserType ?: AdvertiserType.OWNER.key,
            priceUnit = listing.priceUnit,
            locationArea = listing.locationArea.orEmpty(),
            attributes = listing.attributes.mapNotNull { (key, value) ->
                when (value) {
                    is JsonPrimitive -> value.contentOrNull?.let { key to it.removeSuffix(".0") }
                    is JsonArray -> key to value.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }.joinToString(",")
                    else -> null
                }
            }.toMap(),
        )
    }
}

/** Arabic-Indic, Persian and Latin digits all count; separators and spaces are ignored. null = not a number. */
fun parsePrice(text: String): Int? {
    val digits = text.mapNotNull { ch ->
        when (ch) {
            in '0'..'9' -> ch
            in '٠'..'٩' -> '0' + (ch - '٠')
            in '۰'..'۹' -> '0' + (ch - '۰')
            else -> null
        }
    }.joinToString("")
    return digits.takeIf { it.isNotEmpty() && it.length <= 9 }?.toIntOrNull()
}

/** Keeps only digits (any of the three scripts) in the price field. */
fun cleanPriceInput(text: String): String = text.filter { it in '0'..'9' || it in '٠'..'٩' || it in '۰'..'۹' }.take(9)

/** For areas and widths: digits as typed, and one decimal point ("." "٫" or ",") kept as "." with up to 2 places. */
fun cleanDecimalInput(text: String): String {
    val out = StringBuilder()
    var point = false
    var places = 0
    for (ch in text) {
        val digit = ch in '0'..'9' || ch in '٠'..'٩' || ch in '۰'..'۹'
        when {
            digit && point && places >= 2 -> Unit
            digit -> { out.append(ch); if (point) places++ }
            (ch == '.' || ch == '٫' || ch == ',') && !point -> { out.append('.'); point = true }
        }
    }
    return out.toString().take(12)
}

/** [cleanDecimalInput]'s text as a number; null when there is none. */
fun parseDecimal(text: String): Double? {
    val latin = cleanDecimalInput(text).map { ch ->
        when (ch) {
            in '٠'..'٩' -> '0' + (ch - '٠')
            in '۰'..'۹' -> '0' + (ch - '۰')
            else -> ch
        }
    }.joinToString("")
    return latin.takeIf { it.any(Char::isDigit) }?.toDoubleOrNull()
}

data class ListingFormUiState(
    val listingId: Long? = null,
    val loading: Boolean = false,
    val loadError: String? = null,
    val categories: List<ListingCategoryDto> = emptyList(),
    val draft: ListingFormDraft = ListingFormDraft(),
    /** The form as loaded (an empty one for a new listing): to tell unsaved changes and reviewed edits. */
    val original: ListingFormDraft = ListingFormDraft(),
    /** The sub-type's fields (GET listing_categories/:id/attributes), once a sub-type is picked. */
    val form: CategoryFormDto? = null,
    val formLoading: Boolean = false,
    /** The listing's status when editing. */
    val status: ListingStatus? = null,
    val submitting: Boolean = false,
    /** 0..1 while the photos upload; null otherwise. */
    val progress: Float? = null,
    val error: String? = null,
    /** Server validation errors by field: title, category, condition, price, price_type, description, location_note, images. */
    val fieldErrors: Map<String, String> = emptyMap(),
    /** A listing limit (too many open, too many today): shown as a dialog. */
    val limitError: String? = null,
    val photoError: Int? = null,
    /** A new listing was sent: the success screen shows. */
    val sent: Boolean = false,
    /** An edit was saved; true when it went back to review. The screen closes. */
    val saved: Boolean? = null,
) {
    val isEdit: Boolean get() = listingId != null

    /** The real estate section, with its sub-types. */
    val realEstate: ListingCategoryDto? get() = categories.firstOrNull { it.isRealEstate }

    /** The picked real estate sub-type: the form has its fields. */
    val subType: ListingCategoryDto? get() = realEstate?.subTypes?.firstOrNull { it.id == draft.categoryId }

    val isRealEstate: Boolean get() = subType != null

    /** The section itself is picked: a sub-type must be chosen before anything can be sent. */
    val needsSubType: Boolean get() = realEstate != null && draft.categoryId == realEstate?.id

    val maxPhotos: Int get() = subType?.maxImages ?: realEstate?.takeIf { needsSubType }?.maxImages ?: MAX_LISTING_PHOTOS

    /** More photos than the category takes (after switching away from real estate): the user must remove some. */
    val photosOver: Int get() = (draft.photos.size - maxPhotos).coerceAtLeast(0)

    val canSubmit: Boolean
        get() = draft.isComplete && !needsSubType && draft.photos.size <= maxPhotos &&
            (!isRealEstate || form?.let(draft::realEstateComplete) == true)
    val hasChanges: Boolean get() = draft != original
    /** Editing a live listing in a way the server reviews again: warn before saving. */
    val needsReviewWarning: Boolean get() = status == ListingStatus.ACTIVE && draft.changesReviewedFields(original)
}

/** Create ([listingId] null) or edit one of the user's listings. */
class ListingFormViewModel(
    private val handle: SavedStateHandle,
    private val market: MarketplaceRepository,
    private val listingId: Long?,
    /** Where picked photos wait as files until they are sent (the app's cache). */
    private val photoDir: File,
    private val json: Json,
    private val analytics: AnalyticsService,
) : ViewModel() {

    private val _state = MutableStateFlow(ListingFormUiState(listingId = listingId))
    val state: StateFlow<ListingFormUiState> = _state.asStateFlow()

    init {
        val draft = handle.get<String>(KEY_DRAFT)?.let { runCatching { json.decodeFromString<ListingFormDraft>(it) }.getOrNull() }
        val original = handle.get<String>(KEY_ORIGINAL)?.let { runCatching { json.decodeFromString<ListingFormDraft>(it) }.getOrNull() }
        val status = ListingStatus.fromKey(handle.get<String>(KEY_STATUS))
        if (draft != null && original != null) {
            // Back after rotation or process death: keep what the user had, do not reload it.
            _state.update { it.copy(draft = draft.withoutMissingFiles(), original = original, status = status) }
            loadCategories()
            draft.categoryId?.let(::loadForm)
        } else {
            load()
        }
    }

    fun load() {
        _state.update { it.copy(loading = true, loadError = null) }
        viewModelScope.launch {
            val categories = when (val r = market.categories()) {
                is ApiResult.Success -> r.data
                is ApiResult.Failure -> return@launch _state.update { it.copy(loading = false, loadError = r.message) }
            }
            if (listingId == null) {
                _state.update { it.copy(loading = false, categories = categories) }
                persist()
                return@launch
            }
            when (val r = market.listing(listingId)) {
                is ApiResult.Success -> {
                    val loaded = ListingFormDraft.from(r.data)
                    _state.update { it.copy(loading = false, categories = categories, draft = loaded, original = loaded, status = r.data.statusEnum) }
                    persist()
                    loaded.categoryId?.let(::loadForm)
                }
                is ApiResult.Failure -> _state.update { it.copy(loading = false, loadError = r.message) }
            }
        }
    }

    private fun loadCategories() {
        viewModelScope.launch {
            (market.categories() as? ApiResult.Success)?.let { r -> _state.update { it.copy(categories = r.data) } }
        }
    }

    fun edit(transform: ListingFormDraft.() -> ListingFormDraft) {
        val before = _state.value.draft.categoryId
        _state.update { it.copy(draft = it.draft.transform(), error = null, fieldErrors = emptyMap(), photoError = null) }
        val after = _state.value.draft.categoryId
        if (after != before) {
            _state.update { it.copy(form = null) }
            after?.let(::loadForm)
        }
        persist()
    }

    /** A sub-type's fields; picking one also fills the deal and the unit the first time. */
    private fun loadForm(categoryId: Long) {
        val s = _state.value
        if (s.realEstate?.subTypes?.none { it.id == categoryId } != false && s.categories.isNotEmpty()) return
        _state.update { it.copy(formLoading = true) }
        viewModelScope.launch {
            val r = market.categoryForm(categoryId)
            if (_state.value.draft.categoryId != categoryId) return@launch
            when (r) {
                is ApiResult.Success -> {
                    val form = r.data
                    if (!form.realEstate) return@launch _state.update { it.copy(formLoading = false) }
                    _state.update { st ->
                        val d = st.draft
                        val deal = d.dealType ?: DealType.SALE.key
                        val units = form.priceUnits[deal].orEmpty().map { it.value }
                        val keys = form.attributes.map { it.key }.toSet()
                        st.copy(
                            formLoading = false,
                            form = form,
                            draft = d.copy(
                                dealType = deal,
                                priceUnit = d.priceUnit?.takeIf { it in units } ?: units.firstOrNull(),
                                priceType = if (d.priceTypeEnum == PriceType.FREE) PriceType.FIXED.key else d.priceType,
                                // A field of another sub-type would be refused.
                                attributes = d.attributes.filterKeys { it in keys },
                            ),
                        )
                    }
                    persist()
                }
                is ApiResult.Failure -> _state.update { it.copy(formLoading = false, error = r.message) }
            }
        }
    }

    fun retryForm() { _state.value.draft.categoryId?.let(::loadForm) }

    /** A deal changes which units and fields apply; a field the new deal does not have (a deposit on a sale) is dropped. */
    fun setDeal(deal: String) = edit {
        val form = _state.value.form
        val units = form?.priceUnits?.get(deal).orEmpty().map { it.value }
        val dealType = DealType.fromKey(deal)
        val hidden = form?.attributes.orEmpty().filterNot { it.appliesTo(dealType) }.map { it.key }.toSet()
        copy(
            dealType = deal,
            priceUnit = priceUnit?.takeIf { it in units } ?: units.firstOrNull(),
            rentPeriod = if (deal == DealType.RENT.key) rentPeriod else null,
            attributes = attributes - hidden,
        )
    }

    fun setAttribute(key: String, value: String) = edit { copy(attributes = attributes + (key to value)) }

    /** multi_enum: adds or removes one value of the comma-separated list. */
    fun toggleAttribute(key: String, value: String) = edit {
        val current = attributes[key].orEmpty().split(",").filter { it.isNotBlank() }.toMutableList()
        if (value in current) current.remove(value) else current.add(value)
        copy(attributes = attributes + (key to current.joinToString(",")))
    }

    /** Photos already scaled down for upload ([loadPhotoForUpload]); stored as files, past the limit dropped with a word. */
    fun addPhotos(images: List<ByteArray>) {
        viewModelScope.launch {
            val s = _state.value
            // Before the categories load (back from process death) the limit is not known yet: allow the largest.
            val max = if (s.categories.isEmpty()) REAL_ESTATE_MAX_PHOTOS else s.maxPhotos
            val room = (max - s.draft.photos.size).coerceAtLeast(0)
            val files = withContext(Dispatchers.IO) {
                photoDir.mkdirs()
                images.take(room).map { bytes ->
                    File(photoDir, "${UUID.randomUUID()}.img").also { it.writeBytes(bytes) }
                }
            }
            edit { copy(photos = photos + files.map { FormPhoto.Picked(it.path).key }) }
            if (images.size > room) _state.update { it.copy(photoError = R.string.listing_form_photos_dropped) }
        }
    }

    fun onPhotoUnreadable() = _state.update { it.copy(photoError = R.string.error_image_unreadable) }

    fun removePhoto(key: String) = edit { copy(photos = photos - key) }

    fun movePhoto(from: Int, to: Int) = edit {
        if (from !in photos.indices || to !in photos.indices || from == to) this
        else copy(photos = photos.toMutableList().apply { add(to, removeAt(from)) })
    }

    fun submit() {
        val s = _state.value
        if (s.submitting || !s.canSubmit) return
        _state.update { it.copy(submitting = true, progress = 0f, error = null, fieldErrors = emptyMap()) }
        viewModelScope.launch {
            val photos = withContext(Dispatchers.IO) {
                s.draft.photoList.map { photo ->
                    when (photo) {
                        is FormPhoto.Existing -> ListingPhoto.Existing(photo.id)
                        is FormPhoto.Picked -> ListingPhoto.New(File(photo.path).readBytes())
                    }
                }
            }
            val onProgress: (Float) -> Unit = { p -> _state.update { it.copy(progress = p) } }
            val result = if (listingId == null) {
                market.create(s.draft.toListingDraft(s.isRealEstate), photos.map { (it as ListingPhoto.New).bytes }, onProgress)
            } else {
                // The photo list is sent only when it changed, so an edit of the text never re-uploads them.
                val changedPhotos = photos.takeIf { s.draft.photos != s.original.photos }
                market.update(listingId, s.draft.toListingDraft(s.isRealEstate), changedPhotos, onProgress)
            }
            when (result) {
                is ApiResult.Success -> {
                    if (listingId == null) analytics.log(AnalyticsEvent.ListingCreated(result.data.id, result.data.category.id, photos.size))
                    deletePickedFiles(s.draft)
                    handle.remove<String>(KEY_DRAFT)
                    handle.remove<String>(KEY_ORIGINAL)
                    _state.update {
                        if (listingId == null) it.copy(submitting = false, progress = null, sent = true)
                        else it.copy(submitting = false, progress = null, saved = result.data.statusEnum == ListingStatus.PENDING && s.status != ListingStatus.PENDING)
                    }
                }
                is ApiResult.Failure -> _state.update {
                    // Field errors show under their fields; anything else (network, a photo-less field) in the banner.
                    val shownInPlace = result.fieldErrors.keys.any { key -> key in FIELDS || key.startsWith("attributes.") }
                    when (result.code) {
                        "listing_limit_reached", "listing_daily_limit" -> it.copy(submitting = false, progress = null, limitError = result.message)
                        else -> it.copy(
                            submitting = false,
                            progress = null,
                            fieldErrors = result.fieldErrors,
                            error = if (shownInPlace) null else result.message,
                        )
                    }
                }
            }
        }
    }

    fun dismissLimit() = _state.update { it.copy(limitError = null) }

    /** "Add another" on the success screen: a fresh, empty form. */
    fun startOver() {
        _state.update { ListingFormUiState(categories = it.categories) }
        persist()
    }

    /** Leaving without saving: the picked photos are not needed any more. */
    fun discard() {
        deletePickedFiles(_state.value.draft)
        handle.remove<String>(KEY_DRAFT)
        handle.remove<String>(KEY_ORIGINAL)
    }

    private fun persist() {
        val s = _state.value
        handle[KEY_DRAFT] = json.encodeToString(ListingFormDraft.serializer(), s.draft)
        handle[KEY_ORIGINAL] = json.encodeToString(ListingFormDraft.serializer(), s.original)
        handle[KEY_STATUS] = s.status?.key
    }

    /** The cache can be cleared while the app is away: drop photos whose file is gone. */
    private fun ListingFormDraft.withoutMissingFiles() =
        copy(photos = photos.filter { key -> (FormPhoto.decode(key) as? FormPhoto.Picked)?.let { File(it.path).exists() } ?: true })

    private fun deletePickedFiles(draft: ListingFormDraft) {
        draft.photoList.filterIsInstance<FormPhoto.Picked>().forEach { File(it.path).delete() }
    }

    private companion object {
        const val KEY_DRAFT = "listing_form_draft"
        const val KEY_ORIGINAL = "listing_form_original"
        const val KEY_STATUS = "listing_form_status"
        val FIELDS = setOf(
            "title", "category", "condition", "price", "price_type", "description", "location_note", "images",
            "deal_type", "rent_period", "advertiser_type", "price_unit", "location_area",
        )
    }
}
