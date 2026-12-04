package com.aghourservices.data.repository

import com.aghourservices.data.remote.AghourApi
import com.aghourservices.data.remote.ApiResult
import com.aghourservices.data.remote.ArticleDto
import com.aghourservices.data.remote.CategoryDto
import com.aghourservices.data.remote.FirmDto
import com.aghourservices.data.remote.FirmAdDto
import com.aghourservices.data.remote.HomeBannerDto
import com.aghourservices.data.remote.ListResponse
import com.aghourservices.data.remote.PublicUserDto
import com.aghourservices.data.remote.safeApiCall
import kotlinx.serialization.json.Json
import com.aghourservices.BuildConfig
import okhttp3.HttpUrl.Companion.toHttpUrl

/** Public browsing data: categories, firms and news. */
class CatalogRepository(private val api: AghourApi, private val json: Json) {

    @Volatile private var cachedCategories: List<CategoryDto>? = null

    /**
     * Categories (with their icon keys) are needed by almost every screen to draw icons, and they
     * rarely change, so they are kept in memory for the app's lifetime. [refresh] re-fetches them.
     */
    suspend fun categories(refresh: Boolean = false): ApiResult<List<CategoryDto>> {
        cachedCategories?.takeIf { !refresh }?.let { return ApiResult.Success(it) }
        return safeApiCall(json) { api.categories().data }
            .also { if (it is ApiResult.Success) cachedCategories = it.data }
    }

    suspend fun homeBanners(): ApiResult<List<com.aghourservices.ui.home.HomeBannerItem>> =
        safeApiCall(json) { api.homeBanners().data }
            .mapData { banners ->
                banners.sortedBy(HomeBannerDto::position).map { banner ->
                    com.aghourservices.ui.home.HomeBannerItem(
                        id = banner.id.toString(),
                        imageUrl = resolveImageUrl(banner.imageUrl),
                        title = banner.title,
                        description = banner.description,
                        destination = banner.destination?.takeIf(String::isNotBlank),
                    )
                }
            }

    suspend fun firmAds(): ApiResult<List<com.aghourservices.ui.home.HomeAdItem>> =
        safeApiCall(json) { api.firmAds().data }
            .mapData { ads ->
                ads.sortedBy(FirmAdDto::position).map { ad ->
                    val firm = ad.firm
                    com.aghourservices.ui.home.HomeAdItem(
                        firm = FirmDto(
                            id = firm.id,
                            name = firm.name,
                            description = firm.description,
                            phone = firm.phone,
                            whatsapp = firm.whatsapp,
                            address = firm.address,
                            latitude = firm.latitude,
                            longitude = firm.longitude,
                            workingHours = firm.workingHours,
                            category = firm.category,
                            // Ads expose public firms, and this endpoint omits the status property.
                        ),
                    )
                }
            }

    private fun resolveImageUrl(path: String): String =
        BuildConfig.API_BASE_URL.toHttpUrl().resolve(path)?.toString() ?: path

    private inline fun <T, R> ApiResult<T>.mapData(transform: (T) -> R): ApiResult<R> = when (this) {
        is ApiResult.Success -> ApiResult.Success(transform(data))
        is ApiResult.Failure -> this
    }

    suspend fun categoryFirms(categoryId: Long, query: String?, page: Int): ApiResult<ListResponse<FirmDto>> =
        safeApiCall(json) { api.categoryFirms(categoryId, query?.takeIf { it.isNotBlank() }, page) }

    /** Explore: all visible firms, filtered by name and/or category. */
    suspend fun firms(query: String?, categoryId: Long?, page: Int, perPage: Int = 20): ApiResult<ListResponse<FirmDto>> =
        safeApiCall(json) {
            api.firms(query = query?.trim()?.takeIf { it.isNotEmpty() }, categoryId = categoryId, page = page, perPage = perPage)
        }

    /** Home's featured section: a random sample of visible firms, different on every load. Not pageable. */
    suspend fun featuredFirms(count: Int): ApiResult<ListResponse<FirmDto>> =
        safeApiCall(json) { api.firms(page = 1, perPage = count, sort = "random") }

    suspend fun firm(id: Long): ApiResult<FirmDto> =
        safeApiCall(json) { api.firm(id).data }

    suspend fun articles(page: Int, perPage: Int = 20, kind: String? = null): ApiResult<ListResponse<ArticleDto>> =
        safeApiCall(json) { api.articles(kind = kind, page = page, perPage = perPage) }

    suspend fun article(id: Long): ApiResult<ArticleDto> =
        safeApiCall(json) { api.article(id).data }

    /** Someone's public profile; a Failure with httpStatus 404 when it is not public. */
    suspend fun userProfile(id: Long): ApiResult<PublicUserDto> =
        safeApiCall(json) { api.user(id).data }

    suspend fun ownerFirms(ownerId: Long, page: Int, perPage: Int = 20): ApiResult<ListResponse<FirmDto>> =
        safeApiCall(json) { api.firms(ownerId = ownerId, page = page, perPage = perPage) }

    suspend fun authorArticles(authorId: Long, page: Int, perPage: Int = 20): ApiResult<ListResponse<ArticleDto>> =
        safeApiCall(json) { api.articles(authorId = authorId, page = page, perPage = perPage) }
}
