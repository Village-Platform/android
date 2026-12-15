package com.aghourservices.data.remote

import kotlinx.serialization.json.JsonObject
import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.HTTP
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.PartMap
import retrofit2.http.Path
import retrofit2.http.Query

/** Rails API under /api/v1 (see aghour_services README). Null query params are omitted. */
interface AghourApi {

    @GET("categories")
    suspend fun categories(
        @Query("page") page: Int = 1,
        @Query("per_page") perPage: Int = 50,
    ): ListResponse<CategoryDto>

    @GET("categories/{id}/firms")
    suspend fun categoryFirms(
        @Path("id") categoryId: Long,
        @Query("q") query: String? = null,
        @Query("page") page: Int = 1,
        @Query("per_page") perPage: Int = 20,
    ): ListResponse<FirmDto>

    /** Visible firms, optionally filtered by name and/or category. mine=true -> the signed-in owner's firms. */
    @GET("firms")
    suspend fun firms(
        @Query("q") query: String? = null,
        @Query("category_id") categoryId: Long? = null,
        @Query("mine") mine: Boolean? = null,
        /** One owner's visible firms (a public profile), through the API's filter allowlist. */
        @Query("f[owner_id_eq]") ownerId: Long? = null,
        @Query("page") page: Int = 1,
        @Query("per_page") perPage: Int = 20,
        /** "random" = a fresh sample each call; read page 1 only. Older servers ignore it (name order). */
        @Query("sort") sort: String? = null,
        /** true = only firms open right now (Cairo time); firms with unknown hours are left out. */
        @Query("open_now") openNow: Boolean? = null,
        /** Explore's filter sheet: any of these categories (ransack category_id_in). */
        @Query("f[category_id_in][]") categoryIds: List<Long>? = null,
    ): ListResponse<FirmDto>

    /** The home screen in one call: user, categories, news, market, featured firms, emergency numbers. */
    @GET("home")
    suspend fun home(): ItemResponse<HomeDto>

    @GET("firms/{id}")
    suspend fun firm(@Path("id") id: Long): ItemResponse<FirmDto>

    /** Published articles. mine=true -> all of the signed-in author's own (pending, rejected, drafts too). */
    @GET("articles")
    suspend fun articles(
        @Query("kind") kind: String? = null,
        @Query("mine") mine: Boolean? = null,
        /** One author's published articles (a public profile), through the API's filter allowlist. */
        @Query("f[author_id_eq]") authorId: Long? = null,
        @Query("page") page: Int = 1,
        @Query("per_page") perPage: Int = 20,
    ): ListResponse<ArticleDto>

    @GET("articles/{id}")
    suspend fun article(@Path("id") id: Long): ItemResponse<ArticleDto>

    // ---- Favorites (server-side), reactions and comments ----

    @POST("firms/{id}/favorite")
    suspend fun favoriteFirm(@Path("id") id: Long): ItemResponse<FavoriteToggleDto>

    @DELETE("firms/{id}/favorite")
    suspend fun unfavoriteFirm(@Path("id") id: Long): ItemResponse<FavoriteToggleDto>

    @POST("articles/{id}/favorite")
    suspend fun favoriteArticle(@Path("id") id: Long): ItemResponse<FavoriteToggleDto>

    @DELETE("articles/{id}/favorite")
    suspend fun unfavoriteArticle(@Path("id") id: Long): ItemResponse<FavoriteToggleDto>

    @GET("me/favorites/firms")
    suspend fun favoriteFirms(@Query("page") page: Int = 1, @Query("per_page") perPage: Int = 20): ListResponse<FirmDto>

    @GET("me/favorites/articles")
    suspend fun favoriteArticles(@Query("page") page: Int = 1, @Query("per_page") perPage: Int = 20): ListResponse<ArticleDto>

    /** kind: like / love / pray. One per user; sending another changes it. */
    @PUT("articles/{id}/reaction")
    suspend fun react(@Path("id") id: Long, @Body body: ReactionRequest): ItemResponse<ReactionStateDto>

    @DELETE("articles/{id}/reaction")
    suspend fun unreact(@Path("id") id: Long): ItemResponse<ReactionStateDto>

    /** Oldest first, 30 per page. Public. */
    @GET("articles/{id}/comments")
    suspend fun articleComments(@Path("id") id: Long, @Query("page") page: Int = 1): ListResponse<CommentDto>

    @POST("articles/{id}/comments")
    suspend fun addArticleComment(@Path("id") id: Long, @Body body: CommentRequest): ItemResponse<CommentDto>

