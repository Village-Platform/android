package com.aghourservices.data.food

import com.aghourservices.data.remote.AghourApi
import com.aghourservices.data.remote.ApiResult
import com.aghourservices.data.remote.safeApiCall
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import java.time.OffsetDateTime

/**
 * The DorfSys token: a JWT our backend signs for the signed-in user (`POST dorfsys/token`), which
 * DorfSys checks to take an order from them. It lives 15 minutes and is kept **in memory only**:
 * nothing on disk to steal, and a new process simply asks again.
 *
 * [token] answers from memory while the token has more than a minute left, and otherwise asks the
 * backend. The [Mutex] makes callers that arrive together share one request (single flight)
 * instead of each signing a token. [invalidate] drops it after DorfSys answered `401 unauthorized`
 * (a key rotated, a clock off): the next [token] gets a fresh one.
 *
 * The backend's own failures come back as is: 401 for a guest (the AuthInterceptor then signs out),
 * 403 `feature_unavailable` outside the food_ordering rollout, 503 `ordering_unavailable`.
 */
class DorfSysTokenProvider(
    private val api: AghourApi,
    private val json: Json,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private data class Held(val token: String, val expiresAtMillis: Long)

    private val mutex = Mutex()
    @Volatile private var held: Held? = null

    suspend fun token(): ApiResult<String> = mutex.withLock {
        held?.takeIf { it.expiresAtMillis - now() > REFRESH_MARGIN_MILLIS }?.let { return ApiResult.Success(it.token) }
        when (val result = safeApiCall(json) { api.dorfsysToken().data }) {
            is ApiResult.Failure -> result
            is ApiResult.Success -> {
                val expiresAt = runCatching { OffsetDateTime.parse(result.data.expiresAt).toInstant().toEpochMilli() }
                    // Unreadable: use it for this request only, ask again next time.
                    .getOrDefault(now())
                held = Held(result.data.token, expiresAt)
                ApiResult.Success(result.data.token)
            }
        }
    }

    fun invalidate() {
        held = null
    }

    private companion object {
        const val REFRESH_MARGIN_MILLIS = 60_000L
    }
}
