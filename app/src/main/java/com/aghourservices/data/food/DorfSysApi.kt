package com.aghourservices.data.food

import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Path

/**
 * The DorfSys routes the Food Delivery tab reads, relative to `dorfsys_api_url` from app_config.
 * None of them needs a token. [cacheControl] steers the HTTP cache ([FoodRepository]): null uses it
 * as the server allows (60 s, then a conditional request with the last ETag).
 */
interface DorfSysApi {

    @GET("aghour/restaurants")
    suspend fun restaurants(@Header("Cache-Control") cacheControl: String? = null): FoodRestaurantsResponse

    @GET("public/restaurants/{slug}")
    suspend fun restaurant(
        @Path("slug") slug: String,
        @Header("Cache-Control") cacheControl: String? = null,
    ): FoodRestaurantDto

    @GET("public/restaurants/{slug}/menu")
    suspend fun menu(
        @Path("slug") slug: String,
        @Header("Cache-Control") cacheControl: String? = null,
    ): FoodMenuDto
}
