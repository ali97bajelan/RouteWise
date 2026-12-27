package com.example.routewise.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.routewise.R
import com.example.routewise.data.MetroTimetable
import com.example.routewise.data.TehranMetroSnapshot
import com.example.routewise.data.TehranMetroStation
import com.example.routewise.routing.Coordinate
import com.example.routewise.routing.LocationJourney
import com.example.routewise.routing.LocationJourneyOrder
import com.example.routewise.routing.LocationJourneyPlan
import com.example.routewise.routing.WalkingAvailability
import com.example.routewise.routing.buildRouteSteps
import com.example.routewise.routing.walkingAvailability
import java.time.LocalDateTime

@Composable
internal fun RouteResultsScreen(
    journeys: List<LocationJourney>, selected: LocationJourney?, updating: Boolean, page: RoutePage,
    snapshot: TehranMetroSnapshot, english: Boolean, order: LocationJourneyOrder,
    onOrder: (LocationJourneyOrder) -> Unit, onSelect: (LocationJourney) -> Unit, onPage: (RoutePage) -> Unit,
    origin: Coordinate?, destination: Coordinate?, stations: List<TehranMetroStation>,
    timetable: MetroTimetable?, travelTime: LocalDateTime, holiday: Boolean,
    onSave: () -> Unit, saving: Boolean, saveMessage: Int?, plan: LocationJourneyPlan,
) {
    if (page != RoutePage.COMPARE && selected != null) {
        JourneyDetailsScreen(selected, page, snapshot, english, onPage, origin, destination, stations, onSave, saving, saveMessage, updating)
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize().safeDrawingPadding(),
        contentPadding = PaddingValues(RouteWiseSpacing.lg), verticalArrangement = Arrangement.spacedBy(RouteWiseSpacing.md),
    ) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                RouteWiseTextButton(onClick = { onPage(if (page == RoutePage.COMPARE) RoutePage.EDIT else RoutePage.COMPARE) }) {
                    Text(stringResource(R.string.results_back))
                }
                Column(Modifier.weight(1f)) {
                    Text(stringResource(if (page == RoutePage.COMPARE) R.string.results_compare else R.string.results_journey), style = MaterialTheme.typography.titleLarge)
                    Text(stringResource(R.string.results_options, journeys.size), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (page == RoutePage.COMPARE) RouteWiseTextButton(onClick = { onPage(RoutePage.EDIT) }) { Text(stringResource(R.string.results_edit)) }
            }
        }
        if (page == RoutePage.COMPARE) {
            item {
                RouteWiseWarningNotice(stringResource(R.string.results_notice))
            }
            if (updating) item { RouteSearchProgress() }
            else {
                if (plan.hasTruncatedMetroSearch) item {
                    RouteWiseWarningNotice(stringResource(R.string.metro_search_incomplete))
                }
                if (plan.hasReducedShortlist) item {
                    RouteWiseWarningNotice(stringResource(R.string.metro_shortlist_reduced))
                }
                if (plan.hasUnconnectedCandidates) item {
                    RouteWiseWarningNotice(stringResource(R.string.metro_candidates_unconnected, plan.connectedOrigins, plan.originCandidates,
                        plan.connectedDestinations, plan.destinationCandidates))
                }
                walkingAvailability(journeys).forEach { reason ->
                    item {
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
            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(RouteWiseSpacing.sm)) {
                    LocationJourneyOrder.entries.forEach { value ->
                        RouteWiseFilterChip(selected = order == value, onClick = { onOrder(value) }, label = {
                            Text(stringResource(when (value) {
                                LocationJourneyOrder.ESTIMATED_EFFORT -> R.string.metro_sort_estimated
                                LocationJourneyOrder.LEAST_WALKING -> R.string.metro_sort_walking
                                LocationJourneyOrder.FEWEST_TRANSFERS -> R.string.metro_sort_transfers
                                LocationJourneyOrder.BALANCED -> R.string.metro_sort_balanced
                            }))
                        })
                    }
                }
                Text(stringResource(R.string.metro_sort_scope), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (journeys.isEmpty()) item { Text(stringResource(R.string.metro_no_route)) }
            itemsIndexed(journeys) { index, journey ->
                val steps = remember(journey, snapshot) { buildRouteSteps(journey.metro, snapshot.graph) }
                if (index == 0 && journeys.size > 1) {
                    Text(stringResource(R.string.metro_top_choice), Modifier.padding(bottom = RouteWiseSpacing.xs),
                        style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
                SuggestedRouteCard(journey, steps, snapshot, english, timetable, travelTime, holiday) { onSelect(journey) }
            }
        } else if (selected != null) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(RouteWiseSpacing.sm)) {
                    RouteWiseFilterChip(selected = page == RoutePage.STEPS, onClick = { onPage(RoutePage.STEPS) }, label = { Text(stringResource(R.string.results_steps)) })
                    RouteWiseFilterChip(selected = page == RoutePage.MAP, onClick = { onPage(RoutePage.MAP) }, label = { Text(stringResource(R.string.results_map)) })
                }
            }
            if (page == RoutePage.MAP) item {
                JourneyRouteMap(origin, destination, stations, selected.accessRoute, selected.egressRoute, Modifier.fillMaxWidth().height(420.dp))
            }
            item {
                MetroRouteCard(index = journeys.indexOf(selected) + 1, journey = selected, showBalancedScore = false, balancedScore = null,
                    snapshot = snapshot, english = english, timetable = timetable, travelTime = travelTime, holiday = holiday,
                    selected = false, onSelect = null)
            }
            item {
                Column {
                    Text(stringResource(R.string.saved_metro_save_notice), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    RouteWiseTextButton(onClick = onSave, enabled = !saving && saveMessage != R.string.saved_metro_saved) { Text(stringResource(R.string.saved_metro_save)) }
                    saveMessage?.let { Text(stringResource(it), style = MaterialTheme.typography.bodySmall) }
                }
            }
        }
    }
}

@Composable
internal fun RouteSearchProgress(modifier: Modifier = Modifier) {
    RouteWiseProgress(stringResource(R.string.metro_refining), modifier)
}

