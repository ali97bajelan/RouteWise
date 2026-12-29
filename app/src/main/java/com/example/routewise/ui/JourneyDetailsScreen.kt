package com.example.routewise.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import com.example.routewise.data.TehranMetroSnapshot
import com.example.routewise.data.TehranMetroStation
import com.example.routewise.routing.CandidateStation
import com.example.routewise.routing.Coordinate
import com.example.routewise.routing.LocationJourney
import com.example.routewise.routing.MetroRouteStep
import com.example.routewise.routing.buildRouteSteps
import kotlin.math.ceil

@Composable
internal fun JourneyDetailsScreen(
    journey: LocationJourney, page: RoutePage, snapshot: TehranMetroSnapshot, english: Boolean,
    onPage: (RoutePage) -> Unit, origin: Coordinate?, destination: Coordinate?, stations: List<TehranMetroStation>,
    routingStations: List<CandidateStation>, originStationId: String?, destinationStationId: String?,
    onSave: () -> Unit, saving: Boolean, saveMessage: Int?, updating: Boolean,
) {
    val steps = remember(journey, snapshot) { buildRouteSteps(journey.metro, snapshot.graph) }
    val startEntrance = journeyMapEntrance(routingStations, journey.pair.originId, origin, originStationId)
    val endEntrance = journeyMapEntrance(routingStations, journey.pair.destinationId, destination, destinationStationId)
    val metroLineSegments = remember(steps, snapshot, startEntrance, endEntrance) {
        buildMetroMapLineSegments(steps, snapshot, startEntrance, endEntrance)
    }
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().safeDrawingPadding().background(colors.surface)) {
        Row(Modifier.fillMaxWidth().background(colors.surfaceContainerLow).padding(horizontal = RouteWiseSpacing.lg, vertical = RouteWiseSpacing.md), verticalAlignment = Alignment.CenterVertically) {
            val backLabel = stringResource(R.string.results_back)
            RouteWiseTextButton(onClick = { onPage(RoutePage.COMPARE) }, modifier = Modifier.size(48.dp).semantics { contentDescription = backLabel }, contentPadding = PaddingValues(0.dp)) {
                Text(if (LocalLayoutDirection.current == LayoutDirection.Rtl) "→" else "←", style = MaterialTheme.typography.titleLarge, color = colors.onSurface)
            }
            Column(Modifier.weight(1f).padding(start = RouteWiseSpacing.sm)) {
                Text(stringResource(R.string.results_journey), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.metro_route_counts, journey.metroStops, journey.metro.transfers), style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            }
            Row(Modifier.background(colors.surfaceContainer, CircleShape).padding(3.dp).selectableGroup()) {
                listOf(RoutePage.STEPS to R.string.results_steps, RoutePage.MAP to R.string.results_map).forEach { (key, label) ->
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
        if (journey.accessRoute?.isMatrixEstimate == true || journey.egressRoute?.isMatrixEstimate == true) {
            RouteWiseWarningNotice(stringResource(R.string.walking_matrix_caveat), Modifier.padding(horizontal = RouteWiseSpacing.lg))
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = RouteWiseSpacing.lg, vertical = RouteWiseSpacing.md), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(RouteWiseSpacing.sm)) {
            val walk = journey.walkingMeters
            val seconds = journey.walkingSeconds
            Text(if (walk != null && seconds != null) stringResource(R.string.results_total_walk, walkingDistanceLabel(walk), ceil(seconds / 60.0).toInt()) else stringResource(R.string.metro_walking_unknown), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(start = RouteWiseSpacing.lg, end = RouteWiseSpacing.lg, top = RouteWiseSpacing.sm, bottom = RouteWiseSpacing.xl), verticalArrangement = Arrangement.spacedBy(RouteWiseSpacing.lg)) {
            if (page == RoutePage.MAP) item {
                JourneyRouteMap(
                    origin = origin,
                    destination = destination,
                    metroStations = stations,
                    accessRoute = journey.accessRoute,
                    egressRoute = journey.egressRoute,
                    modifier = Modifier.fillMaxWidth().height(420.dp),
                    metroLineSegments = metroLineSegments,
                )
            }
            if (page == RoutePage.STEPS) {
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
                SaveJourneyAction(
                    onSave = onSave,
                    saving = saving,
                    message = saveMessage,
                    enabled = !updating || (journey.access != null && journey.egress != null),
                )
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
            Column(Modifier.padding(RouteWiseSpacing.md), verticalArrangement = Arrangement.spacedBy(6.dp), content = content)
        }
    }
}

