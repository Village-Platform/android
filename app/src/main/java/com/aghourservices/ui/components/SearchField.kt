package com.aghourservices.ui.components

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aghourservices.R
import com.aghourservices.ui.theme.Aghour

/**
 * The design system's search field: a 50-high pill on surface with a line border, a search icon and
 * a clear button. Built on BasicTextField with no vertical padding: a Material OutlinedTextField needs
 * 56dp, and squeezed to 50 it clipped the Arabic text (tall Noto glyphs) and pushed it off centre.
 * The typed text and the hint share one style, so typing does not change the size.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    hint: String,
    modifier: Modifier = Modifier,
    /** Read by TalkBack for the field (the hint is only an example). */
    label: String = hint,
    onSearch: () -> Unit = {},
) {
    val c = Aghour.colors
    val interaction = remember { MutableInteractionSource() }
    val style = MaterialTheme.typography.bodyMedium.copy(
        color = c.ink,
        textAlign = TextAlign.Start,
        // Centre the line in its box, so Arabic text sits in the middle of the pill.
        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both),
    )
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth().height(50.dp).semantics { contentDescription = label },
        singleLine = true,
        textStyle = style,
        cursorBrush = SolidColor(c.primary),
        interactionSource = interaction,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSearch() }),
    ) { inner ->
        OutlinedTextFieldDefaults.DecorationBox(
            value = value,
            innerTextField = inner,
            enabled = true,
            singleLine = true,
            visualTransformation = androidx.compose.ui.text.input.VisualTransformation.None,
            interactionSource = interaction,
            placeholder = { Text(hint, style = style.copy(color = c.muted), maxLines = 1, overflow = TextOverflow.Ellipsis) },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = c.muted, modifier = Modifier.size(20.dp)) },
            trailingIcon = if (value.isNotEmpty()) ({
                IconButton(onClick = { onValueChange("") }) {
                    Icon(Icons.Filled.Clear, contentDescription = stringResource(R.string.clear_search), tint = c.muted)
                }
            }) else null,
            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = c.surface,
                unfocusedContainerColor = c.surface,
                focusedTextColor = c.ink,
                unfocusedTextColor = c.ink,
                focusedBorderColor = c.primary,
                unfocusedBorderColor = c.line,
                cursorColor = c.primary,
            ),
            container = {
                OutlinedTextFieldDefaults.Container(
                    enabled = true,
                    isError = false,
                    interactionSource = interaction,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = c.surface,
                        unfocusedContainerColor = c.surface,
                        focusedBorderColor = c.primary,
                        unfocusedBorderColor = c.line,
                    ),
                    shape = RoundedCornerShape(50),
                )
            },
        )
    }
}
