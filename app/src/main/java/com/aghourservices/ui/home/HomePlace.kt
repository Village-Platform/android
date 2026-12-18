package com.aghourservices.ui.home

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.os.CancellationSignal
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume

/**
 * The place shown under the name on Home: the town or village the phone is in, in Arabic
 * ("أجهور الكبرى", "طوخ", "بنها"), or null until it is known (Home then shows the app's village).
 * [request] asks for the location permission when it is missing, otherwise looks again.
 */
class HomePlace internal constructor(val name: String?, val request: () -> Unit)

/** A fix older than this may be from another town: ask for a new one. */
private const val MAX_FIX_AGE_MS = 30 * 60_000L

/** Home asks for the location once per install by itself; after that only a tap on the place asks. */
private const val PREFS = "home_place"
private const val KEY_ASKED = "asked"

/** The last name found, kept for the process so going back to Home doesn't look it up again. */
private object HomePlaceCache {
    var name: String? = null
}

/**
 * Approximate location is enough to name a town, so either permission works. Platform
 * LocationManager and Geocoder: no Play Services dependency (see [com.aghourservices.ui.components.rememberCurrentLocation]).
 */
@Composable
fun rememberHomePlace(): HomePlace {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf(HomePlaceCache.name) }
    var busy by remember { mutableStateOf(false) }

    fun resolve() {
        if (busy) return
        busy = true
        scope.launch {
            val found = runCatching { context.currentPlaceName() }.getOrNull()
            if (found != null) {
                HomePlaceCache.name = found
                name = found
            }
            busy = false
        }
    }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        if (granted.values.any { it }) resolve()
    }
    val ask = {
        launcher.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION))
    }

    LaunchedEffect(Unit) {
        if (context.hasAnyLocation()) {
            if (name == null) resolve()
            return@LaunchedEffect
        }
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_ASKED, false)) return@LaunchedEffect
        // Let Home draw (and any other first-run prompt settle) before the system dialog.
        delay(1_200)
        prefs.edit().putBoolean(KEY_ASKED, true).apply()
        ask()
    }

    return HomePlace(name) { if (context.hasAnyLocation()) resolve() else ask() }
}

private fun Context.hasAnyLocation(): Boolean =
    listOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION)
        .any { ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED }

/** Where the phone is, named in Arabic; null without a fix, a geocoder or a network. */
private suspend fun Context.currentPlaceName(): String? {
    val location = currentLocation() ?: return null
    val address = withTimeoutOrNull(10_000) { geocode(location) } ?: return null
    return placeName(address.locality, address.subAdminArea, address.adminArea)
}

/** The most specific name the geocoder gave: the town or village, else the district, else the governorate. */
internal fun placeName(locality: String?, subAdminArea: String?, adminArea: String?): String? =
    listOf(locality, subAdminArea, adminArea).firstOrNull { !it.isNullOrBlank() }?.trim()

@SuppressLint("MissingPermission") // only called after hasAnyLocation()
private suspend fun Context.currentLocation(): Location? {
    if (!hasAnyLocation()) return null
    val lm = getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
    if (!LocationManagerCompat.isLocationEnabled(lm)) return null
    val enabled = lm.getProviders(true)
    val recent = enabled
        .mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
        .filter { (SystemClock.elapsedRealtimeNanos() - it.elapsedRealtimeNanos) / 1_000_000 <= MAX_FIX_AGE_MS }
        .maxByOrNull { it.elapsedRealtimeNanos }
    if (recent != null) return recent
    // Network first: fast and close enough to name a town.
    val provider = listOf(LocationManager.NETWORK_PROVIDER, "fused", LocationManager.GPS_PROVIDER).firstOrNull { it in enabled } ?: return null
    return withTimeoutOrNull(20_000) {
        suspendCancellableCoroutine { cont ->
            val signal = CancellationSignal()
            cont.invokeOnCancellation { signal.cancel() }
            LocationManagerCompat.getCurrentLocation(lm, provider, signal, ContextCompat.getMainExecutor(this@currentLocation)) { location ->
                if (cont.isActive) cont.resume(location)
            }
        }
    }
}

private suspend fun Context.geocode(location: Location): Address? {
    if (!Geocoder.isPresent()) return null
    val geocoder = Geocoder(this, Locale("ar", "EG"))
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        suspendCancellableCoroutine { cont ->
            geocoder.getFromLocation(
                location.latitude,
                location.longitude,
                1,
                object : Geocoder.GeocodeListener {
                    override fun onGeocode(addresses: MutableList<Address>) {
                        if (cont.isActive) cont.resume(addresses.firstOrNull())
                    }

                    override fun onError(errorMessage: String?) {
                        if (cont.isActive) cont.resume(null)
                    }
                },
            )
        }
    } else {
        withContext(Dispatchers.IO) {
            @Suppress("DEPRECATION")
            runCatching { geocoder.getFromLocation(location.latitude, location.longitude, 1)?.firstOrNull() }.getOrNull()
        }
    }
}
