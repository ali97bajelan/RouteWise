package com.example.routewise.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.stringResource
import com.example.routewise.R

@Composable
internal fun SaveJourneyAction(
    onSave: () -> Unit,
    saving: Boolean,
    message: Int?,
    enabled: Boolean = true,
) {
    Column(verticalArrangement = Arrangement.spacedBy(RouteWiseSpacing.xs)) {
        Text(
            stringResource(R.string.saved_metro_save_notice),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        RouteWiseTextButton(onClick = onSave, enabled = enabled && !saving && message != R.string.saved_metro_saved) {
            Text(stringResource(R.string.saved_metro_save))
        }
        message?.let {
            when (it) {
                R.string.saved_metro_error -> RouteWiseErrorText(stringResource(it))
                R.string.saved_metro_limit -> RouteWiseWarningBadge(
                    stringResource(it),
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
                else -> RouteWiseStatusText(stringResource(it))
            }
        }
    }
}
