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

    /** Uploads the old device favorites for the signed-in user, then forgets them. */
    suspend fun uploadTo(engagement: EngagementRepository) {
        val raw = store.data.first()[FIRMS] ?: return
        val ids = runCatching {
            (json.parseToJsonElement(raw) as JsonArray).mapNotNull { it.jsonObject["id"]?.jsonPrimitive?.longOrNull }
        }.getOrDefault(emptyList())
        // Oldest first, so the server's "latest saved first" keeps the order the user saw.
        val failed = ids.reversed().count { id ->
            val result = engagement.setFavorite(FavoriteKind.Firm, id, true)
            // 404: the firm is gone or hidden; nothing to keep.
            result is ApiResult.Failure && result.httpStatus != 404
        }
        if (failed == 0) store.edit { it.remove(FIRMS) }
    }

    private companion object {
        val FIRMS = stringPreferencesKey("firms")
    }
}
