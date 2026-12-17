package com.aghourservices.data.repository

import com.aghourservices.data.remote.HomeBannerDto
import com.aghourservices.data.remote.AghourApi
import com.aghourservices.data.remote.ApiResult
import com.aghourservices.data.remote.ArticleDto
import com.aghourservices.data.remote.CategoryDto
import com.aghourservices.data.remote.FirmDto
import com.aghourservices.data.remote.HomeArticleDto
import com.aghourservices.data.remote.HomeDto
import com.aghourservices.data.remote.HomeListingDto
import com.aghourservices.data.remote.HomeNewsDto
import com.aghourservices.data.remote.ListResponse
import com.aghourservices.data.remote.PublicUserDto
import com.aghourservices.data.remote.safeApiCall
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Public browsing data: the home screen, categories, firms and news. [offlineDir] keeps the last
 * home screen, shown first on the next start and when the network is down.
 */
class CatalogRepository(private val api: AghourApi, private val json: Json, private val offlineDir: File? = null) {

    /**
     * GET /home. A success is saved for [savedHome]. A server without that endpoint yet (404) gets
     * the screen built from the older per-section endpoints instead, so the app keeps working against
     * a server deployed before it.
     */
    /** The main banners; a failure just means none are shown. */
    suspend fun homeBanners(): ApiResult<List<HomeBannerDto>> =
        safeApiCall(json) { api.homeBanners().data }

    suspend fun home(): ApiResult<HomeDto> =
        safeApiCall(json) { api.home().data }.let { result ->
            if (result is ApiResult.Failure && result.httpStatus == 404) homeFromSections() else result
        }.also { result ->
            if (result is ApiResult.Success) {
                withContext(Dispatchers.IO) {
                    offlineDir?.let { dir -> runCatching { dir.mkdirs(); dir.resolve(HOME_FILE).writeText(json.encodeToString(HomeDto.serializer(), result.data)) } }
                }
            }
        }

    /**
     * The home screen from categories, featured firms and articles, as before GET /home existed.
     * Categories are required (their failure is the result); firms and news are optional sections.
     * The market row (optional too) comes from the market's own list; emergency numbers have no
     * older endpoint, so they stay empty.
     */
    private suspend fun homeFromSections(): ApiResult<HomeDto> = coroutineScope {
        val categories = async { categories() }
        val firms = async { featuredFirms(count = 6) }
        val news = async { articles(page = 1, perPage = 4) }
        val market = async { safeApiCall(json) { api.listings(perPage = 6) } }
        when (val cats = categories.await()) {
            is ApiResult.Failure -> cats
            is ApiResult.Success -> {
                val articles = (news.await() as? ApiResult.Success)?.data?.data.orEmpty()
                ApiResult.Success(
                    HomeDto(
                        categories = cats.data,
                        featuredBusinesses = (firms.await() as? ApiResult.Success)?.data?.data.orEmpty(),
                        newInMarket = (market.await() as? ApiResult.Success)?.data?.data.orEmpty().map {
                            HomeListingDto(
                                id = it.id,
                                title = it.title,
                                coverThumbUrl = it.coverThumbUrl,
                                price = it.price,
                                priceType = it.priceType,
                                createdAt = it.createdAt,
                            )
                        },
                        latestNews = HomeNewsDto(
                            featured = articles.firstOrNull(),
                            items = articles.drop(1).map { HomeArticleDto(id = it.id, title = it.title, kind = it.kind, publishedAt = it.publishedAt) },
                        ),
                    ),
                )
            }
        }
    }

    /** The last home screen saved by [home], or null. */
    suspend fun savedHome(): HomeDto? = withContext(Dispatchers.IO) {
        offlineDir?.resolve(HOME_FILE)?.takeIf { it.exists() }
            ?.let { file -> runCatching { json.decodeFromString(HomeDto.serializer(), file.readText()) }.getOrNull() }
    }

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

    suspend fun categoryFirms(categoryId: Long, query: String?, page: Int): ApiResult<ListResponse<FirmDto>> =
        safeApiCall(json) { api.categoryFirms(categoryId, query?.takeIf { it.isNotBlank() }, page) }

    /** Explore: all visible firms, filtered by name, category and open right now. */
    /** [categoryIds]: any of these categories (Explore's filter sheet); empty = every category. */
    suspend fun firms(
        query: String?,
        categoryId: Long?,
        page: Int,
        perPage: Int = 20,
        openNow: Boolean = false,
        categoryIds: Set<Long> = emptySet(),
    ): ApiResult<ListResponse<FirmDto>> =
        safeApiCall(json) {
            api.firms(
                query = query?.trim()?.takeIf { it.isNotEmpty() },
                categoryId = categoryId,
                page = page,
                perPage = perPage,
                openNow = openNow.takeIf { it },
                categoryIds = categoryIds.sorted().takeIf { it.isNotEmpty() },
            )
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

    private companion object {
        const val HOME_FILE = "home.json"
    }
    /** Someone's public profile; a Failure with httpStatus 404 when it is not public. */
    suspend fun userProfile(id: Long): ApiResult<PublicUserDto> =
        safeApiCall(json) { api.user(id).data }

    suspend fun ownerFirms(ownerId: Long, page: Int, perPage: Int = 20): ApiResult<ListResponse<FirmDto>> =
        safeApiCall(json) { api.firms(ownerId = ownerId, page = page, perPage = perPage) }

    suspend fun authorArticles(authorId: Long, page: Int, perPage: Int = 20): ApiResult<ListResponse<ArticleDto>> =
        safeApiCall(json) { api.articles(authorId = authorId, page = page, perPage = perPage) }
}
