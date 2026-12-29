package com.example.routewise.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.routewise.R
import com.example.routewise.routing.WalkingError
import com.example.routewise.routing.WalkingRoute
import com.example.routewise.routing.WalkingRouteResult
import kotlin.math.ceil
import kotlin.math.roundToInt

@Composable
internal fun WalkingRoutesSummary(
    access: WalkingRouteResult?,
    egress: WalkingRouteResult?,
    originStationName: String,
    destinationStationName: String,
) {
    val uriHandler = LocalUriHandler.current
    val showAccess = access.shouldDisplayWalkingLeg()
    val showEgress = egress.shouldDisplayWalkingLeg()
    if (!showAccess && !showEgress) return
    RouteWiseCard {
        Column(
            modifier = Modifier.fillMaxWidth().padding(RouteWiseSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(RouteWiseSpacing.md),
        ) {
            Text(stringResource(R.string.walking_routes_title), style = MaterialTheme.typography.titleMedium)
            if (showAccess) {
                WalkingLegSummary(
                    label = stringResource(R.string.walking_access_title, originStationName),
                    result = access,
                )
            }
            if (showEgress) {
                WalkingLegSummary(
                    label = stringResource(R.string.walking_egress_title, destinationStationName),
                    result = egress,
                )
            }
            Text(
                stringResource(R.string.walking_snap_and_access_caveat),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                stringResource(if (com.example.routewise.BuildConfig.VALHALLA_BASE_URL.isNotBlank()) R.string.walking_valhalla_attribution else R.string.walking_attribution),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(RouteWiseSpacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RouteWiseTextButton(
                    onClick = { uriHandler.openUri("https://www.openstreetmap.org/copyright") },
                    contentPadding = PaddingValues(horizontal = RouteWiseSpacing.sm),
                ) {
                    Text(stringResource(R.string.walking_openstreetmap))
                }
                RouteWiseTextButton(
                    onClick = { uriHandler.openUri("https://www.openstreetmap.org/edit") },
                    contentPadding = PaddingValues(horizontal = RouteWiseSpacing.sm),
                ) {
                    Text(stringResource(R.string.walking_fix_map))
                }
            }
        }
    }
}

internal fun WalkingRouteResult?.shouldDisplayWalkingLeg(): Boolean =
    this !is WalkingRouteResult.Success || route.hasVisibleWalkingDistance()

internal fun WalkingRoute.hasVisibleWalkingDistance(): Boolean = leg.distanceMeters.roundToInt() > 0

@Composable
internal fun WalkingLegSummary(label: String, result: WalkingRouteResult?) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        when (result) {
            null -> Text(
                stringResource(R.string.walking_no_mapped_entrance),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            is WalkingRouteResult.Success -> Text(
                stringResource(
                    R.string.walking_route_measure,
                    ceil(result.route.leg.durationSeconds / 60.0).toInt(),
                    result.route.leg.distanceMeters.roundToInt(),
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            WalkingRouteResult.NoRoute -> RouteWiseErrorText(stringResource(R.string.walking_no_route))
            is WalkingRouteResult.Failure -> RouteWiseErrorText(stringResource(walkingErrorMessage(result.error)))
        }
    }
}

private fun walkingErrorMessage(error: WalkingError): Int = when (error) {
    WalkingError.RateLimited -> R.string.walking_rate_limited
    WalkingError.SnapLimitExceeded -> R.string.walking_snap_too_far
    WalkingError.SnapEvidenceMissing,
    WalkingError.SnapValidationLimitExceeded -> R.string.walking_snap_unverified
    WalkingError.Unavailable,
    WalkingError.NetworkFailure,
    WalkingError.TimedOut,
    WalkingError.Unauthorized,
    WalkingError.Unsupported -> R.string.walking_service_unavailable
    WalkingError.InvalidRequest,
    WalkingError.InvalidResponse,
    WalkingError.ResponseTooLarge,
    WalkingError.FallbackLimitExceeded -> R.string.walking_invalid_response
}

