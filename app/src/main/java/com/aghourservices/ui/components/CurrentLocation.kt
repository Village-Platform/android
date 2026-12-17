package com.aghourservices.ui.components

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.SystemClock
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.os.CancellationSignal
import com.aghourservices.R

/** One position the phone reported, reduced to what deciding whether to trust it needs. */
internal data class LocationFix(val latitude: Double, val longitude: Double, val accuracyMeters: Float?, val ageMillis: Long)

/** A cached fix older than this may be from somewhere else: ask for a new one. */
internal const val MAX_CACHED_FIX_AGE_MS = 60_000L

/** A cached fix rougher than this (a cell-tower guess) is not good enough to pin a door. */
internal const val MAX_CACHED_FIX_ACCURACY_M = 50f

/**
 * The phone's cached fixes are used only when recent and precise, the most precise first.
 * Using the newest cached fix whatever its age was the bug: the phone keeps its last position for
 * hours (and after location is switched off), so "my location" could land in another town.
 */
internal fun usableCachedFix(fixes: List<LocationFix>): LocationFix? =
    fixes
        .filter { it.ageMillis in 0..MAX_CACHED_FIX_AGE_MS }
        .filter { (it.accuracyMeters ?: Float.MAX_VALUE) <= MAX_CACHED_FIX_ACCURACY_M }
        .minByOrNull { it.accuracyMeters ?: Float.MAX_VALUE }

/**
 * Providers to ask for a new fix, in order: "fused" (Android 12+, mixes GPS, Wi-Fi and cells),
 * then GPS (precise but slow indoors), then network (fast, rough). "passive" never gets its own fix.
 */
internal fun providersToAsk(enabled: Set<String>): List<String> =
    listOf(FUSED, LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER).filter { it in enabled }

private const val FUSED = "fused" // LocationManager.FUSED_PROVIDER, API 31

private fun Location.toFix() = LocationFix(
    latitude = latitude,
    longitude = longitude,
    accuracyMeters = if (hasAccuracy()) accuracy else null,
    ageMillis = (SystemClock.elapsedRealtimeNanos() - elapsedRealtimeNanos) / 1_000_000,
)

/** "My location": [request] asks for the permission if needed, then reports one fix. */
class CurrentLocationRequest internal constructor(val fetching: Boolean, val request: () -> Unit)

/**
 * The phone's position, once, for a "use my location" button (the firm form, the map picker, the
 * food checkout). Platform LocationManager on purpose: no Play Services dependency for one button.
 *
 * Precise location is required: with only "approximate" Android blurs the position by up to ~2 km,
 * which is the wrong street in a village, so the user is asked to allow precise location instead.
 */
@SuppressLint("MissingPermission") // fetch() checks hasPreciseLocation() before every location call.
@Composable
fun rememberCurrentLocation(onLocation: (lat: Double, lng: Double) -> Unit): CurrentLocationRequest {
    val context = LocalContext.current
    val report by rememberUpdatedState(onLocation)
    var fetching by remember { mutableStateOf(false) }
    val pending = remember { arrayOfNulls<CancellationSignal>(1) }
    DisposableEffect(Unit) { onDispose { pending[0]?.cancel() } }

    fun toast(message: Int) = Toast.makeText(context, message, Toast.LENGTH_LONG).show()

    // Ask each provider in turn until one answers; each request times out on its own (~30 s).
    fun ask(lm: LocationManager, providers: List<String>, index: Int) {
        if (index >= providers.size) {
            fetching = false
            toast(R.string.location_not_found)
            return
        }
        val signal = CancellationSignal()
        pending[0] = signal
        LocationManagerCompat.getCurrentLocation(lm, providers[index], signal, ContextCompat.getMainExecutor(context)) { location ->
            if (signal.isCanceled) return@getCurrentLocation
            if (location != null) {
                fetching = false
                report(location.latitude, location.longitude)
            } else {
                ask(lm, providers, index + 1)
            }
        }
    }

    fun fetch() {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return toast(R.string.location_permission_required)
        if (!context.hasPreciseLocation()) return toast(R.string.location_precise_required)
        if (!LocationManagerCompat.isLocationEnabled(lm)) {
            toast(R.string.location_services_off)
            runCatching { context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            return
        }
        val cached = listOf(FUSED, LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            .mapNotNull { provider -> runCatching { lm.getLastKnownLocation(provider) }.getOrNull()?.toFix() }
        usableCachedFix(cached)?.let { return report(it.latitude, it.longitude) }

        val providers = providersToAsk(lm.getProviders(true).toSet())
        if (providers.isEmpty()) return toast(R.string.location_services_off)
        pending[0]?.cancel()
        fetching = true
        ask(lm, providers, 0)
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { permissions ->
        when {
            permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true -> fetch()
            permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true -> toast(R.string.location_precise_required)
            else -> toast(R.string.location_permission_required)
        }
    }

    return CurrentLocationRequest(fetching) {
        if (fetching) return@CurrentLocationRequest
        // Also asked when only "approximate" was granted: Android then offers to upgrade it to precise.
        if (context.hasPreciseLocation()) fetch()
        else permissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
    }
}

private fun Context.hasPreciseLocation(): Boolean =
    ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
