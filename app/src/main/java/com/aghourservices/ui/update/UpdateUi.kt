package com.aghourservices.ui.update

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import com.aghourservices.ui.components.BrandLogo
import com.aghourservices.ui.components.GoldButton
import com.aghourservices.ui.components.MutedText
import com.aghourservices.ui.components.StatusBarIcons
import com.aghourservices.ui.theme.Aghour

/** Replaces the app while this install is below the dashboard's minimum version. */
@Composable
fun ForceUpdateScreen(onUpdate: () -> Unit) {
    val c = Aghour.colors
    StatusBarIcons()
    Column(
        Modifier.fillMaxSize().background(c.page).padding(28.dp).navigationBarsPadding(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BrandLogo(Modifier.height(110.dp))
        Spacer(Modifier.height(24.dp))
        Text(
            stringResource(R.string.force_update_title),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Black,
            color = c.ink,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        MutedText(stringResource(R.string.force_update_body))
        Spacer(Modifier.height(24.dp))
        GoldButton(stringResource(R.string.force_update_button), onUpdate)
    }
}

/** Shown at the bottom once a flexible update has downloaded: restart into it. */
@Composable
fun UpdateReadyBar(onRestart: () -> Unit, modifier: Modifier = Modifier) {
    val c = Aghour.colors
    Box(modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp).navigationBarsPadding()) {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(c.ink)
                .padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.SystemUpdate, contentDescription = null, tint = c.page, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text(stringResource(R.string.update_ready), color = c.page, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            TextButton(onClick = onRestart) {
                Text(stringResource(R.string.update_restart), color = c.primary, fontWeight = FontWeight.Bold)
            }
        }
    }
}
