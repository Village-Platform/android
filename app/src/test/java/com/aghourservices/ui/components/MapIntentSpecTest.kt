package com.aghourservices.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MapIntentSpecTest {

    @Test
    fun placeOpensAGeoUriWithAnEncodedLabelAndAWebFallback() {
        val spec = mapIntentSpec(30.3601, 31.2173, "مخبز (الشارع)", MapMode.Place)

        assertEquals(
            "geo:30.3601,31.2173?q=30.3601,31.2173(%D9%85%D8%AE%D8%A8%D8%B2%20%28%D8%A7%D9%84%D8%B4%D8%A7%D8%B1%D8%B9%29)",
            spec.uri,
        )
        assertEquals("https://www.google.com/maps/search/?api=1&query=30.3601,31.2173", spec.fallbackUri)
    }

    @Test
    fun placeWithoutALabelLeavesOutTheParentheses() {
        assertEquals("geo:30.1,31.2?q=30.1,31.2", mapIntentSpec(30.1, 31.2, null, MapMode.Place).uri)
        assertEquals("geo:30.1,31.2?q=30.1,31.2", mapIntentSpec(30.1, 31.2, "  ", MapMode.Place).uri)
    }

    @Test
    fun directionsOpenGoogleMapsRouteToTheDestination() {
        val spec = mapIntentSpec(30.3601, 31.2173, "ignored", MapMode.Directions)

        assertEquals("https://www.google.com/maps/dir/?api=1&destination=30.3601,31.2173", spec.uri)
        assertNull(spec.fallbackUri)
    }

    @Test
    fun coordinatesAreRoundedToSixDecimals() {
        assertEquals("geo:30.123457,31.000001?q=30.123457,31.000001", mapIntentSpec(30.1234567, 31.0000009, null, MapMode.Place).uri)
    }

    @Test
    fun shareLinkKeepsTheShortGoogleMapsForm() {
        assertEquals("https://maps.google.com/?q=30.1,31.2", mapShareUrl(30.1, 31.2))
    }
}
