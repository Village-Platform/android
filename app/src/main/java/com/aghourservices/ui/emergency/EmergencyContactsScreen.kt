package com.aghourservices.ui.emergency

import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aghourservices.R
import com.aghourservices.data.emergency.EmergencyContact
import com.aghourservices.data.emergency.EmergencyContactCategory
import com.aghourservices.ui.components.FilterChipsRow
import com.aghourservices.ui.components.MessageBox
import com.aghourservices.ui.components.ScreenTitle
import com.aghourservices.ui.components.SearchField
import com.aghourservices.ui.components.appContainer
import com.aghourservices.ui.components.asHeading
import com.aghourservices.ui.components.copyToClipboard
import com.aghourservices.ui.components.openDialer
import com.aghourservices.ui.theme.Aghour

/**
 * The emergency directory. Calling comes first: the urgent numbers as large tiles, then a pinned
 * search box and filter chips, then each section's numbers. A whole row dials, the round button
 * dials, a long press copies the number. Reads EmergencyContactsRepository (bundled, saved, server).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun EmergencyContactsScreen(
    initialCategory: String?,
    onBack: () -> Unit,
) {
    val repository = appContainer().emergency
    val directory by repository.directory.collectAsStateWithLifecycle()
    // null = "all"; a filter the server no longer sends falls back to all.
    var selectedFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    val activeFilter = selectedFilter?.takeIf { key -> directory.filters.any { it.key == key } }
    // The urgent tiles show while not searching; the sections then leave those numbers out.
    val urgent = directory.homeShortcuts.takeIf { query.isBlank() }.orEmpty()
    val categories = directory.categoriesFor(activeFilter, query, exclude = urgent.mapTo(HashSet()) { it.id })
    val listState = rememberLazyListState()
    var barHeight by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { repository.refresh() }

    // Item indexes: the urgent tiles (when shown), the pinned bar, then the sections.
    val barIndex = if (urgent.isNotEmpty()) 1 else 0
    LaunchedEffect(initialCategory, directory.categories.size) {
        val section = initialCategory?.let { key -> categories.indexOfFirst { it.key == key } } ?: -1
        if (section >= 0) listState.scrollToItem(barIndex + 1 + section, scrollOffset = -barHeight)
    }
    // A new filter or search shows its first result just under the pinned bar.
    LaunchedEffect(activeFilter, query) {
        if (listState.firstVisibleItemIndex > barIndex) listState.scrollToItem(barIndex)
    }

    Column(Modifier.fillMaxSize().background(Aghour.colors.page)) {
        ScreenTitle(stringResource(R.string.emergency_contacts_title), subtitle = stringResource(R.string.emergency_subtitle), onBack = onBack)
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (urgent.isNotEmpty()) {
                item(key = "urgent") { UrgentTiles(urgent, Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) }
            }
            stickyHeader(key = "bar") {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .background(Aghour.colors.page)
                        .padding(vertical = 6.dp)
                        .onSizeChanged { barHeight = it.height },
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SearchField(
                        value = query,
                        onValueChange = { query = it },
                        hint = stringResource(R.string.emergency_search_hint),
                        label = stringResource(R.string.emergency_search_label),
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                    if (directory.filters.isNotEmpty()) {
                        FilterChipsRow(
                            options = listOf<Pair<String?, String>>(null to stringResource(R.string.all)) +
                                directory.filters.map { it.key to it.label },
                            selected = activeFilter,
                            onSelect = { selectedFilter = it },
                            minTouchTarget = true,
                        )
                    }
                }
            }
            if (categories.isEmpty()) {
                item(key = "empty") { MessageBox(stringResource(R.string.emergency_no_results)) }
            }
            items(categories, key = { it.key }) { category ->
                EmergencyCategorySection(category, Modifier.padding(horizontal = 16.dp))
            }
            item(key = "hint") {
                Text(
                    stringResource(R.string.emergency_copy_hint),
                    color = Aghour.colors.muted,
                    style = MaterialTheme.typography.labelSmall,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).navigationBarsPadding(),
                )
            }
        }
    }
}

/** The numbers the dashboard marks for Home, as big one-tap tiles. */
@Composable
private fun UrgentTiles(contacts: List<EmergencyContact>, modifier: Modifier = Modifier) {
    val c = Aghour.colors
    val context = LocalContext.current
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        contacts.forEach { contact ->
            val description = stringResource(R.string.emergency_call_description, contact.name, contact.phoneNumber)
            val shape = RoundedCornerShape(18.dp)
            Column(
                Modifier
                    .weight(1f)
                    .heightIn(min = 112.dp)
                    .clip(shape)
                    .background(c.bad.copy(alpha = 0.08f))
                    .border(1.dp, c.bad.copy(alpha = 0.22f), shape)
                    .clickable(role = Role.Button) { context.openDialer(contact.phoneNumber) }
                    .semantics(mergeDescendants = true) { contentDescription = description }
                    .padding(horizontal = 6.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
            ) {
                Box(Modifier.size(40.dp).clip(CircleShape).background(c.bad.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                    EmergencyContactIconView(contact.icon, contentDescription = null, modifier = Modifier.size(22.dp), tint = c.bad)
                }
                Text(
                    contact.homeLabel,
                    color = c.ink,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    contact.phoneNumber,
                    color = c.bad,
                    style = MaterialTheme.typography.titleLarge.copy(textDirection = TextDirection.Ltr),
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun EmergencyCategorySection(category: EmergencyContactCategory, modifier: Modifier = Modifier) {
    val c = Aghour.colors
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            category.name,
            color = if (category.isCritical) c.bad else c.ink,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.asHeading(),
        )
        val shape = RoundedCornerShape(16.dp)
        Column(
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(c.surface)
                .border(1.dp, c.line, shape),
        ) {
            category.contacts.forEachIndexed { index, contact ->
                if (index > 0) HorizontalDivider(color = c.line, modifier = Modifier.padding(start = 66.dp))
                EmergencyContactRow(contact)
            }
        }
    }
}

/** Tap: dial. Long press: copy the number. The alternative number has its own call action. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun EmergencyContactRow(contact: EmergencyContact) {
    val c = Aghour.colors
    val context = LocalContext.current
    val accent = if (contact.isCritical) c.bad else c.brand
    val copied = stringResource(R.string.copied)
    val copyLabel = stringResource(R.string.copy)
    val description = stringResource(R.string.emergency_call_description, contact.name, contact.phoneNumber)
    val copy = {
        context.copyToClipboard(contact.name, contact.phoneNumber)
        // Android 13+ confirms a copy itself.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) Toast.makeText(context, copied, Toast.LENGTH_SHORT).show()
    }
    Row(
        Modifier
            .fillMaxWidth()
            .combinedClickable(role = Role.Button, onClick = { context.openDialer(contact.phoneNumber) }, onLongClick = copy)
            .semantics(mergeDescendants = true) {
                contentDescription = description
                onLongClick(label = copyLabel) { copy(); true }
            }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(42.dp).clip(CircleShape).background(accent.copy(alpha = 0.1f)), contentAlignment = Alignment.Center) {
            EmergencyContactIconView(contact.icon, contentDescription = null, modifier = Modifier.size(22.dp), tint = accent)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(contact.name, color = c.ink, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Text(
                contact.phoneNumber,
                color = c.muted,
                style = MaterialTheme.typography.titleMedium.copy(textDirection = TextDirection.Ltr),
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Start,
                maxLines = 1,
            )
            contact.alternativePhoneNumber?.let { number -> AlternativeNumber(contact, number) }
        }
        Spacer(Modifier.width(8.dp))
        CallButton(accent = c.primary, onClick = { context.openDialer(contact.phoneNumber) })
    }
}

/** The 48dp round call button at the end of a row (the row says what it calls). */
@Composable
private fun CallButton(accent: Color, onClick: () -> Unit) {
    val c = Aghour.colors
    Box(
        Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(accent)
            .clickable(role = Role.Button, onClick = onClick)
            // The row already reads «اتصل بـ…» and dials: one action for TalkBack, not two.
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Filled.Call, contentDescription = null, tint = c.onPrimary, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun AlternativeNumber(contact: EmergencyContact, number: String) {
    val c = Aghour.colors
    val context = LocalContext.current
    val description = stringResource(R.string.emergency_call_description, contact.name, number)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.emergency_alternative_number), color = c.muted, style = MaterialTheme.typography.labelSmall)
        Spacer(Modifier.width(4.dp))
        Text(
            number,
            color = c.muted,
            style = MaterialTheme.typography.labelLarge.copy(textDirection = TextDirection.Ltr),
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.width(6.dp))
        Row(
            Modifier
                .heightIn(min = 40.dp)
                .clip(RoundedCornerShape(50))
                .clickable(role = Role.Button) { context.openDialer(number) }
                .semantics(mergeDescendants = true) { contentDescription = description }
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Call, contentDescription = null, tint = c.brand, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(3.dp))
            Text(stringResource(R.string.emergency_call_action), color = c.brand, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        }
    }
}
