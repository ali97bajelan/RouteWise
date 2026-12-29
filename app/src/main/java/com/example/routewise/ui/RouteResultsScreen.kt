package com.example.routewise.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.example.routewise.R
import com.example.routewise.data.MetroTimetable
import com.example.routewise.data.TehranMetroSnapshot
import com.example.routewise.routing.LocationJourney
import com.example.routewise.routing.LocationJourneyOrder
import com.example.routewise.routing.WalkingAvailability
import com.example.routewise.routing.buildRouteSteps
import com.example.routewise.routing.walkingAvailability
import java.time.LocalDateTime

@Composable
internal fun RouteResultsScreen(
    content: RoutePageContent.Compare,
    journeys: List<LocationJourney>,
    snapshot: TehranMetroSnapshot,
    english: Boolean,
    order: LocationJourneyOrder,
    onOrder: (LocationJourneyOrder) -> Unit,
    onSelect: (LocationJourney) -> Unit,
    onPage: (RoutePage) -> Unit,
    timetable: MetroTimetable?,
    travelTime: LocalDateTime,
    holiday: Boolean,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().safeDrawingPadding(),
        contentPadding = PaddingValues(RouteWiseSpacing.lg), verticalArrangement = Arrangement.spacedBy(RouteWiseSpacing.md),
    ) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                RouteWiseTextButton(onClick = { onPage(RoutePage.EDIT) }) {
                    Text(stringResource(R.string.results_back))
                }
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.results_compare), style = MaterialTheme.typography.titleLarge)
                    Text(stringResource(R.string.results_options, journeys.size), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                RouteWiseTextButton(onClick = { onPage(RoutePage.EDIT) }) { Text(stringResource(R.string.results_edit)) }
            }
        }
        if (content.plan.updating) item { RouteSearchProgress() }
        else {
            if (content.plan.hasSearchWarnings()) item {
                RouteSearchWarnings(content.plan)
            }
            val walkingWarnings = walkingAvailability(journeys)
            if (walkingWarnings.isNotEmpty()) item {
                Column(
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    verticalArrangement = Arrangement.spacedBy(RouteWiseSpacing.xs),
                ) {
                    walkingWarnings.forEach { reason ->
                        val message = when (reason) {
                            WalkingAvailability.MISSING_ENTRANCE -> R.string.compare_walking_missing_entrance
                            WalkingAvailability.NO_ROUTE -> R.string.compare_walking_no_route
                            WalkingAvailability.TEMPORARILY_UNAVAILABLE -> R.string.compare_walking_unavailable
                            WalkingAvailability.OTHER_FAILURE -> R.string.compare_walking_other_failure
                        }
                        RouteWiseWarningNotice(stringResource(message))
                    }
                }
            }
        }
        if (journeys.any { it.accessRoute?.isMatrixEstimate == true || it.egressRoute?.isMatrixEstimate == true }) {
            item { RouteWiseWarningNotice(stringResource(R.string.walking_matrix_caveat)) }
        }
        item {
            RouteOrderSelector(order, onOrder)
        }
        if (journeys.isEmpty()) item { Text(stringResource(R.string.metro_no_route)) }
        content.selected?.takeIf { selected -> journeys.none { it.metro == selected.metro } }?.let { selected ->
            item {
                MetroRouteCard(
                    index = 0,
                    journey = selected,
                    routeLabel = stringResource(R.string.metro_selected_route),
                    showBalancedScore = false,
                    balancedScore = null,
                    snapshot = snapshot,
                    english = english,
                    timetable = timetable,
                    travelTime = travelTime,
                    holiday = holiday,
                    selected = true,
                    onSelect = { onSelect(selected) },
                )
            }
        }
        itemsIndexed(journeys) { index, journey ->
            val steps = remember(journey, snapshot) { buildRouteSteps(journey.metro, snapshot.graph) }
            if (index == 0 && journeys.size > 1) {
                Text(stringResource(R.string.metro_top_choice), Modifier.padding(bottom = RouteWiseSpacing.xs),
                    style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
            SuggestedRouteCard(journey, steps, snapshot, english, timetable, travelTime, holiday) { onSelect(journey) }
        }
    }
}

@Composable
internal fun RouteSearchProgress(modifier: Modifier = Modifier) {
    RouteWiseProgress(stringResource(R.string.metro_refining), modifier)
}
