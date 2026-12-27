package com.example.routewise.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.routewise.R
import com.example.routewise.data.MetroTimetable
import com.example.routewise.data.TehranMetroSnapshot
import com.example.routewise.data.TehranMetroStation
import com.example.routewise.routing.Coordinate
import com.example.routewise.routing.LocationJourney
import com.example.routewise.routing.LocationJourneyOrder
import com.example.routewise.routing.LocationJourneyPlan
import com.example.routewise.routing.MetroRouteStep
import com.example.routewise.routing.WalkingAvailability
import com.example.routewise.routing.buildRouteSteps
import com.example.routewise.routing.walkingAvailability
import java.time.LocalDateTime
import kotlin.math.ceil

@Composable
internal fun RouteResultsScreen(
    journeys: List<LocationJourney>, selected: LocationJourney?, updating: Boolean, page: String,
    snapshot: TehranMetroSnapshot, english: Boolean, order: LocationJourneyOrder,
    onOrder: (LocationJourneyOrder) -> Unit, onSelect: (LocationJourney) -> Unit, onPage: (String) -> Unit,
    origin: Coordinate?, destination: Coordinate?, stations: List<TehranMetroStation>,
    timetable: MetroTimetable?, travelTime: LocalDateTime, holiday: Boolean,
    onSave: () -> Unit, saving: Boolean, saveMessage: Int?, plan: LocationJourneyPlan,
) {
    if (page != "compare" && selected != null) {
        JourneyDetailsScreen(selected, page, snapshot, english, onPage, origin, destination, stations, onSave, saving, saveMessage, updating)
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize().safeDrawingPadding(),
        contentPadding = PaddingValues(RouteWiseSpacing.lg), verticalArrangement = Arrangement.spacedBy(RouteWiseSpacing.md),
    ) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                RouteWiseTextButton(onClick = { onPage(if (page == "compare") "edit" else "compare") }) {
                    Text(stringResource(R.string.results_back))
                }
                Column(Modifier.weight(1f)) {
                    Text(stringResource(if (page == "compare") R.string.results_compare else R.string.results_journey), style = MaterialTheme.typography.titleLarge)
                    Text(stringResource(R.string.results_options, journeys.size), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (page == "compare") RouteWiseTextButton(onClick = { onPage("edit") }) { Text(stringResource(R.string.results_edit)) }
            }
        }
        if (page == "compare") {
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
                    RouteWiseFilterChip(selected = page == "steps", onClick = { onPage("steps") }, label = { Text(stringResource(R.string.results_steps)) })
                    RouteWiseFilterChip(selected = page == "map", onClick = { onPage("map") }, label = { Text(stringResource(R.string.results_map)) })
                }
            }
            if (page == "map") item {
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
private fun RouteSearchProgress(modifier: Modifier = Modifier) {
    RouteWiseProgress(stringResource(R.string.metro_refining), modifier)
}

@Composable
private fun JourneyDetailsScreen(
    journey: LocationJourney, page: String, snapshot: TehranMetroSnapshot, english: Boolean,
    onPage: (String) -> Unit, origin: Coordinate?, destination: Coordinate?, stations: List<TehranMetroStation>,
    onSave: () -> Unit, saving: Boolean, saveMessage: Int?, updating: Boolean,
) {
    val steps = remember(journey, snapshot) { buildRouteSteps(journey.metro, snapshot.graph) }
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().safeDrawingPadding().background(colors.surface)) {
        Row(Modifier.fillMaxWidth().background(colors.surfaceContainerLow).padding(horizontal = RouteWiseSpacing.lg, vertical = RouteWiseSpacing.md), verticalAlignment = Alignment.CenterVertically) {
            val backLabel = stringResource(R.string.results_back)
            RouteWiseTextButton(onClick = { onPage("compare") }, modifier = Modifier.size(48.dp).semantics { contentDescription = backLabel }, contentPadding = PaddingValues(0.dp)) {
                Text(if (LocalLayoutDirection.current == LayoutDirection.Rtl) "→" else "←", style = MaterialTheme.typography.titleLarge, color = colors.onSurface)
            }
            Column(Modifier.weight(1f).padding(start = RouteWiseSpacing.sm)) {
                Text(stringResource(R.string.results_journey), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.metro_route_counts, journey.metroStops, journey.metro.transfers), style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            }
            Row(Modifier.background(colors.surfaceContainer, CircleShape).padding(3.dp).selectableGroup()) {
                listOf("steps" to R.string.results_steps, "map" to R.string.results_map).forEach { (key, label) ->
                    Surface(
                        modifier = Modifier.selectable(selected = page == key, role = Role.Tab, onClick = { onPage(key) }),
                        shape = CircleShape,
                        color = if (page == key) colors.primary else Color.Transparent,
                    ) {
                        Box(Modifier.heightIn(min = RouteWiseMinimumTouchTarget).widthIn(min = RouteWiseMinimumTouchTarget).padding(horizontal = RouteWiseSpacing.md), contentAlignment = Alignment.Center) {
                            Text(stringResource(label), style = MaterialTheme.typography.labelSmall, color = if (page == key) colors.onPrimary else colors.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        if (updating) RouteSearchProgress(Modifier.padding(horizontal = RouteWiseSpacing.lg))
        Row(Modifier.fillMaxWidth().padding(horizontal = RouteWiseSpacing.lg, vertical = RouteWiseSpacing.md), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(RouteWiseSpacing.sm)) {
            val walk = journey.walkingMeters
            val seconds = journey.walkingSeconds
            Text(if (walk != null && seconds != null) stringResource(R.string.results_total_walk, walkingDistanceLabel(walk), ceil(seconds / 60.0).toInt()) else stringResource(R.string.metro_walking_unknown), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            RouteWiseWarningBadge(stringResource(R.string.results_wait_unknown))
        }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(start = RouteWiseSpacing.lg, end = RouteWiseSpacing.lg, top = RouteWiseSpacing.sm, bottom = RouteWiseSpacing.xl), verticalArrangement = Arrangement.spacedBy(RouteWiseSpacing.lg)) {
            if (page == "map") item {
                JourneyRouteMap(origin, destination, stations, journey.accessRoute, journey.egressRoute, Modifier.fillMaxWidth().height(420.dp))
            }
            if (page == "steps") {
                if ((!updating || journey.access != null) && journey.access.shouldDisplayWalkingLeg()) item {
                    JourneyTimelineItem("🚶", colors.onSurfaceVariant, true) {
                        WalkingLegSummary(stringResource(R.string.walking_access_title, stationName(snapshot.stations.getValue(journey.pair.originId), english)), journey.access)
                    }
                }
                itemsIndexed(steps) { _, step ->
                    when (step) {
                        is MetroRouteStep.Ride -> {
                            val line = snapshot.lines.getValue(step.pattern.lineId)
                            JourneyTimelineItem(line.code, metroLineColor(line), true, lineBadge = true) {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Text(stringResource(R.string.detail_ride_toward, line.code, stationName(snapshot.stations.getValue(step.stationIds.last()), english)), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                                    Text(stringResource(R.string.detail_stops, step.stationIds.size - 1), style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                                }
                                RouteWiseWarningBadge(stringResource(R.string.results_wait_unknown))
                                Text(step.stationIds.joinToString(" · ") { stationName(snapshot.stations.getValue(it), english) }, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                            }
                        }
                        is MetroRouteStep.Transfer -> JourneyTimelineItem("⇄", colors.primary, true, true) {
                            Text(stringResource(R.string.results_transfer_at, stationName(snapshot.stations.getValue(step.fromStationId), english)), style = MaterialTheme.typography.titleSmall)
                            Text(if (step.fromStationId == step.toStationId) stringResource(R.string.metro_transfer_step, stationName(snapshot.stations.getValue(step.fromStationId), english), snapshot.lines.getValue(step.fromLineId).code, snapshot.lines.getValue(step.toLineId).code) else stringResource(R.string.metro_transfer_between_stations, snapshot.lines.getValue(step.fromLineId).code, stationName(snapshot.stations.getValue(step.fromStationId), english), snapshot.lines.getValue(step.toLineId).code, stationName(snapshot.stations.getValue(step.toStationId), english)), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                        }
                    }
                }
                if ((!updating || journey.egress != null) && journey.egress.shouldDisplayWalkingLeg()) item {
                    JourneyTimelineItem("⌖", colors.primary, false) {
                        WalkingLegSummary(stringResource(R.string.walking_egress_title, stationName(snapshot.stations.getValue(journey.pair.destinationId), english)), journey.egress)
                    }
                }
            }
            item {
                Column {
                    Text(stringResource(R.string.saved_metro_save_notice), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    val waitingForLeg = updating && (journey.access == null || journey.egress == null)
                    RouteWiseTextButton(
                        onClick = onSave,
                        enabled = !waitingForLeg && !saving && saveMessage != R.string.saved_metro_saved,
                    ) { Text(stringResource(R.string.saved_metro_save)) }
                    saveMessage?.let { Text(stringResource(it), style = MaterialTheme.typography.bodySmall) }
                }
            }
        }
    }
}

@Composable
private fun JourneyTimelineItem(badge: String, accent: Color, connected: Boolean, transfer: Boolean = false, lineBadge: Boolean = false, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(RouteWiseSpacing.md)) {
        Column(Modifier.width(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(32.dp).background(accent, CircleShape), contentAlignment = Alignment.Center) {
                Text(badge, style = if (lineBadge) RouteWiseMonoSmall else MaterialTheme.typography.labelSmall, color = routeWiseOnAccent(accent))
            }
            if (connected) Box(Modifier.padding(top = RouteWiseSpacing.xs).width(3.dp).height(48.dp).background(accent))
        }
        Surface(Modifier.weight(1f), shape = MaterialTheme.shapes.medium, color = if (transfer) colors.surfaceContainer else colors.surfaceContainerLow, border = BorderStroke(1.dp, if (transfer) colors.primary else colors.outlineVariant)) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp), content = content)
        }
    }
}

