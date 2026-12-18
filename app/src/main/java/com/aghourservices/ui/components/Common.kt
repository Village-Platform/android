package com.aghourservices.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.DeliveryDining
import androidx.compose.material.icons.outlined.Handshake
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.Storefront
import android.content.res.Configuration
import androidx.annotation.PluralsRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.aghourservices.BuildConfig
import com.aghourservices.R
import com.aghourservices.data.remote.ArticleDto
import com.aghourservices.data.remote.CategoryDto
import com.aghourservices.data.remote.FirmDto
import com.aghourservices.data.remote.ListingCondition
import com.aghourservices.data.remote.ListingReportReason
import com.aghourservices.data.remote.ListingStatus
import com.aghourservices.data.remote.PriceType
import java.util.Locale
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import okhttp3.HttpUrl.Companion.toHttpUrl

/**
 * A plurals string counted with Arabic rules whatever the phone's language. The app's text is always
 * Arabic, but Android picks the quantity (one / two / few / many / other) by the device locale, so an
 * English phone would get "٨ منشأة" instead of "٨ منشآت". Use this instead of pluralStringResource.
 */
@Composable
fun arabicPluralResource(@PluralsRes id: Int, count: Int, vararg args: Any): String {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val resources = remember(context, configuration) {
        val arabic = Configuration(configuration).apply { setLocale(Locale.forLanguageTag("ar")) }
        context.createConfigurationContext(arabic).resources
    }
    return resources.getQuantityString(id, count, *args)
}

private val DateFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy/MM/dd")

private fun parse(iso: String?): OffsetDateTime? = iso?.let { runCatching { OffsetDateTime.parse(it) }.getOrNull() }

/** Rails sends ISO-8601 with offset, e.g. 2026-10-24T19:00:00.000+03:00 */
fun formatDate(iso: String?): String = parse(iso)?.format(DateFormat) ?: ""

/**
 * "٧:٤٥ م" for a moment of an order's timeline, in the device's zone; one that is not today gets
 * the short date first ("١٢ ديسمبر ٧:٤٥ م").
 */
fun formatClock(iso: String?): String {
    val time = parse(iso)?.atZoneSameInstant(ZoneId.systemDefault()) ?: return ""
    val locale = Locale.forLanguageTag("ar")
    val clock = time.format(DateTimeFormatter.ofPattern("h:mm a", locale))
    if (time.toLocalDate() == LocalDate.now(time.zone)) return clock
    return time.format(DateTimeFormatter.ofPattern("d MMM", locale)) + " " + clock
}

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

private const val ARABIC_DIGITS = "٠١٢٣٤٥٦٧٨٩"

/** Arabic-Indic digits with the Arabic thousands separator (4500 -> 4,500 in Arabic digits). */
fun arabicNumber(value: Long): String =
    String.format(Locale.US, "%,d", value)
        .map { ch -> if (ch in '0'..'9') ARABIC_DIGITS[ch - '0'] else if (ch == ',') '٬' else ch }
        .joinToString("")

/** Latin digits in [text] as Arabic-Indic ones ("123" -> "١٢٣"); other characters stay. */
fun arabicDigits(text: String): String =
    text.map { ch -> if (ch in '0'..'9') ARABIC_DIGITS[ch - '0'] else ch }.joinToString("")

/**
 * A marketplace price (whole pounds): the amount with the pound sign, the negotiable note after it,
 * or the free label for a free item.
 * [withNegotiableNote] false leaves the note out, for screens that show it beside the price.
 */
fun listingPrice(price: Int?, priceType: String, withNegotiableNote: Boolean = true): String {
    val type = PriceType.fromKey(priceType)
    if (type == PriceType.FREE) return "ببلاش / هدية"
    val amount = price?.let { "${arabicNumber(it.toLong())} ج" }
    val note = "قابل للتفاوض".takeIf { type == PriceType.NEGOTIABLE && withNegotiableNote }
    return listOfNotNull(amount, note).joinToString(" · ")
}

/**
 * "N listings" with Arabic counting (one, two, 3 to 10, 11 and up). Picked here rather than with
 * <plurals>, which follow the phone's language: on an English phone Arabic would get English rules.
 */
@Composable
fun listingCountLabel(count: Int): String = when {
    count <= 0 -> stringResource(R.string.listing_count_zero)
    count == 1 -> stringResource(R.string.listing_count_one)
    count == 2 -> stringResource(R.string.listing_count_two)
    count % 100 in 3..10 -> stringResource(R.string.listing_count_few, arabicNumber(count.toLong()))
    else -> stringResource(R.string.listing_count_many, arabicNumber(count.toLong()))
}

/** The price as TalkBack should say it: the full word for pounds instead of the short sign. */
@Composable
fun listingPriceSpoken(price: Int?, priceType: String): String = when (PriceType.fromKey(priceType)) {
    PriceType.FREE -> stringResource(R.string.price_spoken_free)
    PriceType.NEGOTIABLE -> price?.let { stringResource(R.string.price_spoken_negotiable, it.toString()) } ?: stringResource(R.string.price_type_negotiable)
    else -> price?.let { stringResource(R.string.price_spoken, it.toString()) }.orEmpty()
}

@Composable
fun listingStatusLabel(status: ListingStatus): String = stringResource(
    when (status) {
        ListingStatus.PENDING -> R.string.listing_status_pending
        ListingStatus.ACTIVE -> R.string.listing_status_active
        ListingStatus.REJECTED -> R.string.listing_status_rejected
        ListingStatus.SOLD -> R.string.listing_status_sold
        ListingStatus.RENTED -> R.string.listing_status_rented
        ListingStatus.EXPIRED -> R.string.listing_status_expired
    },
)

