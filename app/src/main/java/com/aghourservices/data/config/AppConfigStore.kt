package com.aghourservices.data.config

import android.content.Context
import android.os.SystemClock
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.aghourservices.BuildConfig
import com.aghourservices.data.remote.AghourApi
import com.aghourservices.data.remote.ApiResult
import com.aghourservices.data.remote.AppConfigDto
import com.aghourservices.data.remote.safeApiCall
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

private val Context.appConfigDataStore by preferencesDataStore(name = "app_config")

/**
 * What the dashboard sets for the apps (GET app_config): feature flags, the optional support
 * accounts, the contact links and the minimum Android version. Read on every app start (at most
 * every 5 minutes) and kept on disk, so an offline launch shows what the server last said.
 *
 * Everything fails closed: until the server has answered once, [config] is an empty [AppConfigDto]
 * (no flags, no support accounts, no contact links, no forced update). It is null only while the saved
 * copy loads from disk.
 *
 * The answer depends on who asks: `features` is worked out on the server from the token (rollout
 * rules such as `user_ids` in its config/feature_flags.yml). So a change of [sessionToken] (the saved
 * token read from disk at launch, a sign-in, a sign-out) asks again at once, past the 5-minute limit,
 * and drops any answer still on its way for the previous caller.
 */
class AppConfigStore(
    context: Context,
    private val api: AghourApi,
    private val json: Json,
    private val scope: CoroutineScope,
    sessionToken: StateFlow<String?>,
) {
    private val store = context.applicationContext.appConfigDataStore

    val config: StateFlow<AppConfigDto?> = store.data
        .map { prefs -> prefs[CONFIG]?.let { saved -> runCatching { json.decodeFromString<AppConfigDto>(saved) }.getOrNull() } ?: AppConfigDto() }
        .stateIn(scope, SharingStarted.Eagerly, null)

    private val lock = Any()
    private var lastFetch = 0L
    private var fetch: Job? = null

    init {
        // The first value is the StateFlow's placeholder (null) before the session is read from disk.
        // A cold start's onStart fetch can go out in that window with a guest token; the saved user
        // token arriving here asks again for that user.
        scope.launch { sessionToken.drop(1).collect { refresh(force = true) } }
    }

    /**
     * Asks the server again, at most every 5 minutes (the API caches its answer for that long),
     * unless [force]d because the caller changed. Debug builds never wait: every start asks.
     */
    fun refresh(force: Boolean = false) = synchronized(lock) {
        val now = SystemClock.elapsedRealtime()
        if (!force && !BuildConfig.DEBUG && lastFetch != 0L && now - lastFetch < REFRESH_MS) return@synchronized
        lastFetch = now
        // Answers for an earlier caller must not land after this one's.
        fetch?.cancel()
        fetch = scope.launch {
            val result = safeApiCall(json) { api.appConfig().data }
            // Superseded: a cancelled call comes back as a network Failure; leave the newer fetch be.
            ensureActive()
            when (result) {
                is ApiResult.Success -> store.edit { it[CONFIG] = json.encodeToString(AppConfigDto.serializer(), result.data) }
                is ApiResult.Failure -> synchronized(lock) { lastFetch = 0L } // keep the saved copy; try again next time
            }
        }
    }

    private companion object {
        const val REFRESH_MS = 5 * 60 * 1000L
        val CONFIG = stringPreferencesKey("config_json")
    }
}
