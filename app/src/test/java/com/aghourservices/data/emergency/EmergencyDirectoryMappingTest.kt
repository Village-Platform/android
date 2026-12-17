package com.aghourservices.data.emergency

import com.aghourservices.data.remote.EmergencyDirectoryDto
import com.aghourservices.data.remote.ItemResponse
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EmergencyDirectoryMappingTest {

    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        coerceInputValues = true
    }

    // The shape in the backend's docs/home-discover-api.md, with an icon this version does not know.
    private val body = """
        {"data": {
          "categories": [
            {"key": "critical", "name": "الحالات الحرجة والطوارئ", "numbers": [
              {"id": 1, "name": "الإسعاف", "number": "123", "alternative_number": null, "icon": "ambulance",
               "tags": ["immediate", "health"], "show_on_home": true, "home_label": "الإسعاف"},
              {"id": 2, "name": "شرطة النجدة", "number": "122", "icon": "jetpack",
               "tags": ["immediate"], "show_on_home": true, "home_label": " "}
            ]},
            {"key": "local_services", "name": "قريب منك", "numbers": [
              {"id": 9, "name": "غرفة العمليات", "number": "114", "alternative_number": "0133222979",
               "icon": "government", "tags": [], "show_on_home": false, "home_label": "غرفة العمليات", "new_field": 1}
            ]},
            {"key": "other", "name": "أخرى", "numbers": [
              {"id": 20, "name": "بدون رقم", "number": ""}
            ]}
          ],
          "filters": [{"key": "immediate", "name": "طوارئ فورية"}, {"key": "health", "name": "الصحة"}]
        }}
    """.trimIndent()

    private fun parse() = json.decodeFromString(ItemResponse.serializer(EmergencyDirectoryDto.serializer()), body).data.toDirectory()

    @Test
    fun mapsTheServersDirectory() {
        val directory = parse()

        assertEquals(listOf("critical", "local_services"), directory.categories.map { it.key })
        val ambulance = directory.categories[0].contacts[0]
        assertEquals(EmergencyContact(
            id = "1", name = "الإسعاف", phoneNumber = "123", icon = EmergencyContactIcon.AMBULANCE,
            categoryKey = "critical", filterKeys = setOf("immediate", "health"), alternativePhoneNumber = null,
            showOnHome = true, homeLabel = "الإسعاف",
        ), ambulance)
        assertEquals("0133222979", directory.categories[1].contacts[0].alternativePhoneNumber)
        assertEquals(listOf(EmergencyFilter("immediate", "طوارئ فورية"), EmergencyFilter("health", "الصحة")), directory.filters)
    }

    @Test
    fun unknownIconsShowAsAPhoneAndABlankHomeLabelAsTheName() {
        val police = parse().categories[0].contacts[1]
        assertEquals(EmergencyContactIcon.PHONE, police.icon)
        assertEquals("شرطة النجدة", police.homeLabel)
    }

    @Test
    fun dropsNumbersWithoutANumberAndSectionsLeftEmpty() {
        assertEquals(listOf("123", "122", "114"), parse().categories.flatMap { it.contacts }.map { it.phoneNumber })
    }

    @Test
    fun homeShortcutsComeFromShowOnHome() {
        assertEquals(listOf("123", "122"), parse().homeShortcuts.map { it.phoneNumber })
    }

    @Test
    fun aSavedCopyThatIsMissingBrokenOrEmptyIsIgnored() {
        assertNull(parseCachedDirectory(json, null))
        assertNull(parseCachedDirectory(json, ""))
        assertNull(parseCachedDirectory(json, "{not json"))
        assertNull(parseCachedDirectory(json, """{"categories": [], "filters": []}"""))
    }
}
