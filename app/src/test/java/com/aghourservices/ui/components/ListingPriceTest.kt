package com.aghourservices.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class ListingPriceTest {

    @Test
    fun formatsArabicDigitsWithTheArabicThousandsSeparator() {
        assertEquals("٠", arabicNumber(0))
        assertEquals("٩٥٠", arabicNumber(950))
        assertEquals("٤٬٥٠٠", arabicNumber(4500))
        assertEquals("١٬٢٥٠٬٠٠٠", arabicNumber(1_250_000))
    }

    @Test
    fun formatsAFixedPrice() {
        assertEquals("٤٬٥٠٠ ج", listingPrice(4500, "fixed"))
    }

    @Test
    fun appendsTheNegotiableNote() {
        assertEquals("٤٬٥٠٠ ج · قابل للتفاوض", listingPrice(4500, "negotiable"))
        assertEquals("٤٬٥٠٠ ج", listingPrice(4500, "negotiable", withNegotiableNote = false))
    }

    @Test
    fun saysFreeForAFreeItemWhateverThePrice() {
        assertEquals("ببلاش / هدية", listingPrice(null, "free"))
        assertEquals("ببلاش / هدية", listingPrice(100, "free"))
    }

    @Test
    fun copesWithAMissingPriceOrAnUnknownType() {
        assertEquals("قابل للتفاوض", listingPrice(null, "negotiable"))
        assertEquals("", listingPrice(null, "fixed"))
        assertEquals("٣٠٠ ج", listingPrice(300, "barter"))
    }
}
