package com.aghourservices.ui.support

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.VolunteerActivism
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.aghourservices.R
import com.aghourservices.ui.components.Chevron
import com.aghourservices.ui.components.GoldButton
import com.aghourservices.ui.components.SurfaceCard
import com.aghourservices.ui.theme.Aghour

/**
 * «ادعم أجهور الكبرى»: a card that opens the support screen, on Home (with [onClose], hidden for a
 * while once closed) and on the profile. Callers show it only while the dashboard offers support.
 */
@Composable
fun SupportCard(onOpen: () -> Unit, modifier: Modifier = Modifier, onClose: (() -> Unit)? = null) {
    val c = Aghour.colors
    SurfaceCard(modifier = modifier, onClick = onOpen, padding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(c.primary.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.VolunteerActivism, contentDescription = null, tint = c.brand, modifier = Modifier.size(24.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(R.string.support_card_title), color = c.ink, style = MaterialTheme.typography.titleSmall)
                Text(stringResource(R.string.support_card_body), color = c.muted, style = MaterialTheme.typography.bodySmall)
            }
            if (onClose != null) {
                IconButton(onClick = onClose) {
                    Icon(Icons.Outlined.Close, stringResource(R.string.support_card_close), tint = c.muted, modifier = Modifier.size(20.dp))
                }
            } else {
                Chevron()
            }
        }
    }
}

/** The gentle ask after something went well (SupportPrompter decides when): support, or later. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SupportPromptSheet(onOpen: () -> Unit, onDismiss: () -> Unit) {
    val c = Aghour.colors
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = c.surface) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 16.dp).navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                Modifier.size(64.dp).clip(CircleShape).background(c.primary.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.VolunteerActivism, contentDescription = null, tint = c.brand, modifier = Modifier.size(32.dp))
            }
            Text(
                stringResource(R.string.support_prompt_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Black,
                color = c.ink,
                textAlign = TextAlign.Center,
            )
            Text(
                stringResource(R.string.support_prompt_body),
                style = MaterialTheme.typography.bodyMedium,
                color = c.muted,
                textAlign = TextAlign.Center,
            )
            GoldButton(stringResource(R.string.support_prompt_action), onOpen, Modifier.fillMaxWidth())
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.support_prompt_later), color = c.muted) }
        }
    }
}
