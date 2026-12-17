package com.aghourservices.data.rating

import android.app.Activity
import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.google.android.play.core.review.ReviewManagerFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private val Context.ratingDataStore by preferencesDataStore(name = "rating")

/**
 * Asks for a Play rating with the in-app review flow, at a good moment and rarely: after at least
 * [MIN_SESSIONS] app starts spread over [MIN_DAYS] days, and only once the person has done something
 * that went well since the last ask (a firm, article or listing saved,
 * see [recordPositive]). At most once every [COOLDOWN_DAYS] days; Play also applies its own quota and
 * may show nothing, which is fine — it never says whether a review was left.
 */
class RatePrompter(context: Context, private val scope: CoroutineScope) {
    private val store = context.applicationContext.ratingDataStore
    private val reviews = ReviewManagerFactory.create(context.applicationContext)

    /** Each time the app comes to the front. */
    fun recordSession() {
        scope.launch {
            store.edit { prefs ->
                if (prefs[FIRST_OPEN] == null) prefs[FIRST_OPEN] = System.currentTimeMillis()
                prefs[SESSIONS] = (prefs[SESSIONS] ?: 0) + 1
            }
        }
    }

    /** Something the person set out to do worked: a good moment to ask later. */
    fun recordPositive() {
        scope.launch { store.edit { it[POSITIVE] = (it[POSITIVE] ?: 0) + 1 } }
    }

    /** Launches the review flow over [activity] when it is time; otherwise does nothing. */
    fun maybeAsk(activity: Activity, onLaunched: () -> Unit = {}) {
        scope.launch {
            val prefs = store.data.first()
            val now = System.currentTimeMillis()
            val firstOpen = prefs[FIRST_OPEN] ?: now
            val due = (prefs[SESSIONS] ?: 0) >= MIN_SESSIONS &&
                now - firstOpen >= MIN_DAYS * DAY_MS &&
                (prefs[POSITIVE] ?: 0) > 0 &&
                now - (prefs[LAST_ASKED] ?: 0L) >= COOLDOWN_DAYS * DAY_MS
            if (!due) return@launch
            // Counted as asked before Play answers, so a failure cannot make it ask on every start.
            store.edit {
                it[LAST_ASKED] = now
                it[POSITIVE] = 0
            }
            activity.runOnUiThread {
                reviews.requestReviewFlow().addOnSuccessListener { info ->
                    if (!activity.isFinishing) {
                        reviews.launchReviewFlow(activity, info)
                        onLaunched()
                    }
                }
            }
        }
    }

    private companion object {
        const val MIN_SESSIONS = 5
        const val MIN_DAYS = 3L
        const val COOLDOWN_DAYS = 120L
        const val DAY_MS = 24 * 60 * 60 * 1000L
        val FIRST_OPEN = longPreferencesKey("first_open_ms")
        val SESSIONS = intPreferencesKey("sessions")
        val POSITIVE = intPreferencesKey("positive_moments")
        val LAST_ASKED = longPreferencesKey("last_asked_ms")
    }
}
