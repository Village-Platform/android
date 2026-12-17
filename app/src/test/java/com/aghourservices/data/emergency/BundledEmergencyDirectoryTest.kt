package com.aghourservices.data.emergency

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The offline fallback keeps the directory the app shipped (#71) until the server has answered once. */
class BundledEmergencyDirectoryTest {

    private val directory = BundledEmergencyDirectory.directory
    private fun numbersIn(key: String) = directory.categories.first { it.key == key }.contacts.map { it.phoneNumber }

    @Test
    fun keepsTheSectionsAndNumbersInOrder() {
        assertEquals(listOf("critical", "local_services", "utilities", "other"), directory.categories.map { it.key })
        assertEquals(listOf("123", "122", "180", "16474", "16000"), numbersIn("critical"))
        assertEquals(listOf("0132460004", "0132460003", "0132465116", "114", "01200288880"), numbersIn("local_services"))
        assertEquals(listOf("121", "129", "125", "175"), numbersIn("utilities"))
        assertEquals(listOf("128", "01221110000", "105", "19588", "16528", "155"), numbersIn("other"))
    }

    @Test
    fun qalyubiaOperationsKeepsItsSecondNumber() {
        val operations = directory.categories.flatMap { it.contacts }.single { it.phoneNumber == "114" }
        assertEquals("0133222979", operations.alternativePhoneNumber)
    }

    @Test
    fun homeShowsTheThreeCriticalShortcuts() {
        assertEquals(listOf("الإسعاف", "النجدة", "المطافئ"), directory.homeShortcuts.map { it.homeLabel })
        assertTrue(directory.homeShortcuts.all { it.isCritical })
    }

    @Test
    fun filtersKeepTheirOrderAndMatchOnlyTheirNumbers() {
        assertEquals(listOf("immediate", "local_services", "utilities", "roads", "health"), directory.filters.map { it.key })
        val expected = mapOf(
            "immediate" to setOf("123", "122", "180", "16474", "16000", "114", "128", "01221110000"),
            "local_services" to setOf("0132460004", "0132460003", "0132465116", "114", "01200288880"),
            "utilities" to setOf("0132465116", "01200288880", "121", "129", "125", "175"),
            "roads" to setOf("128", "01221110000"),
            "health" to setOf("123", "16474", "0132460004", "105"),
        )
        expected.forEach { (key, numbers) ->
            val contacts = directory.categoriesFor(key).flatMap { it.contacts }
            assertEquals(key, numbers, contacts.map { it.phoneNumber }.toSet())
            assertEquals(contacts.map { it.id }.distinct(), contacts.map { it.id })
        }
        assertEquals(20, directory.categoriesFor(null).sumOf { it.contacts.size })
    }

    @Test
    fun numbersAreWesternDigitsOnly() {
        val numbers = directory.categories.flatMap { it.contacts }.flatMap { listOfNotNull(it.phoneNumber, it.alternativePhoneNumber) }
        assertTrue(numbers.all { number -> number.all { it in '0'..'9' } })
    }
}
