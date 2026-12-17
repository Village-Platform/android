package com.aghourservices.data.food

import com.aghourservices.BuildConfig
import com.aghourservices.data.remote.ApiResult
import com.aghourservices.data.remote.safeApiCall
import kotlinx.serialization.json.Json
import okhttp3.Cache
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * What the Food Delivery tab reads from DorfSys: the restaurants listed in Aghour, one restaurant,
 * and its menu. DorfSys is another company's server, so it gets its own HTTP client: no
 * AuthInterceptor, no Aghour token, no guest token (placing an order, #74, adds a DorfSys token).
 *
 * The client keeps an HTTP disk cache. DorfSys sends `Cache-Control: public, max-age=60` and an
 * ETag, so a menu opened twice in a minute costs no request, and after that OkHttp asks again with
 * `If-None-Match` and gets a body-less 304 when nothing changed. With no network the last answer
 * is shown, marked [Loaded.offline].
 *
 * [baseUrl] is `dorfsys_api_url` from app_config, read on each call: the server can move without
 * an app release.
 */
class FoodRepository(
    private val json: Json,
    cacheDir: File,
    private val baseUrl: () -> String?,
) {
    /** A result and whether it came from the disk cache because the network failed. */
    data class Loaded<T>(val data: T, val offline: Boolean = false)

    private val okHttp = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .cache(Cache(cacheDir, CACHE_BYTES))
        .addInterceptor { chain ->
            // DorfSys's error messages come in the language asked for.
            chain.proceed(chain.request().newBuilder().header("Accept-Language", "ar").build())
        }
        .apply {
            if (BuildConfig.DEBUG) addInterceptor(HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC })
        }
        .build()

    @Volatile private var api: Pair<String, DorfSysApi>? = null

    /** The API for the current base URL, rebuilt only when app_config names another server. */
    private fun api(): DorfSysApi? {
        val url = baseUrl()?.trim()?.takeIf { it.isNotEmpty() }?.let { it.trimEnd('/') + "/" } ?: return null
        api?.let { (cachedUrl, cached) -> if (cachedUrl == url) return cached }
        val created = runCatching {
            Retrofit.Builder()
                .baseUrl(url)
                .client(okHttp)
                .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
                .build()
                .create(DorfSysApi::class.java)
        }.getOrNull() ?: return null // not a URL: treated like no server
        api = url to created
        return created
    }

    /** Restaurants listed in Aghour, open ones first. [fresh]: pull to refresh, skips the 60 s cache. */
    suspend fun restaurants(fresh: Boolean = false): ApiResult<Loaded<List<FoodRestaurantDto>>> =
        load(fresh) { api, cache -> api.restaurants(cache).restaurants.sortedByDescending { it.canOrder } }

    suspend fun restaurant(slug: String, fresh: Boolean = false): ApiResult<Loaded<FoodRestaurantDto>> =
        load(fresh) { api, cache -> api.restaurant(slug, cache) }

    /** The menu as DorfSys lists it: unavailable items, sizes and extras are already left out. */
    suspend fun menu(slug: String, fresh: Boolean = false): ApiResult<Loaded<FoodMenuDto>> =
        load(fresh) { api, cache -> api.menu(slug, cache) }

    /**
     * Asks the network (revalidating when [fresh]); if there is no answer at all, the copy on disk,
     * however old, as [Loaded.offline]. A server error is shown as is, never hidden behind a stale copy.
     */
    private suspend fun <T> load(fresh: Boolean, call: suspend (DorfSysApi, String?) -> T): ApiResult<Loaded<T>> {
        val api = api() ?: return ApiResult.Failure(NOT_CONFIGURED)
        val live = safeApiCall(json) { Loaded(call(api, if (fresh) "no-cache" else null)) }
        val noNetwork = live is ApiResult.Failure && live.httpStatus == null && live.code == null
        if (!noNetwork) return live
        val saved = safeApiCall(json) { Loaded(call(api, "only-if-cached, max-stale=$MAX_STALE_SECONDS"), offline = true) }
        return if (saved is ApiResult.Success) saved else live
    }

    private companion object {
        const val CACHE_BYTES = 5L * 1024 * 1024
        const val MAX_STALE_SECONDS = 7 * 24 * 60 * 60
        const val NOT_CONFIGURED = "توصيل الأكل مش متاح دلوقتي."
    }
}
