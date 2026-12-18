package com.aghourservices.ui.market

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ListingFormDraftTest {

    private val complete = ListingFormDraft(
        title = "غسالة توشيبا",
        categoryId = 2,
        priceType = "fixed",
        price = "4500",
        photos = listOf("p:/cache/listing-photos/a.img"),
    )

    @Test
    fun readsArabicPersianAndEnglishDigits() {
        assertEquals(4500, parsePrice("4500"))
        assertEquals(4500, parsePrice("٤٥٠٠"))
        assertEquals(4500, parsePrice("۴۵۰۰"))
        assertEquals(4500, parsePrice("٤٬٥٠٠"))
        assertEquals(1250, parsePrice("1٢5٠"))
        assertNull(parsePrice(""))
        assertNull(parsePrice("ببلاش"))
        assertNull(parsePrice("1234567890"))
    }

    @Test
    fun keepsOnlyDigitsInThePriceField() {
        assertEquals("٤٥٠٠", cleanPriceInput("٤٬٥٠٠ ج"))
        assertEquals("4500", cleanPriceInput("4,500"))
    }

    @Test
    fun isCompleteWithAPhotoATitleACategoryAndAPrice() {
        assertTrue(complete.isComplete)
        assertTrue(complete.copy(price = "٤٥٠٠").isComplete)
        assertFalse(complete.copy(photos = emptyList()).isComplete)
        assertFalse(complete.copy(title = " ab ").isComplete)
        assertFalse(complete.copy(categoryId = null).isComplete)
        assertFalse(complete.copy(price = "").isComplete)
        assertFalse(complete.copy(price = "0").isComplete)
        assertTrue(complete.copy(priceType = "free", price = "").isComplete)
        assertFalse(complete.copy(description = "a".repeat(LISTING_DESCRIPTION_MAX + 1)).isComplete)
    }

    @Test
    fun tellsTheEditsAReviewerSeesAgain() {
        val loaded = complete.copy(photos = listOf("e:12:/rails/a.webp"))

        assertFalse(loaded.copy(description = "وصف جديد", locationNote = "شارع المدرسة", condition = "new").changesReviewedFields(loaded))
        assertFalse(loaded.copy(price = "٤٥٠٠").changesReviewedFields(loaded))
        assertFalse(loaded.copy(photos = emptyList()).changesReviewedFields(loaded))
        assertTrue(loaded.copy(title = "غسالة شارب").changesReviewedFields(loaded))
        assertTrue(loaded.copy(price = "4000").changesReviewedFields(loaded))
        assertTrue(loaded.copy(priceType = "negotiable").changesReviewedFields(loaded))
        assertTrue(loaded.copy(photos = loaded.photos + "p:/cache/b.img").changesReviewedFields(loaded))
    }

    @Test
    fun turnsIntoTheRequestDraft() {
        val request = complete.copy(price = "٤٥٠٠", condition = "like_new").toListingDraft()

        assertEquals(4500, request.price)
        assertEquals(2L, request.categoryId)
        assertEquals("like_new", request.condition?.key)
    }

    @Test
    fun encodesPhotosAsKeys() {
        assertEquals(FormPhoto.Existing(12, "/rails/x:y.webp"), FormPhoto.decode("e:12:/rails/x:y.webp"))
        assertEquals(FormPhoto.Picked("/cache/a.img"), FormPhoto.decode("p:/cache/a.img"))
        assertNull(FormPhoto.decode("x:1"))
        assertEquals("e:12:/rails/a.webp", FormPhoto.Existing(12, "/rails/a.webp").key)
    }
}
