package com.aghourservices.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShareTextsTest {

    private val signature = "من تطبيق أجهور الكبرى\n$PLAY_STORE_URL"

    @Test
    fun playStoreLinkIsTheReleasePackage() {
        assertEquals("https://play.google.com/store/apps/details?id=com.aghourservices", PLAY_STORE_URL)
        assertEquals("market://details?id=com.aghourservices", PLAY_STORE_MARKET_URI)
    }

    @Test
    fun signatureGoesAfterABlankLine() {
        assertEquals("نص\n\n$signature", withSignature("نص  \n", signature))
    }

    @Test
    fun shortPostIsSharedWhole() {
        val text = articleShareText(title = "", body = "خبر قصير", signature = signature)
        assertEquals("خبر قصير\n\n$signature", text)
        assertFalse(text.contains("…"))
    }

    @Test
    fun titledPostLeadsWithTheTitle() {
        val text = articleShareText(title = "العنوان", body = "النص", signature = signature)
        assertEquals("العنوان\n\nالنص\n\n$signature", text)
    }

    @Test
    fun longPostIsCutAtAWord() {
        val body = (1..100).joinToString(" ") { "كلمة$it" }
        val text = articleShareText(title = "", body = body, signature = signature)
        val excerpt = text.substringBefore("\n\n")
        assertTrue(excerpt.endsWith("…"))
        assertTrue(excerpt.length <= 301)
        assertTrue(body.startsWith(excerpt.removeSuffix("…")))
        assertTrue(body[excerpt.length - 1] == ' ')
    }

    @Test
    fun firmLinesSkipMissingParts() {
        val text = firmShareText(
            name = "صيدلية الشفاء",
            category = "صيدليات",
            address = " ",
            phone = "01012345678",
            latitude = null,
            longitude = null,
            signature = signature,
        )
        assertEquals("صيدلية الشفاء\nصيدليات\n01012345678\n\n$signature", text)
    }

    @Test
    fun firmWithALocationGetsAMapsLink() {
        val text = firmShareText("مخبز", null, "الشارع الرئيسي", null, 30.1, 31.2, signature)
        assertEquals("مخبز\nالشارع الرئيسي\nhttps://maps.google.com/?q=30.1,31.2\n\n$signature", text)
    }
}
