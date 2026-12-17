package com.aghourservices.ui.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.net.toUri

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

fun Context.openMap(lat: Double, lng: Double, label: String) =
    startSafely(Intent(Intent.ACTION_VIEW, Uri.parse("geo:$lat,$lng?q=$lat,$lng(${Uri.encode(label)})")))

fun Context.shareText(text: String) =
    startSafely(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null))

fun Context.copyToClipboard(label: String, text: String) {
    val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
    clipboard.setPrimaryClip(android.content.ClipData.newPlainText(label, text))
}

/** Opens a web link; a wa.me link opens WhatsApp when it is installed, the browser otherwise. */
fun Context.openLink(url: String) =
    startSafely(Intent(Intent.ACTION_VIEW, Uri.parse(url)))

/** Directions to a place in Google Maps (the app when installed, the website otherwise). */
fun Context.openDirections(lat: Double, lng: Double) =
    startSafely(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/maps/dir/?api=1&destination=$lat,$lng")))

/** This app's Google Play page: the Play Store app when installed, the website otherwise. */
fun Context.openPlayStore() {
    val market = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$packageName"))
    try {
        startActivity(market)
    } catch (_: ActivityNotFoundException) {
        startSafely(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$packageName")))
    }
}
