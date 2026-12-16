package com.aghourservices.ui.support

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aghourservices.R
import com.aghourservices.data.analytics.AnalyticsEvent
import com.aghourservices.ui.components.GhostButton
import com.aghourservices.ui.components.MutedText
import com.aghourservices.ui.components.ScreenTitle
import com.aghourservices.ui.components.SurfaceCard
import com.aghourservices.ui.components.appContainer
import com.aghourservices.ui.components.copyToClipboard
import com.aghourservices.ui.components.openLink
import com.aghourservices.ui.theme.Aghour
import kotlinx.coroutines.delay

/**
 * Optional support: the InstaPay and Vodafone Cash accounts set in the dashboard, each with a copy
 * button, and the thank-you message. Nothing in the app depends on it. Only reachable while the
 * server sends at least one account (AppNavigation hides the entry points otherwise).
 */
@Composable
fun SupportScreen(onBack: () -> Unit) {
    val container = appContainer()
    val config by container.appConfig.config.collectAsStateWithLifecycle()
    val support = config?.support
    val context = LocalContext.current
    val c = Aghour.colors

    LaunchedEffect(Unit) { container.analytics.log(AnalyticsEvent.SupportOpened) }

    Column(Modifier.fillMaxSize().background(c.page)) {
        ScreenTitle(stringResource(R.string.support_title), onBack = onBack)
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                Modifier
                    .align(Alignment.CenterHorizontally)
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(c.primary.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.FavoriteBorder, contentDescription = null, tint = c.primary, modifier = Modifier.size(36.dp))
            }
            Text(
                stringResource(R.string.support_headline),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Black,
                color = c.ink,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            support?.message?.takeIf { it.isNotBlank() }?.let { message ->
                Text(message, style = MaterialTheme.typography.bodyLarge, color = c.ink, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
            MutedText(stringResource(R.string.support_optional), Modifier.fillMaxWidth())

            support?.instapay?.takeIf { it.isNotBlank() }?.let { address ->
                AccountCard(
                    icon = Icons.Outlined.AccountBalanceWallet,
                    title = stringResource(R.string.support_instapay),
                    account = address,
                    onCopy = {
                        context.copyToClipboard("InstaPay", address)
                        container.analytics.log(AnalyticsEvent.SupportAction("instapay", "copy"))
                    },
                ) {
                    support.instapayLink?.takeIf { it.isNotBlank() }?.let { link ->
                        Spacer(Modifier.height(10.dp))
                        GhostButton(stringResource(R.string.support_open_instapay), onClick = {
                            context.openLink(link)
                            container.analytics.log(AnalyticsEvent.SupportAction("instapay", "open"))
                        })
                    }
                }
            }
            support?.vodafoneCash?.takeIf { it.isNotBlank() }?.let { number ->
                AccountCard(
                    icon = Icons.Outlined.PhoneAndroid,
                    title = stringResource(R.string.support_vodafone_cash),
                    account = number,
                    onCopy = {
                        context.copyToClipboard("Vodafone Cash", number)
                        container.analytics.log(AnalyticsEvent.SupportAction("vodafone_cash", "copy"))
                    },
                )
            }

            Spacer(Modifier.height(4.dp))
            Text(
                stringResource(R.string.support_thanks),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = c.brand,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun AccountCard(
    icon: ImageVector,
    title: String,
    account: String,
    onCopy: () -> Unit,
    extra: @Composable () -> Unit = {},
) {
    val c = Aghour.colors
    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(2_000)
            copied = false
        }
    }
    SurfaceCard(padding = 16.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = c.brand, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.labelLarge, color = c.muted)
                // Isolated left-to-right, so a number or name@instapay reads correctly in Arabic text.
                Text("\u2066$account\u2069", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = c.ink)
            }
            TextButton(onClick = { onCopy(); copied = true }) {
                Icon(Icons.Outlined.ContentCopy, contentDescription = null, tint = c.brand, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(stringResource(if (copied) R.string.support_copied else R.string.support_copy_account), color = c.brand)
            }
        }
        extra()
    }
}
