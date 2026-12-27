package com.example.routewise.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.activity.compose.BackHandler
import androidx.core.graphics.toColorInt
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.routewise.R
import com.example.routewise.data.TehranMetroSnapshot
import com.example.routewise.data.TehranMetroSnapshotReader
import com.example.routewise.data.TehranMetroLine
import com.example.routewise.data.TehranMetroStation
import com.example.routewise.data.MetroTimetable
import com.example.routewise.data.findTrip
import com.example.routewise.data.findFirstTrip
import com.example.routewise.data.readMetroTimetable
import com.example.routewise.data.readStationDirectory
import com.example.routewise.data.routingStations
import com.example.routewise.data.matchedDirectoryStations
import com.example.routewise.routing.CandidateStation
import com.example.routewise.routing.Coordinate
import com.example.routewise.routing.LOCATION_ROUTE_LIMIT
import com.example.routewise.routing.LocationJourney
import com.example.routewise.routing.LocationJourneyPlan
import com.example.routewise.routing.LocationJourneyPlanner
import com.example.routewise.routing.LocationJourneyOrder
import com.example.routewise.routing.LocationOrderExplanation
import com.example.routewise.routing.balancedLocationScores
import com.example.routewise.routing.explainLocationOrder
import com.example.routewise.routing.orderLocationJourneys
import com.example.routewise.routing.MINUTES_PER_METRO_STOP
import com.example.routewise.routing.MINUTES_PER_METRO_TRANSFER
import com.example.routewise.routing.MetroPath
import com.example.routewise.routing.MetroRouter
import com.example.routewise.routing.MetroRouteStep
import com.example.routewise.routing.buildRouteSteps
import com.example.routewise.routing.CachedWalkingProvider
import com.example.routewise.routing.OsrmWalkingProvider
import com.example.routewise.routing.WalkingError
import com.example.routewise.routing.WalkingAvailability
import com.example.routewise.routing.walkingAvailability
import com.example.routewise.routing.WalkingRoute
import com.example.routewise.routing.WalkingRouteResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.ceil
import kotlin.math.roundToInt

private enum class MapPickTarget { ORIGIN, DESTINATION }

private sealed interface MetroSnapshotUiState {
    data object Loading : MetroSnapshotUiState
    data class Ready(
        val snapshot: TehranMetroSnapshot,
        val stations: List<CandidateStation>,
        val directoryStationIds: Map<String, String>,
    ) : MetroSnapshotUiState
    data object Failed : MetroSnapshotUiState
}

