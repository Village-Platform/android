package com.aghourservices.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

// ---- Envelopes (match the Rails API: { data, meta } and { error }) ----

@Serializable
data class ListResponse<T>(val data: List<T>, val meta: PageMeta)

@Serializable
data class ItemResponse<T>(val data: T)

/** Lists that are not paginated (no meta). */
@Serializable
data class DataList<T>(val data: List<T>)

@Serializable
data class PageMeta(
    val page: Int,
    @SerialName("per_page") val perPage: Int,
    val total: Int,
    @SerialName("total_pages") val totalPages: Int,
    @SerialName("unread_count") val unreadCount: Int = 0,
)

/**
 * GET app_config, edited in the dashboard. Unknown flags are ignored and a missing flag means off;
 * an unset value is null and whatever it would show stays hidden.
 */
@Serializable
data class AppConfigDto(
    val features: Map<String, Boolean> = emptyMap(),
    val support: SupportConfigDto = SupportConfigDto(),
    val contact: ContactConfigDto = ContactConfigDto(),
    val android: AndroidConfigDto = AndroidConfigDto(),
    /** The DorfSys server the Food Delivery tab talks to (android#73); null hides the tab. */
    @SerialName("dorfsys_api_url") val dorfsysApiUrl: String? = null,
) {
    /**
     * Ordering food: the cart, checkout and the user's orders. The `food_ordering` flag on and a
     * DorfSys server to ask. The server refuses a DorfSys token outside it anyway; this only hides
     * what would fail.
     */
    val foodOrderingOn: Boolean get() = features["food_ordering"] == true && !dorfsysApiUrl.isNullOrBlank()

    /**
     * The Food Delivery tab: restaurants and menus. `food_browsing` shows it without ordering.
     * Versions before it know only `food_ordering`, which still shows the tab on its own, so the
     * server keeps that flag meaning "may order" (never widen it to people who should only browse).
     */
    val foodTabOn: Boolean get() = foodOrderingOn || (features["food_browsing"] == true && !dorfsysApiUrl.isNullOrBlank())
}

/** Optional support: where people may send money if they want to (InstaPay, Vodafone Cash). */
@Serializable
data class SupportConfigDto(
    val instapay: String? = null,
    /** An ipn.eg payment link: opens the InstaPay app on the transfer. */
    @SerialName("instapay_link") val instapayLink: String? = null,
    @SerialName("vodafone_cash") val vodafoneCash: String? = null,
    /** The thank-you text for the support screen (the server sends a default one). */
    val message: String? = null,
) {
    /** At least one account to show: otherwise the support entry points are hidden. */
    val available: Boolean get() = !instapay.isNullOrBlank() || !vodafoneCash.isNullOrBlank()
}

@Serializable
data class ContactConfigDto(
    @SerialName("facebook_url") val facebookUrl: String? = null,
    /** Local spelling, digits only: 01xxxxxxxxx. */
    val whatsapp: String? = null,
) {
    val available: Boolean get() = !facebookUrl.isNullOrBlank() || !whatsapp.isNullOrBlank()
}

@Serializable
data class AndroidConfigDto(
    /** Installs with a lower versionCode must update from Google Play before using the app. */
    @SerialName("min_version_code") val minVersionCode: Int? = null,
)

@Serializable
data class ErrorEnvelope(val error: ApiErrorBody)

@Serializable
data class ApiErrorBody(
    val code: String,
    val message: String,
    val details: JsonObject? = null,
)

// ---- Resources ----

@Serializable
data class CategoryDto(
    val id: Long,
    val name: String,
    val description: String? = null,
    val icon: String? = null,
    /** Category image (relative to the API host, see categoryIconUrl); null = show the app logo. */
    @SerialName("icon_url") val iconUrl: String? = null,
    val position: Int = 0,
    /** Only a super admin receives inactive categories. */
    val active: Boolean = true,
)

@Serializable
data class CategoryRefDto(
    val id: Long,
    val name: String,
    /** Same key as CategoryDto.icon; optional so the app works before/after the API includes it. */
    val icon: String? = null,
    @SerialName("icon_url") val iconUrl: String? = null,
)

