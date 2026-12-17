package com.aghourservices.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BannerTargetTest {

    @Test
    fun webLinksOpenInTheBrowser() {
        assertEquals(BannerTarget.Web("https://aghour.example/x"), bannerTarget("https://aghour.example/x"))
        assertEquals(BannerTarget.Web("http://a.b"), bannerTarget(" http://a.b "))
    }

    @Test
    fun appScreensByKindAndId() {
        assertEquals(BannerTarget.Firm(12), bannerTarget("firm:12"))
        assertEquals(BannerTarget.Article(5), bannerTarget("article:5"))
        assertEquals(BannerTarget.Listing(7), bannerTarget("listing:7"))
        assertEquals(BannerTarget.Category(3), bannerTarget("category:3"))
    }

    @Test
    fun anythingElseIsNotTappable() {
        listOf(null, "", "  ", "firm:", "firm:abc", "market", "/firms", "javascript:alert(1)", "shop:1")
            .forEach { assertNull(it, bannerTarget(it)) }
    }
}
