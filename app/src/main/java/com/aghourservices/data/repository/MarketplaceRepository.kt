package com.aghourservices.data.repository

import com.aghourservices.data.remote.AghourApi
import com.aghourservices.data.remote.ApiResult
import com.aghourservices.data.remote.CountingRequestBody
import com.aghourservices.data.remote.UploadProgress
import com.aghourservices.data.remote.ListResponse
import com.aghourservices.data.remote.ListingCategoryDto
import com.aghourservices.data.remote.ListingCondition
import com.aghourservices.data.remote.ListingDetailsDto
import com.aghourservices.data.remote.ListingDto
import com.aghourservices.data.remote.ListingReportReason
import com.aghourservices.data.remote.ListingSort
import com.aghourservices.data.remote.ListingStatus
import com.aghourservices.data.remote.MyListingDto
import com.aghourservices.data.remote.PriceType
import com.aghourservices.data.remote.ReportListingRequest
import com.aghourservices.data.remote.safeApiCall
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody

/** Filters of the market list. Null and blank values are left out of the request. */
data class ListingFilters(
    val query: String? = null,
    val categoryId: Long? = null,
    val condition: ListingCondition? = null,
    val priceType: PriceType? = null,
    val minPrice: Int? = null,
    val maxPrice: Int? = null,
    val sort: ListingSort = ListingSort.NEWEST,
)

/** The fields of a listing the owner writes. Sent whole on create and edit; the server decides what changed. */
data class ListingDraft(
    val title: String,
    val categoryId: Long,
    val condition: ListingCondition,
    val priceType: PriceType,
    /** Ignored (sent empty) when [priceType] is free. */
    val price: Int?,
    val description: String? = null,
    val locationNote: String? = null,
) {
    /** listing[...] multipart fields. Empty strings clear optional fields on the server. */
    fun toParts(): Map<String, RequestBody> = buildMap {
        put("listing[title]", text(title.trim()))
        put("listing[category_id]", text(categoryId.toString()))
        put("listing[condition]", text(condition.key))
        put("listing[price_type]", text(priceType.key))
        put("listing[price]", text(if (priceType == PriceType.FREE) "" else price?.toString().orEmpty()))
        put("listing[description]", text(description?.trim().orEmpty()))
        put("listing[location_note]", text(locationNote?.trim().orEmpty()))
    }
}

/** One entry of a listing's photo list on edit: a photo it already has, or a new one (bytes ready to upload). */
sealed interface ListingPhoto {
    data class Existing(val id: Long) : ListingPhoto
    class New(val bytes: ByteArray) : ListingPhoto
}

/**
 * The full new photo list, in order, as images[] parts: ids for kept photos, files for new ones.
 * With [onProgress], the files report how much of them has been sent (0..1).
 */
internal fun List<ListingPhoto>.toImageParts(onProgress: ((Float) -> Unit)? = null): List<MultipartBody.Part> {
    val progress = onProgress?.let { UploadProgress(filterIsInstance<ListingPhoto.New>().sumOf { it.bytes.size.toLong() }, it) }
    return map { photo ->
        when (photo) {
            is ListingPhoto.Existing -> MultipartBody.Part.createFormData(IMAGES_PART, photo.id.toString())
            is ListingPhoto.New -> {
                val part = photo.bytes.imagePart(IMAGES_PART)
                if (progress == null) part else MultipartBody.Part.create(part.headers, CountingRequestBody(part.body, progress))
            }
        }
    }
}

private const val IMAGES_PART = "images[]"

private fun text(value: String): RequestBody = value.toRequestBody("text/plain; charset=utf-8".toMediaType())

/**
 * The marketplace: browsing, favorites, reports, and the user's own listings. [offlineDir] keeps
 * the last first page of the unfiltered market and the categories, shown when the network is down.
 */
class MarketplaceRepository(private val api: AghourApi, private val json: Json, private val offlineDir: File? = null) {

    private val _changes = MutableStateFlow(0)

    /** Bumped when the user deletes one of their listings, so the market and Home drop it. */
    val changes: StateFlow<Int> = _changes.asStateFlow()

    @Volatile private var cachedCategories: List<ListingCategoryDto>? = null

    /** Eight categories that rarely change: kept in memory for the app's lifetime, like CatalogRepository's. */
    suspend fun categories(refresh: Boolean = false): ApiResult<List<ListingCategoryDto>> {
        cachedCategories?.takeIf { !refresh }?.let { return ApiResult.Success(it) }
        val result = safeApiCall(json) { api.listingCategories().data.sortedBy { it.position } }
        if (result is ApiResult.Success) {
            cachedCategories = result.data
            writeOffline(CATEGORIES_FILE, json.encodeToString(ListSerializer(ListingCategoryDto.serializer()), result.data))
            return result
        }
        // Offline: the chips the market had last time, so it does not shrink to "all" alone.
        val saved = readOffline(CATEGORIES_FILE)?.let { runCatching { json.decodeFromString(ListSerializer(ListingCategoryDto.serializer()), it) }.getOrNull() }
        return saved?.let { ApiResult.Success(it) } ?: result
    }

