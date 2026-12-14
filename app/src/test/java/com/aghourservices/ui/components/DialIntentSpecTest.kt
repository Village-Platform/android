package com.aghourservices.ui.components

import android.content.Intent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DialIntentSpecTest {

    @Test
    fun buildsAnActionDialIntentSpecForTheSelectedNumber() {
        val spec = dialIntentSpec("01221110000")

        assertEquals(Intent.ACTION_DIAL, spec?.action)
        assertEquals("tel:01221110000", spec?.uri)
    }

    @Test
    fun doesNotBuildDialIntentForMissingOrBlankNumbers() {
        assertNull(dialIntentSpec(null))
        assertNull(dialIntentSpec(""))
        assertNull(dialIntentSpec("  "))
    }

    @Test
    fun alternativeOperationsRoomNumberCanBeDialedWithoutNormalization() {
        val alternative = "0133222979"
        val spec = dialIntentSpec(alternative)

        assertEquals(Intent.ACTION_DIAL, spec?.action)
        assertEquals("tel:0133222979", spec?.uri)
    }
}