@Serializable
data class FirmDto(
    val id: Long,
    val name: String,
    val description: String? = null,
    val phone: String? = null,
    val whatsapp: String? = null,
    val address: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    @SerialName("working_hours") val workingHours: String? = null,
    val status: String,
    val category: CategoryRefDto,
    /** Optional so the app works with older API responses; null hides the owner controls. */
    @SerialName("owner_id") val ownerId: Long? = null,
    /** Set when review rejected the firm (status is then "suspended"). Only its owner and staff see it. */
    @SerialName("rejection_reason") val rejectionReason: String? = null,
    /** What the signed-in user may do, from the server's FirmPolicy. null on older API versions. */
    val can: CanDto? = null,
    /** Up to five images (issue #169). Empty on older API versions. */
    val attachments: List<AttachmentDto> = emptyList(),
    /** Open right now in Cairo time; null when the firm's hours are unknown (or an older API). */
    @SerialName("is_open_now") val isOpenNow: Boolean? = null,
    /** Ready to show, Egyptian Arabic: "مفتوح · يقفل ١٢ بالليل", "مقفول · يفتح ١٠ الصبح", or the firm's note. */
    @SerialName("status_text") val statusText: String? = null,
    /** Open around the clock (the owner said so); `hours` is then usually empty. */
    @SerialName("is_24h") val is24h: Boolean = false,
    /** The owner's note ("بالحجز المسبق"); the server shows it as [statusText] when set. */
    @SerialName("hours_note") val hoursNote: String? = null,
    /** The weekly opening periods (FirmHour), Saturday first; empty when the firm set none or on older APIs. */
    val hours: List<FirmHourDto> = emptyList(),
    @SerialName("is_featured") val isFeatured: Boolean = false,
    /** The green verified badge, granted by super admins; false on older API versions. */
    val verified: Boolean = false,
    /** Shown first in its category as an ad (the server orders it): tagged «إعلان». */
    val advertised: Boolean = false,
    /** The owner's public card; null for staff-owned directory entries and on older API versions. */
    val owner: PublicUserDto? = null,
    /** Saved to the signed-in user's favorites (server-side; false for guests). */
    @SerialName("is_favorite") val isFavorite: Boolean = false,
) {
    /** Rejected in review (Firm#rejected? on the server), as opposed to suspended later. */
    val isRejected: Boolean get() = status == "suspended" && !rejectionReason.isNullOrBlank()
}

/**
 * One opening period of a firm on one day: [dayOfWeek] 0 Saturday … 6 Friday, times "HH:MM" (24 h).
 * A closing time not after the opening one runs past midnight. [isClosed] marks a day off.
 */
@Serializable
data class FirmHourDto(
    @SerialName("day_of_week") val dayOfWeek: Int,
    @SerialName("is_closed") val isClosed: Boolean = false,
    @SerialName("opens_at") val opensAt: String? = null,
    @SerialName("closes_at") val closesAt: String? = null,
)

/** An image of a firm or an article. [url] is relative to the API host (resolve with [apiAssetUrl]). */
@Serializable
data class AttachmentDto(
    val id: Long,
    val url: String,
    @SerialName("content_type") val contentType: String? = null,
)

/**
 * What the signed-in user may do with a firm, an article, a listing or a comment, from the server's
 * policy. The apps show a control only when its flag is true; the server still decides. Every flag
 * defaults to false, so a flag an older server does not send hides its control.
 */
@Serializable
data class CanDto(
    val update: Boolean = false,
    val destroy: Boolean = false,
    /** Approve / reject a submission (reviewers). */
    val review: Boolean = false,
    /** Firms: change the status (super admins). */
    val moderate: Boolean = false,
    /** Save to favorites (any signed-in user). */
    val favorite: Boolean = false,
    /** Articles: react and comment (signed-in users, published articles). */
    val react: Boolean = false,
    val comment: Boolean = false,
    /** Listings: report (signed-in users other than the owner). */
    val report: Boolean = false,
)

@Serializable
data class AuthorDto(
    val id: Long,
    val name: String,
    /** Relative to the API host; null without a picture or on older API versions. */
    @SerialName("avatar_url") val avatarUrl: String? = null,
    /** Granted by a super admin only (backend #236); false on older API versions. */
    val verified: Boolean = false,
)

/**
 * Someone else's public profile (GET users/{id}), or the short card embedded as a firm's owner.
 * Never carries the phone, email or role: the server sends a separate allowlisted shape.
 */
@Serializable
data class PublicUserDto(
    val id: Long,
    val name: String,
    @SerialName("avatar_url") val avatarUrl: String? = null,
    /** Profile only (null in the short card). */
    @SerialName("joined_at") val joinedAt: String? = null,
    @SerialName("firms_count") val firmsCount: Int? = null,
    @SerialName("articles_count") val articlesCount: Int? = null,
    /** Granted by a super admin only (backend #236); false on older API versions. */
    val verified: Boolean = false,
)

