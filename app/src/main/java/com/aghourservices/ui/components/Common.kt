package com.aghourservices.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.Handshake
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.aghourservices.BuildConfig
import com.aghourservices.R
import com.aghourservices.data.remote.ArticleDto
import com.aghourservices.data.remote.CategoryDto
import com.aghourservices.data.remote.FirmDto
import java.time.Duration
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import okhttp3.HttpUrl.Companion.toHttpUrl

private val DateFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy/MM/dd")

private fun parse(iso: String?): OffsetDateTime? = iso?.let { runCatching { OffsetDateTime.parse(it) }.getOrNull() }

/** Rails sends ISO-8601 with offset, e.g. 2026-10-24T19:00:00.000+03:00 */
fun formatDate(iso: String?): String = parse(iso)?.format(DateFormat) ?: ""

/** "من ساعتين", "من يوم", "من ٣ أيام"… (Egyptian colloquial); falls back to the date after a month. */
fun relativeTime(iso: String?): String {
    val time = parse(iso) ?: return ""
    val minutes = Duration.between(time, OffsetDateTime.now()).toMinutes()
    return when {
        minutes < 0 -> formatDate(iso)
        minutes < 1 -> "دلوقتي"
        minutes < 60 -> when (minutes) {
            1L -> "من دقيقة"
            2L -> "من دقيقتين"
            in 3..10 -> "من $minutes دقايق"
            else -> "من $minutes دقيقة"
        }
        minutes < 60 * 24 -> when (val h = minutes / 60) {
            1L -> "من ساعة"
            2L -> "من ساعتين"
            in 3..10 -> "من $h ساعات"
            else -> "من $h ساعة"
        }
        else -> when (val d = minutes / (60 * 24)) {
            1L -> "من يوم"
            2L -> "من يومين"
            in 3..6 -> "من $d أيام"
            in 7..13 -> "من أسبوع"
            in 14..29 -> "من ${d / 7} أسابيع"
            else -> formatDate(iso)
        }
    }
}

/** 24900 piasters -> "249 ج.م" */
fun egp(cents: Int): String {
    val pounds = cents / 100.0
    val text = if (pounds % 1.0 == 0.0) pounds.toLong().toString() else "%.2f".format(pounds)
    return "$text ج.م"
}

fun greeting(): String = if (LocalTime.now().hour < 12) "صباح الخير" else "مساء الخير"

/**
 * Absolute URL of a category image. The API sends `icon_url` relative to its host
 * (e.g. /api/v1/categories/3/icon?v=…), so it is resolved against the API base URL.
 * null when the category has no image: callers show the app logo instead.
 */
fun categoryIconUrl(iconUrl: String?): String? =
    iconUrl?.takeIf { it.isNotBlank() }?.let { BuildConfig.API_BASE_URL.toHttpUrl().resolve(it)?.toString() }

/** The firm's category image: from the firm's own category if the API sent it, else from the loaded list. */
fun firmIconUrl(firm: FirmDto, categories: List<CategoryDto>): String? =
    categoryIconUrl(firm.category.iconUrl ?: categories.firstOrNull { it.id == firm.category.id }?.iconUrl)

/** Icon for a notification row, from the server's `kind` (unknown kinds get a bell). */
fun notificationIcon(kind: String): ImageVector = when {
    "payment" in kind || "subscription" in kind -> Icons.Outlined.CreditCard
    "firm" in kind -> Icons.Outlined.Storefront
    "article" in kind || "news" in kind -> Icons.Outlined.Newspaper
    "invit" in kind -> Icons.Outlined.Handshake
    else -> Icons.Outlined.Notifications
}

@Composable
fun kindLabel(kind: String): String = when (kind) {
    "article" -> stringResource(R.string.kind_article)
    "announcement" -> stringResource(R.string.kind_announcement)
    else -> stringResource(R.string.kind_news)
}

fun kindTone(kind: String): BadgeTone = when (kind) {
    "announcement" -> BadgeTone.Brand
    "article" -> BadgeTone.Gray
    else -> BadgeTone.Green
}

/**
 * Badge for a firm on its owner's screens: rejected in review is told apart from suspended (both
 * are "suspended" on the server; a rejection carries its reason).
 */
@Composable
fun firmStatusBadge(firm: FirmDto): Pair<String, BadgeTone> = when {
    firm.isRejected -> stringResource(R.string.firm_status_rejected) to BadgeTone.Red
    firm.status == "pending" -> firmStatusLabel(firm.status) to BadgeTone.Gold
    firm.status == "suspended" -> firmStatusLabel(firm.status) to BadgeTone.Red
    else -> firmStatusLabel(firm.status) to BadgeTone.Green
}

/**
 * Where an article stands, for its author: waiting for review, rejected, a draft, scheduled or
 * published. Review comes first: a pending article may already carry a publish date.
 */
/** Approved and its publish date has come: everyone sees it (an older API sends no review status). */
fun isPublic(article: ArticleDto): Boolean {
    val publishAt = parse(article.publishedAt) ?: return false
    return (article.reviewStatus == null || article.reviewStatus == "approved") && !publishAt.isAfter(OffsetDateTime.now())
}

@Composable
fun articleStatusBadge(article: ArticleDto): Pair<String, BadgeTone> {
    val publishAt = parse(article.publishedAt)
    return when {
        article.reviewStatus == "pending" -> stringResource(R.string.review_pending) to BadgeTone.Gold
        article.reviewStatus == "rejected" -> stringResource(R.string.review_rejected) to BadgeTone.Red
        publishAt == null -> stringResource(R.string.draft) to BadgeTone.Gray
        publishAt.isAfter(OffsetDateTime.now()) -> stringResource(R.string.scheduled) to BadgeTone.Gold
        else -> stringResource(R.string.published_status) to BadgeTone.Green
    }
}

/** Firm status from the API (pending / active / suspended); an unknown one is shown as sent. */
@Composable
fun firmStatusLabel(status: String): String = when (status) {
    "active" -> stringResource(R.string.firm_status_active)
    "pending" -> stringResource(R.string.firm_status_pending)
    "suspended" -> stringResource(R.string.firm_status_suspended)
    else -> status
}

/** Subscription state -> label + badge tone (states come from the API: pending/rejected/scheduled/current/expired). */
fun subscriptionState(state: String): Pair<String, BadgeTone> = when (state) {
    "current" -> "ساري" to BadgeTone.Green
    "scheduled" -> "مجدول" to BadgeTone.Gold
    "pending" -> "تحت المراجعة" to BadgeTone.Gold
    "rejected" -> "مرفوض" to BadgeTone.Red
    else -> "منتهي" to BadgeTone.Gray
}

fun paymentMethodLabel(key: String): String = when (key) {
    "instapay" -> "إنستاباي"
    "vodafone_cash" -> "فودافون كاش"
    else -> key
}
