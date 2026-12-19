package com.aghourservices.data.food

import com.aghourservices.BuildConfig
import com.aghourservices.data.remote.ApiErrorReporter
import com.aghourservices.data.remote.ApiResult
import com.aghourservices.data.remote.ErrorEnvelope
import com.aghourservices.data.remote.safeApiCall
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.Cache
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * What the Food Delivery tab asks DorfSys: the restaurants listed in Aghour, one restaurant, its
 * menu, and placing an order. DorfSys is another company's server, so it gets its own HTTP client:
 * no AuthInterceptor, never the Aghour token. Placing an order sends the DorfSys token from
 * [tokens] instead, a short-lived one our backend signs for that purpose only.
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
    private val tokens: DorfSysTokenProvider,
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
            if (BuildConfig.DEBUG) {
                // Debug builds skip the HTTP cache: every call goes to DorfSys.
                addInterceptor { chain -> chain.proceed(chain.request().newBuilder().header("Cache-Control", "no-cache").build()) }
                addInterceptor(HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC })
            }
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

    /**
     * One restaurant, picked out of [restaurants]: DorfSys has no route for one (the old
     * `public/restaurants/{slug}` is gone). A slug no longer listed is `not_found`.
     */
    suspend fun restaurant(slug: String, fresh: Boolean = false): ApiResult<Loaded<FoodRestaurantDto>> =
        when (val all = restaurants(fresh)) {
            is ApiResult.Failure -> all
            is ApiResult.Success -> all.data.data.firstOrNull { it.slug == slug }
                ?.let { ApiResult.Success(Loaded(it, all.data.offline)) }
                ?: ApiResult.Failure(RESTAURANT_GONE, code = CODE_NOT_FOUND)
        }

    /** The menu as DorfSys lists it: unavailable items, sizes and extras are already left out. */
    suspend fun menu(slug: String, fresh: Boolean = false): ApiResult<Loaded<FoodMenuDto>> =
        load(fresh) { api, cache -> api.menu(slug, cache) }

    /**
     * Places the order. This is the one repository call that does not answer [ApiResult]: checkout
     * branches on more than a message (the items DorfSys refused, `Retry-After`), and above all on
     * whether an order may exist, which decides if the next attempt may change the body.
     *
     * A DorfSys `401 unauthorized` (a stale or rotated token) gets a fresh token and one more try
     * with the same [idempotencyKey]: if the first one got through after all, DorfSys answers with
     * that order. OkHttp may also resend the POST on a broken connection; the key makes that safe.
     */
    suspend fun placeOrder(slug: String, order: FoodOrderRequest, idempotencyKey: String): PlaceOrderResult {
        val api = api() ?: return PlaceOrderResult.NotSent(NOT_CONFIGURED)
        repeat(2) { attempt ->
            val token = when (val t = tokens.token()) {
                is ApiResult.Success -> t.data
                // Nothing went to DorfSys this time; an earlier attempt may still have.
                is ApiResult.Failure -> return PlaceOrderResult.NotSent(t.message, code = t.code)
            }
            val result = try {
                PlaceOrderResult.Placed(api.placeOrder(slug, "Bearer $token", idempotencyKey, order).trackingToken)
            } catch (e: HttpException) {
                orderFailure(e)
            } catch (e: IOException) {
                PlaceOrderResult.Ambiguous(NETWORK_ERROR)
            } catch (e: SerializationException) {
                // A 2xx we can't read: the order was most likely made.
                ApiErrorReporter.report(e)
                PlaceOrderResult.Ambiguous(UNREADABLE_ANSWER)
            }
            if (result is PlaceOrderResult.Rejected && result.code == CODE_UNAUTHORIZED && attempt == 0) {
                tokens.invalidate()
            } else {
                return result
            }
        }
        error("unreachable: the second attempt always returns")
    }

    /** A 4xx in DorfSys's error shape is a refusal (no order); anything else may hide an order. */
    private fun orderFailure(e: HttpException): PlaceOrderResult {
        val raw = runCatching { e.response()?.errorBody()?.string() }.getOrNull()
        val body = raw?.let { runCatching { json.decodeFromString<ErrorEnvelope>(it).error }.getOrNull() }
        if (e.code() >= 500 || body == null) return PlaceOrderResult.Ambiguous(SERVER_ERROR)
        fun list(key: String) = (body.details?.get(key) as? JsonArray).orEmpty().mapNotNull { it as? JsonPrimitive }
        return PlaceOrderResult.Rejected(
            message = body.message,
            code = body.code,
            itemIds = list("items").mapNotNull { it.longOrNull }.toSet(),
            fields = list("fields").map { it.content }.toSet(),
            // DorfSys sends seconds (a minute for too many pending orders, until tomorrow for the daily cap).
            retryAfterSeconds = e.response()?.headers()?.get("Retry-After")?.trim()?.toLongOrNull(),
        )
    }

    /**
     * The user's orders, newest first. These routes answer `Cache-Control: private, no-store`, so the
     * HTTP disk cache never keeps them: personal data stays off the disk and a status is never stale.
     */
    suspend fun myOrders(before: String? = null): ApiResult<FoodMyOrdersResponse> =
        authed { api, auth -> api.myOrders(auth, before) }

    /** One order by its tracking token (a token that is not the user's is `not_found`). Not cached, like [myOrders]. */
    suspend fun order(trackingToken: String): ApiResult<FoodOrderDto> =
        authed { api, auth -> api.order(trackingToken, auth) }

    /** The driver's first name and latest position; `404 not_found` once the order is not out for delivery. */
    suspend fun tracking(trackingToken: String): ApiResult<FoodTrackingDto> =
        authed { api, auth -> api.tracking(trackingToken, auth).data }

    /**
     * Cancels one of the user's orders while it is still `pending`; DorfSys answers `not_cancellable`
     * once the restaurant has moved it on. Takes the DorfSys token, like the other order routes.
     */
    suspend fun cancelOrder(trackingToken: String): ApiResult<FoodOrderDto> =
        authed { api, auth -> api.cancelOrder(trackingToken, auth) }

    /**
     * A call that needs the DorfSys token. A `401 unauthorized` (stale or rotated token) gets a fresh
     * token and one more try, the same rule [placeOrder] follows.
     */
    private suspend fun <T> authed(call: suspend (DorfSysApi, String) -> T): ApiResult<T> {
        val api = api() ?: return ApiResult.Failure(NOT_CONFIGURED)
        repeat(2) { attempt ->
            val token = when (val t = tokens.token()) {
                is ApiResult.Success -> t.data
                is ApiResult.Failure -> return t
            }
            val result = safeApiCall(json) { call(api, "Bearer $token") }
            if (result is ApiResult.Failure && result.code == CODE_UNAUTHORIZED && attempt == 0) {
                tokens.invalidate()
            } else {
                return result
            }
        }
        error("unreachable: the second attempt always returns")
    }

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
        const val RESTAURANT_GONE = "المطعم ده مش موجود دلوقتي. ارجع للقائمة."
        const val NETWORK_ERROR = "النت فصل قبل ما نتأكد إن الطلب وصل. جرّب تاني، ومش هيتطلب مرتين."
        const val SERVER_ERROR = "المطعم ماردّش. جرّب تاني، ومش هيتطلب مرتين."
        const val UNREADABLE_ANSWER = "مش متأكدين إن الطلب وصل. جرّب تاني، ومش هيتطلب مرتين."
        const val CODE_UNAUTHORIZED = "unauthorized"
    }
}

