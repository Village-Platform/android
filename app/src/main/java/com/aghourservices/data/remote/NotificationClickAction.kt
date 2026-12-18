package com.aghourservices.data.remote

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

sealed interface NotificationClickAction {
    data class OpenFirm(val firmId: Long) : NotificationClickAction
    data class OpenArticle(val articleId: Long) : NotificationClickAction
    data class OpenCategory(val categoryId: Long) : NotificationClickAction
    data object OpenMyFirms : NotificationClickAction
    data object OpenNews : NotificationClickAction
    data object OpenNotifications : NotificationClickAction
    /** An approved marketplace listing: its details page. */
    data class OpenListing(val listingId: Long) : NotificationClickAction
    /** Anything else about the user's own listing (rejected, expiring, expired): "my listings". */
    data object OpenMyListings : NotificationClickAction
    /** The user's wanted request was approved or rejected: their requests. */
    data object OpenMyWanted : NotificationClickAction
    /** New listings match a saved search: the alerts tab. */
    data object OpenSavedSearches : NotificationClickAction
    /** A food order changed status: its status screen. [trackingToken] is a string, not a number. */
    data class OpenFoodOrder(val trackingToken: String) : NotificationClickAction
}

/** Parses server destination (screen + id) or falls back to notification kind. */
fun parseNotificationAction(
    screen: String?,
    rawId: String?,
    kind: String?,
): NotificationClickAction? {
    val id = rawId?.toLongOrNull()

    if (screen != null && screen != "none") {
        return when (screen) {
            "article" -> id?.let { NotificationClickAction.OpenArticle(it) } ?: NotificationClickAction.OpenNews
            "firm" -> id?.let { NotificationClickAction.OpenFirm(it) } ?: NotificationClickAction.OpenMyFirms
            "category" -> id?.let { NotificationClickAction.OpenCategory(it) }
            // The kind travels with inbox rows, and with pushes once the server adds it to their data.
            "my_listing" -> if (kind == "listing_approved" && id != null) NotificationClickAction.OpenListing(id)
            else NotificationClickAction.OpenMyListings
            "my_wanted_request" -> NotificationClickAction.OpenMyWanted
            "saved_search" -> NotificationClickAction.OpenSavedSearches
            "food_order" -> rawId?.takeIf { it.isNotBlank() }?.let { NotificationClickAction.OpenFoodOrder(it) }
                ?: NotificationClickAction.OpenNotifications
            else -> NotificationClickAction.OpenNotifications
        }
    }

    if (kind.isNullOrBlank()) return null

    return when {
        "wanted_request" in kind -> NotificationClickAction.OpenMyWanted
        "saved_search" in kind -> NotificationClickAction.OpenSavedSearches
        "listing" in kind -> NotificationClickAction.OpenMyListings
        "firm" in kind -> NotificationClickAction.OpenMyFirms
        "article" in kind || "news" in kind -> NotificationClickAction.OpenNews
        else -> NotificationClickAction.OpenNotifications
    }
}

fun notificationAction(n: NotificationDto): NotificationClickAction? {
    val data: JsonObject? = n.data
    val screen = data?.get("screen")?.jsonPrimitive?.contentOrNull
    val id = data?.get("id")?.jsonPrimitive?.contentOrNull
    return parseNotificationAction(screen, id, n.kind)
}
