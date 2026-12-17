package com.aghourservices.ui.food

import androidx.annotation.StringRes
import com.aghourservices.R
import com.aghourservices.data.food.FoodOrderStatus
import com.aghourservices.ui.components.BadgeTone

/** What an order status is called. A status this app version does not know reads as a neutral "order status". */
@StringRes
fun foodStatusLabel(status: String): Int = when (status) {
    FoodOrderStatus.PENDING -> R.string.food_status_pending
    FoodOrderStatus.RECEIVED -> R.string.food_status_received
    FoodOrderStatus.PREPARING -> R.string.food_status_preparing
    FoodOrderStatus.READY -> R.string.food_status_ready
    FoodOrderStatus.OUT_FOR_DELIVERY -> R.string.food_status_out_for_delivery
    FoodOrderStatus.DELIVERED -> R.string.food_status_delivered
    FoodOrderStatus.CANCELLED -> R.string.food_status_cancelled
    else -> R.string.food_status_unknown
}

/** Gold = waiting on the restaurant, green = on its way, brand = done. Cancelled is grey, not red: it is not an error. */
fun foodStatusTone(status: String): BadgeTone = when (status) {
    FoodOrderStatus.PENDING -> BadgeTone.Gold
    FoodOrderStatus.RECEIVED, FoodOrderStatus.PREPARING, FoodOrderStatus.READY, FoodOrderStatus.OUT_FOR_DELIVERY -> BadgeTone.Green
    FoodOrderStatus.DELIVERED -> BadgeTone.Brand
    else -> BadgeTone.Gray
}

/** One line under the status. Final or unknown statuses have none of their own: cancelled uses [foodCancelReason]. */
@StringRes
fun foodStatusHint(status: String): Int? = when (status) {
    FoodOrderStatus.PENDING -> R.string.food_hint_pending
    FoodOrderStatus.RECEIVED -> R.string.food_hint_received
    FoodOrderStatus.PREPARING -> R.string.food_hint_preparing
    FoodOrderStatus.READY -> R.string.food_hint_ready
    FoodOrderStatus.OUT_FOR_DELIVERY -> R.string.food_hint_out_for_delivery
    FoodOrderStatus.DELIVERED -> R.string.food_hint_delivered
    else -> null
}

/** Why an order was cancelled; a reason DorfSys adds later falls back to the generic sentence. */
@StringRes
fun foodCancelReason(reason: String?): Int = when (reason) {
    "rejected" -> R.string.food_cancel_rejected
    "expired" -> R.string.food_cancel_expired
    "customer_cancelled" -> R.string.food_cancel_customer
    "staff_cancelled" -> R.string.food_cancel_staff
    else -> R.string.food_cancel_generic
}
