package com.aghourservices.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color

/**
 * A soft tile colour pair: [fg] is the icon and text colour on [bg], [line] its border.
 *
 * The design system (docs/design/design-system.md) gives colour a meaning: green = action, gold =
 * waiting for you, red = errors only. So every tone is the brand tint (`primary` at 12 % behind a
 * `brand` icon), the "icon tile" of the spec. [AccentTone] is kept so call sites can name what
 * they are without each picking a colour; a new tone must still resolve to a token here.
 */
@Immutable
data class Accent(val fg: Color, val bg: Color, val line: Color)

enum class AccentTone { Green, Blue, Orange, Purple, Pink, Red, Sand, Olive }

@Composable
@ReadOnlyComposable
@Suppress("UNUSED_PARAMETER")
fun accent(tone: AccentTone): Accent {
    val c = Aghour.colors
    return Accent(fg = c.brand, bg = c.primary.copy(alpha = 0.12f), line = c.primary.copy(alpha = 0.25f))
}
