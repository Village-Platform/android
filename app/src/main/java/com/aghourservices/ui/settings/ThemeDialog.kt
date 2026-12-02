package com.aghourservices.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BrightnessAuto
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.aghourservices.R
import com.aghourservices.data.analytics.AnalyticsEvent
import com.aghourservices.data.analytics.AnalyticsService
import com.aghourservices.data.settings.SettingsStore
import com.aghourservices.data.settings.ThemeMode
import com.aghourservices.ui.components.MutedText
import com.aghourservices.ui.components.Segmented
import com.aghourservices.ui.components.appContainer
import com.aghourservices.ui.theme.Aghour
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ThemeViewModel(private val settings: SettingsStore, private val analytics: AnalyticsService) : ViewModel() {
    val themeMode: StateFlow<ThemeMode> = settings.themeMode
        .map { it ?: ThemeMode.System }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), settings.themeMode.value ?: ThemeMode.System)

    fun setThemeMode(mode: ThemeMode) {
        if (mode != themeMode.value) analytics.log(AnalyticsEvent.ChangeTheme(mode.name.lowercase()))
        viewModelScope.launch { settings.setThemeMode(mode) }
    }
}

/**
 * Light / dark / follow the phone, opened from the appearance row in حسابي. A choice applies at
 * once (SettingsStore saves it and AghourTheme recomposes), so the button only closes the dialog.
 */
@Composable
fun ThemeDialog(onDismiss: () -> Unit) {
    val container = appContainer()
    val vm: ThemeViewModel = viewModel { ThemeViewModel(container.settings, container.analytics) }
    val mode by vm.themeMode.collectAsStateWithLifecycle()
    val c = Aghour.colors

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        title = { Text(stringResource(R.string.appearance), fontWeight = FontWeight.Bold, color = c.ink) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Segmented(
                    options = listOf(
                        ThemeMode.Light to stringResource(R.string.theme_light),
                        ThemeMode.Dark to stringResource(R.string.theme_dark),
                        ThemeMode.System to stringResource(R.string.theme_system),
                    ),
                    selected = mode,
                    onSelect = vm::setThemeMode,
                    icons = mapOf(
                        ThemeMode.Light to Icons.Outlined.LightMode,
                        ThemeMode.Dark to Icons.Outlined.DarkMode,
                        ThemeMode.System to Icons.Outlined.BrightnessAuto,
                    ),
                )
                MutedText(stringResource(R.string.theme_system_hint))
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.ok), color = c.goldInk) } },
    )
}
