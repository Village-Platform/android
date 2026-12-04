package com.aghourservices.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

// ---- Envelopes (match the Rails API: { data, meta } and { error }) ----

@Serializable
data class ListResponse<T>(val data: List<T>, val meta: PageMeta)

@Serializable
data class ItemResponse<T>(val data: T)

/** Lists that are not paginated (no meta), e.g. payment methods. */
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

/** GET app_config. Unknown flags are ignored; a missing flag means off. */
@Serializable
data class AppConfigDto(val features: Map<String, Boolean> = emptyMap())

@Serializable
data class HomeBannerDto(
    val id: Long,
    val title: String,
    val description: String? = null,
    @SerialName("image_url") val imageUrl: String,
    val destination: String? = null,
    val position: Int,
)

@Serializable
data class FirmAdDto(
    val id: Long,
    val position: Int,
    val firm: FirmAdFirmDto,
)

/** Public firm shape returned by the firm advertisements endpoint. */
@Serializable
data class FirmAdFirmDto(
    val id: Long,
    val name: String,
    val description: String? = null,
    val phone: String? = null,
    val whatsapp: String? = null,
    val address: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    @SerialName("working_hours") val workingHours: String? = null,
    val category: CategoryRefDto,
    val attachments: List<JsonObject> = emptyList(),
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
    /** Public firm feeds may omit status; those records are already publicly visible. */
    val status: String = "approved",
    val category: CategoryRefDto,
    /** Optional so the app works with older API responses; null hides the owner controls. */
    @SerialName("owner_id") val ownerId: Long? = null,
    /** Set when review rejected the firm (status is then "suspended"). Only its owner and staff see it. */
    @SerialName("rejection_reason") val rejectionReason: String? = null,
    /** What the signed-in user may do, from the server's FirmPolicy. null on older API versions. */
    val can: CanDto? = null,
    /** Up to five images (issue #169). Empty on older API versions. */
    val attachments: List<AttachmentDto> = emptyList(),
    /** The owner's public card; null for staff-owned directory entries and on older API versions. */
    val owner: PublicUserDto? = null,
) {
    /** Rejected in review (Firm#rejected? on the server), as opposed to suspended later. */
    val isRejected: Boolean get() = status == "suspended" && !rejectionReason.isNullOrBlank()
}

/** An image of a firm or an article. [url] is relative to the API host (resolve with [apiAssetUrl]). */
@Serializable
data class AttachmentDto(
    val id: Long,
    val url: String,
    @SerialName("content_type") val contentType: String? = null,
)

/** What the signed-in user may do with a firm or an article, from the server's policy. */
@Serializable
data class CanDto(val update: Boolean = false, val destroy: Boolean = false)

@Serializable
data class AuthorDto(
    val id: Long,
    val name: String,
    /** Relative to the API host; null without a picture or on older API versions. */
    @SerialName("avatar_url") val avatarUrl: String? = null,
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
)

@Serializable
data class ArticleDto(
    val id: Long,
    val title: String,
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
)

@Serializable
data class UserDto(
    val id: Long,
    val name: String,
    val phone: String,
    val email: String? = null,
    val role: String,
    /** Relative to the API host; null = no picture (the letter avatar is shown). */
    @SerialName("avatar_url") val avatarUrl: String? = null,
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
data class SubscriptionPlanDto(
    val id: Long,
    val name: String,
    val description: String? = null,
    @SerialName("price_cents") val priceCents: Int,
    @SerialName("duration_days") val durationDays: Int,
    @SerialName("max_firms") val maxFirms: Int,
    val position: Int = 0,
    /** Only a super admin receives inactive plans. */
    val active: Boolean = true,
)

@Serializable
data class PaymentMethodDto(val key: String, val name: String, val account: String? = null)

@Serializable
data class PlanRefDto(
    val id: Long,
    val name: String,
    @SerialName("duration_days") val durationDays: Int,
    @SerialName("max_firms") val maxFirms: Int,
)

@Serializable
data class SubscriptionDto(
    val id: Long,
    val status: String,
    /** pending / rejected / scheduled / current / expired */
    val state: String,
    val plan: PlanRefDto,
    @SerialName("payment_method") val paymentMethod: String,
    @SerialName("amount_cents") val amountCents: Int,
    @SerialName("transaction_reference") val transactionReference: String,
    @SerialName("days_left") val daysLeft: Int? = null,
    @SerialName("starts_at") val startsAt: String? = null,
    @SerialName("ends_at") val endsAt: String? = null,
    @SerialName("rejection_reason") val rejectionReason: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
)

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
data class CreateSubscriptionRequest(val subscription: NewSubscription)

@Serializable
data class NewSubscription(
    @SerialName("subscription_plan_id") val planId: Long,
    @SerialName("payment_method") val paymentMethod: String,
    @SerialName("transaction_reference") val transactionReference: String,
    @SerialName("payer_phone") val payerPhone: String? = null,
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
