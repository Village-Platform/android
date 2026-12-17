package com.aghourservices.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Locale

class CoordinatesTest {

    @Test
    fun formatsToSixDecimalsRoundingHalfUp() {
        assertEquals("30.360100", formatCoordinate(30.3601))
        assertEquals("31.217346", formatCoordinate(31.2173456))
        assertEquals("31.217346", formatCoordinate(31.2173455))
        assertEquals("-0.000001", formatCoordinate(-0.0000014))
    }

    @Test
    fun formatIgnoresThePhoneLocale() {
        val saved = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("ar-EG"))
            assertEquals("30.360100", formatCoordinate(30.3601))
        } finally {
            Locale.setDefault(saved)
        }
    }

    @Test
    fun compactFormDropsTrailingZerosAndNeverUsesExponents() {
        assertEquals("30.1", compactCoordinate(30.1))
        assertEquals("31", compactCoordinate(31.0))
        assertEquals("0.00001", compactCoordinate(0.00001))
        assertEquals("0", compactCoordinate(0.0))
    }

    @Test
    fun parsesCoordinatesFromTextAndLinks() {
        assertEquals(30.36 to 31.21, LocationUtils.parseCoordinates("30.36, 31.21"))
        assertEquals(30.36 to 31.21, LocationUtils.parseCoordinates("https://maps.google.com/?q=30.36,31.21"))
        assertNull(LocationUtils.parseCoordinates("no numbers here"))
        assertNull(LocationUtils.parseCoordinates("95.0, 31.2"))
    }
}