@Composable
fun TehranMetroPlannerScreen(onBrowseStations: () -> Unit, onBrowseSavedJourneys: () -> Unit, onSettings: () -> Unit) {
    val context = LocalContext.current
    val english = LocalConfiguration.current.locales[0].language == "en"
    var loadState by remember { mutableStateOf<MetroSnapshotUiState>(MetroSnapshotUiState.Loading) }
    val network = loadState as? MetroSnapshotUiState.Ready
    val snapshot = network?.snapshot
    val loadFailed = loadState == MetroSnapshotUiState.Failed
    var originMapPoint by rememberSaveable { mutableStateOf<String?>(null) }
    var destinationMapPoint by rememberSaveable { mutableStateOf<String?>(null) }
    var originStationId by rememberSaveable { mutableStateOf<String?>(null) }
    var destinationStationId by rememberSaveable { mutableStateOf<String?>(null) }
    var mapPickTarget by remember { mutableStateOf<MapPickTarget?>(null) }
    var addressPickTarget by remember { mutableStateOf<MapPickTarget?>(null) }
    var stationPickTarget by remember { mutableStateOf<MapPickTarget?>(null) }
    var searchRequested by rememberSaveable { mutableStateOf(false) }
    var walkingRequestToken by remember { mutableIntStateOf(0) }
    var chosenPath by remember { mutableStateOf<MetroPath?>(null) }
    var resultPage by rememberSaveable { mutableStateOf("edit") }
    var routeOrder by rememberSaveable { mutableStateOf(LocationJourneyOrder.ESTIMATED_EFFORT) }
    val walkingProvider = remember { CachedWalkingProvider(OsrmWalkingProvider()) }
    val router = remember(snapshot) { snapshot?.let { MetroRouter(it.graph) } }
    val savedJourneyStore = remember(context) { SavedMetroJourneyStore(context) }
    val saveScope = rememberCoroutineScope()
    var timetable by remember { mutableStateOf(MetroTimetable(emptyList())) }
    var travelTimeText by rememberSaveable {
        val now = LocalDateTime.now(ZoneId.of("Asia/Tehran"))
        mutableStateOf((if (now.second == 0 && now.nano == 0) now else now.plusMinutes(1)).withSecond(0).withNano(0).toString())
    }
    val travelTime = LocalDateTime.parse(travelTimeText)
    var holiday by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        try {
            loadState = withContext(Dispatchers.IO) {
                val metro = TehranMetroSnapshotReader.read(context)
                val directory = try {
                    readStationDirectory(context)
                } catch (_: IOException) {
                    null
                } catch (error: CancellationException) {
                    throw error
                } catch (_: RuntimeException) {
                    null
                }
                MetroSnapshotUiState.Ready(
                    metro,
                    metro.routingStations(directory),
                    metro.matchedDirectoryStations(directory).mapValues { it.value.id },
                )
            }
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            loadState = MetroSnapshotUiState.Failed
        }
    }

    LaunchedEffect(Unit) {
        timetable = withContext(Dispatchers.IO) {
            val schedules = listOf("line-1.json", "line-2.json", "line-3.json", "line-4.json", "line-5.json", "line-6.json", "line-7.json").flatMap { filename ->
                try {
                    context.assets.open("metro/timetables/$filename").use { readMetroTimetable(it).schedules }
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    emptyList()
                }
            }
            MetroTimetable(schedules)
        }
    }

    val mapOrigin = originMapPoint?.let(::decodeMapCoordinate)?.let { Coordinate(it.latitude, it.longitude) }
    val mapDestination = destinationMapPoint?.let(::decodeMapCoordinate)?.let { Coordinate(it.latitude, it.longitude) }
    var plan by remember(
        snapshot,
        mapOrigin,
        mapDestination,
        originStationId,
        destinationStationId,
        searchRequested,
        walkingRequestToken,
    ) {
        mutableStateOf<LocationJourneyPlan?>(null)
    }
    val result = plan
    LaunchedEffect(result != null) { if (result != null) resultPage = "compare" }
    BackHandler(enabled = resultPage != "edit") {
        resultPage = if (resultPage == "compare") "edit" else "compare"
    }
    val isSearching = searchRequested && (result == null || result.updating)
    val orderedJourneys = remember(result, routeOrder) {
        result?.let { orderLocationJourneys(it.journeys, routeOrder) }.orEmpty()
    }
    val balancedScores = remember(orderedJourneys, routeOrder) {
        if (routeOrder == LocationJourneyOrder.BALANCED) balancedLocationScores(orderedJourneys) else emptyList()
    }
    val selectedJourney = result?.allJourneys?.firstOrNull { it.metro == chosenPath } ?: orderedJourneys.firstOrNull()
    var savingJourney by remember { mutableStateOf(false) }
    var saveMessage by remember(selectedJourney?.metro) { mutableStateOf<Int?>(null) }
    val selectedPath = selectedJourney?.metro

    val selectedMetroStations = remember(selectedPath, snapshot) {
        if (selectedPath == null || snapshot == null) {
            emptyList()
        } else {
            buildRouteSteps(selectedPath, snapshot.graph)
                .flatMap { step ->
                    when (step) {
                        is MetroRouteStep.Ride -> step.stationIds
                        is MetroRouteStep.Transfer -> listOf(step.fromStationId, step.toStationId)
                    }
                }
                .distinct()
                .mapNotNull(snapshot.stations::get)
        }
    }
    val accessRoute = selectedJourney?.accessRoute
    val egressRoute = selectedJourney?.egressRoute

    LaunchedEffect(
        network,
        mapOrigin,
        mapDestination,
        originStationId,
        destinationStationId,
        searchRequested,
        walkingRequestToken,
    ) {
        if (!searchRequested || router == null || network == null || mapOrigin == null || mapDestination == null) {
            return@LaunchedEffect
        }
        plan = withContext(Dispatchers.Default) {
            LocationJourneyPlanner(walkingProvider) { from, to, limit -> router.rankedRoutes(from, to, limit) }
                .plan(
                    mapOrigin,
                    mapDestination,
                    network.stations,
                    originStationId,
                    destinationStationId,
                ) { partial ->
                    withContext(Dispatchers.Main.immediate) { plan = partial }
                }
        }
    }

    val panelListState = rememberLazyListState()
    val plannerPanelContent: @Composable (Modifier) -> Unit = { panelModifier ->
        LazyColumn(
            state = panelListState,
            modifier = panelModifier.widthIn(max = 640.dp).fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("ROUTEWISE", style = MaterialTheme.typography.titleLarge)
                        Text(stringResource(R.string.metro_planner_subtitle), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        TextButton(onClick = onSettings, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(stringResource(R.string.settings_title))
                        }
                        TextButton(onClick = onBrowseStations, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(stringResource(R.string.metro_browse_directory))
                        }
                        TextButton(onClick = onBrowseSavedJourneys, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(stringResource(R.string.saved_metro_title))
                        }
                    }
                }
            }
            item {
                Text(stringResource(R.string.metro_planner_title), style = MaterialTheme.typography.headlineMedium)
            }
            item {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                ) {
                    Text(
                        stringResource(R.string.metro_walk_mode),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
            }
            item {
                Text(
                    stringResource(R.string.map_picker_online_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (snapshot != null) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            TextButton(
                                onClick = { mapPickTarget = MapPickTarget.ORIGIN },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            ) {
                                Text(
                                    stringResource(
                                        if (originMapPoint == null) R.string.map_pick_origin else R.string.map_update_origin,
                                    ),
                                )
                            }
                            TextButton(
                                onClick = { mapPickTarget = MapPickTarget.DESTINATION },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            ) {
                                Text(
                                    stringResource(
                                        if (destinationMapPoint == null) R.string.map_pick_destination else R.string.map_update_destination,
                                    ),
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            TextButton(onClick = { addressPickTarget = MapPickTarget.ORIGIN }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                                Text(stringResource(R.string.address_pick_origin))
                            }
                            TextButton(onClick = { addressPickTarget = MapPickTarget.DESTINATION }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                                Text(stringResource(R.string.address_pick_destination))
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            TextButton(
                                onClick = { stationPickTarget = MapPickTarget.ORIGIN },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            ) {
                                Text(
                                    stringResource(
                                        if (originStationId == null) R.string.station_pick_origin else R.string.station_update_origin,
                                    ),
                                )
                            }
                            TextButton(
                                onClick = { stationPickTarget = MapPickTarget.DESTINATION },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            ) {
                                Text(
                                    stringResource(
                                        if (destinationStationId == null) R.string.station_pick_destination else R.string.station_update_destination,
                                    ),
                                )
                            }
                        }
                        MapPointSummary(
                            point = originMapPoint,
                            selectedStationName = originStationId?.let(snapshot.stations::get)?.let { stationName(it, english) },
                            endpointLabel = stringResource(R.string.metro_origin),
                        )
                        MapPointSummary(
                            point = destinationMapPoint,
                            selectedStationName = destinationStationId?.let(snapshot.stations::get)?.let { stationName(it, english) },
                            endpointLabel = stringResource(R.string.metro_destination),
                        )
                        Text(stringResource(R.string.timetable_departure), style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = {
                                DatePickerDialog(context, { _, year, month, day ->
                                    travelTimeText = travelTime.toLocalTime().atDate(java.time.LocalDate.of(year, month + 1, day)).toString()
                                }, travelTime.year, travelTime.monthValue - 1, travelTime.dayOfMonth).show()
                            }, modifier = Modifier.heightIn(min = 48.dp)) {
                                Text(travelTime.toLocalDate().toString())
                            }
                            TextButton(onClick = {
                                TimePickerDialog(context, { _, hour, minute ->
                                    travelTimeText = travelTime.toLocalDate().atTime(hour, minute).toString()
                                }, travelTime.hour, travelTime.minute, true).show()
                            }, modifier = Modifier.heightIn(min = 48.dp)) {
                                Text(travelTime.format(DateTimeFormatter.ofPattern("HH:mm")))
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = holiday, onCheckedChange = { holiday = it })
                            Text(stringResource(R.string.timetable_holiday), style = MaterialTheme.typography.bodyMedium)
                        }
                        Text(stringResource(R.string.timetable_notice), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Button(
                                onClick = {
                                    chosenPath = null
                                    searchRequested = true
                                    walkingRequestToken++
                                },
                                enabled = mapOrigin != null && mapDestination != null && !isSearching,
                                modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                                shape = MaterialTheme.shapes.small,
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            ) {
                                Text(stringResource(R.string.metro_find_routes))
                            }
                            TextButton(
                                onClick = {
                                    val oldOrigin = originMapPoint
                                    originMapPoint = destinationMapPoint
                                    destinationMapPoint = oldOrigin
                                    val oldOriginStation = originStationId
                                    originStationId = destinationStationId
                                    destinationStationId = oldOriginStation
                                    searchRequested = false
                                    chosenPath = null
                                },
                                enabled = mapOrigin != null || mapDestination != null,
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text(stringResource(R.string.metro_swap))
                            }
                        }
                    }
                }
                if (isSearching) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                            Text(
                                stringResource(R.string.metro_routes_loading),
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            TextButton(
                                onClick = { searchRequested = false },
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text(stringResource(R.string.metro_cancel_search))
                            }
                        }
                    }
                }
                if (result != null && !result.updating) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(stringResource(R.string.metro_results_title), style = MaterialTheme.typography.titleLarge)
                            Text(
                                stringResource(
                                    R.string.metro_results_caption,
                                    MINUTES_PER_METRO_STOP,
                                    MINUTES_PER_METRO_TRANSFER,
                                    LOCATION_ROUTE_LIMIT,
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (result.hasTruncatedMetroSearch) {
                                Text(stringResource(R.string.metro_search_incomplete), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                            }
                            if (result.hasReducedShortlist) {
                                Text(stringResource(R.string.metro_shortlist_reduced), style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (result.hasUnconnectedCandidates) {
                                Text(stringResource(R.string.metro_candidates_unconnected,
                                    result.connectedOrigins, result.originCandidates,
                                    result.connectedDestinations, result.destinationCandidates),
                                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (result.hasIncompleteWalking) {
                                Text(stringResource(R.string.metro_walking_partial), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (result.journeys.isNotEmpty()) {
                                Text(stringResource(R.string.metro_sort_options), style = MaterialTheme.typography.titleMedium)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    LocationJourneyOrder.entries.forEach { order ->
                                        FilterChip(
                                            selected = routeOrder == order,
                                            onClick = { routeOrder = order; chosenPath = null },
                                            label = {
                                                Text(stringResource(when (order) {
                                                    LocationJourneyOrder.ESTIMATED_EFFORT -> R.string.metro_sort_estimated
                                                    LocationJourneyOrder.LEAST_WALKING -> R.string.metro_sort_walking
                                                    LocationJourneyOrder.FEWEST_TRANSFERS -> R.string.metro_sort_transfers
                                                    LocationJourneyOrder.BALANCED -> R.string.metro_sort_balanced
                                                }))
                                            },
                                            modifier = Modifier.heightIn(min = 48.dp),
                                        )
                                    }
                                }
                                Text(stringResource(R.string.metro_sort_scope), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (routeOrder == LocationJourneyOrder.BALANCED) {
                                    Text(stringResource(R.string.metro_balanced_explanation), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(stringResource(R.string.metro_balanced_score_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                val explanation = explainLocationOrder(orderedJourneys, routeOrder)
                                val explanationText = when (explanation) {
                                    LocationOrderExplanation.SINGLE_OPTION -> R.string.metro_order_single
                                    LocationOrderExplanation.WALKING_UNAVAILABLE -> if (routeOrder == LocationJourneyOrder.ESTIMATED_EFFORT) {
                                        R.string.metro_order_effort_unavailable
                                    } else {
                                        R.string.metro_order_walking_unavailable
                                    }
                                    LocationOrderExplanation.LEADER, LocationOrderExplanation.TIED_LEADER -> when (routeOrder) {
                                        LocationJourneyOrder.ESTIMATED_EFFORT -> R.string.metro_order_effort_leader
                                        LocationJourneyOrder.LEAST_WALKING -> R.string.metro_order_walking_leader
                                        LocationJourneyOrder.FEWEST_TRANSFERS -> R.string.metro_order_transfers_leader
                                        LocationJourneyOrder.BALANCED -> R.string.metro_order_balanced_leader
                                    }
                                    null -> null
                                }
                                if (explanationText != null) {
                                    Text(stringResource(explanationText), style = MaterialTheme.typography.bodyMedium)
                                }
                                if (explanation == LocationOrderExplanation.TIED_LEADER) {
                                    Text(stringResource(R.string.metro_order_tied), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                    if (selectedJourney != null) {
                        item {
                            WalkingRoutesSummary(
                                access = selectedJourney.access,
                                egress = selectedJourney.egress,
                                originStationName = stationName(snapshot.stations.getValue(selectedJourney.pair.originId), english),
                                destinationStationName = stationName(snapshot.stations.getValue(selectedJourney.pair.destinationId), english),
                            )
                        }
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(stringResource(R.string.saved_metro_save_notice), style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                TextButton(
                                    onClick = {
                                        savingJourney = true
                                        saveMessage = null
                                        saveScope.launch {
                                            try {
                                                savedJourneyStore.save(snapshotMetroJourney(selectedJourney, snapshot))
                                                saveMessage = R.string.saved_metro_saved
                                            } catch (_: SavedMetroJourneyLimitException) {
                                                saveMessage = R.string.saved_metro_limit
                                            } catch (error: CancellationException) {
                                                throw error
                                            } catch (_: Exception) {
                                                saveMessage = R.string.saved_metro_error
                                            } finally {
                                                savingJourney = false
                                            }
                                        }
                                    },
                                    enabled = !savingJourney && saveMessage != R.string.saved_metro_saved,
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) { Text(stringResource(R.string.saved_metro_save)) }
                                saveMessage?.let { Text(stringResource(it), style = MaterialTheme.typography.bodySmall) }
                            }
                        }
                    }
                    if (result.journeys.isEmpty()) {
                        item {
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            ) {
                                Text(
                                    stringResource(R.string.metro_no_route),
                                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        }
                    } else {
                        itemsIndexed(orderedJourneys) { index, journey ->
                            MetroRouteCard(
                                index = index + 1,
                                journey = journey,
                                showBalancedScore = routeOrder == LocationJourneyOrder.BALANCED,
                                balancedScore = balancedScores.getOrNull(index),
                                snapshot = snapshot,
                                english = english,
                                timetable = timetable,
                                travelTime = travelTime,
                                holiday = holiday,
                                selected = journey.metro == selectedPath,
                                onSelect = { chosenPath = journey.metro },
                            )
                        }
                    }
                }
            } else if (loadFailed) {
                item {
                    Text(stringResource(R.string.metro_snapshot_error), color = MaterialTheme.colorScheme.error)
                }
            } else {
                item { Text(stringResource(R.string.metro_snapshot_loading)) }
            }
        }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        if (resultPage != "edit" && result != null && snapshot != null) {
            RouteResultsScreen(
                journeys = orderedJourneys, selected = selectedJourney, updating = result.updating, page = resultPage,
                snapshot = snapshot, english = english, order = routeOrder,
                onOrder = { routeOrder = it; chosenPath = null },
                onSelect = { chosenPath = it.metro; resultPage = "steps" },
                onPage = { resultPage = it }, origin = mapOrigin, destination = mapDestination,
                stations = selectedMetroStations, timetable = timetable, travelTime = travelTime, holiday = holiday,
                onSave = {
                    selectedJourney?.let { journey ->
                        savingJourney = true
                        saveMessage = null
                        saveScope.launch {
                            try {
                                savedJourneyStore.save(snapshotMetroJourney(journey, snapshot))
                                saveMessage = R.string.saved_metro_saved
                            } catch (_: SavedMetroJourneyLimitException) {
                                saveMessage = R.string.saved_metro_limit
                            } catch (error: CancellationException) { throw error
                            } catch (_: Exception) { saveMessage = R.string.saved_metro_error
                            } finally { savingJourney = false }
                        }
                    }
                }, saving = savingJourney, saveMessage = saveMessage,
                plan = result,
            )
        } else BoxWithConstraints(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
            if (maxWidth >= 840.dp) {
                Row(modifier = Modifier.fillMaxSize()) {
                    JourneyRouteMap(
                        origin = mapOrigin,
                        destination = mapDestination,
                        metroStations = selectedMetroStations,
                        accessRoute = accessRoute,
                        egressRoute = egressRoute,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                    Surface(
                        modifier = Modifier.fillMaxHeight().widthIn(min = 360.dp, max = 480.dp),
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        tonalElevation = 4.dp,
                    ) {
                        plannerPanelContent(Modifier.fillMaxSize())
                    }
                }
            } else {
                Box(modifier = Modifier.fillMaxSize()) {
                    JourneyRouteMap(
                        origin = mapOrigin,
                        destination = mapDestination,
                        metroStations = selectedMetroStations,
                        accessRoute = accessRoute,
                        egressRoute = egressRoute,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .fillMaxHeight(0.78f),
                        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        tonalElevation = 4.dp,
                    ) {
                        plannerPanelContent(Modifier.fillMaxSize())
                    }
                }
            }
        }
    }

    addressPickTarget?.let { target ->
        AddressSearchDialog(
            title = stringResource(if (target == MapPickTarget.ORIGIN) R.string.address_pick_origin else R.string.address_pick_destination),
            onDismiss = { addressPickTarget = null },
            onMap = { addressPickTarget = null; mapPickTarget = target },
            onConfirm = { coordinate ->
                if (target == MapPickTarget.ORIGIN) {
                    originMapPoint = coordinate.encodeMapCoordinate()
                    originStationId = null
                } else {
                    destinationMapPoint = coordinate.encodeMapCoordinate()
                    destinationStationId = null
                }
                searchRequested = false
                chosenPath = null
                addressPickTarget = null
            },
        )
    }

    val activeMapTarget = mapPickTarget
    if (activeMapTarget != null && snapshot != null) {
        val isOrigin = activeMapTarget == MapPickTarget.ORIGIN
        val savedCoordinate = if (isOrigin) originMapPoint else destinationMapPoint
        val initialCoordinate = savedCoordinate?.let(::decodeMapCoordinate)
            ?: MapCoordinate(35.6892, 51.3890)
        MapPointPickerDialog(
            title = stringResource(
                if (isOrigin) R.string.map_pick_origin else R.string.map_pick_destination,
            ),
            initialCoordinate = initialCoordinate,
            onDismiss = { mapPickTarget = null },
            onConfirm = { coordinate ->
                val encoded = coordinate.encodeMapCoordinate()
                val selectedStationId = if (isOrigin) originStationId else destinationStationId
                if (encoded != savedCoordinate || selectedStationId != null) {
                    if (isOrigin) {
                        originMapPoint = encoded
                        originStationId = null
                    } else {
                        destinationMapPoint = encoded
                        destinationStationId = null
                    }
                    searchRequested = false
                    chosenPath = null
                }
                mapPickTarget = null
            },
        )
    }

    val activeStationTarget = stationPickTarget
    if (activeStationTarget != null && snapshot != null && network != null) {
        val isOrigin = activeStationTarget == MapPickTarget.ORIGIN
        StationPickerDialog(
            title = stringResource(
                if (isOrigin) R.string.station_picker_title_origin else R.string.station_picker_title_destination,
            ),
            snapshot = snapshot,
            directoryStationIds = network.directoryStationIds,
            english = english,
            onDismiss = { stationPickTarget = null },
            onSelect = { station ->
                val coordinate = MapCoordinate(station.latitude, station.longitude).encodeMapCoordinate()
                if (isOrigin) {
                    originMapPoint = coordinate
                    originStationId = station.id
                } else {
                    destinationMapPoint = coordinate
                    destinationStationId = station.id
                }
                searchRequested = false
                chosenPath = null
                stationPickTarget = null
            },
        )
    }
}

@Composable
private fun RouteResultsScreen(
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
        contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { onPage(if (page == "compare") "edit" else "compare") }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.results_back))
                }
                Column(Modifier.weight(1f)) {
                    Text(stringResource(if (page == "compare") R.string.results_compare else R.string.results_journey), style = MaterialTheme.typography.titleLarge)
                    Text(stringResource(R.string.results_options, journeys.size), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (page == "compare") TextButton(onClick = { onPage("edit") }) { Text(stringResource(R.string.results_edit)) }
            }
        }
        if (page == "compare") {
            item {
                Surface(shape = MaterialTheme.shapes.small, color = RouteWiseWarningColors.container, border = BorderStroke(1.dp, RouteWiseWarningColors.border)) {
                    Text(stringResource(R.string.results_notice), Modifier.fillMaxWidth().padding(16.dp), color = RouteWiseWarningColors.onContainer, style = MaterialTheme.typography.bodyMedium)
                }
            }
            if (updating) item { RouteSearchProgress() }
            else {
                if (plan.hasTruncatedMetroSearch) item {
                    Text(stringResource(R.string.metro_search_incomplete), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (plan.hasReducedShortlist) item {
                    Text(stringResource(R.string.metro_shortlist_reduced), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (plan.hasUnconnectedCandidates) item {
                    Text(stringResource(R.string.metro_candidates_unconnected, plan.connectedOrigins, plan.originCandidates,
                        plan.connectedDestinations, plan.destinationCandidates), style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                walkingAvailability(journeys).forEach { reason ->
                    item {
                        val message = when (reason) {
                            WalkingAvailability.MISSING_ENTRANCE -> R.string.compare_walking_missing_entrance
                            WalkingAvailability.NO_ROUTE -> R.string.compare_walking_no_route
                            WalkingAvailability.TEMPORARILY_UNAVAILABLE -> R.string.compare_walking_unavailable
                            WalkingAvailability.OTHER_FAILURE -> R.string.compare_walking_other_failure
                        }
                        Text(stringResource(message), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LocationJourneyOrder.entries.forEach { value ->
                        FilterChip(selected = order == value, onClick = { onOrder(value) }, modifier = Modifier.heightIn(min = 48.dp), label = {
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
                    Text(stringResource(R.string.metro_top_choice), Modifier.padding(bottom = 4.dp),
                        style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
                SuggestedRouteCard(journey, steps, snapshot, english, timetable, travelTime, holiday) { onSelect(journey) }
            }
        } else if (selected != null) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = page == "steps", onClick = { onPage("steps") }, label = { Text(stringResource(R.string.results_steps)) }, modifier = Modifier.heightIn(min = 48.dp))
                    FilterChip(selected = page == "map", onClick = { onPage("map") }, label = { Text(stringResource(R.string.results_map)) }, modifier = Modifier.heightIn(min = 48.dp))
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
                    TextButton(onClick = onSave, enabled = !saving && saveMessage != R.string.saved_metro_saved, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.saved_metro_save)) }
                    saveMessage?.let { Text(stringResource(it), style = MaterialTheme.typography.bodySmall) }
                }
            }
        }
    }
}

@Composable
private fun RouteSearchProgress(modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircularProgressIndicator(Modifier.size(20.dp), color = MaterialTheme.colorScheme.secondary, strokeWidth = 2.dp)
        Text(stringResource(R.string.metro_refining), style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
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
        Row(Modifier.fillMaxWidth().background(colors.surfaceContainerLow).padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            val backLabel = stringResource(R.string.results_back)
            TextButton(onClick = { onPage("compare") }, modifier = Modifier.size(48.dp).semantics { contentDescription = backLabel }, contentPadding = PaddingValues(0.dp)) {
                Text("←", style = MaterialTheme.typography.titleLarge, color = colors.onSurface)
            }
            Column(Modifier.weight(1f).padding(start = 8.dp)) {
                Text(stringResource(R.string.results_journey), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.metro_route_counts, journey.metroStops, journey.metro.transfers), style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            }
            Row(Modifier.background(colors.surfaceContainer, CircleShape).padding(3.dp)) {
                listOf("steps" to R.string.results_steps, "map" to R.string.results_map).forEach { (key, label) ->
                    Surface(onClick = { onPage(key) }, shape = CircleShape, color = if (page == key) colors.primary else Color.Transparent) {
                        Box(Modifier.heightIn(min = 48.dp).padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                            Text(stringResource(label), style = MaterialTheme.typography.labelSmall, color = if (page == key) colors.onPrimary else colors.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        if (updating) RouteSearchProgress(Modifier.padding(horizontal = 16.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val walk = journey.walkingMeters
            val seconds = journey.walkingSeconds
            Text(if (walk != null && seconds != null) stringResource(R.string.results_total_walk, walkingDistanceLabel(walk), ceil(seconds / 60.0).toInt()) else stringResource(R.string.metro_walking_unknown), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            Surface(shape = MaterialTheme.shapes.extraSmall, color = RouteWiseWarningColors.container) {
                Text(stringResource(R.string.results_wait_unknown), Modifier.padding(horizontal = 8.dp, vertical = 4.dp), color = RouteWiseWarningColors.onContainer, style = MaterialTheme.typography.labelSmall)
            }
        }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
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
                            JourneyTimelineItem(line.code, metroLineColor(line), true) {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Text(stringResource(R.string.detail_ride_toward, line.code, stationName(snapshot.stations.getValue(step.stationIds.last()), english)), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                                    Text(stringResource(R.string.detail_stops, step.stationIds.size - 1), style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                                }
                                Text(stringResource(R.string.results_wait_unknown), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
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
                    TextButton(
                        onClick = onSave,
                        enabled = !waitingForLeg && !saving && saveMessage != R.string.saved_metro_saved,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text(stringResource(R.string.saved_metro_save)) }
                    saveMessage?.let { Text(stringResource(it), style = MaterialTheme.typography.bodySmall) }
                }
            }
        }
    }
}

@Composable
private fun JourneyTimelineItem(badge: String, accent: Color, connected: Boolean, transfer: Boolean = false, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.width(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(32.dp).background(accent, CircleShape), contentAlignment = Alignment.Center) {
                Text(badge, style = MaterialTheme.typography.labelSmall, color = colors.surface)
            }
            if (connected) Box(Modifier.padding(top = 4.dp).width(3.dp).height(48.dp).background(accent))
        }
        Surface(Modifier.weight(1f), shape = MaterialTheme.shapes.medium, color = if (transfer) colors.surfaceContainer else colors.surfaceContainerLow, border = BorderStroke(1.dp, if (transfer) colors.primary else colors.outlineVariant)) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp), content = content)
        }
    }
}

@Composable
private fun SuggestedRouteCard(
    journey: LocationJourney,
    steps: List<MetroRouteStep>,
    snapshot: TehranMetroSnapshot,
    english: Boolean,
    timetable: MetroTimetable?,
    travelTime: LocalDateTime,
    holiday: Boolean,
    onClick: () -> Unit,
) {
    val rides = steps.filterIsInstance<MetroRouteStep.Ride>()
    val transfers = steps.filterIsInstance<MetroRouteStep.Transfer>()
    val readyAt = journey.accessRoute?.leg?.durationSeconds?.let { travelTime.plusSeconds(ceil(it).toLong()) }
    val scheduled = readyAt?.takeIf { it.toLocalDate() == travelTime.toLocalDate() }
        ?.let { timetable?.findTrip(journey.metro, it, holiday) }
    val firstTrip = readyAt?.takeIf { journey.metro.transfers > 0 && it.toLocalDate() == travelTime.toLocalDate() }
        ?.let { timetable?.findFirstTrip(journey.metro, it, holiday) }
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.primary)) {
            Column(
                Modifier.padding(start = 3.dp).weight(1f).background(MaterialTheme.colorScheme.surfaceContainerLow).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.metro_route_counts, journey.metroStops, journey.metro.transfers), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    if (scheduled == null) {
                        Surface(shape = MaterialTheme.shapes.extraSmall, color = RouteWiseWarningColors.container) {
                            Text(stringResource(R.string.results_wait_unknown), Modifier.padding(horizontal = 8.dp, vertical = 4.dp), color = RouteWiseWarningColors.onContainer, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                if (scheduled != null) {
                    val format = DateTimeFormatter.ofPattern("HH:mm")
                    Text(
                        stringResource(R.string.timetable_train_times, scheduled.boardAt.format(format), scheduled.alightAt.format(format)),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                } else {
                    firstTrip?.let { trip ->
                        val format = DateTimeFormatter.ofPattern("HH:mm")
                        Text(stringResource(R.string.timetable_first_train_times, trip.boardAt.format(format), trip.alightAt.format(format)), style = MaterialTheme.typography.bodyMedium)
                    }
                    Text(
                        stringResource(R.string.timetable_unavailable),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                val distance = journey.walkingMeters?.let { walkingDistanceLabel(it) }
                val minutes = journey.walkingSeconds?.let { ceil(it / 60.0).toInt() }
                Text(
                    if (distance != null && minutes != null) stringResource(R.string.results_total_walk, distance, minutes)
                    else if (distance != null) stringResource(R.string.route_total_walking, distance)
                    else stringResource(R.string.metro_walking_unknown),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(.3f).height(5.dp).background(MaterialTheme.colorScheme.outlineVariant, CircleShape))
                    rides.forEachIndexed { index, ride ->
                        if (index > 0) Box(Modifier.size(10.dp).background(MaterialTheme.colorScheme.onSurface, CircleShape).padding(2.dp).background(MaterialTheme.colorScheme.surface, CircleShape))
                        Box(Modifier.weight(1f).height(5.dp).background(metroLineColor(snapshot.lines.getValue(ride.pattern.lineId)), CircleShape))
                    }
                    Box(Modifier.weight(.3f).height(5.dp).background(MaterialTheme.colorScheme.outlineVariant, CircleShape))
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    journey.accessRoute?.takeIf { it.hasVisibleWalkingDistance() }?.let { CompactWalkingChip(it) }
                    rides.forEachIndexed { index, ride ->
                        if (index > 0) Text(if (LocalLayoutDirection.current == LayoutDirection.Rtl) "←" else "→", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        val line = snapshot.lines.getValue(ride.pattern.lineId)
                        val terminus = ride.pattern.stationIds.lastOrNull()?.let { snapshot.stations[it] }?.let { stationName(it, english) }
                        Surface(shape = CircleShape, color = metroLineColor(line)) {
                            Text(listOfNotNull(line.code, terminus).joinToString(" "), Modifier.padding(horizontal = 8.dp, vertical = 4.dp), color = Color(0xFF111827), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    journey.egressRoute?.takeIf { it.hasVisibleWalkingDistance() }?.let { CompactWalkingChip(it) }
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        transfers.map { stringResource(R.string.results_transfer_at, stationName(snapshot.stations.getValue(it.fromStationId), english)) }.joinToString(" · "),
                        Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(stringResource(R.string.results_view_steps), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun CompactWalkingChip(route: WalkingRoute) {
    val distance = walkingDistanceLabel(route.leg.distanceMeters)
    val minutes = ceil(route.leg.durationSeconds / 60.0).toInt()
    val description = stringResource(R.string.results_walk_leg, distance, minutes)
    Surface(shape = MaterialTheme.shapes.extraSmall, color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Row(
            Modifier.clearAndSetSemantics { contentDescription = description }.padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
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
private fun WalkingRoutesSummary(
    access: WalkingRouteResult?,
    egress: WalkingRouteResult?,
    originStationName: String,
    destinationStationName: String,
) {
    val uriHandler = LocalUriHandler.current
    val showAccess = access.shouldDisplayWalkingLeg()
    val showEgress = egress.shouldDisplayWalkingLeg()
    if (!showAccess && !showEgress) return
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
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
                stringResource(R.string.walking_attribution),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = { uriHandler.openUri("https://www.openstreetmap.org/copyright") },
                    modifier = Modifier.heightIn(min = 48.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                ) {
                    Text(stringResource(R.string.walking_openstreetmap))
                }
                TextButton(
                    onClick = { uriHandler.openUri("https://www.openstreetmap.org/edit") },
                    modifier = Modifier.heightIn(min = 48.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                ) {
                    Text(stringResource(R.string.walking_fix_map))
                }
            }
        }
    }
}

private fun WalkingRouteResult?.shouldDisplayWalkingLeg(): Boolean =
    this !is WalkingRouteResult.Success || route.hasVisibleWalkingDistance()

private fun WalkingRoute.hasVisibleWalkingDistance(): Boolean = leg.distanceMeters.roundToInt() > 0

@Composable
private fun WalkingLegSummary(label: String, result: WalkingRouteResult?) {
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
            WalkingRouteResult.NoRoute -> Text(
                stringResource(R.string.walking_no_route),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
            is WalkingRouteResult.Failure -> Text(
                stringResource(walkingErrorMessage(result.error)),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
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

@Composable
private fun MapPointSummary(point: String?, selectedStationName: String?, endpointLabel: String) {
    if (point == null) return
    val stationName = selectedStationName
    if (stationName != null) {
        Text(
            stringResource(R.string.station_point_summary, endpointLabel, stationName),
            modifier = Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    val coordinate = decodeMapCoordinate(point) ?: return
    Text(
        stringResource(R.string.map_point_summary, endpointLabel, formatMapCoordinate(coordinate)),
        modifier = Modifier.fillMaxWidth(),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun MetroRouteCard(
    index: Int,
    journey: LocationJourney,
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
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.metro_route_option, index), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.route_stations, from, to), style = MaterialTheme.typography.bodyMedium)
                val accessSeconds = journey.accessRoute?.leg?.durationSeconds
                val egressSeconds = journey.egressRoute?.leg?.durationSeconds
                val readyAt = accessSeconds?.let { travelTime.plusSeconds(ceil(it).toLong()) }
                val scheduled = if (readyAt != null && readyAt.toLocalDate() == travelTime.toLocalDate()) {
                    timetable?.findTrip(path, readyAt, holiday)
                } else null
                if (scheduled != null) {
                    val format = DateTimeFormatter.ofPattern("HH:mm")
                    Text(stringResource(R.string.timetable_train_times, scheduled.boardAt.format(format), scheduled.alightAt.format(format)), style = MaterialTheme.typography.bodyMedium)
                    if (egressSeconds != null) {
                        val arrival = scheduled.alightAt.plusSeconds(ceil(egressSeconds).toLong()).let {
                            if (it.second == 0 && it.nano == 0) it else it.plusMinutes(1).withSecond(0).withNano(0)
                        }
                        Text(stringResource(R.string.timetable_arrival, arrival.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))), style = MaterialTheme.typography.titleMedium)
                    } else Text(stringResource(R.string.timetable_walking_unknown), style = MaterialTheme.typography.bodySmall)
                } else {
                    val firstTrip = readyAt?.takeIf { path.transfers > 0 && it.toLocalDate() == travelTime.toLocalDate() }
                        ?.let { timetable?.findFirstTrip(path, it, holiday) }
                    firstTrip?.let { trip ->
                        val format = DateTimeFormatter.ofPattern("HH:mm")
                        Text(stringResource(R.string.timetable_first_train_times, trip.boardAt.format(format), trip.alightAt.format(format)), style = MaterialTheme.typography.bodyMedium)
                    }
                    Text(stringResource(R.string.timetable_unavailable), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(
                    stringResource(R.string.metro_route_counts, journey.metroStops, path.transfers),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    journey.walkingSeconds?.let { seconds ->
                        stringResource(R.string.metro_walking_time, ceil(seconds / 60.0).toInt())
                    } ?: stringResource(R.string.metro_walking_time_unknown),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    journey.rankingSeconds?.let { seconds ->
                        stringResource(R.string.metro_effort_score, ceil(seconds / 60.0).toInt())
                    } ?: stringResource(R.string.metro_effort_score_unknown),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (showBalancedScore) {
                    Text(
                        balancedScore?.let { score ->
                            stringResource(R.string.metro_balanced_score, (score * 100).roundToInt())
                        } ?: stringResource(R.string.metro_balanced_score_unknown),
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                val walking = journey.walkingMeters
                if (walking == null || walking.roundToInt() > 0) {
                    Text(
                        if (walking == null) stringResource(R.string.metro_walking_unknown)
                        else stringResource(R.string.route_total_walking, walkingDistanceLabel(walking)),
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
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
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                stringResource(R.string.metro_ride_step, snapshot.lines.getValue(step.pattern.lineId).code),
                                style = MaterialTheme.typography.labelLarge,
                            )
                            Text(
                                step.stationIds.joinToString("  →  ") {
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

@Composable
private fun WalkingLegChip(route: WalkingRoute, accentColor: Color) {
    Surface(
        shape = MaterialTheme.shapes.extraSmall,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.55f)),
    ) {
        Text(
            stringResource(R.string.walking_leg_chip, walkingDistanceLabel(route.leg.distanceMeters)),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun RouteLineChip(line: TehranMetroLine) {
    val lineColor = metroLineColor(line)
    Surface(
        shape = MaterialTheme.shapes.extraSmall,
        color = lineColor.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, lineColor.copy(alpha = 0.55f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(7.dp).background(lineColor, CircleShape))
            Text(
                stringResource(R.string.metro_line_chip, line.code),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun TransferLegChip(station: String) {
    Surface(
        shape = MaterialTheme.shapes.extraSmall,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Text(
            stringResource(R.string.metro_transfer_chip, station),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun walkingDistanceLabel(distanceMeters: Double): String =
    if (distanceMeters >= 1_000.0) {
        stringResource(R.string.walking_distance_km, distanceMeters / 1_000.0)
    } else {
        stringResource(R.string.walking_distance_m, distanceMeters.roundToInt())
    }

@Composable
private fun metroLineColor(line: TehranMetroLine): Color {
    val fallback = MaterialTheme.colorScheme.primary
    return remember(line.colorHex, fallback) {
        line.colorHex?.let { value -> runCatching { Color(value.toColorInt()) }.getOrNull() } ?: fallback
    }
}

private fun MapCoordinate.encodeMapCoordinate(): String = "$latitude,$longitude"

private fun decodeMapCoordinate(value: String): MapCoordinate? {
    val latitude = value.substringBefore(',').toDoubleOrNull() ?: return null
    val longitude = value.substringAfter(',', "").toDoubleOrNull() ?: return null
    if (!latitude.isFinite() || latitude !in -90.0..90.0) return null
    if (!longitude.isFinite() || longitude !in -180.0..180.0) return null
    return MapCoordinate(latitude, longitude)
}

private fun stationName(station: TehranMetroStation, english: Boolean): String =
    if (english && !station.nameEn.isNullOrBlank()) station.nameEn else station.nameFa

