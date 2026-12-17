package com.aghourservices.ui.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.net.toUri
import java.net.URLEncoder

private fun Context.startSafely(intent: Intent) {
    try {
        startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        // No app can handle it (e.g. no maps app installed).
    }
}

internal data class DialIntentSpec(val action: String, val uri: String)

internal fun dialIntentSpec(phone: String?): DialIntentSpec? {
    val value = phone?.takeIf(String::isNotBlank) ?: return null
    return DialIntentSpec(Intent.ACTION_DIAL, "tel:$value")
}

fun Context.openDialer(phone: String?) {
    val spec = dialIntentSpec(phone) ?: return
    startSafely(Intent(spec.action, spec.uri.toUri()))
}

/** Egyptian local numbers (01xxxxxxxxx) become international (201xxxxxxxxx) for wa.me links. */
fun Context.openWhatsApp(number: String) {
    val digits = number.filter { it.isDigit() }
    val international = if (digits.startsWith("0")) "2$digits" else digits
    startSafely(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$international")))
}

/** What a map link shows: the place itself with a pin, or a route to it from where the user is. */
enum class MapMode { Place, Directions }

/** A map intent's URI, and the one to try when no app handles it (e.g. no maps app for geo:). */
internal data class MapIntentSpec(val uri: String, val fallbackUri: String?)

/*
 * URLEncoder is plain JVM (testable without Robolectric) but writes spaces as "+", which a geo: label
 * shows literally, hence %20. It also encodes "(" and ")", which would otherwise end the label early.
 */
private fun encodeComponent(text: String): String = URLEncoder.encode(text, Charsets.UTF_8.name()).replace("+", "%20")

/** The only place the app builds a map URI: every screen goes through [openMap]. */
internal fun mapIntentSpec(lat: Double, lng: Double, label: String?, mode: MapMode): MapIntentSpec {
    val point = "${compactCoordinate(lat)},${compactCoordinate(lng)}"
    return when (mode) {
        MapMode.Place -> {
            val name = label?.trim().orEmpty()
            val query = if (name.isEmpty()) point else "$point(${encodeComponent(name)})"
            MapIntentSpec("geo:$point?q=$query", "https://www.google.com/maps/search/?api=1&query=$point")
        }
        // Google Maps opens this in the app when installed, the website otherwise; no fallback needed.
        MapMode.Directions -> MapIntentSpec("https://www.google.com/maps/dir/?api=1&destination=$point", null)
    }
}

/** A Google Maps link to put in shared text. */
fun mapShareUrl(lat: Double, lng: Double): String = "https://maps.google.com/?q=${compactCoordinate(lat)},${compactCoordinate(lng)}"

/** Opens a location in the phone's maps app: a pin labelled [label], or directions to it. */
fun Context.openMap(lat: Double, lng: Double, label: String? = null, mode: MapMode = MapMode.Place) {
    val spec = mapIntentSpec(lat, lng, label, mode)
    try {
        startActivity(Intent(Intent.ACTION_VIEW, spec.uri.toUri()))
    } catch (_: ActivityNotFoundException) {
        spec.fallbackUri?.let { startSafely(Intent(Intent.ACTION_VIEW, it.toUri())) }
    }
}

fun Context.shareText(text: String) =
    startSafely(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null))

fun Context.copyToClipboard(label: String, text: String) {
    val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
    clipboard.setPrimaryClip(android.content.ClipData.newPlainText(label, text))
}

/** Opens a web link; a wa.me link opens WhatsApp when it is installed, the browser otherwise. */
fun Context.openLink(url: String) =
    startSafely(Intent(Intent.ACTION_VIEW, Uri.parse(url)))

/** The app's Google Play page (the release package, also from debug builds): the Play Store app when installed, the website otherwise. */
fun Context.openPlayStore() {
    val market = Intent(Intent.ACTION_VIEW, Uri.parse(PLAY_STORE_MARKET_URI))
    try {
        startActivity(market)
    } catch (_: ActivityNotFoundException) {
        startSafely(Intent(Intent.ACTION_VIEW, Uri.parse(PLAY_STORE_URL)))
    }
}