@Serializable
data class ArticleDto(
    val id: Long,
    /** Optional: "" when the author wrote none (show the body instead, see [hasTitle]). */
    val title: String = "",
    val body: String,
    val kind: String,
    @SerialName("published_at") val publishedAt: String? = null,
    /** pending / approved / rejected. Only the author and staff ever see a non-approved one. */
    @SerialName("review_status") val reviewStatus: String? = null,
    @SerialName("rejection_reason") val rejectionReason: String? = null,
    val author: AuthorDto,
    /** What the signed-in user may do, from the server's ArticlePolicy. null on older API versions. */
    val can: CanDto? = null,
    /** Up to five images (issue #169). Empty on older API versions. */
    val attachments: List<AttachmentDto> = emptyList(),
    /** خبر / إعلان / مقال / وفاة, sent only inside GET /home (no longer shown). */
    @SerialName("type_label") val typeLabel: String? = null,
    /** Counts per reaction key (like / love / pray). */
    val reactions: Map<String, Int> = emptyMap(),
    @SerialName("reactions_count") val reactionsCount: Int = 0,
    /** The signed-in user's own reaction key, null if none. */
    @SerialName("my_reaction") val myReaction: String? = null,
    @SerialName("comments_count") val commentsCount: Int = 0,
    @SerialName("is_favorite") val isFavorite: Boolean = false,
) {
    val hasTitle: Boolean get() = title.isNotBlank()
}

/** GET /home: the whole home screen in one call. `user` is null for a guest. */
@Serializable
data class HomeDto(
    val user: HomeUserDto? = null,
    val categories: List<CategoryDto> = emptyList(),
    @SerialName("latest_news") val latestNews: HomeNewsDto = HomeNewsDto(),
    @SerialName("new_in_market") val newInMarket: List<HomeListingDto> = emptyList(),
    @SerialName("featured_businesses") val featuredBusinesses: List<FirmDto> = emptyList(),
    @SerialName("emergency_numbers") val emergencyNumbers: List<EmergencyNumberDto> = emptyList(),
)

/** A main banner (GET home_banners). [destination]: see ui/home/bannerTarget; media: ui/home/BannerVideo. */
@Serializable
data class HomeBannerDto(
    val id: Long,
    val title: String = "",
    val description: String? = null,
    @SerialName("image_url") val imageUrl: String? = null,
    /** Optional MP4 shown instead of the image (which is then its poster). Servers before it omit it. */
    @SerialName("video_url") val videoUrl: String? = null,
    val destination: String? = null,
)

@Serializable
data class HomeUserDto(
    val id: Long,
    @SerialName("first_name") val firstName: String = "",
    @SerialName("avatar_initial") val avatarInitial: String? = null,
    @SerialName("avatar_url") val avatarUrl: String? = null,
    @SerialName("unread_notifications_count") val unreadNotificationsCount: Int = 0,
)

/** The newest article in full, then the next ones short. */
@Serializable
data class HomeNewsDto(
    val featured: ArticleDto? = null,
    val items: List<HomeArticleDto> = emptyList(),
)

@Serializable
data class HomeArticleDto(
    val id: Long,
    /** Optional: "" without one (lead with [excerpt] then). */
    val title: String = "",
    val kind: String,
    @SerialName("type_label") val typeLabel: String? = null,
    val excerpt: String? = null,
    @SerialName("cover_url") val coverUrl: String? = null,
    @SerialName("published_at") val publishedAt: String? = null,
    /** The author's public card; null on older API versions. */
    val author: AuthorDto? = null,
    @SerialName("comments_count") val commentsCount: Int = 0,
)

@Serializable
data class HomeListingDto(
    val id: Long,
    /** Optional: "" without one. */
    val title: String = "",
    @SerialName("cover_thumb_url") val coverThumbUrl: String? = null,
    val price: Int? = null,
    @SerialName("price_type") val priceType: String = "fixed",
    /** "٤٬٥٠٠ ج", "٤٬٥٠٠ ج · قابل للتفاوض" or "ببلاش". */
    @SerialName("price_text") val priceText: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    /** Set only on real estate: its [priceText] is then the price to show, [price] being per unit. */
    @SerialName("deal_type") val dealType: String? = null,
)

@Serializable
data class EmergencyNumberDto(val id: Long, val name: String, val number: String)

/** GET emergency_numbers: the emergency directory (backend docs/home-discover-api.md). */
@Serializable
data class EmergencyDirectoryDto(
    val categories: List<EmergencyCategoryDto> = emptyList(),
    val filters: List<EmergencyFilterDto> = emptyList(),
)

@Serializable
data class EmergencyCategoryDto(val key: String, val name: String, val numbers: List<EmergencyDirectoryNumberDto> = emptyList())

@Serializable
data class EmergencyDirectoryNumberDto(
    val id: Long,
    val name: String,
    val number: String,
    @SerialName("alternative_number") val alternativeNumber: String? = null,
    /** A key of EmergencyContactIcon; unknown keys show as a phone. */
    val icon: String? = null,
    val tags: List<String> = emptyList(),
    @SerialName("show_on_home") val showOnHome: Boolean = false,
    @SerialName("home_label") val homeLabel: String? = null,
)

@Serializable
data class EmergencyFilterDto(val key: String, val name: String)

