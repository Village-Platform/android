package com.aghourservices.data.repository

import com.aghourservices.data.remote.AghourApi
import com.aghourservices.data.remote.ApiResult
import com.aghourservices.data.remote.ListResponse
import com.aghourservices.data.remote.SavedSearchBody
import com.aghourservices.data.remote.SavedSearchDto
import com.aghourservices.data.remote.SavedSearchFields
import com.aghourservices.data.remote.WantedContactDto
import com.aghourservices.data.remote.WantedDeal
import com.aghourservices.data.remote.WantedRequestBody
import com.aghourservices.data.remote.WantedRequestDto
import com.aghourservices.data.remote.WantedRequestFields
import com.aghourservices.data.remote.WantedStatus
import com.aghourservices.data.remote.safeApiCall
import kotlinx.serialization.json.Json

/** What a resident asks for in a wanted request. [attributes] as in [ListingDraft.attributes], none required. */
data class WantedDraft(
    val categoryId: Long,
    val deal: WantedDeal,
    val title: String,
    val details: String? = null,
    val budgetMax: Long? = null,
    val areaMin: Double? = null,
    val areaMax: Double? = null,
    val areaUnit: AreaUnit = AreaUnit.M2,
    val attributes: Map<String, String> = emptyMap(),
) {
    fun toBody(): WantedRequestBody = WantedRequestBody(
        WantedRequestFields(
            categoryId = categoryId,
            dealType = deal.key,
            title = title.trim(),
            details = details?.trim()?.takeIf { it.isNotEmpty() },
            budgetMax = budgetMax,
            areaMin = areaMin,
            areaMax = areaMax,
            areaUnit = areaUnit.key,
            attributes = attributes.mapValues { it.value.trim() }.filterValues { it.isNotEmpty() },
        ),
    )
}

/**
 * The real estate section's own features: wanted requests and saved searches.
 * Listings themselves go through [MarketplaceRepository]. Contract: docs/real-estate-api.md.
 */
class RealEstateRepository(private val api: AghourApi, private val json: Json) {

    // ---- Wanted requests ----

    /** [categoryId] a sub-type or the whole section; [deal] null for both. */
    suspend fun wantedRequests(categoryId: Long? = null, deal: WantedDeal? = null, page: Int): ApiResult<ListResponse<WantedRequestDto>> =
        safeApiCall(json) {
            val filters = buildMap {
                categoryId?.let { put("category_id", it.toString()) }
                deal?.let { put("deal_type", it.key) }
            }
            api.wantedRequests(filters, page = page)
        }

    suspend fun wantedRequest(id: Long): ApiResult<WantedRequestDto> = safeApiCall(json) { api.wantedRequest(id).data }

    suspend fun createWanted(draft: WantedDraft): ApiResult<WantedRequestDto> =
        safeApiCall(json) { api.createWantedRequest(draft.toBody()).data }

    /** "I have it": the requester's phone and a WhatsApp link with the message in it. */
    suspend fun wantedContact(id: Long): ApiResult<WantedContactDto> = safeApiCall(json) { api.wantedRequestContact(id).data }

    /** [statuses] empty = every status. */
    suspend fun myWanted(statuses: Set<WantedStatus> = emptySet(), page: Int): ApiResult<ListResponse<WantedRequestDto>> =
        safeApiCall(json) { api.myWantedRequests(statuses.takeIf { it.isNotEmpty() }?.joinToString(",") { it.key }, page = page) }

    suspend fun closeWanted(id: Long): ApiResult<WantedRequestDto> = safeApiCall(json) { api.closeWantedRequest(id).data }

    // ---- Saved searches ----

    suspend fun savedSearches(page: Int = 1): ApiResult<ListResponse<SavedSearchDto>> = safeApiCall(json) { api.savedSearches(page = page) }

    /** From the market's current filters; [label] null lets the server name it (the sub-type and the deal). */
    suspend fun saveSearch(filters: ListingFilters, label: String? = null): ApiResult<SavedSearchDto> {
        val categoryId = requireNotNull(filters.categoryId) { "A saved search needs a real estate category" }
        return safeApiCall(json) {
            api.createSavedSearch(
                SavedSearchBody(SavedSearchFields(categoryId = categoryId, label = label?.trim()?.takeIf { it.isNotEmpty() }, filters = filters.toSavedFilters())),
            ).data
        }
    }

    suspend fun setSavedSearchEnabled(id: Long, enabled: Boolean): ApiResult<SavedSearchDto> =
        safeApiCall(json) { api.updateSavedSearch(id, SavedSearchBody(SavedSearchFields(isEnabled = enabled))).data }

    suspend fun renameSavedSearch(id: Long, label: String): ApiResult<SavedSearchDto> =
        safeApiCall(json) { api.updateSavedSearch(id, SavedSearchBody(SavedSearchFields(label = label.trim()))).data }

    suspend fun deleteSavedSearch(id: Long): ApiResult<Unit> = safeApiCall(json) { api.deleteSavedSearch(id).orThrow() }

    private val _marketSearch = kotlinx.coroutines.flow.MutableStateFlow<ListingFilters?>(null)

    /** A saved search to show in the market tab; the market takes it with [takeMarketSearch]. */
    val marketSearch: kotlinx.coroutines.flow.StateFlow<ListingFilters?> = _marketSearch

    fun showInMarket(filters: ListingFilters) { _marketSearch.value = filters }

    fun takeMarketSearch(): ListingFilters? = _marketSearch.value.also { _marketSearch.value = null }

    /** Call when showing its results: new_matches_count starts again from 0. */
    suspend fun openSavedSearch(id: Long): ApiResult<SavedSearchDto> = safeApiCall(json) { api.openSavedSearch(id).data }
}
