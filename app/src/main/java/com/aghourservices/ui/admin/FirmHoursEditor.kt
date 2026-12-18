package com.aghourservices.ui.admin

import android.app.TimePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aghourservices.R
import com.aghourservices.data.repository.DayHours
import com.aghourservices.data.repository.FirmHoursDraft
import com.aghourservices.data.repository.TimeRange
import com.aghourservices.ui.components.FormField
import com.aghourservices.ui.components.MutedText
import com.aghourservices.ui.components.SurfaceCard
import com.aghourservices.ui.components.clockLabel
import com.aghourservices.ui.theme.Aghour

/**
 * The owner's weekly opening hours in the firm form. Off by default for a firm without hours; on,
 * it shows every day (Saturday first) with up to two periods or «مقفول», a 24-hour switch and an
 * optional note. Times are picked with the phone's clock dialog. The server turns these into the
 * «مفتوح / مقفول» line under the firm's name, so the app never computes it.
 */
@Composable
fun FirmHoursEditor(draft: FirmHoursDraft, onChange: (FirmHoursDraft) -> Unit) {
    val c = Aghour.colors
    SurfaceCard(padding = 12.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SwitchRow(stringResource(R.string.hours_set), draft.enabled, bold = true) { onChange(draft.copy(enabled = it)) }
            MutedText(stringResource(R.string.hours_set_hint))
            if (!draft.enabled) return@Column

            HorizontalDivider(color = c.line)
            SwitchRow(stringResource(R.string.hours_24h), draft.is24h) { onChange(draft.copy(is24h = it)) }

            if (!draft.is24h) {
                val names = stringArrayResource(R.array.week_days)
                draft.days.forEach { day ->
                    HorizontalDivider(color = c.line)
                    DayEditor(names[day.day], day) { updated -> onChange(draft.updateDay(day.day) { updated }) }
                }
                HorizontalDivider(color = c.line)
                Row(
                    Modifier
                        .clickable { onChange(draft.copyToAll(0)) }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = null, tint = c.brand, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.hours_copy_saturday), color = c.brand, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                }
            }

            FormField(
                label = stringResource(R.string.hours_note),
                value = draft.note,
                onChange = { onChange(draft.copy(note = it)) },
                placeholder = stringResource(R.string.hours_note_hint),
            )
        }
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, bold: Boolean = false, onChecked: (Boolean) -> Unit) {
    val c = Aghour.colors
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            label,
            color = c.ink,
            style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else null,
            modifier = Modifier.weight(1f),
        )
        Switch(
            checked = checked,
            onCheckedChange = onChecked,
            colors = SwitchDefaults.colors(checkedTrackColor = c.primary, checkedThumbColor = c.onPrimary),
        )
    }
}

/** One day: its name, its periods (each time a tappable chip) and an open / closed switch. */
@Composable
private fun DayEditor(name: String, day: DayHours, onChange: (DayHours) -> Unit) {
    val c = Aghour.colors
    val open = !day.closed && day.ranges.isNotEmpty()
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(name, color = c.ink, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            if (!open) Text(stringResource(R.string.hours_closed_day), color = c.bad, style = MaterialTheme.typography.labelMedium)
            Spacer(Modifier.width(8.dp))
            Switch(
                checked = open,
                onCheckedChange = { on ->
                    onChange(
                        if (on) day.copy(closed = false, ranges = day.ranges.ifEmpty { listOf(FirmHoursDraft.DefaultRange) })
                        else day.copy(closed = true),
                    )
                },
                colors = SwitchDefaults.colors(checkedTrackColor = c.primary, checkedThumbColor = c.onPrimary),
            )
        }
        if (!open) return@Column
        day.ranges.forEachIndexed { index, range ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TimeChip(stringResource(R.string.hours_opens), range.opens) { m -> onChange(day.withRange(index, range.copy(opens = m))) }
                TimeChip(stringResource(R.string.hours_closes), range.closes) { m -> onChange(day.withRange(index, range.copy(closes = m))) }
                if (index > 0) {
                    IconButton(onClick = { onChange(day.copy(ranges = day.ranges.filterIndexed { i, _ -> i != index })) }) {
                        Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.hours_remove_period), tint = c.muted)
                    }
                }
            }
        }
        if (day.ranges.size < FirmHoursDraft.MAX_RANGES) {
            Row(
                Modifier.clickable {
                    // A second period starts an hour after the first one closes, for four hours.
                    val start = ((day.ranges.last().closes + 60) % 1440)
                    onChange(day.copy(ranges = day.ranges + TimeRange(start, (start + 240) % 1440)))
                },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null, tint = c.brand, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.hours_add_period), color = c.brand, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

private fun DayHours.withRange(index: Int, range: TimeRange) = copy(ranges = ranges.mapIndexed { i, r -> if (i == index) range else r })

/** "بيفتح ٩:٠٠ ص": opens the phone's clock dialog; [onPicked] gets minutes after midnight. */
@Composable
private fun TimeChip(label: String, minute: Int, onPicked: (Int) -> Unit) {
    val c = Aghour.colors
    val context = LocalContext.current
    val shape = RoundedCornerShape(10.dp)
    Column(
        Modifier
            .widthIn(min = 104.dp)
            .background(c.surface2, shape)
            .border(1.dp, c.line, shape)
            .clickable {
                TimePickerDialog(context, { _, h, m -> onPicked(h * 60 + m) }, minute / 60, minute % 60, false).show()
            }
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Text(label, color = c.muted, style = MaterialTheme.typography.labelSmall)
        Text(clockLabel(minute), color = c.ink, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}
