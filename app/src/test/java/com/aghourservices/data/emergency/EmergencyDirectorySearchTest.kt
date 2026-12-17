package com.aghourservices.data.emergency

import org.junit.Assert.assertEquals
import org.junit.Test

class EmergencyDirectorySearchTest {

    private fun contact(id: String, name: String, number: String, category: String, tags: Set<String> = emptySet(), alt: String? = null) =
        EmergencyContact(id, name, number, EmergencyContactIcon.PHONE, category, tags, alt)

    private val directory = EmergencyDirectory(
        categories = listOf(
            EmergencyContactCategory(
                "critical", "الحالات الحرجة",
                listOf(
                    contact("1", "الإسعاف", "123", "critical", setOf("immediate", "health")),
                    contact("2", "شرطة النجدة", "122", "critical", setOf("immediate")),
                ),
            ),
            EmergencyContactCategory(
                "utilities", "المرافق",
                listOf(
                    contact("3", "طوارئ الكهرباء", "121", "utilities", setOf("utilities")),
                    contact("4", "غرفة العمليات", "114", "utilities", alt = "0133222979"),
                ),
            ),
        ),
        filters = listOf(EmergencyFilter("immediate", "طوارئ فورية")),
    )

    private fun ids(filter: String? = null, query: String = "") =
        directory.categoriesFor(filter, query).flatMap { section -> section.contacts.map { it.id } }

    @Test
    fun blankQueryKeepsTheFilterAlone() {
        assertEquals(listOf("1", "2", "3", "4"), ids())
        assertEquals(listOf("1", "2"), ids(filter = "immediate", query = "  "))
    }

    @Test
    fun matchesNamesIgnoringArabicSpellingDifferences() {
        assertEquals(listOf("1"), ids(query = "اسعاف"))
        assertEquals(listOf("3"), ids(query = "الكهربا"))
        assertEquals(listOf("4"), ids(query = "غرفه"))
    }

    @Test
    fun matchesNumbersInWesternOrArabicDigits() {
        assertEquals(listOf("2"), ids(query = "122"))
        assertEquals(listOf("2"), ids(query = "١٢٢"))
        assertEquals(listOf("4"), ids(query = "3222"))
    }

    @Test
    fun searchAndFilterCombineAndEmptySectionsDrop() {
        assertEquals(listOf("2"), ids(filter = "immediate", query = "النجده"))
        assertEquals(emptyList<String>(), ids(filter = "immediate", query = "كهرباء"))
        assertEquals(listOf("utilities"), directory.categoriesFor(null, "عمليات").map { it.key })
    }

    @Test
    fun leavesOutNumbersShownElsewhere() {
        assertEquals(listOf("2", "3", "4"), directory.categoriesFor(null, exclude = setOf("1")).flatMap { c -> c.contacts.map { it.id } })
        assertEquals(listOf("utilities"), directory.categoriesFor(null, exclude = setOf("1", "2")).map { it.key })
    }
}
