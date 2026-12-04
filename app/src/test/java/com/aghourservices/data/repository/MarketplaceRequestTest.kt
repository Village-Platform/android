package com.aghourservices.data.repository

import com.aghourservices.data.remote.ListingCondition
import com.aghourservices.data.remote.PriceType
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okio.Buffer
import org.junit.Assert.assertEquals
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
}
