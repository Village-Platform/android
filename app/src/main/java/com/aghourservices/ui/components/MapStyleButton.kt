package com.aghourservices.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.aghourservices.R
import com.aghourservices.ui.theme.Aghour

/**
 * The layers button on a map: a menu of the [MapStyle]s (streets, light, night, satellite). The pick
 * is saved and every map in the app follows it ([rememberMapStyleChoice]).
 */
@Composable
fun MapStyleButton(modifier: Modifier = Modifier) {
    val c = Aghour.colors
    val choice = rememberMapStyleChoice()
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        SmallFloatingActionButton(onClick = { open = true }, containerColor = c.surface) {
            Icon(Icons.Outlined.Layers, contentDescription = stringResource(R.string.map_style_pick), tint = c.brand)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, containerColor = c.surface) {
            MapStyle.entries.forEach { style ->
                val selected = style == choice.style
                DropdownMenuItem(
                    text = { Text(stringResource(style.label), color = c.ink, fontWeight = if (selected) FontWeight.Bold else null) },
                    leadingIcon = { Icon(style.icon, contentDescription = null, tint = if (selected) c.brand else c.muted) },
                    trailingIcon = if (selected) ({ Icon(Icons.Filled.Check, contentDescription = null, tint = c.brand) }) else null,
                    onClick = {
                        open = false
                        choice.choose(style)
                    },
                )
            }
        }
    }
}
