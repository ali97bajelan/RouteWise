package com.example.routewise.ui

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.routewise.R
import com.example.routewise.data.TehranMetroSnapshot
import com.example.routewise.data.TehranMetroSnapshotReader
import com.example.routewise.data.TehranMetroLine
import com.example.routewise.data.TehranMetroStation
import com.example.routewise.routing.Coordinate
import com.example.routewise.routing.MetroEdge
import com.example.routewise.routing.MetroPath
import com.example.routewise.routing.MetroRouter
import com.example.routewise.routing.OsrmWalkingProvider
import com.example.routewise.routing.ServicePattern
import com.example.routewise.routing.WalkingError
import com.example.routewise.routing.WalkingRoute
import com.example.routewise.routing.WalkingRouteResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.ceil
import kotlin.math.roundToInt

private enum class MapPickTarget { ORIGIN, DESTINATION }

private val SearchPairSaver = Saver<Pair<String, String>?, List<String>>(
    save = { pair -> pair?.let { listOf(it.first, it.second) } },
    restore = { values -> values.takeIf { it.size == 2 }?.let { it[0] to it[1] } },
)

private sealed interface WalkingRoutesUiState {
    data object Idle : WalkingRoutesUiState
    data object Loading : WalkingRoutesUiState
    data class Ready(
        val access: WalkingRouteResult?,
        val egress: WalkingRouteResult?,
    ) : WalkingRoutesUiState
}

private sealed interface MetroSnapshotUiState {
    data object Loading : MetroSnapshotUiState
    data class Ready(val snapshot: TehranMetroSnapshot) : MetroSnapshotUiState
    data object Failed : MetroSnapshotUiState
}

