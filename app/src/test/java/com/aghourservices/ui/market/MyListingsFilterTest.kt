package com.aghourservices.ui.market

import com.aghourservices.data.remote.ListingCategoryRefDto
import com.aghourservices.data.remote.ListingStatus
import com.aghourservices.data.remote.MyListingDto
import com.aghourservices.ui.components.relativeDays
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.OffsetDateTime

class MyListingsFilterTest {

    private fun listing(status: String) =
        MyListingDto(id = 1, title = "x", priceType = "fixed", status = status, category = ListingCategoryRefDto(1, "أخرى"))

    @Test
    fun expiredAlsoShowsRejected() {
        assertTrue(MyListingsFilter.EXPIRED.shows(listing("expired")))
        assertTrue(MyListingsFilter.EXPIRED.shows(listing("rejected")))
        assertFalse(MyListingsFilter.EXPIRED.shows(listing("active")))
        assertEquals(setOf(ListingStatus.EXPIRED, ListingStatus.REJECTED), MyListingsFilter.EXPIRED.statuses)
    }

    @Test
    fun soldAlsoShowsRented() {
        assertTrue(MyListingsFilter.SOLD.shows(listing("rented")))
        assertFalse(MyListingsFilter.ACTIVE.shows(listing("rented")))
    }

    @Test
    fun allShowsEverything() {
        listOf("pending", "active", "rejected", "sold", "expired").forEach { assertTrue(MyListingsFilter.ALL.shows(listing(it))) }
        assertTrue(MyListingsFilter.ALL.statuses.isEmpty())
    }

    @Test
    fun aSoldListingLeavesTheActiveFilter() {
        assertTrue(MyListingsFilter.ACTIVE.shows(listing("active")))
        assertFalse(MyListingsFilter.ACTIVE.shows(listing("sold")))
        assertTrue(MyListingsFilter.SOLD.shows(listing("sold")))
    }

    @Test
    fun saysHowManyDaysAgoInEgyptianArabic() {
        val now = OffsetDateTime.now()
        assertEquals("النهارده", relativeDays(now.toString()))
        assertEquals("امبارح", relativeDays(now.minusDays(1).toString()))
        assertEquals("من يومين", relativeDays(now.minusDays(2).toString()))
        assertEquals("من ٥ أيام", relativeDays(now.minusDays(5).toString()))
        assertEquals("من أسبوع", relativeDays(now.minusDays(8).toString()))
        assertEquals("من أسبوعين", relativeDays(now.minusDays(15).toString()))
        assertEquals("من ٣ أسابيع", relativeDays(now.minusDays(22).toString()))
        assertEquals("", relativeDays(null))
    }
}
