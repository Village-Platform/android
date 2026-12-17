package com.aghourservices.data.food

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

private val Context.checkoutDataStore by preferencesDataStore(name = "food_checkout")

/** Where the last order went, to fill in the next checkout. */
@Serializable
data class DeliveryAddress(val address: String, val lat: Double? = null, val lng: Double? = null)

@Serializable
private data class SavedAddress(val userId: Long, val address: DeliveryAddress)

/**
 * An order sent without a clear answer yet: its Idempotency-Key and the exact body. Written before
 * the request goes out and removed once DorfSys answers clearly, so a checkout opened later (after
 * Back, or after the app was killed mid-request) that sends the same order reuses the key, and
 * DorfSys answers with the first order instead of making a second.
 */
@Serializable
data class PendingOrder(val userId: Long, val slug: String, val idempotencyKey: String, val body: FoodOrderRequest)

/**
 * The last delivery address and the order in flight ([PendingOrder]).
 *
 * The last delivery address is kept on the phone so the next order does not start from scratch.
 * It is personal data, so [clear] runs when the signed-in account changes or signs out
 * (AppContainer), and it is saved with the user id and read back only for that user: on a shared
 * phone, the next account never sees where the last one lives.
 */
class CheckoutStore(context: Context, private val json: Json) {

    private val store = context.applicationContext.checkoutDataStore

    suspend fun lastAddress(userId: Long): DeliveryAddress? =
        store.data.first()[LAST]
            ?.let { runCatching { json.decodeFromString<SavedAddress>(it) }.getOrNull() }
            ?.takeIf { it.userId == userId }
            ?.address

    suspend fun save(userId: Long, address: DeliveryAddress) {
        store.edit { it[LAST] = json.encodeToString(SavedAddress.serializer(), SavedAddress(userId, address)) }
    }

    /** The order still waiting for a clear answer, if it is this user's. */
    suspend fun pending(userId: Long): PendingOrder? =
        store.data.first()[PENDING]
            ?.let { runCatching { json.decodeFromString<PendingOrder>(it) }.getOrNull() }
            ?.takeIf { it.userId == userId }

    suspend fun savePending(order: PendingOrder) {
        store.edit { it[PENDING] = json.encodeToString(PendingOrder.serializer(), order) }
    }

    suspend fun clearPending() {
        store.edit { it.remove(PENDING) }
    }

    suspend fun clear() {
        store.edit { it.remove(LAST); it.remove(PENDING) }
    }

    private companion object {
        val LAST = stringPreferencesKey("last_address_json")
        val PENDING = stringPreferencesKey("pending_order_json")
    }
}
