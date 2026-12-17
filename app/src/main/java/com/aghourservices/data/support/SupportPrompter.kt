package com.aghourservices.data.support

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private val Context.supportDataStore by preferencesDataStore(name = "support_prompt")

private const val DAY_MS = 24 * 60 * 60 * 1000L
private const val MIN_SESSIONS = 3
private const val SHEET_COOLDOWN_DAYS = 60
private const val HOME_CARD_HIDDEN_DAYS = 30

/**
 * The "support us" sheet after something went well: from the [MIN_SESSIONS]th app start, at most
 * every [SHEET_COOLDOWN_DAYS] days, and never in a run where the Play rating prompt was launched
 * (one ask per run is enough).
 */
fun supportSheetDue(sessions: Int, lastShownMs: Long?, nowMs: Long, ratingShownThisRun: Boolean): Boolean =
    sessions >= MIN_SESSIONS && !ratingShownThisRun &&
        (lastShownMs == null || nowMs - lastShownMs >= SHEET_COOLDOWN_DAYS * DAY_MS)

/** The Home support card, unless the user closed it less than [HOME_CARD_HIDDEN_DAYS] days ago. */
fun homeCardVisible(hiddenAtMs: Long?, nowMs: Long): Boolean =
    hiddenAtMs == null || nowMs - hiddenAtMs >= HOME_CARD_HIDDEN_DAYS * DAY_MS

/**
 * When to invite people to support the app, outside the support screen itself: the Home card (until
 * closed) and a sheet after a good moment. Device-level like RatePrompter: counters in DataStore, the
 * rating flag for this run in memory. Whether support is offered at all is the dashboard's call
 * (`app_config.support.available`), checked by the callers.
 */
class SupportPrompter(context: Context, private val scope: CoroutineScope) {
    private val store = context.applicationContext.supportDataStore

    @Volatile
    private var ratingShownThisRun = false

    /** False until DataStore has answered, so a closed card never flashes on start. */
    val homeCardVisible: StateFlow<Boolean> = store.data
        .map { homeCardVisible(it[HOME_HIDDEN_AT], System.currentTimeMillis()) }
        .stateIn(scope, SharingStarted.Eagerly, false)

    private val _sheetDue = MutableStateFlow(false)
    /** True after a good moment when the sheet may show; the caller shows it and calls [markSheetShown]. */
    val sheetDue: StateFlow<Boolean> = _sheetDue.asStateFlow()

    fun hideHomeCard() {
        scope.launch { store.edit { it[HOME_HIDDEN_AT] = System.currentTimeMillis() } }
    }

    /** Each time the app comes to the front. */
    fun recordSession() {
        scope.launch { store.edit { it[SESSIONS] = (it[SESSIONS] ?: 0) + 1 } }
    }

    /** Something the person set out to do worked (a firm, post or listing saved). */
    fun recordPositive() {
        scope.launch {
            val prefs = store.data.first()
            if (supportSheetDue(prefs[SESSIONS] ?: 0, prefs[LAST_SHOWN], System.currentTimeMillis(), ratingShownThisRun)) {
                _sheetDue.value = true
            }
        }
    }

    /** Counted as soon as it shows, so a crash or a quick dismissal cannot make it show again soon. */
    fun markSheetShown() {
        _sheetDue.value = false
        scope.launch { store.edit { it[LAST_SHOWN] = System.currentTimeMillis() } }
    }

    /** The Play rating prompt was launched in this run: no support sheet until the next one. */
    fun noteRatingShown() {
        ratingShownThisRun = true
        _sheetDue.value = false
    }

    private companion object {
        val SESSIONS = intPreferencesKey("sessions")
        val LAST_SHOWN = longPreferencesKey("sheet_last_shown_ms")
        val HOME_HIDDEN_AT = longPreferencesKey("home_card_hidden_ms")
    }
}
