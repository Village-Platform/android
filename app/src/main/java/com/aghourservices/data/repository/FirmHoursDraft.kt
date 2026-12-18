package com.aghourservices.data.repository

import com.aghourservices.data.remote.FirmDto
import com.aghourservices.data.remote.FirmHourDto
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.util.Locale

/**
 * One opening period, minutes after midnight (0..1439). A closing time not after the opening one
 * runs past midnight (18:00–02:00); equal times mean the whole day. Same rules as the server's FirmHour.
 */
data class TimeRange(val opens: Int, val closes: Int)

/** A day of the week, Saturday first (0 Saturday … 6 Friday, as the server counts). */
data class DayHours(val day: Int, val closed: Boolean, val ranges: List<TimeRange>)

/**
 * The owner's weekly opening hours, as edited in the firm form. The server works out
 * open / closed from them (Firms::OpeningHours) and sends `is_open_now` and `status_text` back.
 *
 * [enabled] false = the firm publishes no hours. [hadHours] remembers whether the loaded firm had
 * any, so switching them off clears them on the server, and a form that never had hours sends nothing.
 */
data class FirmHoursDraft(
    val enabled: Boolean = false,
    val is24h: Boolean = false,
    val note: String = "",
    val days: List<DayHours> = defaultWeek(),
    val hadHours: Boolean = false,
) {
    fun updateDay(day: Int, transform: DayHours.() -> DayHours) =
        copy(days = days.map { if (it.day == day) it.transform() else it })

    /** Copies [day]'s periods (and closed flag) to every day: «نفس المواعيد كل يوم». */
    fun copyToAll(day: Int): FirmHoursDraft {
        val source = days.first { it.day == day }
        return copy(days = days.map { it.copy(closed = source.closed, ranges = source.ranges) })
    }

    /**
     * The hour keys of the firm request (Firms::HoursInput), or nothing when there is nothing to
     * change. Every open day goes as one row per period; a closed day as `is_closed`.
     */
    fun writeTo(body: JsonObjectBuilder) {
        if (!enabled) {
            if (!hadHours) return
            body.put("is_24h", false)
            body.put("hours_note", null as String?)
            body.put("hours", buildJsonArray {})
            return
        }
        body.put("is_24h", is24h)
        body.put("hours_note", note.trim().ifEmpty { null })
        if (is24h) return
        body.put(
            "hours",
            buildJsonArray {
                days.forEach { d ->
                    if (d.closed || d.ranges.isEmpty()) {
                        add(buildJsonObject { put("day_of_week", d.day); put("is_closed", true) })
                    } else {
                        d.ranges.forEach { r ->
                            add(
                                buildJsonObject {
                                    put("day_of_week", d.day)
                                    put("opens_at", JsonPrimitive(hhmm(r.opens)))
                                    put("closes_at", JsonPrimitive(hhmm(r.closes)))
                                },
                            )
                        }
                    }
                }
            },
        )
    }

    companion object {
        /** 9 AM – 9 PM every day: a sensible start that the owner adjusts. */
        val DefaultRange = TimeRange(9 * 60, 21 * 60)

        /** A day holds at most this many periods (a clinic open 9–1 and 5–10). */
        const val MAX_RANGES = 2

        fun defaultWeek(): List<DayHours> = (0..6).map { DayHours(it, closed = false, ranges = listOf(DefaultRange)) }

        /** The form's starting point from a loaded firm. */
        fun from(firm: FirmDto): FirmHoursDraft {
            val has = firm.is24h || firm.hours.isNotEmpty()
            if (!has) return FirmHoursDraft(note = firm.hoursNote.orEmpty())
            return FirmHoursDraft(
                enabled = true,
                is24h = firm.is24h,
                note = firm.hoursNote.orEmpty(),
                days = if (firm.hours.isEmpty()) defaultWeek() else weekFrom(firm.hours),
                hadHours = true,
            )
        }

        /** Server rows to seven days. A day the server has no row for is closed. */
        fun weekFrom(rows: List<FirmHourDto>): List<DayHours> = (0..6).map { day ->
            val ofDay = rows.filter { it.dayOfWeek == day }
            val ranges = ofDay.filter { !it.isClosed }.mapNotNull { row ->
                val opens = minuteOf(row.opensAt) ?: return@mapNotNull null
                val closes = minuteOf(row.closesAt) ?: return@mapNotNull null
                TimeRange(opens, closes)
            }.sortedBy { it.opens }
            DayHours(day, closed = ranges.isEmpty(), ranges = ranges)
        }

        /** "15:30" -> 930; null when it isn't a time. */
        fun minuteOf(text: String?): Int? {
            val parts = text?.trim()?.split(":")?.takeIf { it.size == 2 } ?: return null
            val h = parts[0].toIntOrNull() ?: return null
            val m = parts[1].toIntOrNull() ?: return null
            if (h !in 0..24 || m !in 0..59) return null
            return (h % 24) * 60 + m
        }

        /** 930 -> "15:30", the request's 24-hour format. */
        fun hhmm(minute: Int): String = String.format(Locale.US, "%02d:%02d", (minute / 60) % 24, minute % 60)
    }
}
