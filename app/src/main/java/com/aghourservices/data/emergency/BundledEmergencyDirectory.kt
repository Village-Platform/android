package com.aghourservices.data.emergency

/**
 * The directory as the app shipped it before the server had one (#71): shown on a first launch
 * without internet, until the first answer from GET emergency_numbers is saved on the device.
 * Keep it close to the server's seed list (backend db/seeds/emergency_numbers.yml).
 */
object BundledEmergencyDirectory {
    private const val CRITICAL = EmergencyDirectory.CRITICAL

    val directory = EmergencyDirectory(
        categories = listOf(
            EmergencyContactCategory(
                key = "critical",
                name = "الحالات الحرجة والطوارئ",
                contacts = listOf(
                    EmergencyContact(
                        id = "ambulance",
                        name = "الإسعاف",
                        phoneNumber = "123",
                        icon = EmergencyContactIcon.AMBULANCE,
                        categoryKey = CRITICAL,
                        filterKeys = setOf("immediate", "health"),
                        showOnHome = true,
                        homeLabel = "الإسعاف",
                    ),
                    EmergencyContact(
                        id = "police",
                        name = "شرطة النجدة",
                        phoneNumber = "122",
                        icon = EmergencyContactIcon.POLICE,
                        categoryKey = CRITICAL,
                        filterKeys = setOf("immediate"),
                        showOnHome = true,
                        homeLabel = "النجدة",
                    ),
                    EmergencyContact(
                        id = "fire_department",
                        name = "المطافئ والحماية المدنية",
                        phoneNumber = "180",
                        icon = EmergencyContactIcon.FIRE,
                        categoryKey = CRITICAL,
                        filterKeys = setOf("immediate"),
                        showOnHome = true,
                        homeLabel = "المطافئ",
                    ),
                    EmergencyContact(
                        id = "critical_care",
                        name = "الرعاية الحرجة والعاجلة",
                        phoneNumber = "16474",
                        icon = EmergencyContactIcon.HOSPITAL,
                        categoryKey = CRITICAL,
                        filterKeys = setOf("immediate", "health"),
                    ),
                    EmergencyContact(
                        id = "child_rescue",
                        name = "خط نجدة الطفل",
                        phoneNumber = "16000",
                        icon = EmergencyContactIcon.CHILD,
                        categoryKey = CRITICAL,
                        filterKeys = setOf("immediate"),
                    ),
                ),
            ),
            EmergencyContactCategory(
                key = "local_services",
                name = "جهات قريبة منك – طوخ والقليوبية",
                contacts = listOf(
                    EmergencyContact(
                        id = "tuokh_hospital",
                        name = "مستشفى طوخ المركزي",
                        phoneNumber = "0132460004",
                        icon = EmergencyContactIcon.HOSPITAL,
                        categoryKey = "local_services",
                        filterKeys = setOf("local_services", "health"),
                    ),
                    EmergencyContact(
                        id = "tuokh_police",
                        name = "مركز شرطة طوخ",
                        phoneNumber = "0132460003",
                        icon = EmergencyContactIcon.STATION,
                        categoryKey = "local_services",
                        filterKeys = setOf("local_services"),
                    ),
                    EmergencyContact(
                        id = "tuokh_electricity",
                        name = "إدارة كهرباء طوخ",
                        phoneNumber = "0132465116",
                        icon = EmergencyContactIcon.ELECTRICITY,
                        categoryKey = "local_services",
                        filterKeys = setOf("local_services", "utilities"),
                    ),
                    EmergencyContact(
                        id = "qalyubia_operations",
                        name = "غرفة عمليات محافظة القليوبية",
                        phoneNumber = "114",
                        icon = EmergencyContactIcon.GOVERNMENT,
                        categoryKey = "local_services",
                        filterKeys = setOf("immediate", "local_services"),
                        alternativePhoneNumber = "0133222979",
                    ),
                    EmergencyContact(
                        id = "qalyubia_water",
                        name = "طوارئ مياه الشرب بالقليوبية",
                        phoneNumber = "01200288880",
                        icon = EmergencyContactIcon.WATER,
                        categoryKey = "local_services",
                        filterKeys = setOf("local_services", "utilities"),
                    ),
                ),
            ),
            EmergencyContactCategory(
                key = "utilities",
                name = "طوارئ المرافق العامة",
                contacts = listOf(
                    EmergencyContact(
                        id = "electricity",
                        name = "طوارئ الكهرباء",
                        phoneNumber = "121",
                        icon = EmergencyContactIcon.ELECTRICITY,
                        categoryKey = "utilities",
                        filterKeys = setOf("utilities"),
                    ),
                    EmergencyContact(
                        id = "natural_gas",
                        name = "طوارئ الغاز الطبيعي",
                        phoneNumber = "129",
                        icon = EmergencyContactIcon.GAS,
                        categoryKey = "utilities",
                        filterKeys = setOf("utilities"),
                    ),
                    EmergencyContact(
                        id = "water",
                        name = "مياه الشرب",
                        phoneNumber = "125",
                        icon = EmergencyContactIcon.WATER,
                        categoryKey = "utilities",
                        filterKeys = setOf("utilities"),
                    ),
                    EmergencyContact(
                        id = "sewage",
                        name = "طوارئ الصرف الصحي",
                        phoneNumber = "175",
                        icon = EmergencyContactIcon.SEWAGE,
                        categoryKey = "utilities",
                        filterKeys = setOf("utilities"),
                    ),
                ),
            ),
            EmergencyContactCategory(
                key = "other",
                name = "مساعدة وبلاغات أخرى",
                contacts = listOf(
                    EmergencyContact(
                        id = "traffic_police",
                        name = "شرطة المرور",
                        phoneNumber = "128",
                        icon = EmergencyContactIcon.TRAFFIC,
                        categoryKey = "other",
                        filterKeys = setOf("immediate", "roads"),
                    ),
                    EmergencyContact(
                        id = "highway_rescue",
                        name = "نجدة الطرق السريعة",
                        phoneNumber = "01221110000",
                        icon = EmergencyContactIcon.HIGHWAY,
                        categoryKey = "other",
                        filterKeys = setOf("immediate", "roads"),
                    ),
                    EmergencyContact(
                        id = "health_emergency",
                        name = "طوارئ الصحة",
                        phoneNumber = "105",
                        icon = EmergencyContactIcon.HEALTH,
                        categoryKey = "other",
                        filterKeys = setOf("health"),
                    ),
                    EmergencyContact(
                        id = "consumer_protection",
                        name = "حماية المستهلك",
                        phoneNumber = "19588",
                        icon = EmergencyContactIcon.SUPPORT,
                        categoryKey = "other",
                    ),
                    EmergencyContact(
                        id = "government_complaints",
                        name = "منظومة الشكاوى الحكومية",
                        phoneNumber = "16528",
                        icon = EmergencyContactIcon.COMPLAINTS,
                        categoryKey = "other",
                    ),
                    EmergencyContact(
                        id = "telecom_complaints",
                        name = "شكاوى الاتصالات",
                        phoneNumber = "155",
                        icon = EmergencyContactIcon.TELECOM,
                        categoryKey = "other",
                    ),
                ),
            ),
        ),
        filters = listOf(
            EmergencyFilter("immediate", "طوارئ فورية"),
            EmergencyFilter("local_services", "طوخ والقليوبية"),
            EmergencyFilter("utilities", "المرافق"),
            EmergencyFilter("roads", "الطرق"),
            EmergencyFilter("health", "الصحة"),
        ),
    )
}