    /** One page of the market. Page like Explore: keep meta.page / meta.totalPages on the state. */
    suspend fun listings(filters: ListingFilters, page: Int, perPage: Int = PAGE_SIZE): ApiResult<ListResponse<ListingDto>> {
        val result = fetchListings(filters, page, perPage)
        if (result is ApiResult.Success && page == 1 && filters == ListingFilters()) saveOfflinePage(result.data)
        return result
    }

    /** The last unfiltered first page saved by [listings], or null. */
    suspend fun offlinePage(): ListResponse<ListingDto>? =
        readOffline(PAGE_FILE)?.let { runCatching { json.decodeFromString(ListResponse.serializer(ListingDto.serializer()), it) }.getOrNull() }

    private suspend fun saveOfflinePage(page: ListResponse<ListingDto>) =
        writeOffline(PAGE_FILE, json.encodeToString(ListResponse.serializer(ListingDto.serializer()), page))

    private suspend fun readOffline(name: String): String? = withContext(Dispatchers.IO) {
        offlineDir?.resolve(name)?.takeIf { it.exists() }?.let { runCatching { it.readText() }.getOrNull() }
    }

    private suspend fun writeOffline(name: String, text: String) = withContext(Dispatchers.IO) {
        offlineDir?.let { dir -> runCatching { dir.mkdirs(); dir.resolve(name).writeText(text) } }
    }

    private suspend fun fetchListings(filters: ListingFilters, page: Int, perPage: Int): ApiResult<ListResponse<ListingDto>> =
        safeApiCall(json) {
            api.listings(
                categoryId = filters.categoryId,
                query = filters.query?.trim()?.takeIf { it.isNotEmpty() },
                condition = filters.condition?.key,
                priceType = filters.priceType?.key,
                minPrice = filters.minPrice,
                maxPrice = filters.maxPrice,
                sort = filters.sort.key,
                page = page,
                perPage = perPage,
            )
        }

    /** Home's newest-listings row: the newest few, not pageable. */
    suspend fun newestListings(count: Int): ApiResult<List<ListingDto>> =
        safeApiCall(json) { api.listings(page = 1, perPage = count).data }

    suspend fun listing(id: Long): ApiResult<ListingDetailsDto> =
        safeApiCall(json) { api.listing(id).data }

    /** Saves or unsaves a listing; returns the state the server now has. */
    suspend fun setFavorite(id: Long, favorite: Boolean): ApiResult<Boolean> =
        safeApiCall(json) { (if (favorite) api.favoriteListing(id) else api.unfavoriteListing(id)).data.isFavorite }

    suspend fun favorites(page: Int, perPage: Int = PAGE_SIZE): ApiResult<ListResponse<ListingDto>> =
        safeApiCall(json) { api.favoriteListings(page = page, perPage = perPage) }

    suspend fun report(id: Long, reason: ListingReportReason, note: String?): ApiResult<Unit> =
        safeApiCall(json) {
            api.reportListing(id, ReportListingRequest(reason.key, note?.trim()?.takeIf { it.isNotEmpty() })).orThrow()
        }

    // ---- The user's own listings ----

    /** [statuses] empty = every status. */
    suspend fun myListings(statuses: Set<ListingStatus> = emptySet(), page: Int, perPage: Int = PAGE_SIZE): ApiResult<ListResponse<MyListingDto>> =
        safeApiCall(json) {
            api.myListings(status = statuses.takeIf { it.isNotEmpty() }?.joinToString(",") { it.key }, page = page, perPage = perPage)
        }

    /** [photos] are the picked images, in order (the first is the cover), already scaled down. */
    suspend fun create(draft: ListingDraft, photos: List<ByteArray>, onProgress: ((Float) -> Unit)? = null): ApiResult<MyListingDto> =
        safeApiCall(json) {
            api.createListing(draft.toParts(), photos.map { ListingPhoto.New(it) }.toImageParts(onProgress)).data
        }

    /**
     * Edits a listing. [photos] null leaves the photos as they are; otherwise it is the full new list
     * in order. At least one of [draft] and [photos] must be given.
     */
    suspend fun update(id: Long, draft: ListingDraft?, photos: List<ListingPhoto>?, onProgress: ((Float) -> Unit)? = null): ApiResult<MyListingDto> {
        require(draft != null || photos != null) { "Nothing to update" }
        return safeApiCall(json) { api.updateListing(id, draft?.toParts().orEmpty(), photos?.toImageParts(onProgress)).data }
    }

    suspend fun markSold(id: Long): ApiResult<MyListingDto> = safeApiCall(json) { api.markListingSold(id).data }

    suspend fun renew(id: Long): ApiResult<MyListingDto> = safeApiCall(json) { api.renewListing(id).data }

    suspend fun delete(id: Long): ApiResult<Unit> =
        safeApiCall(json) { api.deleteListing(id).orThrow() }.also { if (it is ApiResult.Success) _changes.update { n -> n + 1 } }

    companion object {
        const val PAGE_SIZE = 20
        private const val PAGE_FILE = "first_page.json"
        private const val CATEGORIES_FILE = "categories.json"
    }
}
