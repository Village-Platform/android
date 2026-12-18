package com.aghourservices.data.repository

import com.aghourservices.data.remote.AdvertiserType
import com.aghourservices.data.remote.DealType
import com.aghourservices.data.remote.ListingCondition
import com.aghourservices.data.remote.PriceType
import com.aghourservices.data.remote.PriceUnit
import com.aghourservices.data.remote.WantedDeal
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

/** The multipart requests the repository builds for create and edit (docs/marketplace-api.md). */
class MarketplaceRequestTest {

    private fun RequestBody.text(): String = Buffer().also { writeTo(it) }.readUtf8()

    private fun MultipartBody.Part.disposition(): String = headers!!["Content-Disposition"]!!

    private val draft = ListingDraft(
        title = "  تلاجة توشيبا  ",
        categoryId = 2,
        condition = ListingCondition.LIKE_NEW,
        priceType = PriceType.NEGOTIABLE,
        price = 4500,
        description = " شغالة كويس ",
        locationNote = null,
    )

    @Test
    fun sendsEveryFieldUnderListing() {
        val parts = draft.toParts().mapValues { it.value.text() }

        assertEquals(
            mapOf(
                "listing[title]" to "تلاجة توشيبا",
                "listing[category_id]" to "2",
                "listing[condition]" to "like_new",
                "listing[price_type]" to "negotiable",
                "listing[price]" to "4500",
                "listing[description]" to "شغالة كويس",
                "listing[location_note]" to "",
            ),
            parts,
        )
    }

    @Test
    fun sendsAnEmptyPriceForAFreeItem() {
        val parts = draft.copy(priceType = PriceType.FREE, price = 300).toParts()

        assertEquals("", parts.getValue("listing[price]").text())
        assertEquals("free", parts.getValue("listing[price_type]").text())
    }

    @Test
    fun keepsThePhotoOrderMixingKeptIdsAndNewFiles() {
        val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 1, 2, 3)
        val parts = listOf(ListingPhoto.Existing(12), ListingPhoto.New(jpeg), ListingPhoto.Existing(9)).toImageParts()

        assertEquals(3, parts.size)
        parts.forEach { assertEquals(true, it.disposition().startsWith("form-data; name=\"images[]\"")) }
        assertEquals("12", parts[0].body.text())
        assertEquals("form-data; name=\"images[]\"; filename=\"image.jpg\"", parts[1].disposition())
        assertEquals("image/jpeg", parts[1].body.contentType().toString())
        assertEquals("9", parts[2].body.text())
    }

    @Test
    fun sendsARealEstateListingWithoutACondition() {
        val land = draft.copy(
            title = "أرض زراعية",
            categoryId = 12,
            condition = null,
            priceType = PriceType.FIXED,
            price = 300000,
            dealType = DealType.SALE,
            advertiserType = AdvertiserType.OWNER,
            priceUnit = PriceUnit.PER_QIRAT,
            locationArea = " حوض الشيخ ",
            attributes = mapOf("area_sahm" to "288", "meters" to "electricity,water", "current_crop" to " "),
        )
        val parts = land.toParts().mapValues { it.value.text() }

        assertFalse("listing[condition]" in parts)
        assertEquals("sale", parts["listing[deal_type]"])
        assertEquals("", parts["listing[rent_period]"])
        assertEquals("owner", parts["listing[advertiser_type]"])
        assertEquals("per_qirat", parts["listing[price_unit]"])
        assertEquals("حوض الشيخ", parts["listing[location_area]"])
        assertEquals("288", parts["listing[attributes][area_sahm]"])
        assertEquals("electricity,water", parts["listing[attributes][meters]"])
        // A blank value goes out empty: on edit that removes the stored one.
        assertEquals("", parts["listing[attributes][current_crop]"])
    }

    @Test
    fun buildsTheRealEstateQuery() {
        val filters = ListingFilters(
            categoryId = 9,
            dealType = DealType.RENT,
            subTypes = setOf("flat", "house"),
            minArea = 10.0,
            maxArea = 12.5,
            areaUnit = AreaUnit.QIRAT,
            rooms = setOf(3, 2),
            inspectedOnly = true,
        )

        assertEquals(
            mapOf(
                "deal_type" to "rent",
                "sub_type" to "flat,house",
                "min_area" to "10",
                "max_area" to "12.5",
                "area_unit" to "qirat",
                "rooms" to "2,3",
                "is_inspected" to "true",
            ),
            filters.realEstateQuery(),
        )
        assertEquals(emptyMap<String, String>(), ListingFilters(categoryId = 2).realEstateQuery())
    }

    @Test
    fun aSavedSearchOpensWithTheFiltersItWasSavedWith() {
        val filters = ListingFilters(
            query = " شقة ",
            categoryId = 10,
            maxPrice = 2500,
            dealType = DealType.RENT,
            rooms = setOf(2, 3),
            furnishing = setOf("empty"),
            advertiserType = AdvertiserType.OWNER,
        )
        val saved = filters.toSavedFilters()

        assertEquals("شقة", saved["q"])
        assertEquals("2500", saved["max_price"])
        assertNull(saved["category_id"])
        assertEquals(filters.copy(query = "شقة"), ListingFilters.fromSaved(10, saved))
    }

    @Test
    fun aSavedSearchDropsValuesTheAppDoesNotKnow() {
        val opened = ListingFilters.fromSaved(9, mapOf("deal_type" to "swap", "rooms" to "2,x", "area_unit" to "feddan", "min_area" to "5"))

        assertNull(opened.dealType)
        assertEquals(setOf(2), opened.rooms)
        assertEquals(AreaUnit.M2, opened.areaUnit)
        assertEquals(5.0, opened.minArea!!, 0.0)
    }

    @Test
    fun aWantedRequestLeavesOutBlankFields() {
        val body = WantedDraft(
            categoryId = 10,
            deal = WantedDeal.RENT,
            title = " مطلوب شقة ",
            details = "  ",
            budgetMax = 2000,
            attributes = mapOf("rooms" to "2", "furnishing" to " "),
        ).toBody().wantedRequest

        assertEquals("rent", body.dealType)
        assertEquals("مطلوب شقة", body.title)
        assertNull(body.details)
        assertEquals(mapOf("rooms" to "2"), body.attributes)
        assertEquals("m2", body.areaUnit)
    }

    @Test
    fun dropsTheFiltersASubTypeHasNoFieldFor() {
        val set = ListingFilters(rooms = setOf(3), furnishing = setOf("empty"), irrigation = setOf("canal"), insideKordon = setOf("yes"))

        assertEquals(ListingFilters(irrigation = setOf("canal")), set.forSubType("farm_land"))
        assertEquals(ListingFilters(rooms = setOf(3), furnishing = setOf("empty")), set.forSubType("flat"))
        assertEquals(ListingFilters(insideKordon = setOf("yes")), set.forSubType("building_plot"))
        assertEquals(set, set.forSubType(null))
    }

    @Test
    fun countsAndClearsEverySheetFilter() {
        val set = ListingFilters(
            dealType = DealType.RENT, minPrice = 100, minArea = 2.5, irrigation = setOf("canal"), insideKordon = setOf("no"),
            advertiserType = AdvertiserType.OWNER, inspectedOnly = true,
        )

        assertEquals(6, set.sheetCount)
        assertEquals(ListingFilters(dealType = DealType.RENT), set.withoutSheetFilters())
    }
}
