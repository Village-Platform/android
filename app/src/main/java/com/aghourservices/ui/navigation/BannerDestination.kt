package com.aghourservices.ui.navigation

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.net.URI

/** Destinations intentionally supported by the Home banner contract. */
sealed interface BannerDestination {
    data class ExternalUrl(val url: String) : BannerDestination
    data object Firms : BannerDestination
    data object Categories : BannerDestination
    data class FirmDetails(val firmId: Long) : BannerDestination
    data class CategoryFirms(val categoryId: Long) : BannerDestination
}

/**
 * Contract: https://... and http://... open externally. Internal destinations use
 * aghour://firms, aghour://categories, aghour://firms/{firmId}, or
 * aghour://categories/{categoryId}. Unknown or malformed values return null.
 */
fun resolveBannerDestination(value: String?): BannerDestination? {
    if (value.isNullOrBlank()) return null
    val uri = runCatching { URI(value) }.getOrNull() ?: return null
    val scheme = uri.scheme?.lowercase() ?: return null

    if (scheme == "http" || scheme == "https") {
        if (!uri.isAbsolute || uri.host.isNullOrBlank() || uri.rawUserInfo != null) return null
        if (uri.port !in -1..65535) return null
        val validatedUrl = value.toHttpUrlOrNull() ?: return null
        return BannerDestination.ExternalUrl(validatedUrl.toString())
    }

    if (scheme != "aghour" || uri.rawUserInfo != null || uri.port != -1 || uri.rawQuery != null || uri.rawFragment != null) {
        return null
    }

    val resource = uri.host?.lowercase() ?: return null
    val path = uri.rawPath.orEmpty()
    return when {
        resource == "firms" && path.isEmpty() -> BannerDestination.Firms
        resource == "categories" && path.isEmpty() -> BannerDestination.Categories
        resource == "firms" -> path.toPositiveId()?.let(BannerDestination::FirmDetails)
        resource == "categories" -> path.toPositiveId()?.let(BannerDestination::CategoryFirms)
        else -> null
    }
}

private fun String.toPositiveId(): Long? {
    if (!startsWith('/') || count { it == '/' } != 1) return null
    return drop(1).takeIf { it.isNotEmpty() && it.all(Char::isDigit) }
        ?.toLongOrNull()
        ?.takeIf { it > 0 }
}
