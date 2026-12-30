package com.example.routewise.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.routewise.R
import com.example.routewise.data.ESTIMATED_TRANSFER_MINUTES
import com.example.routewise.data.MetroTimetable
import com.example.routewise.data.TehranMetroSnapshot
import com.example.routewise.data.findFirstTrip
import com.example.routewise.data.findTrip
import com.example.routewise.data.platformReadyAt
import com.example.routewise.data.destinationArrivalAt
import com.example.routewise.data.stationAccessMinutes
import com.example.routewise.routing.LocationJourney
import com.example.routewise.routing.MetroEdge
import com.example.routewise.routing.MetroGraph
import com.example.routewise.routing.MetroPath
import com.example.routewise.routing.MetroRouteStep
import com.example.routewise.routing.WalkingRoute
import com.example.routewise.routing.buildRouteSteps
import java.time.Duration
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.ceil
import kotlin.math.roundToInt

private data class ComparisonStation(val id: String, val incomingLine: String?, val outgoingLine: String?)

private data class StationBadgeColors(val first: Color, val second: Color, val text: Color)

private fun stationBadgeColors(first: Color, second: Color): StationBadgeColors {
    val darkest = minOf(first.luminance(), second.luminance())
    val brightest = maxOf(first.luminance(), second.luminance())
    if ((darkest + 0.05f) / 0.05f >= 4.5f) return StationBadgeColors(first, second, Color.Black)
    if (1.05f / (brightest + 0.05f) >= 4.5f) return StationBadgeColors(first, second, Color.White)

    fun darkenForWhite(color: Color): Color {
        var low = 0f
        var high = 1f
        repeat(12) {
            val alpha = (low + high) / 2f
            val adjusted = Color.Black.copy(alpha = alpha).compositeOver(color)
            if (1.05f / (adjusted.luminance() + 0.05f) >= 4.5f) high = alpha else low = alpha
        }
        return Color.Black.copy(alpha = high).compositeOver(color)
    }
    return StationBadgeColors(darkenForWhite(first), darkenForWhite(second), Color.White)
}

