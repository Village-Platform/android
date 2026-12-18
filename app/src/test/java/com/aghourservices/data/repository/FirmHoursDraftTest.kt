package com.aghourservices.data.repository

import com.aghourservices.data.remote.FirmHourDto
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FirmHoursDraftTest {

    private fun body(draft: FirmHoursDraft) = buildJsonObject { draft.writeTo(this) }

    @Test
    fun aFirmThatNeverHadHoursSendsNothing() {
        assertTrue(body(FirmHoursDraft()).isEmpty())
    }

    @Test
    fun switchingHoursOffClearsThemOnTheServer() {
        val out = body(FirmHoursDraft(enabled = false, hadHours = true))
        assertEquals(JsonArray(emptyList()), out["hours"])
        assertEquals("false", out["is_24h"]!!.jsonPrimitive.content)
        assertEquals(JsonNull, out["hours_note"])
    }

    @Test
    fun everyOpenPeriodIsARowAndClosedDaysAreMarked() {
        val draft = FirmHoursDraft(enabled = true)
            .updateDay(6) { copy(closed = true) }
            .updateDay(0) { copy(ranges = listOf(TimeRange(9 * 60, 13 * 60), TimeRange(17 * 60, 0))) }
        val rows = body(draft)["hours"] as JsonArray
        assertEquals(8, rows.size) // Saturday twice, Friday closed, the rest once
        val saturday = rows.map { it.jsonObject }.filter { it["day_of_week"]!!.jsonPrimitive.content == "0" }
        assertEquals(listOf("09:00", "17:00"), saturday.map { it["opens_at"]!!.jsonPrimitive.content })
        assertEquals("00:00", saturday[1]["closes_at"]!!.jsonPrimitive.content)
        val friday = rows.map { it.jsonObject }.single { it["day_of_week"]!!.jsonPrimitive.content == "6" }
        assertEquals("true", friday["is_closed"]!!.jsonPrimitive.content)
    }

    @Test
    fun aroundTheClockSendsNoRows() {
        val out = body(FirmHoursDraft(enabled = true, is24h = true, note = "  "))
        assertEquals("true", out["is_24h"]!!.jsonPrimitive.content)
        assertFalse(out.containsKey("hours"))
        assertEquals(JsonNull, out["hours_note"])
    }

    @Test
    fun serverRowsBecomeAWeekWithMissingDaysClosed() {
        val week = FirmHoursDraft.weekFrom(
            listOf(
                FirmHourDto(1, opensAt = "17:00", closesAt = "22:00"),
                FirmHourDto(1, opensAt = "09:00", closesAt = "13:00"),
                FirmHourDto(2, isClosed = true),
            ),
        )
        assertEquals(7, week.size)
        assertEquals(listOf(TimeRange(540, 780), TimeRange(1020, 1320)), week[1].ranges)
        assertTrue(week[2].closed)
        assertTrue(week[0].closed) // no row at all
    }

    @Test
    fun copyingSaturdayAppliesItsPeriodsToEveryDay() {
        val draft = FirmHoursDraft(enabled = true).updateDay(0) { copy(ranges = listOf(TimeRange(600, 1380))) }.copyToAll(0)
        assertTrue(draft.days.all { it.ranges == listOf(TimeRange(600, 1380)) && !it.closed })
    }

    @Test
    fun timesRoundTrip() {
        assertEquals(0, FirmHoursDraft.minuteOf("24:00"))
        assertEquals(930, FirmHoursDraft.minuteOf("15:30"))
        assertEquals(null, FirmHoursDraft.minuteOf("nope"))
        assertEquals("15:30", FirmHoursDraft.hhmm(930))
    }
}
