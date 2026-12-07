package com.aghourservices.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color

/**
 * Soft colour pairs that tell things apart at a glance: category tiles, the add sheet's options,
 * the home quick actions. [fg] is the icon and text colour on [bg], checked for contrast in both
 * themes. They carry no meaning of their own, unlike the tokens in [AghourColors].
 */
@Immutable
data class Accent(val fg: Color, val bg: Color, val line: Color)

enum class AccentTone { Green, Blue, Orange, Purple, Pink, Red, Sand, Olive }

private val DarkAccents = mapOf(
    AccentTone.Green to Accent(Color(0xFF7BE9B8), Color(0xFF10261D), Color(0xFF1F4D38)),
    AccentTone.Blue to Accent(Color(0xFF8AB4FF), Color(0xFF162436), Color(0xFF27405F)),
    AccentTone.Orange to Accent(Color(0xFFFFB86B), Color(0xFF2E2412), Color(0xFF5A4320)),
    AccentTone.Purple to Accent(Color(0xFFC7A8FF), Color(0xFF2A2338), Color(0xFF463A5E)),
    AccentTone.Pink to Accent(Color(0xFFF0A6D8), Color(0xFF2E1F2C), Color(0xFF55364F)),
    AccentTone.Red to Accent(Color(0xFFFF9A8F), Color(0xFF2A1414), Color(0xFF5C2A26)),
    AccentTone.Sand to Accent(Color(0xFFF2B77A), Color(0xFF33281C), Color(0xFF5E4A30)),
    AccentTone.Olive to Accent(Color(0xFFD9E27A), Color(0xFF2C2E1B), Color(0xFF4D5130)),
)

private val LightAccents = mapOf(
    AccentTone.Green to Accent(Color(0xFF0B573E), Color(0xFFE3F3EC), Color(0xFFB9DFCD)),
    AccentTone.Blue to Accent(Color(0xFF1D4F9E), Color(0xFFE6EEFB), Color(0xFFBFD2F2)),
    AccentTone.Orange to Accent(Color(0xFF8A4B00), Color(0xFFFDF0E1), Color(0xFFF2D3AE)),
    AccentTone.Purple to Accent(Color(0xFF5E36A6), Color(0xFFF0EAFB), Color(0xFFD7C8F2)),
    AccentTone.Pink to Accent(Color(0xFF94285F), Color(0xFFFBE8F2), Color(0xFFF0C4DB)),
    AccentTone.Red to Accent(Color(0xFFA33A2B), Color(0xFFFBE9E6), Color(0xFFF2C6BE)),
    AccentTone.Sand to Accent(Color(0xFF7A4E17), Color(0xFFF7EEE2), Color(0xFFE6D2B5)),
    AccentTone.Olive to Accent(Color(0xFF545F0E), Color(0xFFF2F4DC), Color(0xFFDCE0AE)),
)

@Composable
@ReadOnlyComposable
fun accent(tone: AccentTone): Accent = (if (Aghour.colors.isDark) DarkAccents else LightAccents).getValue(tone)

/** The tone of a category, from its `icon` key (the seeded categories); others share the green. */
fun categoryTone(iconKey: String?): AccentTone = when (iconKey) {
    "doctor" -> AccentTone.Red
    "pharmacy", "mosque" -> AccentTone.Green
    "restaurant", "bakery" -> AccentTone.Orange
    "shop" -> AccentTone.Purple
    "craft" -> AccentTone.Sand
    "sports" -> AccentTone.Pink
    "services", "school" -> AccentTone.Blue
    "transport" -> AccentTone.Olive
    else -> AccentTone.Green
}
