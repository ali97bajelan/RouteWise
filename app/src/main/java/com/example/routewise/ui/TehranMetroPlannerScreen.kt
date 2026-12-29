package com.example.routewise.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.routewise.R
import com.example.routewise.BuildConfig
import com.example.routewise.routing.ValhallaWalkingProvider
import com.example.routewise.routing.ValhallaWalkingProviderConfig
import com.example.routewise.data.MetroTimetable
import com.example.routewise.routing.PersistentWalkingProvider
import com.example.routewise.routing.WalkingPathCache
import com.example.routewise.routing.CandidateStation
import com.example.routewise.routing.Coordinate
import com.example.routewise.routing.LOCATION_ROUTE_LIMIT
import com.example.routewise.routing.LocationJourney
import com.example.routewise.routing.WalkingEndpoints
import com.example.routewise.routing.WalkingRouteResult
import com.example.routewise.routing.loadWalkingDetails
import com.example.routewise.routing.nearestEntrance
import com.example.routewise.routing.LocationJourneyOrder
import com.example.routewise.routing.LocationJourneyPlan
import com.example.routewise.routing.LocationOrderExplanation
import com.example.routewise.routing.MINUTES_PER_METRO_STOP
import com.example.routewise.routing.MINUTES_PER_METRO_TRANSFER
import com.example.routewise.routing.MetroPath
import com.example.routewise.routing.MetroRouteStep
import com.example.routewise.routing.MetroRouter
import com.example.routewise.routing.OsrmWalkingProvider
import com.example.routewise.routing.PrefetchedWalkingProvider
import com.example.routewise.routing.balancedLocationScores
import com.example.routewise.routing.buildRouteSteps
import com.example.routewise.routing.explainLocationOrder
import com.example.routewise.routing.orderLocationJourneys
import java.net.URI
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun TehranMetroPlannerScreen(onBrowseStations: () -> Unit, onBrowseSavedJourneys: () -> Unit, onSettings: () -> Unit) {
    val context = LocalContext.current
    val english = LocalConfiguration.current.locales[0].language == "en"
    var loadState by remember { mutableStateOf<MetroSnapshotUiState>(MetroSnapshotUiState.Loading) }
    val network = loadState as? MetroSnapshotUiState.Ready
    val snapshot = network?.snapshot
    val loadFailed = loadState == MetroSnapshotUiState.Failed

    val originMapPointState = rememberSaveable { mutableStateOf<String?>(null) }
    var originMapPoint by originMapPointState
    val destinationMapPointState = rememberSaveable { mutableStateOf<String?>(null) }
    var destinationMapPoint by destinationMapPointState
    val originStationIdState = rememberSaveable { mutableStateOf<String?>(null) }
    var originStationId by originStationIdState
    val destinationStationIdState = rememberSaveable { mutableStateOf<String?>(null) }
    var destinationStationId by destinationStationIdState
    var mapPickTarget by remember { mutableStateOf<MapPickTarget?>(null) }
    var addressPickTarget by remember { mutableStateOf<MapPickTarget?>(null) }
    var stationPickTarget by remember { mutableStateOf<MapPickTarget?>(null) }
    val searchRequestedState = rememberSaveable { mutableStateOf(false) }
    var searchRequested by searchRequestedState
    val walkingRequestTokenState = remember { mutableIntStateOf(0) }
    val chosenPathState = remember { mutableStateOf<MetroPath?>(null) }
    val savedResultPageState = rememberSaveable { mutableStateOf(RoutePage.EDIT.savedValue) }
    var savedResultPage by savedResultPageState
    val routeOrderState = rememberSaveable { mutableStateOf(LocationJourneyOrder.ESTIMATED_EFFORT) }
    var routeOrder by routeOrderState
    val useValhalla = BuildConfig.VALHALLA_BASE_URL.isNotBlank()
    val useMatrices = true
    val usesPublicDemo = useValhalla && URI(BuildConfig.VALHALLA_BASE_URL).host.equals("valhalla1.openstreetmap.de", ignoreCase = true)
    val walkingProvider = remember {
        val delegate = if (useValhalla) {
            val baseUri = URI(BuildConfig.VALHALLA_BASE_URL)
            val provider = ValhallaWalkingProvider(
                ValhallaWalkingProviderConfig(
                    baseUri = baseUri,
                    clientId = "routewise-android",
                    userAgent = "RouteWise/1.0 (Android)",
                    requestIntervalMillis = 1_000,
                    maxEndpointSnapGapMeters = 75.0,
                    sourceId = "Valhalla walking service",
                    maxConcurrentRequests = 1,
                    maxRetries = 0,
                ),
            )
            provider
        } else {
            OsrmWalkingProvider()
        }
        val providerId = if (useValhalla) BuildConfig.VALHALLA_BASE_URL else "https://routing.openstreetmap.de/routed-foot"
        PrefetchedWalkingProvider(PersistentWalkingProvider(delegate, WalkingPathCache.get(context), providerId))
    }
    val router = remember(snapshot) { snapshot?.let { MetroRouter(it.graph) } }
    val savedJourneyStore = remember(context) { SavedMetroJourneyStore(context) }
    val saveScope = rememberCoroutineScope()
    var timetable by remember { mutableStateOf(MetroTimetable(emptyList())) }
    val travelTimeTextState = rememberSaveable {
        val now = LocalDateTime.now(ZoneId.of("Asia/Tehran"))
        mutableStateOf((if (now.second == 0 && now.nano == 0) now else now.plusMinutes(1)).withSecond(0).withNano(0).toString())
    }
    var travelTimeText by travelTimeTextState
    val travelTime = LocalDateTime.parse(travelTimeText)
    val holidayState = rememberSaveable { mutableStateOf(false) }
    var holiday by holidayState

    val dataSource = remember(context) { PlannerDataSource(context.applicationContext) }
    val searchController = remember(walkingProvider) { PlannerSearchController(walkingProvider, useMatrices) }
    val plannerState = rememberPlannerUiState(
        originMapPointState = originMapPointState,
        destinationMapPointState = destinationMapPointState,
        originStationIdState = originStationIdState,
        destinationStationIdState = destinationStationIdState,
        searchRequestedState = searchRequestedState,
        walkingRequestTokenState = walkingRequestTokenState,
        chosenPathState = chosenPathState,
        savedResultPageState = savedResultPageState,
        routeOrderState = routeOrderState,
        travelTimeTextState = travelTimeTextState,
        holidayState = holidayState,
        saveScope = saveScope,
        savedJourneyStore = savedJourneyStore,
    )
    val requestedResultPage = RoutePage.fromSavedValue(savedResultPage)

    LaunchedEffect(dataSource) {
        loadState = try {
            dataSource.loadSnapshot()
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            MetroSnapshotUiState.Failed
        }
    }

    LaunchedEffect(dataSource) {
        timetable = dataSource.loadTimetable()
    }

    val mapOrigin = originMapPoint?.let(::decodeMapCoordinate)?.let { Coordinate(it.latitude, it.longitude) }
    val mapDestination = destinationMapPoint?.let(::decodeMapCoordinate)?.let { Coordinate(it.latitude, it.longitude) }
    LaunchedEffect(network, mapOrigin, originStationId) {
        if (network != null && mapOrigin != null && originStationId == null) {
            searchController.prefetchWalkingEstimates(mapOrigin, network.stations, boarding = true)
        }
    }
    LaunchedEffect(network, mapDestination, destinationStationId) {
        if (network != null && mapDestination != null && destinationStationId == null) {
            searchController.prefetchWalkingEstimates(mapDestination, network.stations, boarding = false)
        }
    }
    var plan by remember(
        snapshot,
        mapOrigin,
        mapDestination,
        originStationId,
        destinationStationId,
        searchRequested,
        plannerState.walkingRequestToken,
    ) {
        mutableStateOf<LocationJourneyPlan?>(null)
    }
    val result = plan
    LaunchedEffect(result != null) { if (result != null) savedResultPage = RoutePage.COMPARE.savedValue }
    val isSearching = searchRequested && (result == null || result.updating)
    val orderedJourneys = remember(result, routeOrder) {
        result?.let { orderLocationJourneys(it.journeys, routeOrder) }.orEmpty()
    }
    val balancedScores = remember(orderedJourneys, routeOrder) {
        if (routeOrder == LocationJourneyOrder.BALANCED) balancedLocationScores(orderedJourneys) else emptyList()
    }
    val selectedJourney = plannerState.selectedJourney(result, orderedJourneys)
    val selectedPath = selectedJourney?.metro
    val pageContent = requestedResultPage.content(result, selectedJourney)
    val resultPage = when (pageContent) {
        RoutePageContent.Planner -> RoutePage.EDIT
        is RoutePageContent.Compare -> RoutePage.COMPARE
        is RoutePageContent.Details -> pageContent.page
    }
    BackHandler(enabled = resultPage != RoutePage.EDIT) {
        savedResultPage = if (resultPage == RoutePage.COMPARE) RoutePage.EDIT.savedValue else RoutePage.COMPARE.savedValue
    }
    LaunchedEffect(requestedResultPage, result != null, selectedPath) {
        if (result == null && requestedResultPage != RoutePage.EDIT) {
            savedResultPage = RoutePage.EDIT.savedValue
        } else if (result != null && requestedResultPage in setOf(RoutePage.STEPS, RoutePage.MAP) && selectedJourney == null) {
            savedResultPage = RoutePage.COMPARE.savedValue
        }
    }
    LaunchedEffect(selectedPath) { plannerState.onSelectedPathChanged(selectedPath) }
    val savingJourney = plannerState.savingJourney
    val saveMessage = plannerState.saveMessageFor(selectedPath)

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
    val selectedMetroLineSegments = remember(selectedPath, snapshot) {
        if (selectedPath == null || snapshot == null) {
            emptyList()
        } else {
            buildMetroMapLineSegments(buildRouteSteps(selectedPath, snapshot.graph), snapshot)
        }
    }
    var detailWalks by remember(snapshot, mapOrigin, mapDestination, originStationId, destinationStationId, plannerState.walkingRequestToken) {
        mutableStateOf<Map<WalkingEndpoints, WalkingRouteResult>>(emptyMap())
    }
    fun detailEndpoint(journey: LocationJourney, boarding: Boolean): WalkingEndpoints? {
        val endpoint = if (boarding) mapOrigin else mapDestination
        val stationId = if (boarding) journey.pair.originId else journey.pair.destinationId
        val leg = if (boarding) journey.accessRoute else journey.egressRoute
        if (endpoint == null || leg?.isMatrixEstimate != true) return null
        val entrance = network?.stations?.firstOrNull { it.id == stationId }?.nearestEntrance(endpoint) ?: return null
        return if (boarding) WalkingEndpoints(endpoint, entrance.coordinate) else WalkingEndpoints(entrance.coordinate, endpoint)
    }
    val detailsOpen = pageContent is RoutePageContent.Details
    LaunchedEffect(detailsOpen, selectedJourney?.pair, orderedJourneys, useMatrices) {
        if (useMatrices && detailsOpen && selectedJourney != null) {
            val options = listOf(selectedJourney) + orderedJourneys.take(3)
            for (journey in options) {
                val legs = listOfNotNull(detailEndpoint(journey, true), detailEndpoint(journey, false))
                    .filterNot { it in detailWalks }
                if (legs.isNotEmpty()) {
                    detailWalks = detailWalks + loadWalkingDetails(walkingProvider, listOf(legs))
                }
            }
        }
    }
    val detailedJourney = selectedJourney?.let { journey ->
        journey.copy(
            access = detailEndpoint(journey, true)?.let(detailWalks::get) ?: journey.access,
            egress = detailEndpoint(journey, false)?.let(detailWalks::get) ?: journey.egress,
        )
    }
    val accessRoute = detailedJourney?.accessRoute
    val egressRoute = detailedJourney?.egressRoute

    LaunchedEffect(
        network,
        mapOrigin,
        mapDestination,
        originStationId,
        destinationStationId,
        searchRequested,
        plannerState.walkingRequestToken,
    ) {
        if (!searchRequested || router == null || network == null || mapOrigin == null || mapDestination == null) {
            return@LaunchedEffect
        }
        plan = withContext(Dispatchers.Default) {
            searchController.search(
                router = router,
                origin = mapOrigin,
                destination = mapDestination,
                stations = network.stations,
                originStationId = originStationId,
                destinationStationId = destinationStationId,
            ) { partial ->
                withContext(Dispatchers.Main.immediate) { plan = partial }
            }
        }
    }

    val panelListState = rememberLazyListState()
    val plannerPanelContent: @Composable (Modifier, Boolean) -> Unit = { panelModifier, showMapPreview ->
        LazyColumn(
            state = panelListState,
            modifier = panelModifier.widthIn(max = 640.dp).fillMaxSize(),
            contentPadding = PaddingValues(horizontal = RouteWiseSpacing.lg, vertical = RouteWiseSpacing.md),
            verticalArrangement = Arrangement.spacedBy(RouteWiseSpacing.md),
        ) {
            item {
                PlannerHeaderSection(
                    onSettings = onSettings,
                    onBrowseStations = onBrowseStations,
                    onBrowseSavedJourneys = onBrowseSavedJourneys,
                )
            }
            if (showMapPreview && snapshot != null) {
                item {
                    PlannerMapPreview(
                        origin = mapOrigin,
                        destination = mapDestination,
                        metroStations = selectedMetroStations,
                        metroLineSegments = selectedMetroLineSegments,
                        accessRoute = accessRoute,
                        egressRoute = egressRoute,
                    )
                }
            }
            if (snapshot != null) {
                item {
                    val disclosure = when {
                        usesPublicDemo -> R.string.walking_valhalla_demo_disclosure
                        useValhalla -> R.string.walking_matrix_disclosure
                        else -> R.string.walking_routes_disclosure
                    }
                    Text(stringResource(disclosure), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                item {
                    PlannerEndpointPickerActions(
                        originValue = originStationId?.let(snapshot.stations::get)?.let { stationName(it, english) }
                            ?: originMapPoint?.let(::decodeMapCoordinate)?.let(::formatMapCoordinate),
                        destinationValue = destinationStationId?.let(snapshot.stations::get)?.let { stationName(it, english) }
                            ?: destinationMapPoint?.let(::decodeMapCoordinate)?.let(::formatMapCoordinate),
                        canSwap = mapOrigin != null || mapDestination != null,
                        onSwap = plannerState::swapEndpoints,
                        onPickOriginMap = { mapPickTarget = MapPickTarget.ORIGIN },
                        onPickDestinationMap = { mapPickTarget = MapPickTarget.DESTINATION },
                        onPickOriginAddress = { addressPickTarget = MapPickTarget.ORIGIN },
                        onPickDestinationAddress = { addressPickTarget = MapPickTarget.DESTINATION },
                        onPickOriginStation = { stationPickTarget = MapPickTarget.ORIGIN },
                        onPickDestinationStation = { stationPickTarget = MapPickTarget.DESTINATION },
                    )
                }
                item {
                    PlannerDepartureSection(
                        travelTime = travelTime,
                        holiday = holiday,
                        onTravelTimeChange = { travelTimeText = it },
                        onHolidayChange = { holiday = it },
                    )
                }
                item {
                    PlannerSearchActions(
                        canSearch = mapOrigin != null && mapDestination != null && !isSearching,
                        onSearch = plannerState::requestSearch,
                    )
                }
                if (result == null) {
                    item {
                        RouteWiseCard {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(RouteWiseSpacing.lg),
                                verticalArrangement = Arrangement.spacedBy(RouteWiseSpacing.xs),
                            ) {
                                Text(stringResource(R.string.metro_results_title), style = MaterialTheme.typography.titleMedium)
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
                            }
                        }
                    }
                }
                if (isSearching) {
                    item {
                        RouteWiseProgress(stringResource(R.string.metro_routes_loading)) {
                            RouteWiseTextButton(onClick = { plannerState.cancelSearch() }) {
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
                            if (result.hasSearchWarnings(includeWalking = true)) {
                                RouteSearchWarnings(result, includeWalking = true)
                            }
                            if (result.journeys.isNotEmpty()) {
                                Text(stringResource(R.string.metro_sort_options), style = MaterialTheme.typography.titleMedium)
                                RouteOrderSelector(routeOrder, plannerState::selectOrder)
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
                            SaveJourneyAction(
                                onSave = { plannerState.saveJourney(selectedJourney, snapshot) },
                                saving = savingJourney,
                                message = saveMessage,
                            )
                        }
                    }
                    selectedJourney?.takeIf { selected -> orderedJourneys.none { it.metro == selected.metro } }?.let { selected ->
                        item {
                            MetroRouteCard(
                                index = 0,
                                journey = selected,
                                routeLabel = stringResource(R.string.metro_selected_route),
                                showBalancedScore = routeOrder == LocationJourneyOrder.BALANCED,
                                balancedScore = null,
                                snapshot = snapshot,
                                english = english,
                                timetable = timetable,
                                travelTime = travelTime,
                                holiday = holiday,
                                selected = true,
                                onSelect = { plannerState.selectJourney(selected) },
                            )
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
                                onSelect = { plannerState.selectJourney(journey) },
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
        when (val content = pageContent) {
            RoutePageContent.Planner -> BoxWithConstraints(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
                if (maxWidth >= 840.dp) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        JourneyRouteMap(
                            origin = mapOrigin,
                            destination = mapDestination,
                            metroStations = selectedMetroStations,
                            metroLineSegments = selectedMetroLineSegments,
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
                            plannerPanelContent(Modifier.fillMaxSize(), false)
                        }
                    }
                } else {
                    plannerPanelContent(Modifier.fillMaxSize(), true)
                }
            }
            is RoutePageContent.Compare -> {
                if (snapshot != null) RouteResultsScreen(
                    content = content,
                    journeys = orderedJourneys,
                    snapshot = snapshot,
                    english = english,
                    order = routeOrder,
                    onOrder = plannerState::selectOrder,
                    onSelect = { plannerState.selectJourney(it); savedResultPage = RoutePage.STEPS.savedValue },
                    onPage = { savedResultPage = it.savedValue },
                    timetable = timetable,
                    travelTime = travelTime,
                    holiday = holiday,
                )
            }
            is RoutePageContent.Details -> {
                if (snapshot != null) JourneyDetailsScreen(
                    journey = detailedJourney ?: content.journey,
                    page = content.page,
                    snapshot = snapshot,
                    english = english,
                    onPage = { savedResultPage = it.savedValue },
                    origin = mapOrigin,
                    destination = mapDestination,
                    stations = selectedMetroStations,
                    routingStations = network.stations,
                    originStationId = originStationId,
                    destinationStationId = destinationStationId,
                    onSave = { plannerState.saveJourney(detailedJourney ?: content.journey, snapshot) },
                    saving = savingJourney,
                    saveMessage = saveMessage,
                    updating = content.plan.updating,
                )
            }
        }
    }

    addressPickTarget?.let { target ->
        val savedCoordinate = if (target == MapPickTarget.ORIGIN) originMapPoint else destinationMapPoint
        AddressSearchDialog(
            title = stringResource(if (target == MapPickTarget.ORIGIN) R.string.address_pick_origin else R.string.address_pick_destination),
            initialCoordinate = savedCoordinate?.let(::decodeMapCoordinate) ?: MapCoordinate(35.6892, 51.3890),
            onDismiss = { addressPickTarget = null },
            onConfirm = { coordinate ->
                plannerState.updateEndpoint(target, coordinate)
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
                    plannerState.updateEndpoint(activeMapTarget, coordinate)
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
                plannerState.updateEndpoint(activeStationTarget, MapCoordinate(station.latitude, station.longitude), station.id)
                stationPickTarget = null
            },
        )
    }
}

