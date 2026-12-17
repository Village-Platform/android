package com.aghourservices.ui.components

import java.math.BigDecimal
import java.math.RoundingMode

/** Default centre for maps with no location yet: أجهور الكبرى, Qalyubia, Egypt. */
const val AGHOUR_DEFAULT_LAT = 30.3601
const val AGHOUR_DEFAULT_LNG = 31.2173

/** Six decimals is about 11 cm: finer than a phone's GPS, and what the server keeps. */
private const val COORDINATE_SCALE = 6

/*
 * BigDecimal.valueOf goes through Double.toString (the shortest decimal for the double), so 0.5-ulp
 * ties round the way a person reading the number expects, and the phone's locale (Arabic digits,
 * comma decimal separator) never leaks into a value sent to the server or put in a URI.
 */
private fun rounded(value: Double): BigDecimal = BigDecimal.valueOf(value).setScale(COORDINATE_SCALE, RoundingMode.HALF_UP)

/** "30.360100": a fixed six-decimal form for the form fields and the API. */
fun formatCoordinate(value: Double): String = rounded(value).toPlainString()

/** "30.3601": the shortest form, for links and map URIs. Never scientific notation. */
fun compactCoordinate(value: Double): String = rounded(value).stripTrailingZeros().toPlainString()

/** Reads coordinates out of pasted text: "30.36, 31.21", a Google Maps link, or a geo: URI. */
object LocationUtils {
    private val COORD_REGEX = Regex("""(-?\d{1,2}\.\d+)\s*[,;\s]\s*(-?\d{1,3}\.\d+)""")

    fun parseCoordinates(input: String): Pair<Double, Double>? {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return null

        val match = COORD_REGEX.find(trimmed) ?: return null
        val lat = match.groupValues[1].toDoubleOrNull() ?: return null
        val lng = match.groupValues[2].toDoubleOrNull() ?: return null

        return if (lat in -90.0..90.0 && lng in -180.0..180.0) lat to lng else null
    }
}
