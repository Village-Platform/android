package com.aghourservices.data.emergency

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EmergencyContactsRepositoryTest {

    @Test
    fun keepsContactsGroupedAndNationalNumbersAsRequested() {
        assertEquals(
            listOf(
                EmergencyCategoryId.CRITICAL,
                EmergencyCategoryId.LOCAL_SERVICES,
                EmergencyCategoryId.UTILITIES,
                EmergencyCategoryId.OTHER,
            ),
            EmergencyContactsRepository.categories.map { it.id },
        )

        assertEquals(
            listOf("123", "122", "180", "16474", "16000"),
            EmergencyContactsRepository.category(EmergencyCategoryId.CRITICAL).contacts.map { it.phoneNumber },
        )
        assertEquals(
            listOf("121", "129", "125", "175"),
            EmergencyContactsRepository.category(EmergencyCategoryId.UTILITIES).contacts.map { it.phoneNumber },
        )
        assertEquals(
            listOf("128", "01221110000", "105", "19588", "16528", "155"),
            EmergencyContactsRepository.category(EmergencyCategoryId.OTHER).contacts.map { it.phoneNumber },
        )
    }

    @Test
    fun localServicesAndSewageUseTheSuppliedNumbers() {
        val local = EmergencyContactsRepository.category(EmergencyCategoryId.LOCAL_SERVICES).contacts.associateBy { it.id }
        assertEquals("0132460004", local.getValue(EmergencyContactId.TUOKH_HOSPITAL).phoneNumber)
        assertEquals("0132460003", local.getValue(EmergencyContactId.TUOKH_POLICE).phoneNumber)
        assertEquals("0132465116", local.getValue(EmergencyContactId.TUOKH_ELECTRICITY).phoneNumber)
        assertEquals("114", local.getValue(EmergencyContactId.QALYUBIA_OPERATIONS).phoneNumber)
        assertEquals("0133222979", local.getValue(EmergencyContactId.QALYUBIA_OPERATIONS).alternativePhoneNumber)
        assertEquals("01200288880", local.getValue(EmergencyContactId.QALYUBIA_WATER).phoneNumber)
        assertEquals(
            "175",
            EmergencyContactsRepository.category(EmergencyCategoryId.UTILITIES)
                .contacts.single { it.id == EmergencyContactId.SEWAGE }.phoneNumber,
        )
        assertTrue(local.values.all { it.phoneNumber?.firstOrNull() == '0' || it.id == EmergencyContactId.QALYUBIA_OPERATIONS })
    }

    @Test
    fun homeShortcutsContainOnlyTheThreePrimaryEmergencyContacts() {
        assertEquals(
            listOf(EmergencyContactId.AMBULANCE, EmergencyContactId.POLICE, EmergencyContactId.FIRE_DEPARTMENT),
            EmergencyContactsRepository.homeShortcuts.map { it.id },
        )
        assertTrue(EmergencyContactsRepository.homeShortcuts.all { it.categoryId == EmergencyCategoryId.CRITICAL })
        assertEquals(listOf("الإسعاف", "النجدة", "المطافئ"), EmergencyContactsRepository.homeShortcuts.map { it.homeLabel ?: it.name })
    }

    @Test
    fun exposesFiltersInRequestedOrderAndAllIncludesEveryContact() {
        assertEquals(
            listOf("الكل", "طوارئ فورية", "طوخ والقليوبية", "المرافق", "الطرق", "الصحة"),
            EmergencyContactsRepository.filters.map { it.label },
        )
        assertEquals(
            EmergencyContactsRepository.categories.flatMap { it.contacts },
            EmergencyContactsRepository.contactsFor(EmergencyContactFilter.ALL),
        )
    }

    @Test
    fun eachFilterReturnsOnlyMatchingContactsWithoutDuplicates() {
        val expectedIds = mapOf(
            EmergencyContactFilter.IMMEDIATE to setOf(
                EmergencyContactId.AMBULANCE,
                EmergencyContactId.POLICE,
                EmergencyContactId.FIRE_DEPARTMENT,
                EmergencyContactId.CRITICAL_CARE,
                EmergencyContactId.CHILD_RESCUE,
                EmergencyContactId.QALYUBIA_OPERATIONS,
                EmergencyContactId.TRAFFIC_POLICE,
                EmergencyContactId.HIGHWAY_RESCUE,
            ),
            EmergencyContactFilter.LOCAL_SERVICES to setOf(
                EmergencyContactId.TUOKH_HOSPITAL,
                EmergencyContactId.TUOKH_POLICE,
                EmergencyContactId.TUOKH_ELECTRICITY,
                EmergencyContactId.QALYUBIA_OPERATIONS,
                EmergencyContactId.QALYUBIA_WATER,
            ),
            EmergencyContactFilter.UTILITIES to setOf(
                EmergencyContactId.TUOKH_ELECTRICITY,
                EmergencyContactId.QALYUBIA_WATER,
                EmergencyContactId.ELECTRICITY,
                EmergencyContactId.NATURAL_GAS,
                EmergencyContactId.WATER,
                EmergencyContactId.SEWAGE,
            ),
            EmergencyContactFilter.ROADS to setOf(
                EmergencyContactId.TRAFFIC_POLICE,
                EmergencyContactId.HIGHWAY_RESCUE,
            ),
            EmergencyContactFilter.HEALTH to setOf(
                EmergencyContactId.AMBULANCE,
                EmergencyContactId.CRITICAL_CARE,
                EmergencyContactId.TUOKH_HOSPITAL,
                EmergencyContactId.HEALTH_EMERGENCY,
            ),
        )

        expectedIds.forEach { (filter, expected) ->
            val contacts = EmergencyContactsRepository.contactsFor(filter)
            assertEquals(expected, contacts.map { it.id }.toSet())
            assertTrue(contacts.all { filter in it.filterCategories })
            assertEquals(contacts.map { it.id }.distinct(), contacts.map { it.id })
            assertEquals(contacts, EmergencyContactsRepository.categoriesFor(filter).flatMap { it.contacts })
        }
    }

    @Test
    fun allPhoneNumbersRemainWesternDigitStrings() {
        val contacts = EmergencyContactsRepository.contactsFor(EmergencyContactFilter.ALL)
        assertEquals(
            listOf("0132460004", "0132460003", "0132465116", "114", "01200288880"),
            contacts.filter { it.categoryId == EmergencyCategoryId.LOCAL_SERVICES }.map { it.phoneNumber },
        )
        assertTrue(contacts.flatMap { listOfNotNull(it.phoneNumber, it.alternativePhoneNumber) }
            .all { it.all { digit -> digit in '0'..'9' } })
    }
}
