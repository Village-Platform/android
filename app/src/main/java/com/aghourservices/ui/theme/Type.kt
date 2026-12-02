package com.aghourservices.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.aghourservices.R

/**
 * Noto Sans Arabic (SIL Open Font License, see licenses/NotoSansArabic-OFL.txt), the same face as
 * the admin dashboard. One static file per weight (noto_sans_arabic_regular … _black), cut from the
 * variable font: Android does not reliably apply a variable font's weight axis to resource fonts,
 * so a single variable file would render every weight as Regular. The font has no Latin letters;
 * those fall back to the system font.
 */
val NotoSansArabic = FontFamily(
    Font(R.font.noto_sans_arabic_regular, FontWeight.Normal),
    Font(R.font.noto_sans_arabic_medium, FontWeight.Medium),
    Font(R.font.noto_sans_arabic_semibold, FontWeight.SemiBold),
    Font(R.font.noto_sans_arabic_bold, FontWeight.Bold),
    Font(R.font.noto_sans_arabic_extrabold, FontWeight.ExtraBold),
    Font(R.font.noto_sans_arabic_black, FontWeight.Black),
)

/**
 * Tajawal (SIL Open Font License, see licenses/Tajawal-OFL.txt) — a rounder display face used for
 * the welcome screen call-to-action, to stand apart from the Noto Sans Arabic body text.
 */
val Tajawal = FontFamily(
    Font(R.font.tajawal_bold, FontWeight.Bold),
    Font(R.font.tajawal_extrabold, FontWeight.ExtraBold),
)

private val base = Typography()
private fun TextStyle.noto(weight: FontWeight? = null) =
    copy(fontFamily = NotoSansArabic, fontWeight = weight ?: fontWeight)

/** Titles and headlines are always bold: firm, category, plan and news titles use them. */
val AppTypography = Typography(
    displayLarge = base.displayLarge.noto(FontWeight.Bold),
    displayMedium = base.displayMedium.noto(FontWeight.Bold),
    displaySmall = base.displaySmall.noto(FontWeight.Bold),
    headlineLarge = base.headlineLarge.noto(FontWeight.Bold),
    headlineMedium = base.headlineMedium.noto(FontWeight.Bold),
    headlineSmall = base.headlineSmall.noto(FontWeight.Bold),
    titleLarge = base.titleLarge.noto(FontWeight.Bold),
    titleMedium = base.titleMedium.noto(FontWeight.Bold),
    titleSmall = base.titleSmall.noto(FontWeight.Bold),
    bodyLarge = base.bodyLarge.noto().copy(lineHeight = 28.sp),
    bodyMedium = base.bodyMedium.noto().copy(lineHeight = 22.sp),
    bodySmall = base.bodySmall.noto(),
    labelLarge = base.labelLarge.noto(FontWeight.Bold),
    labelMedium = base.labelMedium.noto(FontWeight.SemiBold),
    labelSmall = base.labelSmall.noto(FontWeight.Medium),
)
