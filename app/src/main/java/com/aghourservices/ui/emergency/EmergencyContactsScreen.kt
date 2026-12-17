package com.aghourservices.ui.emergency

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aghourservices.R
import com.aghourservices.data.emergency.EmergencyCategoryId
import com.aghourservices.data.emergency.EmergencyContact
import com.aghourservices.data.emergency.EmergencyContactCategory
import com.aghourservices.data.emergency.EmergencyContactFilter
import com.aghourservices.data.emergency.EmergencyContactsRepository
import com.aghourservices.ui.components.ScreenTitle
import com.aghourservices.ui.components.asHeading
import com.aghourservices.ui.components.openDialer
import com.aghourservices.ui.theme.Aghour
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue

@Composable
fun EmergencyContactsScreen(
    initialCategory: EmergencyCategoryId?,
    onBack: () -> Unit,
) {
    var selectedFilter by rememberSaveable { mutableStateOf(EmergencyContactFilter.ALL) }
    val categories = EmergencyContactsRepository.categoriesFor(selectedFilter)
    val listState = rememberLazyListState()
    LaunchedEffect(initialCategory, selectedFilter) {
        val index = if (selectedFilter == EmergencyContactFilter.ALL) {
            initialCategory?.let { id -> categories.indexOfFirst { it.id == id } } ?: -1
        } else {
            -1
        }
        listState.scrollToItem(if (index >= 0) index + 1 else 0)
    }

    Column(Modifier.fillMaxSize().background(Aghour.colors.page)) {
        ScreenTitle(stringResource(R.string.emergency_contacts_title), onBack = onBack)
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "filters") {
                EmergencyContactFilterGrid(
                    options = EmergencyContactsRepository.filters.map { it to it.label },
                    selected = selectedFilter,
                    onSelect = { selectedFilter = it },
                )
            }
            items(categories, key = { it.id.name }) { category ->
                EmergencyCategorySection(category)
            }
        }
    }
}

@Composable
private fun EmergencyContactFilterGrid(
    options: List<Pair<EmergencyContactFilter, String>>,
    selected: EmergencyContactFilter,
    onSelect: (EmergencyContactFilter) -> Unit,
) {
    val c = Aghour.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.chunked(3).forEach { rowOptions ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                rowOptions.forEach { (filter, label) ->
                    val isSelected = filter == selected
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(50))
                            .background(if (isSelected) c.primary else c.surface2)
                            .clickable(role = Role.Tab) { onSelect(filter) }
                            .semantics { this.selected = isSelected }
                            .padding(horizontal = 4.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            label,
                            color = if (isSelected) c.onPrimary else c.muted,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmergencyCategorySection(category: EmergencyContactCategory) {
    val c = Aghour.colors
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            category.name,
            color = if (category.id == EmergencyCategoryId.CRITICAL) c.bad else c.ink,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.asHeading(),
        )
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(c.surface)
                .border(1.dp, c.line, RoundedCornerShape(16.dp)),
        ) {
            category.contacts.forEachIndexed { index, contact ->
                if (index > 0) androidx.compose.material3.HorizontalDivider(color = c.line)
                EmergencyContactRow(contact)
            }
        }
    }
}

@Composable
private fun EmergencyContactRow(contact: EmergencyContact) {
    val c = Aghour.colors
    val context = LocalContext.current
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(42.dp).clip(CircleShape).background(
                (if (contact.categoryId == EmergencyCategoryId.CRITICAL) c.bad else c.primary).copy(alpha = 0.1f),
            ),
            contentAlignment = Alignment.Center,
        ) {
            EmergencyContactIconView(contact.icon, contentDescription = null, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(contact.name, color = c.ink, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            if (contact.phoneNumber == null) {
                Text(stringResource(R.string.emergency_number_unavailable), color = c.muted, style = MaterialTheme.typography.bodySmall)
            } else {
                PhoneNumberLine(contact, contact.phoneNumber, alternative = false, numberSize = 24.sp)
            }
            contact.alternativePhoneNumber?.let { number ->
                PhoneNumberLine(contact, number, alternative = true, numberSize = 20.sp)
            }
        }
    }
}

@Composable
private fun PhoneNumberLine(
    contact: EmergencyContact,
    number: String,
    alternative: Boolean,
    numberSize: TextUnit,
) {
    val c = Aghour.colors
    val context = LocalContext.current
    if (alternative) {
        Text(
            stringResource(R.string.emergency_alternative_number),
            color = c.muted,
            style = MaterialTheme.typography.labelSmall,
        )
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            number,
            modifier = Modifier.weight(1f),
            color = c.brand,
            style = MaterialTheme.typography.titleMedium.copy(textDirection = TextDirection.Ltr, fontSize = numberSize),
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Start,
            maxLines = 1,
        )
        val description = stringResource(R.string.emergency_call_description, contact.name, number)
        Row(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(8.dp))
                .clickable(role = Role.Button) { context.openDialer(number) }
                .semantics { contentDescription = description }
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Call, contentDescription = null, tint = c.brand, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text(
                stringResource(R.string.emergency_call_action),
                color = c.brand,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }
    }
}
