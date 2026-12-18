package com.aghourservices.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HomePlaceTest {
    @Test
    fun theMostSpecificNameWins() {
        assertEquals("أجهور الكبرى", placeName("أجهور الكبرى", "طوخ", "القليوبية"))
        assertEquals("طوخ", placeName(" ", "طوخ", "القليوبية"))
        assertEquals("القليوبية", placeName(null, null, " القليوبية "))
        assertNull(placeName(null, "", null))
    }
}
