package com.aghourservices.data.food

import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * The DorfSys routes the Food Delivery tab uses, relative to `dorfsys_api_url` from app_config.
 * Reading the list and menus needs no token; the order routes take the DorfSys token as a per-call header, so the
 * cached reads never carry it. [cacheControl] steers the HTTP cache ([FoodRepository]): null uses it
 * as the server allows (60 s, then a conditional request with the last ETag).
 */
interface DorfSysApi {

    @GET("aghour/restaurants")
    suspend fun restaurants(@Header("Cache-Control") cacheControl: String? = null): FoodRestaurantsResponse

    // DorfSys has no route for one restaurant: [FoodRepository.restaurant] picks it out of [restaurants].

    @GET("aghour/restaurants/{slug}/menu")
    suspend fun menu(
        @Path("slug") slug: String,
        @Header("Cache-Control") cacheControl: String? = null,
    ): FoodMenuDto

    /**
     * Places a `pending` order for the token's user. [idempotencyKey] is one per checkout, reused on
     * every retry of it: DorfSys then answers with the same order instead of a second one.
     */
    @POST("aghour/restaurants/{slug}/orders")
    suspend fun placeOrder(
        @Path("slug") slug: String,
        @Header("Authorization") authorization: String,
        @Header("Idempotency-Key") idempotencyKey: String,
        @Body body: FoodOrderRequest,
    ): FoodOrderPlacedDto

    /** The user's orders, newest first, 20 a page; [before] is the previous page's `next_before`. Never cached (`no-store`). */
    @GET("aghour/me/orders")
    suspend fun myOrders(
        @Header("Authorization") authorization: String,
        @Query("before") before: String? = null,
    ): FoodMyOrdersResponse

    /** One of the user's orders; another user's token answers 404. */
    @GET("aghour/orders/{token}")
    suspend fun order(
        @Path("token") token: String,
        @Header("Authorization") authorization: String,
    ): FoodOrderDto

    /** The driver of one of the user's orders. 404 at any status but `out_for_delivery`. */
    @GET("aghour/orders/{token}/tracking")
    suspend fun tracking(
        @Path("token") token: String,
        @Header("Authorization") authorization: String,
    ): FoodTrackingResponse

    /** Cancels one of the user's orders (another user's token answers 404). 409 `not_cancellable` once past `pending`. */
    @POST("aghour/orders/{token}/cancel")
    suspend fun cancelOrder(
        @Path("token") token: String,
        @Header("Authorization") authorization: String,
    ): FoodOrderDto
}
