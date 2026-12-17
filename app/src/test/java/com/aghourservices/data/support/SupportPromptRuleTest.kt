package com.aghourservices.data.support

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SupportPromptRuleTest {

    private val day = 24 * 60 * 60 * 1000L
    private val now = 1_000 * day

    @Test
    fun waitsForTheThirdAppStart() {
        assertFalse(supportSheetDue(sessions = 2, lastShownMs = null, nowMs = now, ratingShownThisRun = false))
        assertTrue(supportSheetDue(sessions = 3, lastShownMs = null, nowMs = now, ratingShownThisRun = false))
    }

    @Test
    fun showsAtMostEverySixtyDays() {
        assertFalse(supportSheetDue(sessions = 10, lastShownMs = now - 59 * day, nowMs = now, ratingShownThisRun = false))
        assertTrue(supportSheetDue(sessions = 10, lastShownMs = now - 60 * day, nowMs = now, ratingShownThisRun = false))
    }

    @Test
    fun neverInARunWhereTheRatingPromptShowed() {
        assertFalse(supportSheetDue(sessions = 10, lastShownMs = null, nowMs = now, ratingShownThisRun = true))
    }

    @Test
    fun homeCardComesBackAfterThirtyDays() {
        assertTrue(homeCardVisible(hiddenAtMs = null, nowMs = now))
        assertFalse(homeCardVisible(hiddenAtMs = now - 29 * day, nowMs = now))
        assertTrue(homeCardVisible(hiddenAtMs = now - 30 * day, nowMs = now))
    }
}