@Serializable
data class UserDto(
    val id: Long,
    val name: String,
    val phone: String,
    val email: String? = null,
    val role: String,
    /** Relative to the API host; null = no picture (the letter avatar is shown). */
    @SerialName("avatar_url") val avatarUrl: String? = null,
    /** Granted by a super admin only (backend #236); false on older API versions. */
    val verified: Boolean = false,
)

/**
 * Any signed-in user may submit a firm or an article (FirmPolicy / ArticlePolicy#create?); both go
 * to review in the dashboard. The role is not read here: the app is the same for every account.
 */
val UserDto?.canManageFirms: Boolean get() = this != null
val UserDto?.canManageArticles: Boolean get() = this != null

@Serializable
data class AuthPayload(val token: String, val user: UserDto)

@Serializable
data class NotificationDto(
    val id: Long,
    val kind: String,
    val title: String,
    val body: String,
    val read: Boolean,
    val data: JsonObject? = null,
    @SerialName("created_at") val createdAt: String? = null,
)

// ---- Requests ----

@Serializable
data class LoginRequest(val phone: String, val password: String)

@Serializable
data class RegisterRequest(val user: RegisterUser)

@Serializable
data class RegisterUser(
    val name: String,
    val phone: String,
    val email: String? = null,
    val password: String,
    @SerialName("password_confirmation") val passwordConfirmation: String,
)

@Serializable
data class UpdateMeRequest(val user: UpdateMeUser)

@Serializable
data class UpdateMeUser(
    val password: String,
    @SerialName("password_confirmation") val passwordConfirmation: String,
    @SerialName("current_password") val currentPassword: String,
)

/**
 * PATCH /me answer to a new password. The server revokes every token of the user, including the one
 * that sent the request, and returns the replacement in meta.token.
 */
@Serializable
data class PasswordChangedResponse(val data: UserDto, val meta: TokenMeta? = null)

@Serializable
data class TokenMeta(val token: String? = null)

/**
 * PATCH /me with the profile fields. An empty [UpdateProfileUser.email] clears it on the server.
 * Not null: AppContainer's Json drops null fields (explicitNulls = false), so a null would leave the
 * old email in place.
 */
@Serializable
data class UpdateProfileRequest(val user: UpdateProfileUser)

@Serializable
data class UpdateProfileUser(val name: String, val email: String)

@Serializable
data class DeleteMeRequest(val password: String)

@Serializable
data class TopicDto(
    val key: String,
    val name: String,
    val description: String? = null,
    val subscribed: Boolean,
)

@Serializable
data class DeviceDto(
    @SerialName("installation_id") val installationId: String,
    val token: String,
    val platform: String,
    @SerialName("app_version") val appVersion: String? = null,
    val locale: String? = null,
)

@Serializable
data class RegisterDeviceRequest(
    val token: String,
    val locale: String? = null,
    @SerialName("app_version") val appVersion: String? = null,
    val platform: String? = null,
)

@Serializable
data class GuestPayload(val token: String)

// ---- Marketplace. Contract: docs/marketplace-api.md in the backend repo ----
// Enum fields stay strings, like FirmDto.status, so a value a newer server adds never breaks
// decoding; the typed views (ListingStatus, PriceType, ListingCondition) map them.

enum class ListingStatus(val key: String) {
    PENDING("pending"), ACTIVE("active"), REJECTED("rejected"), SOLD("sold"), EXPIRED("expired"),
    /** A real estate listing for rent, closed as rented; the owner can put it back. */
    RENTED("rented");

    companion object {
        fun fromKey(key: String?): ListingStatus? = entries.firstOrNull { it.key == key }
    }
}

enum class PriceType(val key: String) {
    FIXED("fixed"), NEGOTIABLE("negotiable"), FREE("free");

    companion object {
        fun fromKey(key: String?): PriceType? = entries.firstOrNull { it.key == key }
    }
}

enum class ListingCondition(val key: String) {
    NEW("new"), LIKE_NEW("like_new"), USED("used");

    companion object {
        fun fromKey(key: String?): ListingCondition? = entries.firstOrNull { it.key == key }
    }
}

enum class ListingReportReason(val key: String) {
    FRAUD("fraud"), PROHIBITED("prohibited"), WRONG_INFO("wrong_info"), DUPLICATE("duplicate"), OTHER("other"),
    /** Already rented or sold, and fake: offered on real estate listings. */
    ALREADY_CLOSED("already_closed"), FAKE("fake"),
}

// ---- Real estate. Contract: docs/real-estate-api.md in the backend repo ----

/** The parent category's key; its sub-types (flat, house, farm_land, building_plot, shop) sit under it. */
const val REAL_ESTATE_KEY = "real_estate"

enum class DealType(val key: String) {
    SALE("sale"), RENT("rent");

    companion object {
        fun fromKey(key: String?): DealType? = entries.firstOrNull { it.key == key }
    }
}

enum class RentPeriod(val key: String) {
    MONTHLY("monthly"), YEARLY("yearly"), SEASON("season");

