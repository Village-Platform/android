package com.aghourservices.ui.navigation

import org.junit.Assert.assertNull
import org.junit.Test

class EmergencyContactsNavigationTest {

    @Test
    fun homeEmergencySectionOpensTheUnfilteredDirectory() {
        assertNull(emergencyContactsDirectoryRoute().categoryKey)
    }
}
