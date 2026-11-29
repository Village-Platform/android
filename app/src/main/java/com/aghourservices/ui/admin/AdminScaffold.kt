package com.aghourservices.ui.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.aghourservices.R
import com.aghourservices.ui.components.ErrorBanner
import com.aghourservices.ui.components.GoldButton
import com.aghourservices.ui.components.MessageBox
import com.aghourservices.ui.components.ScreenTitle
import com.aghourservices.ui.components.SkeletonRows
import com.aghourservices.ui.theme.Aghour

/** Frame shared by the submission forms: title, loading / load error, the [fields], the error banner and save. */
@Composable
fun AdminFormScaffold(
    title: String,
    onBack: () -> Unit,
    loading: Boolean,
    loadError: String?,
    onRetry: () -> Unit,
    error: String?,
    submitting: Boolean,
    onSave: () -> Unit,
    fields: @Composable ColumnScope.() -> Unit,
) {
    Column(Modifier.fillMaxSize().background(Aghour.colors.page).imePadding()) {
        ScreenTitle(title, onBack = onBack)
        when {
            loading -> SkeletonRows(4, Modifier.padding(16.dp))
            loadError != null -> MessageBox(loadError, onRetry = onRetry)
            else -> Column(
                Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                fields()
                ErrorBanner(error)
                GoldButton(stringResource(R.string.save), onSave, loading = submitting)
            }
        }
    }
}

/** Small grey label above a non-text field (chips, segmented control). */
@Composable
fun FieldLabel(text: String) = Text(text, style = MaterialTheme.typography.labelMedium, color = Aghour.colors.muted)

@Composable
fun FieldError(error: Int?) {
    if (error != null) Text(stringResource(error), color = Aghour.colors.bad, style = MaterialTheme.typography.bodySmall)
}