    companion object {
        fun fromKey(key: String?): RentPeriod? = entries.firstOrNull { it.key == key }
    }
}

enum class AdvertiserType(val key: String) {
    OWNER("owner"), BROKER("broker");

    companion object {
        fun fromKey(key: String?): AdvertiserType? = entries.firstOrNull { it.key == key }
    }
}

/** What [ListingDto.price] is per; [ListingDto.totalPrice] is the whole. */
enum class PriceUnit(val key: String) {
    TOTAL("total"), PER_M2("per_m2"), PER_QIRAT("per_qirat"), PER_FEDDAN_YEAR("per_feddan_year"), PER_MONTH("per_month");

    companion object {
        fun fromKey(key: String?): PriceUnit? = entries.firstOrNull { it.key == key }
    }
}

/** A form field's kind (GET listing_categories/:id/attributes). */
enum class AttributeType(val key: String) {
    NUMBER("number"), ENUM("enum"), MULTI_ENUM("multi_enum"), TEXT("text"), BOOL("bool");

    companion object {
        fun fromKey(key: String?): AttributeType? = entries.firstOrNull { it.key == key }
    }
}

/** An option of an enum field, or a deal / period / unit: the value is sent, the label shown. */
@Serializable
data class LabeledValueDto(val value: String, val label: String)

/** One field of a category's listing form. A sub-type's form also has its parent's fields. */
@Serializable
data class AttributeDefinitionDto(
    val key: String,
    val type: String,
    val label: String,
    val unit: String? = null,
    val required: Boolean = false,
    @SerialName("sort_order") val sortOrder: Int = 0,
    /** For enum and multi_enum. */
    val options: List<LabeledValueDto>? = null,
    /** number: the range; text: max is the length. */
    val min: Double? = null,
    val max: Double? = null,
    /** number: whole numbers only. */
    val integer: Boolean? = null,
    /** "rent" / "sale": the field applies to that deal only (the deposit is rent only). */
    @SerialName("deal_type") val dealType: String? = null,
) {
    val typeEnum: AttributeType? get() = AttributeType.fromKey(type)
    fun appliesTo(deal: DealType?): Boolean = dealType == null || deal == null || dealType == deal.key
}

/** GET listing_categories/:id/attributes: everything the listing form of a category needs. */
@Serializable
data class CategoryFormDto(
    val category: ListingCategoryDto,
    val attributes: List<AttributeDefinitionDto> = emptyList(),
    @SerialName("real_estate") val realEstate: Boolean = false,
    @SerialName("deal_types") val dealTypes: List<LabeledValueDto> = emptyList(),
    @SerialName("rent_periods") val rentPeriods: List<LabeledValueDto> = emptyList(),
    @SerialName("advertiser_types") val advertiserTypes: List<LabeledValueDto> = emptyList(),
    /** By deal key ("sale" / "rent"): the units this sub-type takes. */
    @SerialName("price_units") val priceUnits: Map<String, List<LabeledValueDto>> = emptyMap(),
    @SerialName("listing_days") val listingDays: Int = 30,
)

/** A filled-in attribute as the details page lists it: a label and a value. */
@Serializable
data class AttributeRowDto(
    val key: String,
    val label: String,
    val value: JsonElement? = null,
    val text: String,
)

enum class ListingSort(val key: String) { NEWEST("newest"), PRICE_ASC("price_asc"), PRICE_DESC("price_desc") }

@Serializable
data class ListingCategoryDto(
    val id: Long,
    val name: String,
    /**
     * Key the app maps to a built-in icon: phones, appliances, furniture, vehicles, livestock,
     * agriculture, clothes, other; real_estate, flat, house, farm_land, building_plot, shop.
     */
    val icon: String? = null,
    val position: Int = 0,
    /** real_estate and its sub-types' keys; null for the other categories (and older servers). */
    val key: String? = null,
    @SerialName("parent_id") val parentId: Long? = null,
    @SerialName("max_images") val maxImages: Int = 5,
    /** A listing goes in one of these, never in a category that has them. */
    @SerialName("sub_types") val subTypes: List<ListingCategoryDto> = emptyList(),
) {
    val isRealEstate: Boolean get() = key == REAL_ESTATE_KEY
}

@Serializable
data class ListingCategoryRefDto(
    val id: Long,
    val name: String,
    val icon: String? = null,
    val key: String? = null,
    @SerialName("parent_id") val parentId: Long? = null,
)

/** A photo, in order (position 0 is the cover). Both URLs are relative to the API host and never change. */
@Serializable
data class ListingImageDto(
    val id: Long,
    val position: Int = 0,
    /** Up to 1280 px. */
    val url: String,
    /** Up to 400 px, for lists and grids. */
    @SerialName("thumb_url") val thumbUrl: String,
)

