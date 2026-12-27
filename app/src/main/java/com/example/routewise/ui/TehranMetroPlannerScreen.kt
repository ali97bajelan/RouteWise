package com.example.routewise.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.routewise.R
import com.example.routewise.data.MetroTimetable
import com.example.routewise.data.TehranMetroSnapshot
import com.example.routewise.data.TehranMetroSnapshotReader
import com.example.routewise.data.TehranMetroStation
import com.example.routewise.data.matchedDirectoryStations
import com.example.routewise.data.readMetroTimetable
import com.example.routewise.data.readStationDirectory
import com.example.routewise.data.routingStations
import com.example.routewise.routing.CachedWalkingProvider
import com.example.routewise.routing.CandidateStation
import com.example.routewise.routing.Coordinate
import com.example.routewise.routing.LOCATION_ROUTE_LIMIT
import com.example.routewise.routing.LocationJourneyOrder
import com.example.routewise.routing.LocationJourneyPlan
import com.example.routewise.routing.LocationJourneyPlanner
import com.example.routewise.routing.LocationOrderExplanation
import com.example.routewise.routing.MINUTES_PER_METRO_STOP
import com.example.routewise.routing.MINUTES_PER_METRO_TRANSFER
import com.example.routewise.routing.MetroPath
import com.example.routewise.routing.MetroRouteStep
import com.example.routewise.routing.MetroRouter
import com.example.routewise.routing.OsrmWalkingProvider
import com.example.routewise.routing.balancedLocationScores
import com.example.routewise.routing.buildRouteSteps
import com.example.routewise.routing.explainLocationOrder
import com.example.routewise.routing.orderLocationJourneys
import java.io.IOException
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
            contentPadding = PaddingValues(horizontal = RouteWiseSpacing.lg, vertical = RouteWiseSpacing.xl),
            verticalArrangement = Arrangement.spacedBy(RouteWiseSpacing.lg),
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
                        RouteWiseTextButton(onClick = onSettings) {
                            Text(stringResource(R.string.settings_title))
                        }
                        RouteWiseTextButton(onClick = onBrowseStations) {
                            Text(stringResource(R.string.metro_browse_directory))
                        }
                        RouteWiseTextButton(onClick = onBrowseSavedJourneys) {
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
                        modifier = Modifier.padding(horizontal = RouteWiseSpacing.md, vertical = RouteWiseSpacing.sm),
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
                    Column(verticalArrangement = Arrangement.spacedBy(RouteWiseSpacing.md)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(RouteWiseSpacing.sm),
                        ) {
                            RouteWiseTextButton(
                                onClick = { mapPickTarget = MapPickTarget.ORIGIN },
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(
                                    stringResource(
                                        if (originMapPoint == null) R.string.map_pick_origin else R.string.map_update_origin,
                                    ),
                                )
                            }
                            RouteWiseTextButton(
                                onClick = { mapPickTarget = MapPickTarget.DESTINATION },
                                modifier = Modifier.weight(1f),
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
                            horizontalArrangement = Arrangement.spacedBy(RouteWiseSpacing.sm),
                        ) {
                            RouteWiseTextButton(onClick = { addressPickTarget = MapPickTarget.ORIGIN }, modifier = Modifier.weight(1f)) {
                                Text(stringResource(R.string.address_pick_origin))
                            }
                            RouteWiseTextButton(onClick = { addressPickTarget = MapPickTarget.DESTINATION }, modifier = Modifier.weight(1f)) {
                                Text(stringResource(R.string.address_pick_destination))
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(RouteWiseSpacing.sm),
                        ) {
                            RouteWiseTextButton(
                                onClick = { stationPickTarget = MapPickTarget.ORIGIN },
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(
                                    stringResource(
                                        if (originStationId == null) R.string.station_pick_origin else R.string.station_update_origin,
                                    ),
                                )
                            }
                            RouteWiseTextButton(
                                onClick = { stationPickTarget = MapPickTarget.DESTINATION },
                                modifier = Modifier.weight(1f),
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
                        Row(horizontalArrangement = Arrangement.spacedBy(RouteWiseSpacing.sm)) {
                            RouteWiseTextButton(onClick = {
                                DatePickerDialog(context, { _, year, month, day ->
                                    travelTimeText = travelTime.toLocalTime().atDate(java.time.LocalDate.of(year, month + 1, day)).toString()
                                }, travelTime.year, travelTime.monthValue - 1, travelTime.dayOfMonth).show()
                            }) {
                                Text(travelTime.toLocalDate().toString())
                            }
                            RouteWiseTextButton(onClick = {
                                TimePickerDialog(context, { _, hour, minute ->
                                    travelTimeText = travelTime.toLocalDate().atTime(hour, minute).toString()
                                }, travelTime.hour, travelTime.minute, true).show()
                            }) {
                                Text(travelTime.format(DateTimeFormatter.ofPattern("HH:mm")))
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = holiday, onCheckedChange = { holiday = it })
                            Text(stringResource(R.string.timetable_holiday), style = MaterialTheme.typography.bodyMedium)
                        }
                        Text(stringResource(R.string.timetable_notice), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(RouteWiseSpacing.sm), verticalAlignment = Alignment.CenterVertically) {
                            RouteWisePrimaryButton(
                                onClick = {
                                    chosenPath = null
                                    searchRequested = true
                                    walkingRequestToken++
                                },
                                enabled = mapOrigin != null && mapDestination != null && !isSearching,
                                modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                            ) {
                                Text(stringResource(R.string.metro_find_routes))
                            }
                            RouteWiseTextButton(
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
                            ) {
                                Text(stringResource(R.string.metro_swap))
                            }
                        }
                    }
                }
                if (isSearching) {
                    item {
                        RouteWiseProgress(stringResource(R.string.metro_routes_loading)) {
                            RouteWiseTextButton(onClick = { searchRequested = false }) {
                                Text(stringResource(R.string.metro_cancel_search))
                            }
                        }
                    }
                }
                if (result != null && !result.updating) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(RouteWiseSpacing.xs)) {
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
                                RouteWiseWarningNotice(stringResource(R.string.metro_search_incomplete))
                            }
                            if (result.hasReducedShortlist) {
                                RouteWiseWarningNotice(stringResource(R.string.metro_shortlist_reduced))
                            }
                            if (result.hasUnconnectedCandidates) {
                                RouteWiseWarningNotice(stringResource(R.string.metro_candidates_unconnected,
                                    result.connectedOrigins, result.originCandidates,
                                    result.connectedDestinations, result.destinationCandidates))
                            }
                            if (result.hasIncompleteWalking) {
                                RouteWiseWarningNotice(stringResource(R.string.metro_walking_partial))
                            }
                            if (result.journeys.isNotEmpty()) {
                                Text(stringResource(R.string.metro_sort_options), style = MaterialTheme.typography.titleMedium)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(RouteWiseSpacing.sm)) {
                                    LocationJourneyOrder.entries.forEach { order ->
                                        RouteWiseFilterChip(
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
                            Column(verticalArrangement = Arrangement.spacedBy(RouteWiseSpacing.xs)) {
                                Text(stringResource(R.string.saved_metro_save_notice), style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                RouteWiseTextButton(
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
                                ) { Text(stringResource(R.string.saved_metro_save)) }
                                saveMessage?.let { Text(stringResource(it), style = MaterialTheme.typography.bodySmall) }
                            }
                        }
                    }
                    if (result.journeys.isEmpty()) {
                        item {
                            RouteWiseCard {
                                Text(
                                    stringResource(R.string.metro_no_route),
                                    modifier = Modifier.fillMaxWidth().padding(RouteWiseSpacing.lg),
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
                    RouteWiseErrorText(stringResource(R.string.metro_snapshot_error))
                }
            } else {
                item { RouteWiseStatusText(stringResource(R.string.metro_snapshot_loading)) }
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

private fun MapCoordinate.encodeMapCoordinate(): String = "$latitude,$longitude"

private fun decodeMapCoordinate(value: String): MapCoordinate? {
    val latitude = value.substringBefore(',').toDoubleOrNull() ?: return null
    val longitude = value.substringAfter(',', "").toDoubleOrNull() ?: return null
    if (!latitude.isFinite() || latitude !in -90.0..90.0) return null
    if (!longitude.isFinite() || longitude !in -180.0..180.0) return null
    return MapCoordinate(latitude, longitude)
}

internal fun stationName(station: TehranMetroStation, english: Boolean): String =
    if (english && !station.nameEn.isNullOrBlank()) station.nameEn else station.nameFa