    @PATCH("articles/{id}/comments/{commentId}")
    suspend fun updateArticleComment(
        @Path("id") id: Long,
        @Path("commentId") commentId: Long,
        @Body body: CommentRequest,
    ): ItemResponse<CommentDto>

    /** 204 No Content. */
    @DELETE("articles/{id}/comments/{commentId}")
    suspend fun deleteArticleComment(@Path("id") id: Long, @Path("commentId") commentId: Long): Response<Unit>

    /** A public profile. 404 for users with nothing public (the server hides that they exist). */
    @GET("users/{id}")
    suspend fun user(@Path("id") id: Long): ItemResponse<PublicUserDto>

    @POST("auth/login")
    suspend fun login(@Body body: LoginRequest): ItemResponse<AuthPayload>

    @POST("auth/register")
    suspend fun register(@Body body: RegisterRequest): ItemResponse<AuthPayload>

    @POST("auth/guest")
    suspend fun guestToken(): ItemResponse<GuestPayload>

    @GET("me")
    suspend fun me(): ItemResponse<UserDto>

    @PATCH("me")
    suspend fun updateMe(@Body body: UpdateMeRequest): PasswordChangedResponse

    @PATCH("me")
    suspend fun updateProfile(@Body body: UpdateProfileRequest): ItemResponse<UserDto>

    /** Multipart part "avatar"; PNG/JPEG/WEBP up to 2MB. */
    @Multipart
    @PUT("me/avatar")
    suspend fun uploadAvatar(@Part avatar: MultipartBody.Part): ItemResponse<UserDto>

    @DELETE("me/avatar")
    suspend fun deleteAvatar(): ItemResponse<UserDto>

    /** 204 on success. Plain Unit (not Response<Unit>) so a 422 wrong password throws into safeApiCall. */
    @HTTP(method = "DELETE", path = "me", hasBody = true)
    suspend fun deleteMe(@Body body: DeleteMeRequest)

    // ---- Firm owners: plans, payment, subscriptions ----

    @GET("subscription_plans")
    suspend fun plans(): ListResponse<SubscriptionPlanDto>

    /** Feature flags from the dashboard: { data: { features: { "plans": false } } }. Public. */
    @GET("app_config")
    suspend fun appConfig(): ItemResponse<AppConfigDto>

    @GET("payment_methods")
    suspend fun paymentMethods(): DataList<PaymentMethodDto>

    @GET("subscriptions")
    suspend fun subscriptions(
        @Query("page") page: Int = 1,
        @Query("per_page") perPage: Int = 20,
    ): ListResponse<SubscriptionDto>

    @POST("subscriptions")
    suspend fun createSubscription(@Body body: CreateSubscriptionRequest): ItemResponse<SubscriptionDto>

    // ---- Notifications ----

    @GET("notifications")
    suspend fun notifications(@Query("page") page: Int = 1, @Query("per_page") perPage: Int = 30): ListResponse<NotificationDto>

    @PATCH("notifications/{id}/read")
    suspend fun markNotificationRead(@Path("id") id: Long): ItemResponse<NotificationDto>

    @PATCH("notifications/read_all")
    suspend fun markAllNotificationsRead(): retrofit2.Response<Unit>

    // ---- Devices & Topics ----

    @PUT("devices/{installation_id}")
    suspend fun registerDevice(
        @Path("installation_id") installationId: String,
        @Body body: RegisterDeviceRequest,
    ): ItemResponse<DeviceDto>

    @POST("devices/{installation_id}/detach")
    suspend fun detachDevice(
        @Path("installation_id") installationId: String,
    ): ItemResponse<DeviceDto>

    @GET("topics")
    suspend fun topics(): DataList<TopicDto>

    @PUT("devices/{device_installation_id}/topics/{key}")
    suspend fun subscribeTopic(
        @Path("device_installation_id") deviceInstallationId: String,
        @Path("key") key: String,
    ): ItemResponse<TopicDto>

    @DELETE("devices/{device_installation_id}/topics/{key}")
    suspend fun unsubscribeTopic(
        @Path("device_installation_id") deviceInstallationId: String,
        @Path("key") key: String,
    ): ItemResponse<TopicDto>

    // ---- Submissions: firms (owners) and articles ----
    // Bodies are JsonObject so a cleared field is sent as null (the app's Json drops null properties).

    @POST("firms")
    suspend fun createFirm(@Body body: JsonObject): ItemResponse<FirmDto>

    @PATCH("firms/{id}")
    suspend fun updateFirm(@Path("id") id: Long, @Body body: JsonObject): ItemResponse<FirmDto>

    /** 204 No Content. A Response<Unit> does not throw on 4xx; check isSuccessful. */
    @DELETE("firms/{id}")
    suspend fun deleteFirm(@Path("id") id: Long): Response<Unit>