/** A listing in the market's lists (browse, favorites, home row). Never carries the seller's phone. */
@Serializable
data class ListingDto(
    val id: Long,
    /** Optional: "" without one (the cards then show the category). */
    val title: String = "",
    /** Whole pounds; null exactly when [priceType] is free. */
    val price: Int? = null,
    @SerialName("price_type") val priceType: String,
    val condition: String? = null,
    @SerialName("cover_thumb_url") val coverThumbUrl: String? = null,
    val category: ListingCategoryRefDto,
    @SerialName("location_note") val locationNote: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("is_favorite") val isFavorite: Boolean = false,
    /** Real estate (null / empty elsewhere): flat, house, farm_land, building_plot, shop. */
    @SerialName("sub_type") val subType: String? = null,
    @SerialName("deal_type") val dealType: String? = null,
    @SerialName("rent_period") val rentPeriod: String? = null,
    @SerialName("advertiser_type") val advertiserType: String? = null,
    @SerialName("price_unit") val priceUnit: String? = null,
    /** The area or land basin name, never an address. */
    @SerialName("location_area") val locationArea: String? = null,
    /** Inspected: an admin saw the property. */
    @SerialName("is_inspected") val isInspected: Boolean = false,
    /** The whole price (the price × the area when priced per unit); the price elsewhere. */
    @SerialName("total_price") val totalPrice: Long? = null,
    /** Ready to show: the unit price with the total, or the monthly rent. Null on older servers. */
    @SerialName("price_text") val priceText: String? = null,
    /** Land in every unit (qirat, feddan, …), one entry for the others. */
    @SerialName("area_display") val areaDisplay: List<String> = emptyList(),
    /** 3 to 5 chips for a card: rooms, area, furnishing. */
    val facts: List<String> = emptyList(),
) {
    val priceTypeEnum: PriceType? get() = PriceType.fromKey(priceType)
    val conditionEnum: ListingCondition? get() = ListingCondition.fromKey(condition)
    val dealTypeEnum: DealType? get() = DealType.fromKey(dealType)
    val priceUnitEnum: PriceUnit? get() = PriceUnit.fromKey(priceUnit)
    val isRealEstate: Boolean get() = subType != null
}

@Serializable
data class SellerDto(
    val id: Long,
    @SerialName("first_name") val firstName: String? = null,
    /** yyyy-MM-dd */
    @SerialName("member_since") val memberSince: String? = null,
    @SerialName("active_listings_count") val activeListingsCount: Int = 0,
    /** Granted by a super admin only (backend #236); false on older API versions. */
    val verified: Boolean = false,
)

/** The seller's account phone. Only sent to signed-in users. */
@Serializable
data class ContactDto(
    val phone: String,
    /** https://wa.me/20…, without a message; append ?text= for one. */
    @SerialName("whatsapp_link") val whatsappLink: String,
)

/** GET listings/:id. The owner also opens their own listing in any status ([mine]). */
@Serializable
data class ListingDetailsDto(
    val id: Long,
    /** Optional: "" without one (the screen then leads with the description). */
    val title: String = "",
    val description: String? = null,
    val price: Int? = null,
    @SerialName("price_type") val priceType: String,
    val condition: String? = null,
    val status: String,
    @SerialName("cover_thumb_url") val coverThumbUrl: String? = null,
    val category: ListingCategoryRefDto,
    @SerialName("location_note") val locationNote: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("expires_at") val expiresAt: String? = null,
    @SerialName("is_favorite") val isFavorite: Boolean = false,
    val images: List<ListingImageDto> = emptyList(),
    /** Old servers only; new code reads [can]. */
    val mine: Boolean = false,
    /** What the viewer may do (ListingPolicy): edit, delete, favorite, report, review. */
    val can: CanDto? = null,
    val seller: SellerDto? = null,
    /** null for guests: ask them to sign in before calling. */
    val contact: ContactDto? = null,
    /** Real estate (null / empty elsewhere): flat, house, farm_land, building_plot, shop. */
    @SerialName("sub_type") val subType: String? = null,
    @SerialName("deal_type") val dealType: String? = null,
    @SerialName("rent_period") val rentPeriod: String? = null,
    @SerialName("advertiser_type") val advertiserType: String? = null,
    @SerialName("price_unit") val priceUnit: String? = null,
    /** The area or land basin name, never an address. */
    @SerialName("location_area") val locationArea: String? = null,
    /** Inspected: an admin saw the property. */
    @SerialName("is_inspected") val isInspected: Boolean = false,
    /** The whole price (the price × the area when priced per unit); the price elsewhere. */
    @SerialName("total_price") val totalPrice: Long? = null,
    /** Ready to show: the unit price with the total, or the monthly rent. Null on older servers. */
    @SerialName("price_text") val priceText: String? = null,
    /** Land in every unit (qirat, feddan, …), one entry for the others. */
    @SerialName("area_display") val areaDisplay: List<String> = emptyList(),
    /** 3 to 5 chips for a card: rooms, area, furnishing. */
    val facts: List<String> = emptyList(),
    /** The raw attribute values by key. */
    val attributes: JsonObject = JsonObject(emptyMap()),
    /** The filled-in attributes with Arabic labels, in the form's order. */
    @SerialName("attribute_rows") val attributeRows: List<AttributeRowDto> = emptyList(),
) {
    val statusEnum: ListingStatus? get() = ListingStatus.fromKey(status)
    val priceTypeEnum: PriceType? get() = PriceType.fromKey(priceType)
    val conditionEnum: ListingCondition? get() = ListingCondition.fromKey(condition)
    val dealTypeEnum: DealType? get() = DealType.fromKey(dealType)
    val priceUnitEnum: PriceUnit? get() = PriceUnit.fromKey(priceUnit)
    val isRealEstate: Boolean get() = subType != null
}

