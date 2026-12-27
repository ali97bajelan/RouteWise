package com.example.routewise.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

@Composable
internal fun RouteWiseWarningNotice(message: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = RouteWiseWarningColors.container,
        border = BorderStroke(1.dp, RouteWiseWarningColors.border),
    ) {
        Text(
            text = message,
            modifier = Modifier.fillMaxWidth().padding(RouteWiseSpacing.lg),
            color = RouteWiseWarningColors.onContainer,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
internal fun RouteWiseWarningBadge(message: String, modifier: Modifier = Modifier) {
    Surface(modifier = modifier, shape = MaterialTheme.shapes.extraSmall, color = RouteWiseWarningColors.container) {
        Text(
            text = message,
            modifier = Modifier.padding(horizontal = RouteWiseSpacing.sm, vertical = RouteWiseSpacing.xs),
            color = RouteWiseWarningColors.onContainer,
            style = MaterialTheme.typography.labelSmall,
        )
    }
}

@Composable
internal fun RouteWiseErrorText(message: String, modifier: Modifier = Modifier) {
    Text(
        text = message,
        modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.error,
    )
}

@Composable
internal fun RouteWiseStatusText(message: String, modifier: Modifier = Modifier) {
    Text(
        text = message,
        modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
internal fun RouteWiseProgress(
    message: String,
    modifier: Modifier = Modifier,
    action: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(RouteWiseSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircularProgressIndicator(Modifier.size(24.dp), color = MaterialTheme.colorScheme.secondary, strokeWidth = 2.dp)
        Text(message, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        action()
    }
}
