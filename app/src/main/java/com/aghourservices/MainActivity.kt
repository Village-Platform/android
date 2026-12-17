package com.aghourservices

import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.aghourservices.data.analytics.AnalyticsEvent
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aghourservices.data.remote.parseNotificationAction
import com.aghourservices.data.settings.ThemeMode
import com.aghourservices.di.AppContainer
import com.aghourservices.ui.components.LocalAppContainer
import com.aghourservices.ui.components.openPlayStore
import com.aghourservices.ui.update.AppUpdateController
import com.aghourservices.ui.update.ForceUpdateScreen
import com.aghourservices.ui.update.UpdateReadyBar
import com.aghourservices.ui.navigation.AppNavigation
import com.aghourservices.ui.theme.AghourTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

@SuppressLint("InvalidFragmentVersionForActivityResult")
class MainActivity : ComponentActivity() {

    private val requestNotificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { _ -> }

    /** Play in-app updates; registers its result launcher, so it is created with the activity. */
    private val updates = AppUpdateController(this) { type ->
        (application as AghourApp).container.analytics.log(AnalyticsEvent.UpdateOffered(type))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen() // must be called before super.onCreate
        super.onCreate(savedInstanceState)
        checkAndRequestNotificationPermission()

        val container = (application as AghourApp).container
        handleNotificationIntent(intent, container)

        // Keep the system splash until the theme is read from DataStore, so the launch logo that
        // follows (LaunchScreen) is already in the right theme and takes over seamlessly.
        splash.setKeepOnScreenCondition { container.settings.themeMode.value == null }
        // Screens switch the status-bar icon colour themselves; AghourTheme sets the navigation bar.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )

        // The dashboard's minimum version decides between a flexible and a forced update.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                container.appConfig.config.filterNotNull().map { it.android.minVersionCode }.distinctUntilChanged()
                    .collect { updates.onMinVersion(it) }
            }
        }

        setContent {
            val themeMode by container.settings.themeMode.collectAsStateWithLifecycle()
            val update by updates.state.collectAsStateWithLifecycle()
            CompositionLocalProvider(LocalAppContainer provides container) {
                AghourTheme(themeMode ?: ThemeMode.System) {
                    if (update.forced) {
                        ForceUpdateScreen(onUpdate = { updates.startForcedUpdate { openPlayStore() } })
                    } else {
                        Box(Modifier.fillMaxSize()) {
                            AppNavigation()
                            if (update.readyToInstall) {
                                UpdateReadyBar(onRestart = updates::completeUpdate, modifier = Modifier.align(Alignment.BottomCenter))
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val container = (application as AghourApp).container
        handleNotificationIntent(intent, container)
    }

    @Suppress("DEPRECATION")
    private fun handleNotificationIntent(intent: Intent?, container: AppContainer) {
        val extras = intent?.extras ?: return
        val screen = extras.get("screen")?.toString()
        val rawId = extras.get("id")?.toString()
        val kind = extras.get("kind")?.toString()
        val notificationId = extras.get("notification_id")?.toString()?.toLongOrNull()

        if (notificationId != null) {
            CoroutineScope(Dispatchers.IO).launch {
                runCatching {
                    container.device.markNotificationRead(notificationId)
                }
            }
        }

        val action = parseNotificationAction(screen, rawId, kind)
        if (action != null) {
            container.pendingNotificationAction.value = action
        }
    }

    private fun checkAndRequestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestNotificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    /** Each time the app comes to the front: pick up what changed in the dashboard, maybe ask for a rating. */
    override fun onStart() {
        super.onStart()
        val container = (application as AghourApp).container
        container.appConfig.refresh()
        container.rating.recordSession()
        container.support.recordSession()
        container.rating.maybeAsk(this) {
            container.support.noteRatingShown()
            container.analytics.log(AnalyticsEvent.RateApp("prompt"))
        }
    }

    /** A finished download, or a forced update the user stepped out of, is picked up here. */
    override fun onResume() {
        super.onResume()
        updates.check()
    }

    override fun onDestroy() {
        updates.release()
        super.onDestroy()
    }
}
