package com.example.routewise.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.clearAndSetSemantics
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
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = RouteWiseSpacing.lg, vertical = RouteWiseSpacing.sm), verticalAlignment = Alignment.CenterVertically) {
                RouteWiseTextButton(onClick = { onPage(RoutePage.EDIT) }) { Text(stringResource(R.string.results_back)) }
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.results_compare), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.results_options, journeys.size), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                RouteWiseTextButton(onClick = { onPage(RoutePage.EDIT) }) { Text(stringResource(R.string.results_edit)) }
            }
        }
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(RouteWiseSpacing.lg), verticalArrangement = Arrangement.spacedBy(RouteWiseSpacing.md),
        ) {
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
            item {
                RouteOrderSelector(order, onOrder)
            }
            item { RouteComparisonAssumptions() }
            if (!content.plan.updating && journeys.any { it.metroSeconds == null }) {
                item { RouteWiseWarningNotice(stringResource(R.string.metro_interval_unavailable)) }
            }
            if (journeys.isEmpty()) item { Text(stringResource(R.string.metro_no_route)) }
            content.selected?.takeIf { selected -> journeys.none { it.metro == selected.metro } }?.let { selected ->
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(RouteWiseSpacing.xs)) {
                        Text(stringResource(R.string.metro_selected_route), style = MaterialTheme.typography.labelLarge)
                        val steps = remember(selected, snapshot) { buildRouteSteps(selected.metro, snapshot.graph) }
                        SuggestedRouteCard(selected, steps, snapshot, english, timetable, travelTime, holiday, highlighted = true) { onSelect(selected) }
                    }
                }
            }
            itemsIndexed(journeys) { index, journey ->
                val steps = remember(journey, snapshot) { buildRouteSteps(journey.metro, snapshot.graph) }
                SuggestedRouteCard(journey, steps, snapshot, english, timetable, travelTime, holiday, highlighted = index == 0) { onSelect(journey) }
            }
        }
    }
}

@Composable
private fun RouteComparisonAssumptions() {
    var expanded by remember { mutableStateOf(false) }
    Surface(onClick = { expanded = !expanded }, shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Column(Modifier.fillMaxWidth().padding(RouteWiseSpacing.md), verticalArrangement = Arrangement.spacedBy(RouteWiseSpacing.sm)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(RouteWiseSpacing.sm), verticalAlignment = Alignment.CenterVertically) {
                Text("ⓘ", modifier = Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
                Text(stringResource(R.string.results_assumptions), Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(stringResource(if (expanded) R.string.results_hide_details else R.string.results_details), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
            }
            if (expanded) {
                Text(stringResource(R.string.timetable_transfer_estimate), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(stringResource(R.string.results_station_access_assumption), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(stringResource(R.string.metro_sort_scope), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
internal fun RouteSearchProgress(modifier: Modifier = Modifier) {
    RouteWiseProgress(stringResource(R.string.metro_refining), modifier)
}
