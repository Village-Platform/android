package com.aghourservices.data.remote

import com.aghourservices.BuildConfig
import com.aghourservices.data.session.SessionStore
import okhttp3.Interceptor
import okhttp3.Response

/**
 * This app's type as the server names it (backend Device::APP_PLATFORMS: android, ios and web are the
 * PWA). Sent with the push device and on every API call.
 */
const val APP_PLATFORM = "android"

/**
 * Adds the bearer token, installation ID, the app's platform and version, and asks the API for Arabic
 * messages. If the server rejects our token (401), the local session is cleared.
 *
 * The platform and version go on every call, as the PWA sends them: the server counts requests by them
 * (X-App-Platform, X-App-Version) and its feature-flag rules match on them (X-Platform, X-App-Version)
 * before this install has registered its push device.
 */
class AuthInterceptor(
    private val session: SessionStore,
    private val guestTokenProvider: () -> String?,
    private val installationIdProvider: () -> String?,
    private val onUnauthorized: () -> Unit,
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val requestUrl = chain.request().url.encodedPath
        val isAuthEndpoint = requestUrl.contains("auth/guest") || requestUrl.contains("auth/login") || requestUrl.contains("auth/register")

        var token = session.token.value
        if (!isAuthEndpoint && token == null && session.user.value == null) {
            token = guestTokenProvider()
        }

        val installationId = installationIdProvider()
        val request = chain.request().newBuilder()
            .header("Accept", "application/json")
            .header("Accept-Language", "ar")
            .header("X-App-Platform", APP_PLATFORM)
            .header("X-Platform", APP_PLATFORM)
            .header("X-App-Version", BuildConfig.VERSION_NAME)
            .apply {
                if (token != null) header("Authorization", "Bearer $token")
                if (installationId != null) header("X-Installation-Id", installationId)
            }
            .build()

        val response = chain.proceed(request)
        // Only when the rejected token is still the session's: a request that was in flight while
        // the password changed carries the revoked token, but the session already holds the new one.
        val current = session.token.value
        if (response.code == 401 && token != null && (current == null || current == token)) onUnauthorized()
        return response
    }
}