@Composable
fun priceTypeLabel(type: PriceType): String = stringResource(
    when (type) {
        PriceType.FIXED -> R.string.price_type_fixed
        PriceType.NEGOTIABLE -> R.string.price_type_negotiable
        PriceType.FREE -> R.string.price_type_free
    },
)

@Composable
fun conditionLabel(condition: ListingCondition): String = stringResource(
    when (condition) {
        ListingCondition.NEW -> R.string.condition_new
        ListingCondition.LIKE_NEW -> R.string.condition_like_new
        ListingCondition.USED -> R.string.condition_used
    },
)

@Composable
fun reportReasonLabel(reason: ListingReportReason): String = stringResource(
    when (reason) {
        ListingReportReason.FRAUD -> R.string.report_reason_fraud
        ListingReportReason.PROHIBITED -> R.string.report_reason_prohibited
        ListingReportReason.WRONG_INFO -> R.string.report_reason_wrong_info
        ListingReportReason.DUPLICATE -> R.string.report_reason_duplicate
        ListingReportReason.ALREADY_CLOSED -> R.string.report_reason_already_closed
        ListingReportReason.FAKE -> R.string.report_reason_fake
        ListingReportReason.OTHER -> R.string.report_reason_other
    },
)

/** "2026-01-05" -> the month and year in Arabic with Arabic digits; empty when it cannot be read. */
fun formatMonthYear(date: String?): String {
    val parsed = date?.let { runCatching { java.time.LocalDate.parse(it.take(10)) }.getOrNull() } ?: return ""
    val month = parsed.month.getDisplayName(java.time.format.TextStyle.FULL_STANDALONE, Locale.forLanguageTag("ar"))
    return "$month ${arabicNumber(parsed.year.toLong()).replace("٬", "")}"
}

/**
 * Days since a date as Egyptian Arabic words, for the my-listings meta line: today, yesterday, two
 * days, N days, a week, two weeks, N weeks, then the date itself. Empty when unreadable.
 */
fun relativeDays(iso: String?): String {
    val time = parse(iso) ?: return ""
    val days = java.time.temporal.ChronoUnit.DAYS.between(time.toLocalDate(), java.time.LocalDate.now(time.offset))
    return when {
        days <= 0 -> "النهارده"
        days == 1L -> "امبارح"
        days == 2L -> "من يومين"
        days in 3..6 -> "من ${arabicNumber(days)} أيام"
        days in 7..13 -> "من أسبوع"
        days in 14..20 -> "من أسبوعين"
        days in 21..29 -> "من ${arabicNumber(days / 7)} أسابيع"
        else -> formatDate(iso)
    }
}

/** Words that do not stand alone as a first name: أم أحمد, أبو علي, عبد الله. */
private val NAME_PREFIXES = setOf("أم", "ام", "أبو", "ابو", "عبد")

/** What Home greets a user by: the first word of the name, or the first two after أم / أبو / عبد. */
fun firstName(name: String?): String? {
    val words = name?.trim()?.split(Regex("\\s+"))?.filter { it.isNotEmpty() }.orEmpty()
    if (words.isEmpty()) return null
    return if (words.size > 1 && words[0] in NAME_PREFIXES) "${words[0]} ${words[1]}" else words[0]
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
    "food" in kind -> Icons.Outlined.DeliveryDining
    "listing" in kind -> Icons.Outlined.ShoppingBag
    "firm" in kind -> Icons.Outlined.Storefront
    "article" in kind || "news" in kind -> Icons.Outlined.Newspaper
    "invit" in kind -> Icons.Outlined.Handshake
    else -> Icons.Outlined.Notifications
}

/**
 * Posts have two kinds: news and death notices. The server still knows `article` and
 * `announcement` (older posts carry them), so anything that is not `deaths` reads as news.
 */
@Composable
fun kindLabel(kind: String): String = when (kind) {
    "deaths" -> stringResource(R.string.kind_deaths)
    else -> stringResource(R.string.kind_news)
}

/** A death notice stays neutral (gray); news is green. */
fun kindTone(kind: String): BadgeTone = when (kind) {
    "deaths" -> BadgeTone.Gray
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

// ---- Optional titles: what to show when an article or a listing has none ----

/** The title, or the start of the text when the author wrote none. */
fun displayTitle(title: String, fallback: String?, length: Int = 60): String =
    title.takeIf { it.isNotBlank() } ?: fallback.orEmpty().replace(Regex("\\s+"), " ").trim().let {
        if (it.length > length) it.take(length).trimEnd() + "…" else it
    }

val com.aghourservices.data.remote.ArticleDto.displayTitle: String get() = displayTitle(title, body)
val com.aghourservices.data.remote.HomeArticleDto.displayTitle: String get() = displayTitle(title, excerpt)
val com.aghourservices.data.remote.ListingDto.displayTitle: String get() = displayTitle(title, category.name)
val com.aghourservices.data.remote.ListingDetailsDto.displayTitle: String get() = displayTitle(title, description ?: category.name)
val com.aghourservices.data.remote.MyListingDto.displayTitle: String get() = displayTitle(title, description ?: category.name)
val com.aghourservices.data.remote.HomeListingDto.displayTitle: String get() = displayTitle(title, null)
