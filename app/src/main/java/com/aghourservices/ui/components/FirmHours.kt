package com.aghourservices.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aghourservices.R
import com.aghourservices.data.repository.DayHours
import com.aghourservices.data.repository.FirmHoursDraft
import com.aghourservices.data.repository.TimeRange
import com.aghourservices.ui.theme.Aghour
import java.time.ZoneId
import java.time.ZonedDateTime

/** Today as the server counts days: 0 Saturday … 6 Friday, in Cairo time. */
fun cairoDayIndex(now: ZonedDateTime = ZonedDateTime.now(ZoneId.of("Africa/Cairo"))): Int = (now.dayOfWeek.value + 1) % 7

/** 930 -> "٣:٣٠ م": a time on the 12-hour clock, Arabic digits. */
@Composable
fun clockLabel(minute: Int): String {
    val hour = (minute / 60) % 24
    val min = minute % 60
    val twelve = (hour % 12).let { if (it == 0) 12 else it }
    val suffix = stringResource(if (hour < 12) R.string.time_am else R.string.time_pm)
    return arabicDigits("$twelve:${min.toString().padStart(2, '0')}") + " " + suffix
}

/** "٩:٠٠ ص – ٩:٠٠ م", or «طول اليوم» when it opens and closes at the same minute. */
@Composable
fun rangeLabel(range: TimeRange): String =
    if (range.opens == range.closes) stringResource(R.string.hours_all_day)
    else stringResource(R.string.hours_range, clockLabel(range.opens), clockLabel(range.closes))

/** One day's periods on one line, or «مقفول». */
@Composable
fun dayLabel(day: DayHours): String =
    if (day.closed || day.ranges.isEmpty()) stringResource(R.string.hours_closed_day)
    else day.ranges.map { rangeLabel(it) }.joinToString("  ·  ")

/**
 * The firm page's week: Saturday first, today in bold on the soft highlight. Built from the
 * server's rows ([FirmHoursDraft.weekFrom]), so it reads exactly what the open / closed label reads.
 */
@Composable
fun FirmWeekHours(days: List<DayHours>, modifier: Modifier = Modifier) {
    val c = Aghour.colors
    val names = stringArrayResource(R.array.week_days)
    val today = remember { cairoDayIndex() }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        days.forEach { day ->
            val isToday = day.day == today
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(if (isToday) c.highlight else c.surface, RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    names[day.day] + if (isToday) " (${stringResource(R.string.hours_today)})" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isToday) c.goldInk else c.ink,
                    fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium,
                    modifier = Modifier.weight(1f),
                )
                val closed = day.closed || day.ranges.isEmpty()
                Text(
                    dayLabel(day),
                    style = MaterialTheme.typography.bodySmall,
                    color = when {
                        closed -> c.bad
                        isToday -> c.goldInk
                        else -> c.muted
                    },
                    fontWeight = if (isToday) FontWeight.Bold else null,
                )
            }
        }
    }
}
