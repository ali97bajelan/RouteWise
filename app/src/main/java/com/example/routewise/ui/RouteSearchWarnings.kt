package com.example.routewise.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.example.routewise.R
import com.example.routewise.routing.LocationJourneyPlan

internal fun LocationJourneyPlan.hasSearchWarnings(includeWalking: Boolean = false): Boolean =
    hasTruncatedMetroSearch || hasReducedShortlist || hasUnconnectedCandidates ||
        (includeWalking && hasIncompleteWalking)

@Composable
internal fun RouteSearchWarnings(plan: LocationJourneyPlan, includeWalking: Boolean = false) {
    Column(
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(RouteWiseSpacing.xs),
    ) {
        if (plan.hasTruncatedMetroSearch) {
            RouteWiseWarningNotice(stringResource(R.string.metro_search_incomplete))
        }
        if (plan.hasReducedShortlist) {
            RouteWiseWarningNotice(stringResource(R.string.metro_shortlist_reduced))
        }
        if (plan.hasUnconnectedCandidates) {
            RouteWiseWarningNotice(
                stringResource(
                    R.string.metro_candidates_unconnected,
                    plan.connectedOrigins, plan.originCandidates,
                    plan.connectedDestinations, plan.destinationCandidates,
                ),
            )
        }
        if (includeWalking && plan.hasIncompleteWalking) {
            RouteWiseWarningNotice(stringResource(R.string.metro_walking_partial))
        }
    }
}
