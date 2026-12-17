package com.aghourservices.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CurrentLocationTest {

    private fun fix(accuracy: Float?, ageMillis: Long, lat: Double = 30.36) = LocationFix(lat, 31.21, accuracy, ageMillis)

    @Test
    fun aStaleCachedFixIsNeverUsed() {
        // The bug: the phone's last fix from hours ago, somewhere else, was used as "my location".
        assertNull(usableCachedFix(listOf(fix(accuracy = 5f, ageMillis = 3 * 60 * 60 * 1000L))))
        assertNull(usableCachedFix(listOf(fix(accuracy = 5f, ageMillis = MAX_CACHED_FIX_AGE_MS + 1))))
    }

    @Test
    fun aRoughCachedFixIsNeverUsed() {
        // A network fix can be off by a whole village.
        assertNull(usableCachedFix(listOf(fix(accuracy = 900f, ageMillis = 1_000))))
        assertNull(usableCachedFix(listOf(fix(accuracy = null, ageMillis = 1_000))))
    }

    @Test
    fun aRecentPreciseFixIsUsedAndTheMostPreciseWins() {
        val best = fix(accuracy = 8f, ageMillis = 20_000, lat = 30.1)
        val used = usableCachedFix(listOf(fix(accuracy = 30f, ageMillis = 5_000, lat = 30.2), best, fix(accuracy = 5f, ageMillis = 999_999)))
        assertEquals(best, used)
    }

    @Test
    fun negativeAgesFromClockQuirksAreIgnored() {
        assertNull(usableCachedFix(listOf(fix(accuracy = 5f, ageMillis = -1))))
    }

    @Test
    fun providersAreAskedMostPreciseFirstAndOnlyWhenEnabled() {
        assertEquals(listOf("fused", "gps", "network"), providersToAsk(setOf("network", "gps", "fused", "passive")))
        assertEquals(listOf("gps", "network"), providersToAsk(setOf("network", "gps")))
        assertEquals(listOf("network"), providersToAsk(setOf("network")))
        assertEquals(emptyList<String>(), providersToAsk(setOf("passive")))
    }
}
