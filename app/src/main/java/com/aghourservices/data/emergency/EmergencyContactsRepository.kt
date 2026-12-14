package com.aghourservices.data.emergency

import androidx.annotation.Keep

@Keep
enum class EmergencyCategoryId {
    CRITICAL,
    LOCAL_SERVICES,
    UTILITIES,
    OTHER,
}

enum class EmergencyContactFilter(val label: String) {
    ALL("الكل"),
    IMMEDIATE("طوارئ فورية"),
    LOCAL_SERVICES("طوخ والقليوبية"),
    UTILITIES("المرافق"),
    ROADS("الطرق"),
    HEALTH("الصحة"),
}

enum class EmergencyContactId {
    AMBULANCE,
    POLICE,
    FIRE_DEPARTMENT,
    CRITICAL_CARE,
    TUOKH_HOSPITAL,
    TUOKH_POLICE,
    TUOKH_ELECTRICITY,
    QALYUBIA_OPERATIONS,
    QALYUBIA_WATER,
    ELECTRICITY,
    NATURAL_GAS,
    WATER,
    SEWAGE,
    TRAFFIC_POLICE,
    HIGHWAY_RESCUE,
    CHILD_RESCUE,
    HEALTH_EMERGENCY,
    CONSUMER_PROTECTION,
    GOVERNMENT_COMPLAINTS,
    TELECOM_COMPLAINTS,
}

enum class EmergencyContactIcon {
    AMBULANCE,
    POLICE,
    FIRE,
    HOSPITAL,
    STATION,
    ELECTRICITY,
    GOVERNMENT,
    WATER,
    GAS,
    SEWAGE,
    TRAFFIC,
    HIGHWAY,
    CHILD,
    HEALTH,
    SUPPORT,
    COMPLAINTS,
    TELECOM,
}

data class EmergencyContact(
    val id: EmergencyContactId,
    val name: String,
    val phoneNumber: String?,
    val icon: EmergencyContactIcon,
    val categoryId: EmergencyCategoryId,
    val filterCategories: Set<EmergencyContactFilter> = emptySet(),
    val alternativePhoneNumber: String? = null,
    val homeLabel: String? = null,
)

data class EmergencyContactCategory(
    val id: EmergencyCategoryId,
    val name: String,
    val contacts: List<EmergencyContact>,
)

object EmergencyContactsRepository {
    val filters = EmergencyContactFilter.entries

