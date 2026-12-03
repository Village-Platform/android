package com.aghourservices.ui.theme

import android.app.Activity
import android.graphics.drawable.ColorDrawable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.aghourservices.data.settings.ThemeMode

// Fixed brand colours: used where the colour must not follow the theme
// (welcome artwork, text and buttons drawn over photos). A button over a photo uses
// LightPalette.primary / onPrimary, so it reads the same in both themes.
val Forest = Color(0xFF0B3727)
val LogoGold = Color(0xFFC48A34)
val Cream = Color(0xFFF4ECD9)

/**
 * Design tokens, shared with the admin dashboard and the PWA (light / dark). Screens use these
 * names, never raw colours, so both themes stay correct. Each colour means one thing:
 *
 * - Neutrals: page = screen background, surface = cards, surface2 = fields/chips/tiles,
 *   ink = text, muted = secondary text, line = borders.
 * - Green = action and selection: primary fills buttons, the selected chip/tab/segment, switches,
 *   radios, spinners, focus rings and FABs, with onPrimary for text/icons on it; brand is green
 *   text or an icon on a surface (links, the active tab label, tinted icons).
 * - Gold = "waiting for you", used sparingly: unread counts and dots, pending review, a scheduled
 *   or expiring subscription. gold fills, onGold is text on it, goldInk is gold text on a surface
 *   or on highlight, highlight is the soft gold wash.
 * - ok = success (approved, active, saved). bad = errors and destructive actions only; a pending
 *   count is never red.
 *
 * Text pairs with checked contrast: ink/muted on page, surface, surface2; onPrimary on primary;
 * onGold on gold; goldInk on surface and highlight; brand on surface. Do not pair others for text.
 */
@Immutable
data class AghourColors(
    val page: Color,
    val surface: Color,
    val surface2: Color,
    val ink: Color,
    val muted: Color,
    val line: Color,
    val primary: Color,
    val onPrimary: Color,
    val brand: Color,
    val gold: Color,
    val goldInk: Color,
    val onGold: Color,
    val highlight: Color,
    val ok: Color,
    val bad: Color,
    val isDark: Boolean,
)

val LightPalette = AghourColors(
    page = Color(0xFFF6F7F5),
    surface = Color(0xFFFFFFFF),
    surface2 = Color(0xFFF0F2EF),
    ink = Color(0xFF161B18),
    muted = Color(0xFF5A625D),
    line = Color(0xFFE0E4E0),
    primary = Color(0xFF0E6648),
    onPrimary = Color(0xFFFFFFFF),
    brand = Color(0xFF0B573E),
    gold = Color(0xFFC48A34),
    goldInk = Color(0xFF855814),
    onGold = Color(0xD9000000),
    highlight = Color(0xFFFAF3E4),
    ok = Color(0xFF1F7A4D),
    bad = Color(0xFFB3402F),
    isDark = false,
)

/** GitHub Dark (Primer dark default): its canvas greys, borders and text, with its green, yellow and red for the roles. */
val DarkPalette = AghourColors(
    page = Color(0xFF0D1117),
    surface = Color(0xFF161B22),
    surface2 = Color(0xFF21262D),
    ink = Color(0xFFE6EDF3),
    muted = Color(0xFF9198A1),
    line = Color(0xFF30363D),
    primary = Color(0xFF238636),
    onPrimary = Color(0xFFFFFFFF),
    brand = Color(0xFF3FB950),
    gold = Color(0xFFD29922),
    goldInk = Color(0xFFE3B341),
    onGold = Color(0xD9000000),
    highlight = Color(0xFF2E2A1E),
    ok = Color(0xFF3FB950),
    bad = Color(0xFFF85149),
    isDark = true,
)

private val LocalAghourColors = staticCompositionLocalOf { LightPalette }

/** Read the current tokens: `Aghour.colors.ink`. */
object Aghour {
    val colors: AghourColors
        @Composable @ReadOnlyComposable get() = LocalAghourColors.current
}

/** Material components (dialogs, radio buttons, pull-to-refresh…) take their colours from the same tokens. */
private fun AghourColors.toMaterial() = if (isDark) {
    darkColorScheme(
        primary = primary, onPrimary = onPrimary, secondary = primary, onSecondary = onPrimary,
        tertiary = gold, onTertiary = onGold,
        background = page, onBackground = ink, surface = surface, onSurface = ink,
        surfaceVariant = surface2, onSurfaceVariant = muted,
        surfaceContainerLowest = page, surfaceContainerLow = surface, surfaceContainer = surface,
        surfaceContainerHigh = surface2, surfaceContainerHighest = surface2,
        outline = line, outlineVariant = line, error = bad,
    )
} else {
    lightColorScheme(
        primary = primary, onPrimary = onPrimary, secondary = primary, onSecondary = onPrimary,
        tertiary = gold, onTertiary = onGold,
        background = page, onBackground = ink, surface = surface, onSurface = ink,
        surfaceVariant = surface2, onSurfaceVariant = muted,
        surfaceContainerLowest = page, surfaceContainerLow = surface, surfaceContainer = surface,
        surfaceContainerHigh = surface, surfaceContainerHighest = surface2,
        outline = line, outlineVariant = line, error = bad,
    )
}

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

/**
 * Arabic-first app: the layout is always right-to-left, whatever the phone language is.
 * [mode] is the user's choice from Settings; System follows Android's dark mode.
 */
@Composable
fun AghourTheme(mode: ThemeMode = ThemeMode.System, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.Light -> false
        ThemeMode.Dark -> true
        ThemeMode.System -> isSystemInDarkTheme()
    }
    val colors = if (dark) DarkPalette else LightPalette

    // Window background (seen during transitions) and navigation-bar icons follow the theme.
    // Status-bar icons are set per screen by StatusBarIcons.
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            window.setBackgroundDrawable(ColorDrawable(colors.page.toArgb()))
            WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !dark
        }
    }

    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl,
        LocalAghourColors provides colors,
        // Text without an explicit colour must not fall back to black on the dark page.
        LocalContentColor provides colors.ink,
    ) {
        MaterialTheme(colorScheme = colors.toMaterial(), typography = AppTypography, shapes = AppShapes, content = content)
    }
}
