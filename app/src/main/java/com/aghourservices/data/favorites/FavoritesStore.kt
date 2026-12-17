package com.aghourservices.data.favorites

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.aghourservices.data.remote.ApiResult
import com.aghourservices.data.repository.EngagementRepository
import com.aghourservices.data.repository.FavoriteKind
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

private val Context.favoritesDataStore by preferencesDataStore(name = "favorites")

/**
 * Firms saved on this device by app versions before favorites moved to the server. Read once, on the
 * first sign-in after the update: each firm is saved on the server (idempotent), then the local copy
 * is deleted. Nothing is stored on the device any more.
 */
class LegacyFavorites(context: Context, private val json: Json) {

    private val store = context.applicationContext.favoritesDataStore

    /**
     * Uploads the old device favorites for the signed-in user, oldest first so the server's "latest
     * saved first" keeps the order the user saw. Each one saved (or gone: 404) leaves the device. It
     * stops at the first other failure (offline, or the server's 30-a-minute limit) and keeps the
     * rest for the next sign-in or app start, so a long list goes up over a few runs.
     */
    suspend fun uploadTo(engagement: EngagementRepository) {
        val raw = store.data.first()[FIRMS] ?: return
        val entries = runCatching { json.parseToJsonElement(raw) as JsonArray }.getOrNull().orEmpty()
        val pending = entries.reversed().toMutableList()
        while (pending.isNotEmpty()) {
            val id = runCatching { pending.first().jsonObject["id"]?.jsonPrimitive?.longOrNull }.getOrNull()
            if (id != null) {
                val result = engagement.setFavorite(FavoriteKind.Firm, id, true)
                if (result is ApiResult.Failure && result.httpStatus != 404) break
            }
            pending.removeAt(0)
        }
        store.edit {
            if (pending.isEmpty()) it.remove(FIRMS) else it[FIRMS] = JsonArray(pending.reversed()).toString()
        }
    }

    private companion object {
        val FIRMS = stringPreferencesKey("firms")
    }
}
