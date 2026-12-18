package com.aghourservices.ui.food

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.filled.Check
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aghourservices.R
import com.aghourservices.data.food.CartStore
import com.aghourservices.ui.components.Badge
import com.aghourservices.ui.components.BadgeTone
import com.aghourservices.ui.components.GoldButton
import com.aghourservices.ui.components.asHeading
import com.aghourservices.ui.components.egp
import com.aghourservices.ui.theme.Aghour

/**
 * Choose a size and extras for one item. Every group says its rule (required or optional, pick one
 * or up to N); the button shows the price as it changes and stays off until the rules are met.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ItemSheet(
    choice: ItemChoice,
    onChange: ((ItemChoice) -> ItemChoice) -> Unit,
    onAdd: () -> Unit,
    onDismiss: () -> Unit,
) {
    val c = Aghour.colors
    val item = choice.item
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = c.surface,
        contentColor = c.ink,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        dragHandle = { BottomSheetDefaults.DragHandle(color = c.line) },
    ) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding()) {
            Column(
                Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item.photoUrl?.takeIf { it.isNotBlank() }?.let { url ->
                    AsyncImage(
                        model = url,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(18.dp)).background(c.surface2),
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(item.name, color = c.ink, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.asHeading())
                    if (item.description.isNotBlank()) Text(item.description, color = c.muted, fontSize = 14.sp, lineHeight = 20.sp)
                    Text(egp(choice.variant?.priceCents ?: item.priceCents), color = c.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
                if (item.variants.isNotEmpty()) {
                    Group(
                        stringResource(R.string.food_choose_size),
                        required = true,
                        rule = stringResource(R.string.food_pick_one),
                        done = choice.variant != null,
                    ) {
                        item.variants.forEach { variant ->
                            ChoiceRow(
                                label = variant.displayName,
                                price = egp(variant.priceCents),
                                selected = choice.variantId == variant.id,
                                radio = true,
                                onClick = { onChange { it.copy(variantId = variant.id) } },
                            )
                        }
                    }
                }
                item.optionGroups.forEach { group ->
                    val picked = choice.picked[group.id].orEmpty()
                    val rule = if (group.maxChoices <= 1) stringResource(R.string.food_pick_one) else stringResource(R.string.food_pick_up_to, group.maxChoices)
                    Group(group.name, required = group.required, rule = rule, done = picked.isNotEmpty()) {
                        group.options.forEach { option ->
                            val selected = option.id in picked
                            val radio = group.maxChoices <= 1
                            ChoiceRow(
                                label = option.name,
                                price = if (option.priceDeltaCents == 0) null else "+ ${egp(option.priceDeltaCents)}",
                                selected = selected,
                                radio = radio,
                                // A full "up to N" group: the others wait until one is unticked.
                                enabled = selected || radio || picked.size < group.maxChoices,
                                onClick = { onChange { it.toggle(group.id, option.id) } },
                            )
                        }
                    }
                }
                Spacer(Modifier.size(4.dp))
            }
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                QuantityStepper(
                    quantity = choice.quantity,
                    onChange = { q -> onChange { it.copy(quantity = q) } },
                    max = CartStore.MAX_ITEMS,
                )
                Spacer(Modifier.width(12.dp))
                // Until every required choice is made, the button says which one is missing.
                val missing = when {
                    item.variants.isNotEmpty() && choice.variant == null -> stringResource(R.string.food_choose_size)
                    else -> item.optionGroups.firstOrNull { g -> g.required && choice.picked[g.id].isNullOrEmpty() }
                        ?.let { stringResource(R.string.food_choose_group, it.name) }
                }
                GoldButton(
                    text = missing ?: stringResource(R.string.food_add_to_cart, egp(choice.totalCents)),
                    onClick = onAdd,
                    enabled = choice.complete,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun Group(title: String, required: Boolean, rule: String, done: Boolean, content: @Composable () -> Unit) {
    val c = Aghour.colors
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, color = c.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.asHeading())
                Text(rule, color = c.muted, fontSize = 12.sp)
            }
            // A required group turns green once it is answered, so the missing one stands out.
            when {
                required && done -> Badge(stringResource(R.string.food_done), BadgeTone.Green, icon = Icons.Filled.Check)
                required -> Badge(stringResource(R.string.food_required), BadgeTone.Gold)
                else -> Badge(stringResource(R.string.food_optional), BadgeTone.Gray)
            }
        }
        content()
    }
}

@Composable
private fun ChoiceRow(
    label: String,
    price: String?,
    selected: Boolean,
    radio: Boolean,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    val c = Aghour.colors
    val shape = RoundedCornerShape(12.dp)
    val base = Modifier
        .fillMaxWidth()
        .heightIn(min = 52.dp)
        .clip(shape)
        .background(if (selected) c.primary.copy(alpha = 0.08f) else c.surface)
        .border(if (selected) 1.5.dp else 1.dp, if (selected) c.primary else c.line, shape)
    val interactive = if (radio) {
        base.selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
    } else {
        base.toggleable(value = selected, enabled = enabled, role = Role.Checkbox, onValueChange = { onClick() })
    }
    Row(interactive.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        if (radio) {
            RadioButton(
                selected = selected,
                onClick = null,
                enabled = enabled,
                colors = RadioButtonDefaults.colors(selectedColor = c.primary, unselectedColor = c.muted),
            )
        } else {
            Checkbox(
                checked = selected,
                onCheckedChange = null,
                enabled = enabled,
                colors = CheckboxDefaults.colors(checkedColor = c.primary, uncheckedColor = c.muted, checkmarkColor = c.onPrimary),
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(label, color = if (enabled) c.ink else c.muted, fontSize = 15.sp, fontWeight = if (selected) FontWeight.SemiBold else null, modifier = Modifier.weight(1f))
        if (price != null) Text(price, color = if (selected) c.ink else c.muted, fontSize = 14.sp, modifier = Modifier.padding(end = 10.dp))
    }
}

/** − n +, from 1 to [max] (or from 0 with [min] = 0, where 0 removes the line). */
@Composable
internal fun QuantityStepper(quantity: Int, onChange: (Int) -> Unit, max: Int, min: Int = 1) {
    val c = Aghour.colors
    val quantityLabel = stringResource(R.string.food_quantity, quantity)
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(c.surface2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val decrease = stringResource(R.string.food_decrease)
        val increase = stringResource(R.string.food_increase)
        IconButton(
            onClick = { onChange(quantity - 1) },
            enabled = quantity > min,
            modifier = Modifier.semantics { contentDescription = decrease },
        ) { Icon(Icons.Filled.Remove, contentDescription = null, tint = if (quantity > min) c.ink else c.line) }
        Text(
            quantity.toString(),
            color = c.ink,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.clearAndSetSemantics { contentDescription = quantityLabel },
        )
        IconButton(
            onClick = { onChange(quantity + 1) },
            enabled = quantity < max,
            modifier = Modifier.semantics { contentDescription = increase },
        ) { Icon(Icons.Filled.Add, contentDescription = null, tint = if (quantity < max) c.ink else c.line) }
    }
}
