package com.aghourservices.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class TextLinksTest {

    private fun targets(text: String) = findTextLinks(text).map { it.target }

    private fun spans(text: String) = findTextLinks(text).map { text.substring(it.start, it.end) }

    @Test
    fun findsWebLinks() {
        assertEquals(listOf("https://a.com/x"), targets("شوف https://a.com/x هنا"))
        assertEquals(listOf("http://a.com"), targets("http://a.com"))
    }

    @Test
    fun wwwLinksGetHttps() {
        assertEquals(listOf("https://www.a.com/page"), targets("www.a.com/page"))
    }

    @Test
    fun trailingPunctuationStaysOutOfTheLink() {
        assertEquals(listOf("www.a.com"), spans("زوروا www.a.com."))
        assertEquals(listOf("www.a.com"), spans("زوروا www.a.com، وشكرا"))
        assertEquals(listOf("https://a.com"), spans("(https://a.com)"))
        assertEquals(listOf("https://a.com/x"), spans("https://a.com/x؟"))
    }

    @Test
    fun findsLocalMobileNumbers() {
        assertEquals(listOf("tel:01012345678"), targets("كلمني على 01012345678 بعد العصر"))
        assertEquals(listOf("tel:01512345678"), targets("0151 234 5678"))
        assertEquals(listOf("tel:01112345678"), targets("011-1234-5678"))
    }

    @Test
    fun findsInternationalMobileNumbers() {
        assertEquals(listOf("tel:+201012345678"), targets("+20 101 234 5678"))
        assertEquals(listOf("tel:+201012345678"), targets("00201012345678"))
    }

    @Test
    fun arabicIndicDigitsDialAsWesternDigits() {
        assertEquals(listOf("tel:01223456789"), targets("رقمي ٠١٢٢٣٤٥٦٧٨٩"))
    }

    @Test
    fun aNumberInsideALinkIsPartOfTheLink() {
        val text = "https://a.com/?p=01012345678"
        assertEquals(listOf(text), spans(text))
    }

    @Test
    fun ignoresNumbersThatAreNotMobiles() {
        assertEquals(emptyList<String>(), targets("12345678901234"))
        assertEquals(emptyList<String>(), targets("0133222979"))
        assertEquals(emptyList<String>(), targets("السعر 1500 جنيه"))
        assertEquals(emptyList<String>(), targets("010123456789"))
    }

    @Test
    fun returnsLinksInTextOrder() {
        val text = "01012345678 أو www.a.com"
        assertEquals(listOf("tel:01012345678", "https://www.a.com"), targets(text))
    }
}
