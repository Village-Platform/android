package com.aghourservices.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.aghourservices.R

// What the app puts in the share sheet. Every text ends with the app's signature (R.string.share_signature:
// «من تطبيق أجهور الكبرى» and the Play link), so a shared post or place brings people to the app.

/** The release app's Play page; also used for rating and forced updates (debug builds included). */
const val PLAY_STORE_URL = "https://play.google.com/store/apps/details?id=com.aghourservices"
const val PLAY_STORE_MARKET_URI = "market://details?id=com.aghourservices"

private const val POST_EXCERPT = 300

/** «من تطبيق أجهور الكبرى» and the Play link, for the end of every shared text. */
@Composable
fun shareSignature(): String = stringResource(R.string.share_signature, PLAY_STORE_URL)

fun withSignature(text: String, signature: String): String = text.trimEnd() + "\n\n" + signature

/** The title (when there is one), then the text, cut at a word after about [maxBody] characters. */
fun articleShareText(title: String, body: String, signature: String, maxBody: Int = POST_EXCERPT): String {
    val text = body.trim()
    val excerpt = if (text.length <= maxBody) text else {
        val cut = text.lastIndexOf(' ', maxBody).takeIf { it > maxBody / 2 } ?: maxBody
        text.take(cut).trimEnd() + "…"
    }
    val parts = listOfNotNull(title.trim().takeIf { it.isNotEmpty() }, excerpt.takeIf { it.isNotEmpty() })
    return withSignature(parts.joinToString("\n\n"), signature)
}

/** Name, category, address, phone and a Google Maps link, one per line; missing parts left out. */
fun firmShareText(
    name: String,
    category: String?,
    address: String?,
    phone: String?,
    latitude: Double?,
    longitude: Double?,
    signature: String,
): String {
    val map = if (latitude != null && longitude != null) "https://maps.google.com/?q=$latitude,$longitude" else null
    val lines = listOf(name, category, address, phone, map).mapNotNull { it?.trim()?.takeIf(String::isNotEmpty) }
    return withSignature(lines.joinToString("\n"), signature)
}
