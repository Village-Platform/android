package com.aghourservices.data.remote

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Responses shaped like the backend's (docs/marketplace-api.md), decoded with the app's Json settings. */
class MarketplaceDtosTest {

    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        coerceInputValues = true
    }

    @Test
    fun decodesTheMarketList() {
        val body = """
            {"data":[{"id":7,"title":"تلاجة توشيبا","price":4500,"price_type":"negotiable","condition":"like_new",
              "cover_thumb_url":"/rails/active_storage/representations/proxy/abc/thumb.webp",
              "category":{"id":2,"name":"أجهزة منزلية","icon":"appliances"},"location_note":"جنب الجامع",
              "created_at":"2026-12-03T10:00:00.000+02:00","is_favorite":true,"something_new":1}],
             "meta":{"page":1,"per_page":20,"total":1,"total_pages":1}}
        """
        val page = json.decodeFromString<ListResponse<ListingDto>>(body)

        val listing = page.data.single()
        assertEquals(4500, listing.price)
        assertEquals(PriceType.NEGOTIABLE, listing.priceTypeEnum)
        assertEquals(ListingCondition.LIKE_NEW, listing.conditionEnum)
        assertEquals("appliances", listing.category.icon)
        assertTrue(listing.isFavorite)
        assertEquals(20, page.meta.perPage)
    }

    @Test
    fun decodesTheDetailsWithAndWithoutContact() {
        val signedIn = """
            {"data":{"id":7,"title":"موتوسيكل","price":null,"price_type":"free","condition":"used","status":"active",
              "category":{"id":4,"name":"عربيات وموتوسيكلات","icon":"vehicles"},"expires_at":"2027-01-02T10:00:00.000+02:00",
              "images":[{"id":12,"position":0,"url":"/rails/a.webp","thumb_url":"/rails/a-thumb.webp"},
                        {"id":13,"position":1,"url":"/rails/b.webp","thumb_url":"/rails/b-thumb.webp"}],
              "mine":false,"seller":{"id":3,"first_name":"محمود","member_since":"2026-01-05","active_listings_count":2},
              "contact":{"phone":"01012345678","whatsapp_link":"https://wa.me/201012345678"}}}
        """
        val details = json.decodeFromString<ItemResponse<ListingDetailsDto>>(signedIn).data

        assertNull(details.price)
        assertEquals(PriceType.FREE, details.priceTypeEnum)
        assertEquals(ListingStatus.ACTIVE, details.statusEnum)
        assertEquals(listOf(12L, 13L), details.images.map { it.id })
        assertEquals("محمود", details.seller?.firstName)
        assertEquals("https://wa.me/201012345678", details.contact?.whatsappLink)

        val guest = signedIn.replace("""{"phone":"01012345678","whatsapp_link":"https://wa.me/201012345678"}""", "null")
        assertFalse(guest == signedIn)
        assertNull(json.decodeFromString<ItemResponse<ListingDetailsDto>>(guest).data.contact)
    }

    @Test
    fun decodesTheOwnersView() {
        val body = """
            {"data":{"id":9,"title":"كنبة","price":900,"price_type":"fixed","condition":"used","status":"rejected",
              "rejection_reason":"الصور مش واضحة","category":{"id":3,"name":"أثاث","icon":"furniture"},
              "images":[],"days_left":null,"expires_at":null}}
        """
        val listing = json.decodeFromString<ItemResponse<MyListingDto>>(body).data

        assertEquals(ListingStatus.REJECTED, listing.statusEnum)
        assertEquals("الصور مش واضحة", listing.rejectionReason)
        assertNull(listing.daysLeft)
        assertNull(listing.coverThumbUrl)
    }

    @Test
    fun mapsUnknownValuesToNullInsteadOfFailing() {
        val body = """
            {"data":{"id":9,"title":"x","price":1,"price_type":"barter","condition":"broken","status":"archived",
              "category":{"id":1,"name":"أخرى"}}}
        """
        val listing = json.decodeFromString<ItemResponse<MyListingDto>>(body).data

        assertNull(listing.statusEnum)
        assertNull(listing.priceTypeEnum)
        assertNull(listing.conditionEnum)
    }

    @Test
    fun mapsEveryServerKey() {
        assertEquals(ListingStatus.entries, listOf("pending", "active", "rejected", "sold", "expired", "rented").map { ListingStatus.fromKey(it) })
        assertEquals(PriceType.entries, listOf("fixed", "negotiable", "free").map { PriceType.fromKey(it) })
        assertEquals(ListingCondition.entries, listOf("new", "like_new", "used").map { ListingCondition.fromKey(it) })
        assertFalse(ListingStatus.fromKey(null) != null)
    }
}
