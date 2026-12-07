package com.aghourservices.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aghourservices.R
import com.aghourservices.ui.theme.Aghour

/**
 * Shown once a new listing, firm or article is sent and waits for review, so the user sees what
 * happened instead of a toast that disappears. [highlight] is the part of [body] painted gold (the
 * "under review" words: gold means waiting). Ways out: [onPrimary] (open what was sent, or the
 * user's list), [onSecondary] (another one), [onHome] and the close button ([onClose], back to where
 * the form was opened from).
 */
@Composable
fun SubmissionSentScreen(
    title: String,
    body: String,
    highlight: String,
    primaryLabel: String,
    onPrimary: () -> Unit,
    secondaryLabel: String,
    onSecondary: () -> Unit,
    onHome: () -> Unit,
    onClose: () -> Unit,
) {
    val c = Aghour.colors
    StatusBarIcons()
    Column(Modifier.fillMaxSize().background(c.page).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp)) {
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.close), tint = c.ink)
            }
        }
        Column(
            Modifier.weight(1f).fillMaxWidth().padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        ) {
            Box(Modifier.size(88.dp).clip(CircleShape).background(c.primary), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Check, contentDescription = null, tint = c.onPrimary, modifier = Modifier.size(48.dp))
            }
            Text(title, color = c.ink, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.asHeading())
            Text(
                buildAnnotatedString {
                    val start = body.indexOf(highlight)
                    append(body)
                    if (start >= 0) addStyle(SpanStyle(color = c.goldInk, fontWeight = FontWeight.Bold), start, start + highlight.length)
                },
                color = c.muted,
                fontSize = 15.sp,
                lineHeight = 27.sp,
                textAlign = TextAlign.Center,
            )
        }
        Column(
            Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            GoldButton(primaryLabel, onPrimary)
            GhostButton(secondaryLabel, onSecondary, height = 50.dp)
            TextButton(onClick = onHome) {
                Icon(Icons.Outlined.Home, contentDescription = null, tint = c.brand, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.back_to_home), color = c.brand, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
