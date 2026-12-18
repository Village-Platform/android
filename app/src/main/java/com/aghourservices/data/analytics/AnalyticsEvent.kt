package com.aghourservices.data.analytics

import com.aghourservices.data.remote.ArticleDto
import com.aghourservices.data.remote.FirmDto

/**
 * Tracking plan: every analytics event the app sends, in one place (docs/analytics.md lists them
 * for people reading the dashboard).
 *
 * - Names are snake_case, at most 40 characters. GA4 recommended names (login, sign_up, search,
 *   share) are used where one fits, so Firebase's built-in reports understand them.
 * - Params carry ids, enum keys, counts and business names. Never a user's name, phone or email:
 *   Google Analytics forbids personal data.
 * - Renaming an event or a param splits its history in the dashboard. Add new ones instead.
 */
sealed class AnalyticsEvent(val name: String, val params: Map<String, Any?> = emptyMap()) {

    // ---- Auth ----

    data object Login : AnalyticsEvent("login", mapOf("method" to "phone"))

    data object SignUp : AnalyticsEvent("sign_up", mapOf("method" to "phone"))

    /** The server refused a login or sign-up (wrong password, phone already used…). */
    data class AuthFailed(val flow: AuthFlow, val httpStatus: Int?) :
        AnalyticsEvent("auth_failed", mapOf("flow" to flow.key, "http_status" to httpStatus))

    data object Logout : AnalyticsEvent("logout")

    data object PasswordChanged : AnalyticsEvent("password_changed")

    data object AccountDeleted : AnalyticsEvent("account_deleted")

    /** First-launch welcome screen closed: "start" browses as a guest, "login" opens sign in. */
    data class WelcomeCompleted(val choice: String) : AnalyticsEvent("welcome_completed", mapOf("choice" to choice))

    // ---- Discovery ----

    /** A search that returned its first page; [resultsCount] = 0 shows what people miss. */
    data class Search(val term: String, val categoryId: Long?, val resultsCount: Int) : AnalyticsEvent(
        "search",
        mapOf("search_term" to scrubSearchTerm(term), "category_id" to categoryId, "results_count" to resultsCount),
    )

    data class SelectCategory(val categoryId: Long, val categoryName: String?, val source: Source) : AnalyticsEvent(
        "select_category",
        mapOf("category_id" to categoryId, "category_name" to categoryName, "source" to source.key),
    )

    /** A firm page finished loading. */
    data class ViewFirm(val firm: FirmDto) : AnalyticsEvent(
        "view_firm",
        mapOf(
            "firm_id" to firm.id,
            "firm_name" to firm.name,
            "category_id" to firm.category.id,
            "category_name" to firm.category.name,
        ),
    )

    /** Call / WhatsApp / map tapped on a firm page: the moment the app delivered value. */
    data class ContactFirm(val firm: FirmDto, val channel: ContactChannel) : AnalyticsEvent(
        "contact_firm",
        mapOf("firm_id" to firm.id, "category_id" to firm.category.id, "channel" to channel.key),
    )

    data class Share(val contentType: String, val itemId: Long) :
        AnalyticsEvent("share", mapOf("content_type" to contentType, "item_id" to itemId))

    // ---- News ----

    /** null kind = the "all" chip. */
    data class FilterNews(val kind: String?) : AnalyticsEvent("filter_news", mapOf("kind" to (kind ?: "all")))

    /** An article page finished loading. */
    data class ViewArticle(val article: ArticleDto) : AnalyticsEvent(
        "view_article",
        mapOf("article_id" to article.id, "article_kind" to article.kind, "article_title" to article.title),
    )

    // ---- Account ----

    data class ChangeTheme(val theme: String) : AnalyticsEvent("change_theme", mapOf("theme" to theme))

    data class OpenNotification(val kind: String) : AnalyticsEvent("open_notification", mapOf("kind" to kind))

    data object MarkAllNotificationsRead : AnalyticsEvent("mark_all_notifications_read")

    // ---- Support, rating, updates ----

    /** The optional support screen was opened. */
    data object SupportOpened : AnalyticsEvent("support_opened")

    /** A support account was copied or its app opened ([method]: instapay / vodafone_cash). */
    data class SupportAction(val method: String, val action: String) :
        AnalyticsEvent("support_action", mapOf("method" to method, "action" to action))

    /**
     * The invitation to support outside the support screen: [placement] home (card) / profile (card) /
     * sheet (after a good moment); [action] shown (sheet) / open / close.
     */
    data class SupportPrompt(val placement: String, val action: String) :
        AnalyticsEvent("support_prompt", mapOf("placement" to placement, "action" to action))

    /** "Contact us" tapped ([channel]: facebook / whatsapp). */
    data class ContactUs(val channel: String) : AnalyticsEvent("contact_us", mapOf("channel" to channel))

    /** The Play in-app review flow was launched ([source]: prompt / menu). Play never says if a review was left. */
    data class RateApp(val source: String) : AnalyticsEvent("rate_app", mapOf("source" to source))

    /** A Play update was offered ([type]: flexible / immediate). */
    data class UpdateOffered(val type: String) : AnalyticsEvent("update_offered", mapOf("type" to type))

    // ---- Marketplace ----

    /** The market tab came on screen. */
    data object MarketOpened : AnalyticsEvent("market_opened")

    /** A listing page finished loading (once per visit). The title is the seller's text: not sent. */
    data class ListingViewed(val listingId: Long, val categoryId: Long) :
        AnalyticsEvent("listing_viewed", mapOf("listing_id" to listingId, "category_id" to categoryId))

    /** Call or WhatsApp tapped on a listing: the marketplace's moment of value. */
    data class ListingContact(val listingId: Long, val categoryId: Long, val channel: ContactChannel) :
        AnalyticsEvent("listing_contact", mapOf("listing_id" to listingId, "category_id" to categoryId, "channel" to channel.key))

    data class ListingCreated(val listingId: Long, val categoryId: Long, val photos: Int) :
        AnalyticsEvent("listing_created", mapOf("listing_id" to listingId, "category_id" to categoryId, "photos" to photos))

    data class ListingSold(val listingId: Long, val categoryId: Long) :
        AnalyticsEvent("listing_sold", mapOf("listing_id" to listingId, "category_id" to categoryId))

    // ---- Food delivery ----

    /** Where people enter food delivery from, since it left the bottom bar: is the Home card found? */
    data class FoodOpened(val entry: FoodEntry) : AnalyticsEvent("food_opened", mapOf("entry" to entry.key))

    // ---- Content submitted from the app (firms and articles) ----

    data class ManageContent(val entity: Entity, val action: Action) :
        AnalyticsEvent("manage_content", mapOf("entity" to entity.key, "action" to action.key))

    enum class AuthFlow(val key: String) { Login("login"), SignUp("sign_up") }
    enum class Source(val key: String) { Home("home"), Explore("explore") }
    enum class FoodEntry(val key: String) { HomeCard("home_card"), HomeOrder("home_order"), HomeCart("home_cart"), Explore("explore") }
    enum class ContactChannel(val key: String) { Call("call"), WhatsApp("whatsapp"), Map("map") }
    enum class Entity(val key: String) { Firm("firm"), Article("article") }
    enum class Action(val key: String) { Create("create"), Update("update"), Delete("delete") }

    private companion object {
        val PhoneLike = Regex("\\d{7,}")

        /** People sometimes type a phone number into search; never send one to Analytics. */
        fun scrubSearchTerm(term: String): String = term.trim().lowercase().replace(PhoneLike, "[number]")
    }
}
