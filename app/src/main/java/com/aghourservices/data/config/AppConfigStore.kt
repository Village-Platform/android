package com.aghourservices.data.config

import android.content.Context
import android.os.SystemClock
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.aghourservices.data.remote.AghourApi
import com.aghourservices.data.remote.ApiResult
import com.aghourservices.data.remote.AppConfigDto
import com.aghourservices.data.remote.safeApiCall
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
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
 */
class AppConfigStore(
    context: Context,
    private val api: AghourApi,
    private val json: Json,
    private val scope: CoroutineScope,
) {
    private val store = context.applicationContext.appConfigDataStore

    val config: StateFlow<AppConfigDto?> = store.data
        .map { prefs -> prefs[CONFIG]?.let { saved -> runCatching { json.decodeFromString<AppConfigDto>(saved) }.getOrNull() } ?: AppConfigDto() }
        .stateIn(scope, SharingStarted.Eagerly, null)

    @Volatile private var lastFetch = 0L

    /** Asks the server again, at most every 5 minutes (the API caches its answer for that long). */
    fun refresh() {
        val now = SystemClock.elapsedRealtime()
        if (lastFetch != 0L && now - lastFetch < REFRESH_MS) return
        lastFetch = now
        scope.launch {
            when (val result = safeApiCall(json) { api.appConfig().data }) {
                is ApiResult.Success -> store.edit { it[CONFIG] = json.encodeToString(AppConfigDto.serializer(), result.data) }
                is ApiResult.Failure -> lastFetch = 0L // keep the saved copy; try again next time
            }
        }
    }

    private companion object {
        const val REFRESH_MS = 5 * 60 * 1000L
        val CONFIG = stringPreferencesKey("config_json")
    }
}