/** The owner's view of a listing (my listings, create, edit). */
@Serializable
data class MyListingDto(
    val id: Long,
    /** Optional: "" without one. */
    val title: String = "",
    val description: String? = null,
    val price: Int? = null,
    @SerialName("price_type") val priceType: String,
    val condition: String? = null,
    @SerialName("location_note") val locationNote: String? = null,
    val status: String,
    @SerialName("rejection_reason") val rejectionReason: String? = null,
    val category: ListingCategoryRefDto,
    @SerialName("cover_thumb_url") val coverThumbUrl: String? = null,
    val images: List<ListingImageDto> = emptyList(),
    @SerialName("approved_at") val approvedAt: String? = null,
    @SerialName("expires_at") val expiresAt: String? = null,
    /** Whole days left in the market while active; null otherwise. */
    @SerialName("days_left") val daysLeft: Int? = null,
    @SerialName("sold_at") val soldAt: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
    val can: CanDto? = null,
    @SerialName("rented_at") val rentedAt: String? = null,
    /** Real estate (null / empty elsewhere): flat, house, farm_land, building_plot, shop. */
    @SerialName("sub_type") val subType: String? = null,
    @SerialName("deal_type") val dealType: String? = null,
    @SerialName("rent_period") val rentPeriod: String? = null,
    @SerialName("advertiser_type") val advertiserType: String? = null,
    @SerialName("price_unit") val priceUnit: String? = null,
    /** The area or land basin name, never an address. */
    @SerialName("location_area") val locationArea: String? = null,
    /** Inspected: an admin saw the property. */
    @SerialName("is_inspected") val isInspected: Boolean = false,
    /** The whole price (the price × the area when priced per unit); the price elsewhere. */
    @SerialName("total_price") val totalPrice: Long? = null,
    /** Ready to show: the unit price with the total, or the monthly rent. Null on older servers. */
    @SerialName("price_text") val priceText: String? = null,
    /** Land in every unit (qirat, feddan, …), one entry for the others. */
    @SerialName("area_display") val areaDisplay: List<String> = emptyList(),
    /** 3 to 5 chips for a card: rooms, area, furnishing. */
    val facts: List<String> = emptyList(),
    /** The raw attribute values by key, for the edit form. */
    val attributes: JsonObject = JsonObject(emptyMap()),
) {
    val statusEnum: ListingStatus? get() = ListingStatus.fromKey(status)
    val priceTypeEnum: PriceType? get() = PriceType.fromKey(priceType)
    val conditionEnum: ListingCondition? get() = ListingCondition.fromKey(condition)
    val dealTypeEnum: DealType? get() = DealType.fromKey(dealType)
    val priceUnitEnum: PriceUnit? get() = PriceUnit.fromKey(priceUnit)
    val isRealEstate: Boolean get() = subType != null
    val rentPeriodEnum: RentPeriod? get() = RentPeriod.fromKey(rentPeriod)
    val advertiserTypeEnum: AdvertiserType? get() = AdvertiserType.fromKey(advertiserType)
}

@Serializable
data class FavoriteStateDto(
    @SerialName("listing_id") val listingId: Long,
    @SerialName("is_favorite") val isFavorite: Boolean,
)

@Serializable
data class ReportListingRequest(val reason: String, val note: String? = null)

// ---- Wanted requests and saved searches ----

enum class WantedStatus(val key: String) {
    PENDING("pending"), ACTIVE("active"), REJECTED("rejected"), CLOSED("closed"), EXPIRED("expired");

    companion object {
        fun fromKey(key: String?): WantedStatus? = entries.firstOrNull { it.key == key }
    }
}

/** What the requester wants to do: buy or rent. */
enum class WantedDeal(val key: String) {
    BUY("buy"), RENT("rent");

    companion object {
        fun fromKey(key: String?): WantedDeal? = entries.firstOrNull { it.key == key }
    }
}