@Composable
internal fun SuggestedRouteCard(
    journey: LocationJourney,
    steps: List<MetroRouteStep>,
    snapshot: TehranMetroSnapshot,
    english: Boolean,
    timetable: MetroTimetable?,
    travelTime: LocalDateTime,
    holiday: Boolean,
    highlighted: Boolean = false,
    onClick: () -> Unit,
) {
    val transfers = steps.filterIsInstance<MetroRouteStep.Transfer>()
    val readyAt = platformReadyAt(travelTime, journey.accessRoute?.leg?.durationSeconds, journey.pair.originId)
    val scheduled = readyAt?.takeIf { it.toLocalDate() == travelTime.toLocalDate() }
        ?.let { timetable?.findTrip(journey.metro, it, holiday) }
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(Modifier.fillMaxWidth()) {
            Column(
                Modifier.weight(1f).padding(RouteWiseSpacing.lg),
                verticalArrangement = Arrangement.spacedBy(RouteWiseSpacing.sm),
            ) {
                val resources = LocalContext.current.resources
                val transferLabel = resources.getQuantityString(R.plurals.results_transfer_count, journey.metro.transfers, journey.metro.transfers)
                val stopLabel = resources.getQuantityString(R.plurals.results_stop_count, journey.metroStops, journey.metroStops)
                val distance = journey.walkingMeters?.let { walkingDistanceLabel(it) }
                val minutes = displayedWalkingTotalMinutes(
                    journey.accessRoute?.leg?.durationSeconds,
                    journey.egressRoute?.leg?.durationSeconds,
                )
                val walking = if (distance != null && minutes != null) stringResource(R.string.results_walk_compact, distance, minutes)
                    else if (distance != null) stringResource(R.string.route_total_walking, distance)
                    else stringResource(R.string.metro_walking_unknown)
                val arrival = scheduled?.let { trip ->
                    journey.egressRoute?.leg?.durationSeconds?.let { seconds ->
                        destinationArrivalAt(trip.alightAt, seconds, journey.pair.destinationId)
                    }
                }
                val timing = arrival?.let {
                    val format = DateTimeFormatter.ofPattern("HH:mm")
                    val duration = ceil(Duration.between(travelTime, it).seconds / 60.0).toInt()
                    stringResource(R.string.results_journey_time_compact, travelTime.format(format), it.format(format), duration)
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("$transferLabel · $stopLabel", Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Start)
                    Text(listOfNotNull(timing, walking).joinToString(" · "), Modifier.fillMaxWidth(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Start)
                }
                RouteDurationBar(journey, snapshot, timetable, readyAt, holiday, scheduled != null)
                val rides = steps.filterIsInstance<MetroRouteStep.Ride>()
                val stations = buildList {
                    add(ComparisonStation(journey.pair.originId, rides.firstOrNull()?.pattern?.lineId, null))
                    transfers.forEach { transfer ->
                        add(ComparisonStation(transfer.fromStationId, transfer.fromLineId, transfer.toLineId))
                        if (transfer.toStationId != transfer.fromStationId) {
                            add(ComparisonStation(transfer.toStationId, transfer.fromLineId, transfer.toLineId))
                        }
                    }
                    add(ComparisonStation(journey.pair.destinationId, rides.lastOrNull()?.pattern?.lineId, null))
                }.fold(mutableListOf<ComparisonStation>()) { result, station ->
                    if (result.lastOrNull()?.id == station.id) {
                        if (station.outgoingLine != null) result[result.lastIndex] = station
                    } else result.add(station)
                    result
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    journey.accessRoute?.takeIf { it.hasVisibleWalkingDistance() }?.let { CompactWalkingChip(it) }
                    stations.forEachIndexed { index, station ->
                        if (index > 0) Text(if (LocalLayoutDirection.current == LayoutDirection.Rtl) "←" else "→", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        val fallback = MaterialTheme.colorScheme.surfaceContainerHigh
                        val incoming = station.incomingLine?.let { snapshot.lines[it] }?.let { metroLineColor(it) } ?: fallback
                        val outgoing = station.outgoingLine?.let { snapshot.lines[it] }?.let { metroLineColor(it) } ?: incoming
                        val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
                        val first = if (rtl) outgoing else incoming
                        val second = if (rtl) incoming else outgoing
                        val name = stationName(snapshot.stations.getValue(station.id), english)
                        if (station.outgoingLine != null) {
                            val background = Brush.horizontalGradient(0f to first, 0.5f to first, 0.5f to second, 1f to second)
                            val outlineWidth = with(LocalDensity.current) { 2.dp.toPx() }
                            Box(Modifier.background(background, CircleShape)
                                .padding(horizontal = RouteWiseSpacing.sm, vertical = RouteWiseSpacing.xs)) {
                                Text(name, Modifier.clearAndSetSemantics {}, color = Color.Black,
                                    style = MaterialTheme.typography.labelSmall.copy(drawStyle = Stroke(width = outlineWidth)))
                                Text(name, color = Color.White, style = MaterialTheme.typography.labelSmall)
                            }
                        } else {
                            val colors = stationBadgeColors(first, second)
                            Text(name, Modifier.background(colors.first, CircleShape)
                                .padding(horizontal = RouteWiseSpacing.sm, vertical = RouteWiseSpacing.xs),
                                color = colors.text, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    journey.egressRoute?.takeIf { it.hasVisibleWalkingDistance() }?.let { CompactWalkingChip(it) }
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(RouteWiseSpacing.sm), verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
                    Text(stringResource(R.string.results_view_steps), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

internal data class DurationBarSegment(val seconds: Double, val lineId: String? = null)

/** Uses the same timetable connection as the card, or typical timetable intervals. */
internal fun durationBarSegments(
    journey: LocationJourney,
    graph: MetroGraph,
    timetable: MetroTimetable?,
    readyAt: LocalDateTime?,
    holiday: Boolean,
    useTimetable: Boolean,
): List<DurationBarSegment>? {
    val access = journey.accessRoute?.leg?.durationSeconds ?: return null
    val egress = journey.egressRoute?.leg?.durationSeconds ?: return null
    val segments = mutableListOf(DurationBarSegment(access))
    var nextReady = readyAt
    val rideEdges = mutableListOf<MetroEdge>()
    fun addRide(): Boolean {
        if (rideEdges.isEmpty()) return false
        val lineId = graph.patterns.getValue(rideEdges.first().from.patternId).lineId
        val seconds = if (useTimetable) {
            val trip = timetable?.findFirstTrip(MetroPath(rideEdges.toList()), nextReady ?: return false, holiday) ?: return false
            nextReady = trip.alightAt.plusMinutes(ESTIMATED_TRANSFER_MINUTES)
            Duration.between(trip.boardAt, trip.alightAt).seconds.toDouble()
        } else {
            rideEdges.sumOf { edge ->
                timetable?.intervalSeconds(edge as MetroEdge.Ride)?.toDouble() ?: return false
            }
        }
        segments += DurationBarSegment(seconds, lineId)
        rideEdges.clear()
        return true
    }
    journey.metro.edges.forEach { edge ->
        when (edge) {
            is MetroEdge.Ride -> rideEdges += edge
            is MetroEdge.Transfer -> if (!addRide()) return null
        }
    }
    if (!addRide()) return null
    segments += DurationBarSegment(egress)
    return segments.filter { it.seconds > 0 }
}

@Composable
private fun RouteDurationBar(
    journey: LocationJourney,
    snapshot: TehranMetroSnapshot,
    timetable: MetroTimetable?,
    readyAt: LocalDateTime?,
    holiday: Boolean,
    useTimetable: Boolean,
) {
    val segments = remember(journey, snapshot, timetable, readyAt, holiday, useTimetable) {
        durationBarSegments(journey, snapshot.graph, timetable, readyAt, holiday, useTimetable)
    } ?: return
    if (segments.isEmpty()) return
    val descriptions = mutableListOf<String>()
    for (segment in segments) {
        val minutes = ceil(segment.seconds / 60.0).toInt()
        val line = segment.lineId?.let(snapshot.lines::get)
        descriptions += if (line == null) stringResource(R.string.results_duration_walk, minutes)
        else stringResource(R.string.results_duration_line, line.code, minutes)
    }
    val description = descriptions.joinToString(" · ")
    val estimateLabel = stringResource(if (useTimetable) R.string.results_duration_scheduled else R.string.results_duration_proxy)
    Row(
        modifier = Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = "$estimateLabel: $description" },
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        segments.forEach { segment ->
            val color = segment.lineId?.let(snapshot.lines::get)?.let { metroLineColor(it) }
                ?: MaterialTheme.colorScheme.onSurfaceVariant
            Box(Modifier.weight(segment.seconds.toFloat()).height(5.dp).background(color, CircleShape))
        }
    }
    if (!useTimetable) {
        Text(estimateLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

internal fun displayedWalkingMinutes(seconds: Double): Int = ceil(seconds / 60.0).toInt()

internal fun displayedWalkingTotalMinutes(accessSeconds: Double?, egressSeconds: Double?): Int? =
    if (accessSeconds == null || egressSeconds == null) null
    else displayedWalkingMinutes(accessSeconds) + displayedWalkingMinutes(egressSeconds)

@Composable
private fun CompactWalkingChip(route: WalkingRoute) {
    val distance = walkingDistanceLabel(route.leg.distanceMeters)
    val minutes = displayedWalkingMinutes(route.leg.durationSeconds)
    val description = stringResource(R.string.results_walk_leg, distance, minutes)
    Surface(shape = MaterialTheme.shapes.extraSmall, color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Row(
            Modifier.clearAndSetSemantics { contentDescription = description }.padding(horizontal = RouteWiseSpacing.sm, vertical = RouteWiseSpacing.xs),
            horizontalArrangement = Arrangement.spacedBy(RouteWiseSpacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(painterResource(R.drawable.ic_route_walk), contentDescription = null, modifier = Modifier.size(12.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(distance, style = MaterialTheme.typography.labelSmall)
            Icon(painterResource(R.drawable.ic_route_clock), contentDescription = null, modifier = Modifier.size(12.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(stringResource(R.string.results_walk_minutes, minutes), style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
internal fun MetroRouteCard(
    index: Int,
    journey: LocationJourney,
    routeLabel: String? = null,
    showBalancedScore: Boolean,
    balancedScore: Double?,
    snapshot: TehranMetroSnapshot,
    english: Boolean,
    timetable: MetroTimetable?,
    travelTime: LocalDateTime,
    holiday: Boolean,
    selected: Boolean,
    onSelect: (() -> Unit)?,
) {
    val path = journey.metro
    val steps = remember(path, snapshot) { buildRouteSteps(path, snapshot.graph) }
    val from = stationName(snapshot.stations.getValue(journey.pair.originId), english)
    val to = stationName(snapshot.stations.getValue(journey.pair.destinationId), english)

    Surface(
        modifier = Modifier.fillMaxWidth().then(
            if (onSelect != null) Modifier.selectable(selected = selected, onClick = onSelect, role = Role.RadioButton) else Modifier,
        ),
        shape = MaterialTheme.shapes.medium,
        color = if (selected) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            if (selected) 2.dp else 1.dp,
            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        ),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(RouteWiseSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(RouteWiseSpacing.xs)) {
                Text(routeLabel ?: stringResource(R.string.metro_route_option, index), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.route_stations, from, to), style = MaterialTheme.typography.bodyMedium)
                val accessSeconds = journey.accessRoute?.leg?.durationSeconds
                val egressSeconds = journey.egressRoute?.leg?.durationSeconds
                val readyAt = platformReadyAt(travelTime, accessSeconds, journey.pair.originId)
                val scheduled = if (readyAt != null && readyAt.toLocalDate() == travelTime.toLocalDate()) {
                    timetable?.findTrip(path, readyAt, holiday)
                } else null
                val firstTrip = if (scheduled == null) {
                    readyAt?.takeIf { path.transfers > 0 && it.toLocalDate() == travelTime.toLocalDate() }
                        ?.let { timetable?.findFirstTrip(path, it, holiday) }
                } else null
                RouteTimetableSummary(scheduled, firstTrip, journey.metro.transfers, stationAccessMinutes(journey.pair.originId), stationAccessMinutes(journey.pair.destinationId))
                if (scheduled != null) {
                    if (egressSeconds != null) {
                        val arrival = destinationArrivalAt(scheduled.alightAt, egressSeconds, journey.pair.destinationId)!!.let {
                            if (it.second == 0 && it.nano == 0) it else it.plusMinutes(1).withSecond(0).withNano(0)
                        }
                        Text(stringResource(R.string.timetable_arrival, arrival.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))), style = MaterialTheme.typography.titleMedium)
                    } else RouteWiseWarningBadge(stringResource(R.string.timetable_walking_unknown))
                }
                Text(
                    stringResource(R.string.metro_route_counts, journey.metroStops, path.transfers),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    journey.walkingSeconds?.let { seconds ->
                        stringResource(R.string.metro_walking_time, ceil(seconds / 60.0).toInt())
                    } ?: stringResource(R.string.metro_walking_time_unknown),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    journey.rankingSeconds?.let { seconds ->
                        stringResource(R.string.metro_effort_score, ceil(seconds / 60.0).toInt())
                    } ?: stringResource(R.string.metro_effort_score_unknown),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (showBalancedScore) {
                    Text(
                        balancedScore?.let { score ->
                            stringResource(R.string.metro_balanced_score, (score * 100).roundToInt())
                        } ?: stringResource(R.string.metro_balanced_score_unknown),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                val walking = journey.walkingMeters
                if (walking == null || walking.roundToInt() > 0) {
                    Text(
                        if (walking == null) stringResource(R.string.metro_walking_unknown)
                        else stringResource(R.string.route_total_walking, walkingDistanceLabel(walking)),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                journey.accessRoute?.takeIf { it.hasVisibleWalkingDistance() }?.let {
                    WalkingLegChip(it, MaterialTheme.colorScheme.secondary)
                }
                steps.forEach { step ->
                    when (step) {
                        is MetroRouteStep.Ride -> {
                            RouteLineChip(snapshot.lines.getValue(step.pattern.lineId))
                        }
                        is MetroRouteStep.Transfer -> {
                            TransferLegChip(stationName(snapshot.stations.getValue(step.fromStationId), english))
                        }
                    }
                }
                journey.egressRoute?.takeIf { it.hasVisibleWalkingDistance() }?.let {
                    WalkingLegChip(it, MaterialTheme.colorScheme.primary)
                }
            }

            if (journey.access.shouldDisplayWalkingLeg()) {
                WalkingLegSummary(
                    label = stringResource(R.string.walking_access_title, from),
                    result = journey.access,
                )
            }
            steps.forEach { step ->
                when (step) {
                    is MetroRouteStep.Ride -> {
                        Column(verticalArrangement = Arrangement.spacedBy(RouteWiseSpacing.xs)) {
                            Text(
                                stringResource(R.string.metro_ride_step, snapshot.lines.getValue(step.pattern.lineId).code),
                                style = MaterialTheme.typography.labelLarge,
                            )
                            Text(
                                step.stationIds.joinToString(
                                    if (LocalLayoutDirection.current == LayoutDirection.Rtl) "  ←  " else "  →  ",
                                ) {
                                    stationName(snapshot.stations.getValue(it), english)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    is MetroRouteStep.Transfer -> Text(
                        if (step.fromStationId == step.toStationId) {
                            stringResource(
                                R.string.metro_transfer_step,
                                stationName(snapshot.stations.getValue(step.fromStationId), english),
                                snapshot.lines.getValue(step.fromLineId).code,
                                snapshot.lines.getValue(step.toLineId).code,
                            )
                        } else {
                            stringResource(
                                R.string.metro_transfer_between_stations,
                                snapshot.lines.getValue(step.fromLineId).code,
                                stationName(snapshot.stations.getValue(step.fromStationId), english),
                                snapshot.lines.getValue(step.toLineId).code,
                                stationName(snapshot.stations.getValue(step.toStationId), english),
                            )
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (journey.egress.shouldDisplayWalkingLeg()) {
                WalkingLegSummary(
                    label = stringResource(R.string.walking_egress_title, to),
                    result = journey.egress,
                )
            }
        }
    }
}