    // Images of a firm or an article: one per request, at most five (422 past that).

    @Multipart
    @POST("firms/{id}/attachments")
    suspend fun addFirmAttachment(@Path("id") id: Long, @Part file: MultipartBody.Part): ItemResponse<FirmDto>

    @DELETE("firms/{id}/attachments/{attachmentId}")
    suspend fun deleteFirmAttachment(@Path("id") id: Long, @Path("attachmentId") attachmentId: Long): ItemResponse<FirmDto>

    @Multipart
    @POST("articles/{id}/attachments")
    suspend fun addArticleAttachment(@Path("id") id: Long, @Part file: MultipartBody.Part): ItemResponse<ArticleDto>

    @DELETE("articles/{id}/attachments/{attachmentId}")
    suspend fun deleteArticleAttachment(@Path("id") id: Long, @Path("attachmentId") attachmentId: Long): ItemResponse<ArticleDto>

    @POST("articles")
    suspend fun createArticle(@Body body: JsonObject): ItemResponse<ArticleDto>

    /** The author's own article. An edit of an approved or rejected one sends it back to review. */
    @PATCH("articles/{id}")
    suspend fun updateArticle(@Path("id") id: Long, @Body body: JsonObject): ItemResponse<ArticleDto>

    /** 204 No Content. */
    @DELETE("articles/{id}")
    suspend fun deleteArticle(@Path("id") id: Long): Response<Unit>

    // ---- Marketplace. Contract: docs/marketplace-api.md in the backend repo ----

    @GET("listing_categories")
    suspend fun listingCategories(@Query("per_page") perPage: Int = 100): ListResponse<ListingCategoryDto>

    /** The market: active listings only, 20 per page. Unknown filter values are a 400. */
    @GET("listings")
    suspend fun listings(
        @Query("category_id") categoryId: Long? = null,
        @Query("q") query: String? = null,
        @Query("condition") condition: String? = null,
        @Query("price_type") priceType: String? = null,
        @Query("min_price") minPrice: Int? = null,
        @Query("max_price") maxPrice: Int? = null,
        @Query("sort") sort: String? = null,
        @Query("page") page: Int = 1,
        @Query("per_page") perPage: Int = 20,
    ): ListResponse<ListingDto>

    @GET("listings/{id}")
    suspend fun listing(@Path("id") id: Long): ItemResponse<ListingDetailsDto>

    @POST("listings/{id}/favorite")
    suspend fun favoriteListing(@Path("id") id: Long): ItemResponse<FavoriteStateDto>

    @DELETE("listings/{id}/favorite")
    suspend fun unfavoriteListing(@Path("id") id: Long): ItemResponse<FavoriteStateDto>

    @GET("me/favorites")
    suspend fun favoriteListings(@Query("page") page: Int = 1, @Query("per_page") perPage: Int = 20): ListResponse<ListingDto>

    /** 201 with no body; 409 already_reported, 403 for the owner's own listing. */
    @POST("listings/{id}/report")
    suspend fun reportListing(@Path("id") id: Long, @Body body: ReportListingRequest): Response<Unit>

    /** Multipart: listing[...] fields and images[] (1–5 files, in order). Starts pending. */
    @Multipart
    @POST("listings")
    suspend fun createListing(
        @PartMap fields: Map<String, @JvmSuppressWildcards RequestBody>,
        @Part images: List<MultipartBody.Part>,
    ): ItemResponse<MyListingDto>

    /** status: one value or several comma-separated (e.g. "expired,rejected"); null = all. */
    @GET("me/listings")
    suspend fun myListings(
        @Query("status") status: String? = null,
        @Query("page") page: Int = 1,
        @Query("per_page") perPage: Int = 20,
    ): ListResponse<MyListingDto>

    /**
     * images: null leaves the photos alone; otherwise the full new list in order, each part the id of
     * a photo to keep or a new file. Some edits send the listing back to review.
     */
    @Multipart
    @PUT("me/listings/{id}")
    suspend fun updateListing(
        @Path("id") id: Long,
        @PartMap fields: Map<String, @JvmSuppressWildcards RequestBody>,
        @Part images: List<MultipartBody.Part>?,
    ): ItemResponse<MyListingDto>

    @POST("me/listings/{id}/sold")
    suspend fun markListingSold(@Path("id") id: Long): ItemResponse<MyListingDto>

    @POST("me/listings/{id}/renew")
    suspend fun renewListing(@Path("id") id: Long): ItemResponse<MyListingDto>

    /** 204 No Content. */
    @DELETE("me/listings/{id}")
    suspend fun deleteListing(@Path("id") id: Long): Response<Unit>
}