/** DorfSys error codes the order screen branches on. */
const val CODE_NOT_CANCELLABLE = "not_cancellable"
const val CODE_NOT_FOUND = "not_found"

/** What placing an order came to. */
sealed interface PlaceOrderResult {
    data class Placed(val trackingToken: String) : PlaceOrderResult

    /**
     * Never reached DorfSys: no DorfSys server configured, or no DorfSys token (the backend refused
     * it, [code] `feature_unavailable` / `ordering_unavailable`, or no network). This attempt made
     * no order, but says nothing about an earlier one, so the key stays.
     */
    data class NotSent(val message: String, val code: String? = null) : PlaceOrderResult

    /**
     * DorfSys refused it: **no order exists** under this key, so the user may change the cart or the
     * address and send again under a new Idempotency-Key. [code] is DorfSys's
     * (`restaurant_closed`, `item_unavailable`, …).
     */
    data class Rejected(
        val message: String,
        val code: String? = null,
        /** `details.items`: the menu items DorfSys refused. */
        val itemIds: Set<Long> = emptySet(),
        /** `details.fields`: the request fields at fault, e.g. `phone` (the account's) or `delivery_address`. */
        val fields: Set<String> = emptySet(),
        val retryAfterSeconds: Long? = null,
    ) : PlaceOrderResult

    /**
     * No clear answer (the network dropped, a 5xx): the order **may exist**. The next attempt must
     * send the same body under the same Idempotency-Key, so DorfSys returns that order rather
     * than make a second one.
     */
    data class Ambiguous(val message: String) : PlaceOrderResult
}