@Composable
fun TehranMetroPlannerScreen(onBrowseStations: () -> Unit) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val english = LocalConfiguration.current.locales[0].language == "en"
    var loadState by remember { mutableStateOf<MetroSnapshotUiState>(MetroSnapshotUiState.Loading) }
    val snapshot = (loadState as? MetroSnapshotUiState.Ready)?.snapshot
    val loadFailed = loadState == MetroSnapshotUiState.Failed
    var originQuery by rememberSaveable { mutableStateOf("") }
    var destinationQuery by rememberSaveable { mutableStateOf("") }
    var originId by rememberSaveable { mutableStateOf<String?>(null) }
    var destinationId by rememberSaveable { mutableStateOf<String?>(null) }
    var originMapPoint by rememberSaveable { mutableStateOf<String?>(null) }
    var destinationMapPoint by rememberSaveable { mutableStateOf<String?>(null) }
    var mapPickTarget by remember { mutableStateOf<MapPickTarget?>(null) }
    var searchPair by rememberSaveable(stateSaver = SearchPairSaver) {
        mutableStateOf<Pair<String, String>?>(null)
    }
    var walkingRequestToken by remember { mutableIntStateOf(0) }
    var selectedRouteIndex by rememberSaveable { mutableIntStateOf(0) }
    var walkingState by remember { mutableStateOf<WalkingRoutesUiState>(WalkingRoutesUiState.Idle) }
    val walkingProvider = remember { OsrmWalkingProvider() }

    LaunchedEffect(Unit) {
        try {
            loadState = MetroSnapshotUiState.Ready(
                withContext(Dispatchers.IO) { TehranMetroSnapshotReader.read(context) },
            )
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            loadState = MetroSnapshotUiState.Failed
        }
    }

    val router = remember(snapshot) { snapshot?.let { MetroRouter(it.graph) } }
    val result = remember(router, searchPair) {
        searchPair?.let { (origin, destination) ->
            router?.routeProfiles(origin, destination, limitPerProfile = 3, maxTransfers = 5)
        }
    }
    LaunchedEffect(searchPair) { selectedRouteIndex = 0 }

    val selectedPath = result?.paths?.getOrNull(selectedRouteIndex)
    val selectedMetroStations = remember(selectedPath, snapshot) {
        if (selectedPath == null || snapshot == null) {
            emptyList()
        } else {
            buildRouteSteps(selectedPath, snapshot)
                .flatMap { step ->
                    when (step) {
                        is MetroRouteStep.Ride -> step.stationIds
                        is MetroRouteStep.Transfer -> listOf(step.stationId)
                    }
                }
                .distinct()
                .mapNotNull(snapshot.stations::get)
        }
    }
    val mapOrigin = originMapPoint?.let(::decodeMapCoordinate)?.let {
        Coordinate(it.latitude, it.longitude)
    } ?: originId?.let { snapshot?.stations?.get(it) }?.let {
        Coordinate(it.latitude, it.longitude)
    }
    val mapDestination = destinationMapPoint?.let(::decodeMapCoordinate)?.let {
        Coordinate(it.latitude, it.longitude)
    } ?: destinationId?.let { snapshot?.stations?.get(it) }?.let {
        Coordinate(it.latitude, it.longitude)
    }
    val completedWalking = walkingState as? WalkingRoutesUiState.Ready
    val accessRoute = (completedWalking?.access as? WalkingRouteResult.Success)?.route
    val egressRoute = (completedWalking?.egress as? WalkingRouteResult.Success)?.route

    LaunchedEffect(searchPair, originMapPoint, destinationMapPoint, snapshot, walkingRequestToken) {
        val pair = searchPair
        val currentSnapshot = snapshot
        if (pair == null || currentSnapshot == null) {
            walkingState = WalkingRoutesUiState.Idle
            return@LaunchedEffect
        }

        val originPoint = originMapPoint?.let(::decodeMapCoordinate)
        val destinationPoint = destinationMapPoint?.let(::decodeMapCoordinate)
        if (originPoint == null && destinationPoint == null) {
            walkingState = WalkingRoutesUiState.Ready(access = null, egress = null)
            return@LaunchedEffect
        }
        walkingState = WalkingRoutesUiState.Loading

        suspend fun routeSafely(source: Coordinate, target: Coordinate): WalkingRouteResult =
            try {
                walkingProvider.route(source, target)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                WalkingRouteResult.Failure(WalkingError.NetworkFailure)
            }

        val originStation = currentSnapshot.stations[pair.first]
        val destinationStation = currentSnapshot.stations[pair.second]
        val access = if (originPoint != null && originStation != null) {
            routeSafely(
                Coordinate(originPoint.latitude, originPoint.longitude),
                Coordinate(originStation.latitude, originStation.longitude),
            )
        } else null
        val egress = if (destinationPoint != null && destinationStation != null) {
            routeSafely(
                Coordinate(destinationStation.latitude, destinationStation.longitude),
                Coordinate(destinationPoint.latitude, destinationPoint.longitude),
            )
        } else null
        walkingState = WalkingRoutesUiState.Ready(access, egress)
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
                    TextButton(onClick = onBrowseStations, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.metro_browse_directory))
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
                        StationSelectionField(
                            label = stringResource(R.string.metro_origin),
                            query = originQuery,
                            selectedId = originId,
                            snapshot = snapshot,
                            english = english,
                            onQueryChange = {
                                originQuery = it
                                originId = null
                                originMapPoint = null
                                searchPair = null
                            },
                            onSelect = {
                                originId = it.id
                                originQuery = stationName(it, english)
                                originMapPoint = null
                                searchPair = null
                            },
                        )
                        StationSelectionField(
                            label = stringResource(R.string.metro_destination),
                            query = destinationQuery,
                            selectedId = destinationId,
                            snapshot = snapshot,
                            english = english,
                            onQueryChange = {
                                destinationQuery = it
                                destinationId = null
                                destinationMapPoint = null
                                searchPair = null
                            },
                            onSelect = {
                                destinationId = it.id
                                destinationQuery = stationName(it, english)
                                destinationMapPoint = null
                                searchPair = null
                            },
                        )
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
                        MapPointSummary(
                            point = originMapPoint,
                            endpointLabel = stringResource(R.string.metro_origin),
                            snapshot = snapshot,
                            english = english,
                        )
                        MapPointSummary(
                            point = destinationMapPoint,
                            endpointLabel = stringResource(R.string.metro_destination),
                            snapshot = snapshot,
                            english = english,
                        )
                        Text(
                            stringResource(R.string.map_picker_route_disclosure),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            stringResource(R.string.walking_routes_disclosure),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (originId != null && originId == destinationId) {
                            Text(stringResource(R.string.metro_same_station), color = MaterialTheme.colorScheme.error)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Button(
                                onClick = {
                                    val origin = originId
                                    val destination = destinationId
                                    if (origin != null && destination != null && origin != destination) {
                                        searchPair = origin to destination
                                        walkingRequestToken++
                                    }
                                },
                                enabled = originId != null && destinationId != null && originId != destinationId,
                                modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            ) {
                                Text(stringResource(R.string.metro_find_routes))
                            }
                            TextButton(
                                onClick = {
                                    val oldId = originId
                                    val oldQuery = originQuery
                                    val oldMapPoint = originMapPoint
                                    originId = destinationId
                                    originQuery = destinationQuery
                                    originMapPoint = destinationMapPoint
                                    destinationId = oldId
                                    destinationQuery = oldQuery
                                    destinationMapPoint = oldMapPoint
                                    searchPair = null
                                },
                                enabled = originId != null || destinationId != null,
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text(stringResource(R.string.metro_swap))
                            }
                        }
                    }
                }
                if (result != null) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(stringResource(R.string.metro_results_title), style = MaterialTheme.typography.titleLarge)
                            Text(stringResource(R.string.metro_results_caption), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    item {
                        WalkingRoutesSummary(
                            state = walkingState,
                            needsOriginPoint = originMapPoint == null,
                            needsDestinationPoint = destinationMapPoint == null,
                            originStationName = searchPair?.first
                                ?.let(snapshot.stations::get)
                                ?.let { stationName(it, english) }
                                .orEmpty(),
                            destinationStationName = searchPair?.second
                                ?.let(snapshot.stations::get)
                                ?.let { stationName(it, english) }
                                .orEmpty(),
                        )
                    }
                    if (result.paths.isEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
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
                        itemsIndexed(result.paths, key = { _, path -> path.edges.hashCode() }) { index, path ->
                            MetroRouteCard(
                                index = index + 1,
                                path = path,
                                snapshot = snapshot,
                                english = english,
                                walkingAccess = accessRoute,
                                walkingEgress = egressRoute,
                                selected = index == selectedRouteIndex,
                                onSelect = { selectedRouteIndex = index },
                            )
                        }
                        if (result.truncated) {
                            item {
                                Text(stringResource(R.string.metro_search_incomplete), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
                item {
                    MetroDataNotice(
                        snapshot = snapshot,
                        failed = loadFailed,
                        onOpenSource = {
                            uriHandler.openUri("https://github.com/aliinreallife/metto-data/tree/89c3d8126a94a4e3e453314fbe5c9abfc87cca52/data/cities/tehran")
                        },
                        onOpenLicense = {
                            uriHandler.openUri("https://github.com/aliinreallife/metto-data/blob/89c3d8126a94a4e3e453314fbe5c9abfc87cca52/DATA_LICENSE.md")
                        },
                    )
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
        BoxWithConstraints(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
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
                        shape = RoundedCornerShape(20.dp),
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

    val activeMapTarget = mapPickTarget
    if (activeMapTarget != null && snapshot != null) {
        val isOrigin = activeMapTarget == MapPickTarget.ORIGIN
        val savedCoordinate = if (isOrigin) originMapPoint else destinationMapPoint
        val selectedStationId = if (isOrigin) originId else destinationId
        val selectedStation = selectedStationId?.let(snapshot.stations::get)
        val initialCoordinate = savedCoordinate?.let(::decodeMapCoordinate)
            ?: selectedStation?.let { MapCoordinate(it.latitude, it.longitude) }
            ?: MapCoordinate(35.6892, 51.3890)
        MapPointPickerDialog(
            title = stringResource(
                if (isOrigin) R.string.map_pick_origin else R.string.map_pick_destination,
            ),
            initialCoordinate = initialCoordinate,
            snapshot = snapshot,
            english = english,
            onDismiss = { mapPickTarget = null },
            onConfirm = { coordinate, station, _ ->
                if (isOrigin) {
                    originId = station.id
                    originQuery = stationName(station, english)
                    originMapPoint = coordinate.encodeMapCoordinate()
                } else {
                    destinationId = station.id
                    destinationQuery = stationName(station, english)
                    destinationMapPoint = coordinate.encodeMapCoordinate()
                }
                searchPair = null
                mapPickTarget = null
            },
        )
    }
}

@Composable
private fun WalkingRoutesSummary(
    state: WalkingRoutesUiState,
    needsOriginPoint: Boolean,
    needsDestinationPoint: Boolean,
    originStationName: String,
    destinationStationName: String,
) {
    val uriHandler = LocalUriHandler.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.walking_routes_title), style = MaterialTheme.typography.titleMedium)
            when (state) {
                WalkingRoutesUiState.Idle -> {
                    Text(stringResource(R.string.walking_select_points), style = MaterialTheme.typography.bodyMedium)
                }
                WalkingRoutesUiState.Loading -> {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                        Text(stringResource(R.string.walking_routes_loading), style = MaterialTheme.typography.bodyMedium)
                    }
                }
                is WalkingRoutesUiState.Ready -> {
                    if (needsOriginPoint || needsDestinationPoint) {
                        Text(
                            stringResource(R.string.walking_select_points),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (state.access != null) {
                        WalkingLegSummary(
                            label = stringResource(R.string.walking_access_title, originStationName),
                            result = state.access,
                        )
                    }
                    if (state.egress != null) {
                        WalkingLegSummary(
                            label = stringResource(R.string.walking_egress_title, destinationStationName),
                            result = state.egress,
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
    }
}

@Composable
private fun WalkingLegSummary(label: String, result: WalkingRouteResult) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        when (result) {
            is WalkingRouteResult.Success -> Text(
                stringResource(
                    R.string.walking_route_measure,
                    ceil(result.route.leg.durationSeconds / 60.0).toInt().coerceAtLeast(1),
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
    WalkingError.SnapLimitExceeded,
    WalkingError.SnapEvidenceMissing,
    WalkingError.SnapValidationLimitExceeded -> R.string.walking_snap_too_far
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
private fun MapPointSummary(
    point: String?,
    endpointLabel: String,
    snapshot: TehranMetroSnapshot,
    english: Boolean,
) {
    val coordinate = point?.let(::decodeMapCoordinate) ?: return
    val nearest = remember(snapshot, coordinate) {
        snapshot.nearestRoutableStation(coordinate.latitude, coordinate.longitude)
    } ?: return
    val nearestName = stationName(nearest.station, english)
    Text(
        stringResource(
            R.string.map_point_summary,
            endpointLabel,
            formatMapCoordinate(coordinate),
            nearestName,
            nearest.distanceMeters,
        ),
        modifier = Modifier.fillMaxWidth(),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun StationSelectionField(
    label: String,
    query: String,
    selectedId: String?,
    snapshot: TehranMetroSnapshot,
    english: Boolean,
    onQueryChange: (String) -> Unit,
    onSelect: (TehranMetroStation) -> Unit,
) {
    val suggestions = remember(snapshot, query, selectedId) {
        if (selectedId == null) snapshot.searchStations(query).take(6) else emptyList()
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text(label) },
            singleLine = true,
        )
        if (suggestions.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    suggestions.forEach { station ->
                        TextButton(
                            onClick = { onSelect(station) },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = stationName(station, english),
                                modifier = Modifier.fillMaxWidth(),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodyLarge,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetroDataNotice(snapshot: TehranMetroSnapshot?, failed: Boolean, onOpenSource: () -> Unit, onOpenLicense: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.metro_data_notice),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.metro_data_attribution),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (snapshot != null) {
                Text(
                    text = stringResource(R.string.metro_snapshot_version, snapshot.generatedAt.take(10), snapshot.version),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else if (failed) {
                Text(stringResource(R.string.metro_snapshot_error), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onOpenSource, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.metro_source_data))
                }
                TextButton(onClick = onOpenLicense, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.metro_source_license))
                }
            }
        }
    }
}

private sealed interface MetroRouteStep {
    data class Ride(val pattern: ServicePattern, val stationIds: List<String>) : MetroRouteStep
    data class Transfer(val stationId: String, val fromLineId: String, val toLineId: String) : MetroRouteStep
}

private fun buildRouteSteps(path: MetroPath, snapshot: TehranMetroSnapshot): List<MetroRouteStep> {
    val result = mutableListOf<MetroRouteStep>()
    var activePattern: ServicePattern? = null
    var activeStations = mutableListOf<String>()

    fun finishRide() {
        activePattern?.let { result += MetroRouteStep.Ride(it, activeStations.toList()) }
        activePattern = null
        activeStations = mutableListOf()
    }

    path.edges.forEach { edge ->
        when (edge) {
            is MetroEdge.Ride -> {
                val pattern = snapshot.graph.patterns.getValue(edge.from.patternId)
                if (activePattern?.id != pattern.id) {
                    finishRide()
                    activePattern = pattern
                    activeStations += edge.from.stationId
                }
                activeStations += edge.to.stationId
            }
            is MetroEdge.Transfer -> {
                finishRide()
                val fromLine = snapshot.graph.patterns.getValue(edge.from.patternId).lineId
                val toLine = snapshot.graph.patterns.getValue(edge.to.patternId).lineId
                result += MetroRouteStep.Transfer(edge.from.stationId, fromLine, toLine)
            }
        }
    }
    finishRide()
    return result
}

@Composable
private fun MetroRouteCard(
    index: Int,
    path: MetroPath,
    snapshot: TehranMetroSnapshot,
    english: Boolean,
    walkingAccess: WalkingRoute?,
    walkingEgress: WalkingRoute?,
    selected: Boolean,
    onSelect: () -> Unit,
) {
    val steps = remember(path, snapshot) { buildRouteSteps(path, snapshot) }
    val totalWalkingMeters = (walkingAccess?.leg?.distanceMeters ?: 0.0) +
        (walkingEgress?.leg?.distanceMeters ?: 0.0)

    Surface(
        modifier = Modifier.fillMaxWidth().selectable(
            selected = selected,
            onClick = onSelect,
            role = Role.RadioButton,
        ),
        shape = RoundedCornerShape(18.dp),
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(stringResource(R.string.metro_route_option, index), style = MaterialTheme.typography.titleMedium)
                    Text(
                        stringResource(R.string.metro_route_counts, path.stops, path.transfers),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (totalWalkingMeters > 0.0) {
                    Text(
                        stringResource(R.string.route_total_walking, walkingDistanceLabel(totalWalkingMeters)),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                walkingAccess?.let { WalkingLegChip(it, MaterialTheme.colorScheme.secondary) }
                steps.forEach { step ->
                    when (step) {
                        is MetroRouteStep.Ride -> {
                            RouteLineChip(snapshot.lines.getValue(step.pattern.lineId))
                        }
                        is MetroRouteStep.Transfer -> {
                            TransferLegChip(stationName(snapshot.stations.getValue(step.stationId), english))
                        }
                    }
                }
                walkingEgress?.let { WalkingLegChip(it, MaterialTheme.colorScheme.primary) }
            }

            steps.filterIsInstance<MetroRouteStep.Ride>().forEach { ride ->
                Text(
                    ride.stationIds.joinToString("  →  ") {
                        stationName(snapshot.stations.getValue(it), english)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun WalkingLegChip(route: WalkingRoute, accentColor: Color) {
    Surface(
        shape = RoundedCornerShape(8.dp),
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
        shape = RoundedCornerShape(8.dp),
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
        shape = RoundedCornerShape(8.dp),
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