    val categories = listOf(
        EmergencyContactCategory(
            id = EmergencyCategoryId.CRITICAL,
            name = "الحالات الحرجة والطوارئ",
            contacts = listOf(
                EmergencyContact(
                    id = EmergencyContactId.AMBULANCE,
                    name = "الإسعاف",
                    phoneNumber = "123",
                    icon = EmergencyContactIcon.AMBULANCE,
                    categoryId = EmergencyCategoryId.CRITICAL,
                    filterCategories = setOf(EmergencyContactFilter.IMMEDIATE, EmergencyContactFilter.HEALTH),
                ),
                EmergencyContact(
                    id = EmergencyContactId.POLICE,
                    name = "شرطة النجدة",
                    phoneNumber = "122",
                    icon = EmergencyContactIcon.POLICE,
                    categoryId = EmergencyCategoryId.CRITICAL,
                    filterCategories = setOf(EmergencyContactFilter.IMMEDIATE),
                    homeLabel = "النجدة",
                ),
                EmergencyContact(
                    id = EmergencyContactId.FIRE_DEPARTMENT,
                    name = "المطافئ والحماية المدنية",
                    phoneNumber = "180",
                    icon = EmergencyContactIcon.FIRE,
                    categoryId = EmergencyCategoryId.CRITICAL,
                    filterCategories = setOf(EmergencyContactFilter.IMMEDIATE),
                    homeLabel = "المطافئ",
                ),
                EmergencyContact(
                    id = EmergencyContactId.CRITICAL_CARE,
                    name = "الرعاية الحرجة والعاجلة",
                    phoneNumber = "16474",
                    icon = EmergencyContactIcon.HOSPITAL,
                    categoryId = EmergencyCategoryId.CRITICAL,
                    filterCategories = setOf(EmergencyContactFilter.IMMEDIATE, EmergencyContactFilter.HEALTH),
                ),
                EmergencyContact(
                    id = EmergencyContactId.CHILD_RESCUE,
                    name = "خط نجدة الطفل",
                    phoneNumber = "16000",
                    icon = EmergencyContactIcon.CHILD,
                    categoryId = EmergencyCategoryId.CRITICAL,
                    filterCategories = setOf(EmergencyContactFilter.IMMEDIATE),
                ),
            ),
        ),
        EmergencyContactCategory(
            id = EmergencyCategoryId.LOCAL_SERVICES,
            name = "جهات قريبة منك – طوخ والقليوبية",
            contacts = listOf(
                EmergencyContact(
                    id = EmergencyContactId.TUOKH_HOSPITAL,
                    name = "مستشفى طوخ المركزي",
                    phoneNumber = "0132460004",
                    icon = EmergencyContactIcon.HOSPITAL,
                    categoryId = EmergencyCategoryId.LOCAL_SERVICES,
                    filterCategories = setOf(EmergencyContactFilter.LOCAL_SERVICES, EmergencyContactFilter.HEALTH),
                ),
                EmergencyContact(
                    id = EmergencyContactId.TUOKH_POLICE,
                    name = "مركز شرطة طوخ",
                    phoneNumber = "0132460003",
                    icon = EmergencyContactIcon.STATION,
                    categoryId = EmergencyCategoryId.LOCAL_SERVICES,
                    filterCategories = setOf(EmergencyContactFilter.LOCAL_SERVICES),
                ),
                EmergencyContact(
                    id = EmergencyContactId.TUOKH_ELECTRICITY,
                    name = "إدارة كهرباء طوخ",
                    phoneNumber = "0132465116",
                    icon = EmergencyContactIcon.ELECTRICITY,
                    categoryId = EmergencyCategoryId.LOCAL_SERVICES,
                    filterCategories = setOf(EmergencyContactFilter.LOCAL_SERVICES, EmergencyContactFilter.UTILITIES),
                ),
                EmergencyContact(
                    id = EmergencyContactId.QALYUBIA_OPERATIONS,
                    name = "غرفة عمليات محافظة القليوبية",
                    phoneNumber = "114",
                    icon = EmergencyContactIcon.GOVERNMENT,
                    categoryId = EmergencyCategoryId.LOCAL_SERVICES,
                    filterCategories = setOf(EmergencyContactFilter.IMMEDIATE, EmergencyContactFilter.LOCAL_SERVICES),
                    alternativePhoneNumber = "0133222979",
                ),
                EmergencyContact(
                    id = EmergencyContactId.QALYUBIA_WATER,
                    name = "طوارئ مياه الشرب بالقليوبية",
                    phoneNumber = "01200288880",
                    icon = EmergencyContactIcon.WATER,
                    categoryId = EmergencyCategoryId.LOCAL_SERVICES,
                    filterCategories = setOf(EmergencyContactFilter.LOCAL_SERVICES, EmergencyContactFilter.UTILITIES),
                ),
            ),
        ),
        EmergencyContactCategory(
            id = EmergencyCategoryId.UTILITIES,
            name = "طوارئ المرافق العامة",
            contacts = listOf(
                EmergencyContact(
                    id = EmergencyContactId.ELECTRICITY,
                    name = "طوارئ الكهرباء",
                    phoneNumber = "121",
                    icon = EmergencyContactIcon.ELECTRICITY,
                    categoryId = EmergencyCategoryId.UTILITIES,
                    filterCategories = setOf(EmergencyContactFilter.UTILITIES),
                ),
                EmergencyContact(
                    id = EmergencyContactId.NATURAL_GAS,
                    name = "طوارئ الغاز الطبيعي",
                    phoneNumber = "129",
                    icon = EmergencyContactIcon.GAS,
                    categoryId = EmergencyCategoryId.UTILITIES,
                    filterCategories = setOf(EmergencyContactFilter.UTILITIES),
                ),
                EmergencyContact(
                    id = EmergencyContactId.WATER,
                    name = "مياه الشرب",
                    phoneNumber = "125",
                    icon = EmergencyContactIcon.WATER,
                    categoryId = EmergencyCategoryId.UTILITIES,
                    filterCategories = setOf(EmergencyContactFilter.UTILITIES),
                ),
                EmergencyContact(
                    id = EmergencyContactId.SEWAGE,
                    name = "طوارئ الصرف الصحي",
                    phoneNumber = "175",
                    icon = EmergencyContactIcon.SEWAGE,
                    categoryId = EmergencyCategoryId.UTILITIES,
                    filterCategories = setOf(EmergencyContactFilter.UTILITIES),
                ),
            ),
        ),
        EmergencyContactCategory(
            id = EmergencyCategoryId.OTHER,
            name = "مساعدة وبلاغات أخرى",
            contacts = listOf(
                EmergencyContact(
                    id = EmergencyContactId.TRAFFIC_POLICE,
                    name = "شرطة المرور",
                    phoneNumber = "128",
                    icon = EmergencyContactIcon.TRAFFIC,
                    categoryId = EmergencyCategoryId.OTHER,
                    filterCategories = setOf(EmergencyContactFilter.IMMEDIATE, EmergencyContactFilter.ROADS),
                ),
                EmergencyContact(
                    id = EmergencyContactId.HIGHWAY_RESCUE,
                    name = "نجدة الطرق السريعة",
                    phoneNumber = "01221110000",
                    icon = EmergencyContactIcon.HIGHWAY,
                    categoryId = EmergencyCategoryId.OTHER,
                    filterCategories = setOf(EmergencyContactFilter.IMMEDIATE, EmergencyContactFilter.ROADS),
                ),
                EmergencyContact(
                    id = EmergencyContactId.HEALTH_EMERGENCY,
                    name = "طوارئ الصحة",
                    phoneNumber = "105",
                    icon = EmergencyContactIcon.HEALTH,
                    categoryId = EmergencyCategoryId.OTHER,
                    filterCategories = setOf(EmergencyContactFilter.HEALTH),
                ),
                EmergencyContact(
                    id = EmergencyContactId.CONSUMER_PROTECTION,
                    name = "حماية المستهلك",
                    phoneNumber = "19588",
                    icon = EmergencyContactIcon.SUPPORT,
                    categoryId = EmergencyCategoryId.OTHER,
                ),
                EmergencyContact(
                    id = EmergencyContactId.GOVERNMENT_COMPLAINTS,
                    name = "منظومة الشكاوى الحكومية",
                    phoneNumber = "16528",
                    icon = EmergencyContactIcon.COMPLAINTS,
                    categoryId = EmergencyCategoryId.OTHER,
                ),
                EmergencyContact(
                    id = EmergencyContactId.TELECOM_COMPLAINTS,
                    name = "شكاوى الاتصالات",
                    phoneNumber = "155",
                    icon = EmergencyContactIcon.TELECOM,
                    categoryId = EmergencyCategoryId.OTHER,
                ),
            ),
        ),
    )

    private val allContacts = categories.flatMap(EmergencyContactCategory::contacts)
    private val contactsById = allContacts.associateBy(EmergencyContact::id)

    val homeShortcuts = listOf(
        contactsById.getValue(EmergencyContactId.AMBULANCE),
        contactsById.getValue(EmergencyContactId.POLICE),
        contactsById.getValue(EmergencyContactId.FIRE_DEPARTMENT),
    )

    fun category(id: EmergencyCategoryId): EmergencyContactCategory =
        categories.first { it.id == id }

    fun contactsFor(filter: EmergencyContactFilter): List<EmergencyContact> =
        if (filter == EmergencyContactFilter.ALL) allContacts
        else allContacts.filter { filter in it.filterCategories }

    fun categoriesFor(filter: EmergencyContactFilter): List<EmergencyContactCategory> =
        categories.mapNotNull { category ->
            val matchingContacts = category.contacts.filter { filter == EmergencyContactFilter.ALL || filter in it.filterCategories }
            matchingContacts.takeIf { it.isNotEmpty() }?.let { category.copy(contacts = it) }
        }
}
