package com.aghourservices.data.emergency

import com.aghourservices.data.remote.EmergencyDirectoryDto

/**
 * The icons the app draws for emergency numbers, by the server's key (EmergencyNumber::ICONS).
 * A key this version does not know falls back to [PHONE], so the dashboard can add icons later.
 */
enum class EmergencyContactIcon {
    PHONE,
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
    ;

    companion object {
        fun fromKey(key: String?): EmergencyContactIcon =
            entries.firstOrNull { it.name.equals(key, ignoreCase = true) } ?: PHONE
    }
}

/** One number in the directory. [filterKeys] are the server's tag keys; [homeLabel] the Home shortcut's text. */
data class EmergencyContact(
    val id: String,
    val name: String,
    val phoneNumber: String,
    val icon: EmergencyContactIcon,
    val categoryKey: String,
    val filterKeys: Set<String> = emptySet(),
    val alternativePhoneNumber: String? = null,
    val showOnHome: Boolean = false,
    val homeLabel: String = name,
) {
    val isCritical: Boolean get() = categoryKey == EmergencyDirectory.CRITICAL
}

data class EmergencyContactCategory(
    val key: String,
    val name: String,
    val contacts: List<EmergencyContact>,
) {
    val isCritical: Boolean get() = key == EmergencyDirectory.CRITICAL
}

/** A filter chip: the server's tag key and its Arabic name. "All" is the screen's own chip. */
data class EmergencyFilter(val key: String, val label: String)

/** The whole directory: sections in display order and the filter chips that match something. */
data class EmergencyDirectory(
    val categories: List<EmergencyContactCategory>,
    val filters: List<EmergencyFilter>,
) {
    private val allContacts: List<EmergencyContact> get() = categories.flatMap { it.contacts }

    /** The numbers marked for Home, in directory order. */
    val homeShortcuts: List<EmergencyContact> get() = allContacts.filter { it.showOnHome }

    /**
     * The sections with only the numbers that carry [filterKey] (null = every number) and match
     * [query]: part of the name, Arabic spelling differences ignored, or part of either number, in
     * Western or Arabic digits. Numbers whose id is in [exclude] are left out (shown elsewhere on the
     * screen). Empty sections dropped.
     */
    fun categoriesFor(filterKey: String?, query: String = "", exclude: Set<String> = emptySet()): List<EmergencyContactCategory> {
        val text = foldArabic(query)
        val digits = text.filter { it.isDigit() }
        return categories.mapNotNull { category ->
            category.contacts
                .filter { it.id !in exclude && (filterKey == null || filterKey in it.filterKeys) }
                .filter { text.isEmpty() || it.matches(text, digits) }
                .takeIf { it.isNotEmpty() }
                ?.let { category.copy(contacts = it) }
        }
    }

    private fun EmergencyContact.matches(text: String, digits: String): Boolean =
        foldArabic(name).contains(text) ||
            (digits.isNotEmpty() && listOfNotNull(phoneNumber, alternativePhoneNumber).any { it.filter(Char::isDigit).contains(digits) })

    val isEmpty: Boolean get() = categories.isEmpty()

    companion object {
        /** The server's key for the first section, drawn in the error colour. */
        const val CRITICAL = "critical"
    }
}

/**
 * The server's answer as the screens use it: numbers without a number and sections left empty are
 * dropped, unknown icons become [EmergencyContactIcon.PHONE], a blank Home label becomes the name.
 */
fun EmergencyDirectoryDto.toDirectory(): EmergencyDirectory = EmergencyDirectory(
    categories = categories.mapNotNull { category ->
        val contacts = category.numbers.filter { it.number.isNotBlank() }.map { number ->
            EmergencyContact(
                id = number.id.toString(),
                name = number.name,
                phoneNumber = number.number,
                icon = EmergencyContactIcon.fromKey(number.icon),
                categoryKey = category.key,
                filterKeys = number.tags.toSet(),
                alternativePhoneNumber = number.alternativeNumber?.takeIf { it.isNotBlank() },
                showOnHome = number.showOnHome,
                homeLabel = number.homeLabel?.takeIf { it.isNotBlank() } ?: number.name,
            )
        }
        contacts.takeIf { it.isNotEmpty() }?.let { EmergencyContactCategory(category.key, category.name, it) }
    },
    filters = filters.map { EmergencyFilter(it.key, it.name) },
)

/**
 * Search text without the spelling differences people type: alef forms, taa marbuta / haa, alef
 * maqsura / yaa, diacritics and tatweel; Arabic-Indic digits as Western digits; trimmed, single spaces.
 */
internal fun foldArabic(value: String): String = buildString {
    value.trim().lowercase().forEach { ch ->
        when (ch) {
            'أ', 'إ', 'آ', 'ٱ' -> append('ا')
            'ة' -> append('ه')
            'ى' -> append('ي')
            in '٠'..'٩' -> append('0' + (ch - '٠'))
            in '۰'..'۹' -> append('0' + (ch - '۰'))
            'ـ', in '\u064B'..'\u0652' -> Unit
            else -> append(ch)
        }
    }
}.replace(Regex("\\s+"), " ")
