package com.aghourservices.ui.update

import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import com.aghourservices.BuildConfig
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * What the update UI shows. [forced]: this install is older than the dashboard's minimum version, so
 * the app is replaced by a "please update" screen until it is updated. [readyToInstall]: a flexible
 * update finished downloading; a bar offers to restart into it.
 */
data class UpdateUiState(val forced: Boolean = false, val readyToInstall: Boolean = false)

/**
 * Google Play in-app updates. Normally a flexible update: Play's own prompt, the download runs in the
 * background, then [UpdateUiState.readyToInstall]. When the installed versionCode is below the
 * dashboard's `min_version_code`, an immediate (blocking) update instead; if Play cannot run one (a
 * build not installed from Play, no update published yet) the app shows the forced-update screen,
 * whose button opens the Play listing.
 *
 * Create it in the activity's constructor or onCreate (it registers an activity-result launcher).
 */
class AppUpdateController(
    private val activity: ComponentActivity,
    private val onOffered: (type: String) -> Unit = {},
) {
    // Lazy: the controller is built with the activity, before it has a context to hand Play.
    private val manager: AppUpdateManager by lazy {
        AppUpdateManagerFactory.create(activity).also { it.registerListener(installListener) }
    }
    private val launcher: ActivityResultLauncher<IntentSenderRequest> =
        activity.registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { /* re-checked on resume */ }

    private val _state = MutableStateFlow(UpdateUiState())
    val state: StateFlow<UpdateUiState> = _state.asStateFlow()

    private var minVersionCode: Int? = null
    private var flexibleOffered = false
    private var checked = false

    private val installListener = InstallStateUpdatedListener { install ->
        if (install.installStatus() == InstallStatus.DOWNLOADED) _state.update { it.copy(readyToInstall = true) }
    }

    /** The minimum versionCode from app_config changed (null = none). */
    fun onMinVersion(min: Int?) {
        if (min == minVersionCode && min != null) return
        minVersionCode = min
        check()
    }

    /** Call from onResume: picks up a finished download, or resumes a forced update the user left. */
    fun check() {
        checked = true
        val forced = minVersionCode?.let { BuildConfig.VERSION_CODE < it } ?: false
        _state.update { it.copy(forced = forced) }
        manager.appUpdateInfo
            .addOnSuccessListener { info -> handle(info, forced) }
            .addOnFailureListener { /* not installed from Play, or no Play Store: forced screen stays as is */ }
    }

    /** "Restart" on the ready bar: installs the downloaded update and restarts the app. */
    fun completeUpdate() {
        manager.completeUpdate()
    }

    /** The forced screen's button: the immediate flow if Play can run it, else the Play listing. */
    fun startForcedUpdate(openPlayStore: () -> Unit) {
        manager.appUpdateInfo
            .addOnSuccessListener { info ->
                if (!start(info, AppUpdateType.IMMEDIATE)) openPlayStore()
            }
            .addOnFailureListener { openPlayStore() }
    }

    fun release() {
        if (checked) manager.unregisterListener(installListener) // else the manager was never created
    }

    private fun handle(info: AppUpdateInfo, forced: Boolean) {
        if (info.installStatus() == InstallStatus.DOWNLOADED) {
            _state.update { it.copy(readyToInstall = true) }
            return
        }
        val availability = info.updateAvailability()
        when {
            // An immediate update the user backgrounded: Play expects it resumed.
            availability == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS -> start(info, AppUpdateType.IMMEDIATE)
            availability != UpdateAvailability.UPDATE_AVAILABLE -> Unit
            forced -> if (start(info, AppUpdateType.IMMEDIATE)) onOffered("immediate")
            // Once per app run: Play's dialog on every resume would nag.
            !flexibleOffered && info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE) -> {
                flexibleOffered = true
                if (start(info, AppUpdateType.FLEXIBLE)) onOffered("flexible")
            }
        }
    }

    private fun start(info: AppUpdateInfo, type: Int): Boolean {
        if (!info.isUpdateTypeAllowed(type)) return false
        return runCatching {
            manager.startUpdateFlowForResult(info, launcher, AppUpdateOptions.newBuilder(type).build())
        }.getOrDefault(false)
    }
}
