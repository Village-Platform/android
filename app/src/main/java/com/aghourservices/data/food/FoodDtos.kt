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

/**
 * POST /aghour/restaurants/{slug}/orders. No name or phone: DorfSys takes them from the DorfSys
 * token. DorfSys prices the order itself from the ids, so no price goes up.
 */
@Serializable
data class FoodOrderRequest(
    @SerialName("delivery_address") val deliveryAddress: String,
    @SerialName("delivery_lat") val deliveryLat: Double? = null,
    @SerialName("delivery_lng") val deliveryLng: Double? = null,
    val notes: String = "",
    val items: List<FoodOrderItemRequest>,
)

@Serializable
data class FoodOrderItemRequest(
    @SerialName("menu_item_id") val menuItemId: Long,
    val quantity: Int,
    @SerialName("variant_id") val variantId: Long? = null,
    @SerialName("option_ids") val optionIds: List<Long> = emptyList(),
)

/** 201 for a new order, 200 when the Idempotency-Key was seen before: the same order either way. */
@Serializable
data class FoodOrderPlacedDto(
    @SerialName("tracking_token") val trackingToken: String,
    @SerialName("status_url") val statusUrl: String? = null,
)

/** The statuses DorfSys gives an order. Kept as strings, not an enum: one the app does not know must not break decoding. */
object FoodOrderStatus {
    const val PENDING = "pending"
    const val RECEIVED = "received"
    const val PREPARING = "preparing"
    const val READY = "ready"
    const val OUT_FOR_DELIVERY = "out_for_delivery"
    const val DELIVERED = "delivered"
    const val CANCELLED = "cancelled"

    /** The happy path in timeline order; `cancelled` is a branch off it, not a step. */
    val STEPS = listOf(PENDING, RECEIVED, PREPARING, READY, OUT_FOR_DELIVERY, DELIVERED)

    /** Nothing changes after these two, so polling stops. */
    fun isFinal(status: String) = status == DELIVERED || status == CANCELLED
}

/** GET /aghour/me/orders: one page, newest first. [nextBefore] is the cursor for the next page, null at the end. */
@Serializable
data class FoodMyOrdersResponse(
    val orders: List<FoodOrderSummaryDto> = emptyList(),
    @SerialName("next_before") val nextBefore: String? = null,
)

@Serializable
data class FoodOrderSummaryDto(
    @SerialName("tracking_token") val trackingToken: String,
    @SerialName("restaurant_slug") val restaurantSlug: String = "",
    @SerialName("restaurant_name") val restaurantName: String = "",
    val status: String = "",
    @SerialName("cancel_reason") val cancelReason: String? = null,
    @SerialName("total_cents") val totalCents: Int = 0,
    @SerialName("created_at") val createdAt: String? = null,
) {
    val isFinal: Boolean get() = FoodOrderStatus.isFinal(status)
}

/**
 * GET /aghour/orders/{tracking_token} (and the answer of cancel). [steps] maps a status to the time
 * the order reached it, null when it has not. The delivery address comes only from the aghour route
 * (token-gated to the order's own user); the public route hides it, and older DorfSys leaves it out.
 */
@Serializable
data class FoodOrderDto(
    val status: String = "",
    @SerialName("cancel_reason") val cancelReason: String? = null,
    @SerialName("restaurant_slug") val restaurantSlug: String = "",
    @SerialName("created_at") val createdAt: String? = null,
    val steps: Map<String, String?> = emptyMap(),
    val items: List<FoodOrderLineDto> = emptyList(),
    @SerialName("subtotal_cents") val subtotalCents: Int = 0,
    @SerialName("delivery_fee_cents") val deliveryFeeCents: Int = 0,
    @SerialName("service_fee_cents") val serviceFeeCents: Int = 0,
    @SerialName("total_cents") val totalCents: Int = 0,
    @SerialName("restaurant_name") val restaurantName: String = "",
    @SerialName("restaurant_phone") val restaurantPhone: String? = null,
    @SerialName("delivery_address") val deliveryAddress: String? = null,
    @SerialName("delivery_lat") val deliveryLat: Double? = null,
    @SerialName("delivery_lng") val deliveryLng: Double? = null,
) {
    val isFinal: Boolean get() = FoodOrderStatus.isFinal(status)
}

@Serializable
data class FoodOrderLineDto(
    val name: String = "",
    val quantity: Int = 1,
    @SerialName("unit_price_cents") val unitPriceCents: Int = 0,
    val variant: FoodOrderLineVariantDto? = null,
    val options: List<FoodOrderLineOptionDto> = emptyList(),
)

@Serializable
data class FoodOrderLineVariantDto(
    val name: String = "",
    @SerialName("name_ar") val nameAr: String = "",
) {
    val displayName: String get() = nameAr.ifBlank { name }
}

@Serializable
data class FoodOrderLineOptionDto(
    @SerialName("group_name") val groupName: String = "",
    val name: String = "",
    @SerialName("price_delta_cents") val priceDeltaCents: Int = 0,
)

/** GET /aghour/orders/{tracking_token}/tracking: only while the order is out for delivery. */
@Serializable
data class FoodTrackingResponse(val data: FoodTrackingDto)

@Serializable
data class FoodTrackingDto(
    val status: String = "",
    val driver: FoodDriverDto? = null,
    /** Null when the driver has sent no fix in the last 5 minutes. */
    val position: FoodPositionDto? = null,
    /** Straight line to the delivery pin; null without a pin or a position. */
    @SerialName("distance_m") val distanceM: Int? = null,
)

/** First name only: the customer never gets the driver's last name or phone. */
@Serializable
data class FoodDriverDto(@SerialName("first_name") val firstName: String? = null)

@Serializable
data class FoodPositionDto(
    val lat: Double,
    val lng: Double,
    @SerialName("recorded_at") val recordedAt: String? = null,
)
