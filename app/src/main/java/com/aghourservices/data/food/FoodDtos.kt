package com.aghourservices.data.food

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// DorfSys's public shapes (docs/food-ordering.md in the backend repo). Unlike the Rails API there
// is no { data } envelope here: each route answers its own object. Money is in piasters (cents).

@Serializable
data class FoodRestaurantsResponse(val restaurants: List<FoodRestaurantDto> = emptyList())

/** GET /aghour/restaurants (each item) and GET /public/restaurants/{slug}. */
@Serializable
data class FoodRestaurantDto(
    val slug: String,
    val name: String,
    @SerialName("name_ar") val nameAr: String? = null,
    @SerialName("logo_url") val logoUrl: String? = null,
    val address: String? = null,
    @SerialName("open_now") val openNow: Boolean = false,
    @SerialName("accepting_orders") val acceptingOrders: Boolean = false,
    @SerialName("delivery_fee_cents") val deliveryFeeCents: Int = 0,
    @SerialName("service_fee_cents") val serviceFeeCents: Int = 0,
) {
    /** The Arabic name when the restaurant set one. */
    val displayName: String get() = nameAr?.takeIf { it.isNotBlank() } ?: name

    /** Open now and taking online orders: anything else shows "مقفول دلوقتي" and a read-only menu. */
    val canOrder: Boolean get() = openNow && acceptingOrders
}

/** GET /public/restaurants/{slug}/menu: only what can be ordered right now is listed. */
@Serializable
data class FoodMenuDto(
    @SerialName("restaurant_slug") val restaurantSlug: String = "",
    val categories: List<FoodCategoryDto> = emptyList(),
)

@Serializable
data class FoodCategoryDto(val id: Long, val name: String, val items: List<FoodItemDto> = emptyList())

/** [priceCents] is the item's price, or its cheapest size's when it has [variants]: then one must be picked. */
@Serializable
data class FoodItemDto(
    val id: Long,
    val name: String,
    val description: String = "",
    @SerialName("price_cents") val priceCents: Int,
    @SerialName("photo_url") val photoUrl: String? = null,
    val variants: List<FoodVariantDto> = emptyList(),
    @SerialName("option_groups") val optionGroups: List<FoodOptionGroupDto> = emptyList(),
) {
    /** Nothing to choose: one tap adds it to the cart. */
    val isSimple: Boolean get() = variants.isEmpty() && optionGroups.isEmpty()
}

/** A size, priced as a whole. */
@Serializable
data class FoodVariantDto(
    val id: Long,
    val name: String,
    @SerialName("name_ar") val nameAr: String = "",
    @SerialName("price_cents") val priceCents: Int,
) {
    val displayName: String get() = nameAr.ifBlank { name }
}

/** Extras: "pick one" when [maxChoices] is 1, else "pick up to [maxChoices]"; [required] needs a pick. */
@Serializable
data class FoodOptionGroupDto(
    val id: Long,
    val name: String,
    val required: Boolean = false,
    @SerialName("max_choices") val maxChoices: Int = 1,
    val options: List<FoodOptionDto> = emptyList(),
)

@Serializable
data class FoodOptionDto(
    val id: Long,
    val name: String,
    @SerialName("price_delta_cents") val priceDeltaCents: Int = 0,
)
