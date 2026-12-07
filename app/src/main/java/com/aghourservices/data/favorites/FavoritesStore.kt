package com.aghourservices.data.favorites

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.aghourservices.data.remote.FirmDto
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

private val Context.favoritesDataStore by preferencesDataStore(name = "favorites")

/**
 * Firms the user saved, kept on this device only (the API has no favourites yet). Each entry is a
 * snapshot of the firm when it was saved, so the profile can list them without a request per firm;
 * opening one still loads the current firm. Newest first.
 *
 * Device-level like [com.aghourservices.data.settings.SettingsStore]: it survives logout. When the
 * server gets favourites, upload these ids once on sign-in (idempotent PUT) and treat this as a cache.
 */
class FavoritesStore(context: Context, private val json: Json, private val scope: CoroutineScope) {

    private val store = context.applicationContext.favoritesDataStore
    private val serializer = ListSerializer(FirmDto.serializer())

    val firms: StateFlow<List<FirmDto>> = store.data
        .map { prefs -> prefs[FIRMS]?.let { decode(it) }.orEmpty() }
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    val ids: StateFlow<Set<Long>> = firms
        .map { list -> list.mapTo(HashSet()) { it.id } }
        .stateIn(scope, SharingStarted.Eagerly, emptySet())

    fun toggle(firm: FirmDto) {
        scope.launch {
            store.edit { prefs ->
                val current = prefs[FIRMS]?.let { decode(it) }.orEmpty()
                val next = if (current.any { it.id == firm.id }) current.filterNot { it.id == firm.id }
                else listOf(firm) + current
                prefs[FIRMS] = json.encodeToString(serializer, next)
            }
        }
    }

    // A snapshot written by an older app version may not parse; start over rather than crash.
    private fun decode(raw: String): List<FirmDto>? = runCatching { json.decodeFromString(serializer, raw) }.getOrNull()

    private companion object {
        val FIRMS = stringPreferencesKey("firms")
    }
}
