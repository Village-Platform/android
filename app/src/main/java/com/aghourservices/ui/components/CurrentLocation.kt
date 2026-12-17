package com.aghourservices.ui.components

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.aghourservices.R

/** "My location": [request] asks for the permission if needed, then reports one fix. */
class CurrentLocationRequest internal constructor(val fetching: Boolean, val request: () -> Unit)

/**
 * The phone's position, once, for a "use my location" button (the firm form, the food checkout).
 * Uses the last known fix when there is one, else waits for a single update. Platform
 * LocationManager on purpose: no Play Services location dependency for one button.
 */
@SuppressLint("MissingPermission")
@Composable
fun rememberCurrentLocation(onLocation: (lat: Double, lng: Double) -> Unit): CurrentLocationRequest {
    val context = LocalContext.current
    val report by rememberUpdatedState(onLocation)
    var fetching by remember { mutableStateOf(false) }

    fun hasPermission() =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    fun fetch() {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        if (lm == null || !hasPermission()) {
            Toast.makeText(context, R.string.location_permission_required, Toast.LENGTH_SHORT).show()
            return
        }
        fetching = true
        val last = runCatching { lm.getLastKnownLocation(LocationManager.GPS_PROVIDER) }.getOrNull()
            ?: runCatching { lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER) }.getOrNull()
        if (last != null) {
            report(last.latitude, last.longitude)
            fetching = false
            return
        }
        val listener = object : LocationListener {
            override fun onLocationChanged(loc: Location) {
                report(loc.latitude, loc.longitude)
                fetching = false
                lm.removeUpdates(this)
            }
        }
        val provider = if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) LocationManager.GPS_PROVIDER else LocationManager.NETWORK_PROVIDER
        runCatching {
            @Suppress("DEPRECATION")
            lm.requestSingleUpdate(provider, listener, null)
        }.onFailure { fetching = false }
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { permissions ->
        val granted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) fetch() else Toast.makeText(context, R.string.location_permission_required, Toast.LENGTH_SHORT).show()
    }

    return CurrentLocationRequest(fetching) {
        if (hasPermission()) fetch()
        else permissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
    }
}
