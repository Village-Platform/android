package com.aghourservices.di

import com.aghourservices.data.remote.safeApiCall
import com.aghourservices.data.emergency.EmergencyContactsRepository
import android.content.Context
import com.aghourservices.BuildConfig
import com.aghourservices.data.config.AppConfigStore
import com.aghourservices.data.food.CartStore
import com.aghourservices.data.food.CheckoutStore
import com.aghourservices.data.food.DorfSysTokenProvider
import com.aghourservices.data.food.FoodRepository
import com.aghourservices.data.favorites.LegacyFavorites
import com.aghourservices.data.rating.RatePrompter
import com.aghourservices.data.support.SupportPrompter
import com.aghourservices.data.repository.EngagementRepository
import com.aghourservices.data.remote.AghourApi
import com.aghourservices.data.remote.ApiErrorReporter
import com.aghourservices.data.remote.AuthInterceptor
import com.aghourservices.data.remote.NotificationClickAction
import com.aghourservices.data.repository.AdminRepository
import com.aghourservices.data.repository.AuthRepository
import com.aghourservices.data.repository.CatalogRepository
import com.aghourservices.data.repository.DeviceRepository
import com.aghourservices.data.repository.MarketplaceRepository
import com.aghourservices.data.repository.RealEstateRepository
import com.aghourservices.data.repository.OwnerRepository
import com.aghourservices.data.analytics.AnalyticsService
import com.aghourservices.data.analytics.FirebaseAnalyticsService
import com.aghourservices.data.analytics.CrashReportingService
import com.aghourservices.data.analytics.FirebaseCrashReportingService
import kotlinx.coroutines.flow.MutableStateFlow
import com.aghourservices.data.session.SessionStore
import com.aghourservices.data.settings.SettingsStore
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

/**
 * Opens Explore with these filters. [focusSearch] puts the cursor in the search box with the
 * keyboard up, and leaves the current filters alone.
 */
data class ExploreRequest(
    val categoryId: Long? = null,
    val openNow: Boolean = false,
    val focusSearch: Boolean = false,
)

/**
 * Simple manual dependency injection: one instance per app.
 * Can be replaced by Hilt later without touching the screens much.
 */
class AppContainer(context: Context) {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val json = Json {
        ignoreUnknownKeys = true // the API may add fields at any time
        explicitNulls = false
        coerceInputValues = true
    }

    val session = SessionStore(context, json, appScope)
    val settings = SettingsStore(context, appScope)
    val analytics: AnalyticsService = FirebaseAnalyticsService(context)
    val crashReporting: CrashReportingService = FirebaseCrashReportingService()

    private val okHttp = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .addInterceptor(
            AuthInterceptor(
                session = session,
                guestTokenProvider = { kotlinx.coroutines.runBlocking { auth.ensureGuestToken() } },
                installationIdProvider = { settings.installationId.value },
                onUnauthorized = { appScope.launch { session.clear() } },
            )
        )
        .apply {
            if (BuildConfig.DEBUG) {
                addInterceptor(HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC })
            }
        }
        .build()

    private val api: AghourApi = Retrofit.Builder()
        .baseUrl(BuildConfig.API_BASE_URL)
        .client(okHttp)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()
        .create(AghourApi::class.java)

    val catalog = CatalogRepository(api, json, offlineDir = java.io.File(context.filesDir, "home"))
    val device = DeviceRepository(api, settings, json)
    val auth = AuthRepository(api, session, { device }, json)
    val owner = OwnerRepository(api, json)
    val admin = AdminRepository(api, json, analytics)
    val marketplace = MarketplaceRepository(api, json, offlineDir = java.io.File(context.filesDir, "market"))
    val realEstate = RealEstateRepository(api, json)
    /** Dashboard-set values: feature flags, support accounts, contact links, minimum app version. */
    val appConfig = AppConfigStore(context, api, json, appScope, session.token)
    val rating = RatePrompter(context, appScope)
    /** DorfSys, for the Food Delivery tab: its own HTTP client, at the server app_config names. */
    private val dorfsysTokens = DorfSysTokenProvider(api, json)
    val food = FoodRepository(json, java.io.File(context.cacheDir, "dorfsys"), dorfsysTokens) { appConfig.config.value?.dorfsysApiUrl }
    /**
     * Tracking tokens a push just reported a change for (`food_order`), so an open order screen
     * refreshes at once instead of waiting for its next poll. Dropped when nobody is listening.
     */
    val foodOrderUpdates = kotlinx.coroutines.flow.MutableSharedFlow<String>(extraBufferCapacity = 8)
    /** The food cart, kept on disk. */
    val cart = CartStore(context, json, appScope)
    /** The last delivery address, for the next checkout. */
    val checkout = CheckoutStore(context, json)
    /** When to invite people to support the app (Home card, the sheet after a good moment). */
    val support = SupportPrompter(context, appScope)
    /** The emergency directory: the server's, the last one saved on the device, or the bundled one. */
    val emergency = EmergencyContactsRepository(
        fetch = { safeApiCall(json) { api.emergencyNumbers().data } },
        json = json,
        cacheFile = java.io.File(context.filesDir, "emergency_numbers.json"),
        scope = appScope,
    )
    /** Favorites, reactions and comments (server-side; this run's changes shared across screens). */
    val engagement = EngagementRepository(api, json)
    private val legacyFavorites = LegacyFavorites(context, json)

    /** Filters for the Explore tab picked elsewhere (Home, a notification); Explore applies and clears it. */
    val exploreRequest = MutableStateFlow<ExploreRequest?>(null)

    /** Pending push notification tap to navigate to when the app opens or receives a deep link. */
    val pendingNotificationAction = MutableStateFlow<NotificationClickAction?>(null)

    // Must stay last: initializers run top to bottom, and this coroutine runs on another thread,
    // so any property declared below it could still be null when it is read.
    init {
        ApiErrorReporter.report = crashReporting::recordException
        appScope.launch {
            var lastUserId: Long? = null
            auth.currentUser.collect { user ->
                // Another account (or none): this run's favorite / reaction changes were someone else's.
                if (user?.id != lastUserId) {
                    // Signed out or another account (not the first load at launch): the DorfSys
                    // token and the saved address were the previous user's.
                    if (lastUserId != null) {
                        dorfsysTokens.invalidate()
                        checkout.clear()
                    }
                    engagement.reset()
                    lastUserId = user?.id
                    if (user != null) appScope.launch { legacyFavorites.uploadTo(engagement) }
                }
                crashReporting.setUserId(user?.id?.toString() ?: "")
                analytics.setUserId(user?.id?.toString())
                analytics.setUserRole(user?.role ?: "guest")
            }
        }
        appScope.launch {
            auth.fetchGuestToken()
        }
        // A firm, article or listing saved: a good moment to ask for a rating later (RatePrompter).
        appScope.launch {
            admin.changes.drop(1).collect {
                rating.recordPositive()
                support.recordPositive()
            }
        }
        appScope.launch {
            marketplace.changes.drop(1).collect {
                rating.recordPositive()
                support.recordPositive()
            }
        }
        FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
            appScope.launch {
                device.registerDevice(token)
            }
        }
    }
}