/** A wanted request. Never carries the requester's phone: see [WantedContactDto]. */
@Serializable
data class WantedRequestDto(
    val id: Long,
    val title: String,
    val details: String? = null,
    @SerialName("deal_type") val dealType: String,
    val category: ListingCategoryRefDto,
    @SerialName("sub_type") val subType: String? = null,
    @SerialName("budget_max") val budgetMax: Long? = null,
    @SerialName("area_min_m2") val areaMinM2: Double? = null,
    @SerialName("area_max_m2") val areaMaxM2: Double? = null,
    val attributes: JsonObject = JsonObject(emptyMap()),
    /** Chips for the card: area range, rooms, budget. */
    val facts: List<String> = emptyList(),
    val status: String,
    @SerialName("rejection_reason") val rejectionReason: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("approved_at") val approvedAt: String? = null,
    @SerialName("expires_at") val expiresAt: String? = null,
    @SerialName("closed_at") val closedAt: String? = null,
    val mine: Boolean = false,
    val can: WantedCanDto? = null,
) {
    val statusEnum: WantedStatus? get() = WantedStatus.fromKey(status)
    val dealEnum: WantedDeal? get() = WantedDeal.fromKey(dealType)
}

@Serializable
data class WantedCanDto(val close: Boolean = false, val contact: Boolean = false, val review: Boolean = false)

/** GET wanted_requests/:id/contact: "I have it". [whatsappLink] already carries [message]. */
@Serializable
data class WantedContactDto(
    val phone: String,
    @SerialName("whatsapp_link") val whatsappLink: String,
    val message: String,
    @SerialName("first_name") val firstName: String? = null,
)

/** POST wanted_requests: [attributes] values as strings ("2", "empty", "electricity,water"). */
@Serializable
data class WantedRequestBody(@SerialName("wanted_request") val wantedRequest: WantedRequestFields)

@Serializable
data class WantedRequestFields(
    @SerialName("category_id") val categoryId: Long,
    @SerialName("deal_type") val dealType: String,
    val title: String,
    val details: String? = null,
    @SerialName("budget_max") val budgetMax: Long? = null,
    @SerialName("area_min") val areaMin: Double? = null,
    @SerialName("area_max") val areaMax: Double? = null,
    /** "m2" or "qirat": the unit of areaMin / areaMax. */
    @SerialName("area_unit") val areaUnit: String = "m2",
    val attributes: Map<String, String> = emptyMap(),
)

/** A saved search. [filters] are GET listings params; open its results with them. */
@Serializable
data class SavedSearchDto(
    val id: Long,
    val label: String,
    /** The filters in one line, ready to show. */
    val summary: String = "",
    val category: ListingCategoryRefDto,
    val filters: Map<String, String> = emptyMap(),
    @SerialName("is_enabled") val isEnabled: Boolean = true,
    /** Matching listings approved since it was last opened. */
    @SerialName("new_matches_count") val newMatchesCount: Int = 0,
    @SerialName("last_opened_at") val lastOpenedAt: String? = null,
    @SerialName("last_notified_at") val lastNotifiedAt: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
)

@Serializable
data class SavedSearchBody(@SerialName("saved_search") val savedSearch: SavedSearchFields)

/** Create sends category, filters and an optional label; update sends only what changes. */
@Serializable
data class SavedSearchFields(
    @SerialName("category_id") val categoryId: Long? = null,
    val label: String? = null,
    val filters: Map<String, String>? = null,
    @SerialName("is_enabled") val isEnabled: Boolean? = null,
)

// ---- Favorites (listings, firms, articles), reactions and comments ----

/** POST / DELETE <items>/{id}/favorite. The id comes back as listing_id / firm_id / article_id. */
@Serializable
data class FavoriteToggleDto(@SerialName("is_favorite") val isFavorite: Boolean)

@Serializable
data class ReactionRequest(val kind: String)

/** PUT / DELETE articles/{id}/reaction: the article's new counts. */
@Serializable
data class ReactionStateDto(
    @SerialName("article_id") val articleId: Long,
    val reactions: Map<String, Int> = emptyMap(),
    @SerialName("reactions_count") val reactionsCount: Int = 0,
    @SerialName("my_reaction") val myReaction: String? = null,
)

/** A comment under an article (and later firms and listings). */
@Serializable
data class CommentDto(
    val id: Long,
    val body: String,
    /** null for an account deleted since. */
    val author: AuthorDto? = null,
    @SerialName("created_at") val createdAt: String? = null,
    val edited: Boolean = false,
    val can: CanDto? = null,
)

@Serializable
data class CommentRequest(val body: String)

/** POST dorfsys/token: [expiresAt] is ISO 8601 (15 minutes after it was signed). */
@Serializable
data class DorfSysTokenDto(
    val token: String,
    @SerialName("expires_at") val expiresAt: String,
)
