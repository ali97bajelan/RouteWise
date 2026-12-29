package com.example.routewise.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.routewise.R
import com.example.routewise.data.TehranMetroSnapshot
import com.example.routewise.routing.LocationJourney
import com.example.routewise.routing.LocationJourneyOrder
import com.example.routewise.routing.LocationJourneyPlan
import com.example.routewise.routing.MetroPath
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

internal enum class MapPickTarget { ORIGIN, DESTINATION }

/** Owns planner state transitions while the composable retains compatible saveable slots. */
@Stable
internal class PlannerUiState internal constructor(
    internal val originMapPointState: MutableState<String?>,
    internal val destinationMapPointState: MutableState<String?>,
    internal val originStationIdState: MutableState<String?>,
    internal val destinationStationIdState: MutableState<String?>,
    internal val searchRequestedState: MutableState<Boolean>,
    internal val walkingRequestTokenState: MutableIntState,
    chosenPathState: MutableState<MetroPath?>,
    internal val savedResultPageState: MutableState<String>,
    internal val routeOrderState: MutableState<LocationJourneyOrder>,
    internal val travelTimeTextState: MutableState<String>,
    internal val holidayState: MutableState<Boolean>,
    private val saveScope: CoroutineScope,
    private val savedJourneyStore: SavedMetroJourneyStore,
) {
    var originMapPoint by originMapPointState
    var destinationMapPoint by destinationMapPointState
    var originStationId by originStationIdState
    var destinationStationId by destinationStationIdState
    var searchRequested by searchRequestedState
    var walkingRequestToken by walkingRequestTokenState
    var routeOrder by routeOrderState
    var holiday by holidayState

    var chosenPath by chosenPathState
        private set
    var savingJourney by mutableStateOf(false)
        private set
    var saveMessage by mutableStateOf<Int?>(null)
        private set
    private var messagePath by mutableStateOf<MetroPath?>(null)
    private var currentSelection by mutableStateOf<MetroPath?>(null)

    fun updateEndpoint(target: MapPickTarget, coordinate: MapCoordinate, stationId: String? = null) {
        val encoded = coordinate.encodeMapCoordinate()
        if (target == MapPickTarget.ORIGIN) {
            originMapPoint = encoded
            originStationId = stationId
        } else {
            destinationMapPoint = encoded
            destinationStationId = stationId
        }
        searchRequested = false
        chosenPath = null
        saveMessage = null
    }

    fun clearEndpoint(target: MapPickTarget) {
        if (target == MapPickTarget.ORIGIN) {
            originMapPoint = null
            originStationId = null
        } else {
            destinationMapPoint = null
            destinationStationId = null
        }
        searchRequested = false
        chosenPath = null
        saveMessage = null
    }

    fun swapEndpoints() {
        val oldOrigin = originMapPoint
        originMapPoint = destinationMapPoint
        destinationMapPoint = oldOrigin
        val oldOriginStation = originStationId
        originStationId = destinationStationId
        destinationStationId = oldOriginStation
        searchRequested = false
        chosenPath = null
        saveMessage = null
    }

    fun requestSearch() {
        chosenPath = null
        saveMessage = null
        searchRequested = true
        walkingRequestToken++
    }

    fun cancelSearch() {
        searchRequested = false
    }

    fun selectOrder(order: LocationJourneyOrder) {
        routeOrder = order
        chosenPath = null
        saveMessage = null
    }

    fun selectJourney(journey: LocationJourney) {
        chosenPath = journey.metro
        saveMessage = null
    }

    fun selectedJourney(plan: LocationJourneyPlan?, ordered: List<LocationJourney>): LocationJourney? =
        selectedPlannerJourney(plan, chosenPath, ordered)

    fun onSelectedPathChanged(path: MetroPath?) {
        if (currentSelection != path) {
            currentSelection = path
            messagePath = null
            saveMessage = null
        }
    }

    fun saveJourney(journey: LocationJourney, snapshot: TehranMetroSnapshot) {
        if (savingJourney) return
        messagePath = journey.metro
        savingJourney = true
        saveMessage = null
        saveScope.launch {
            try {
                savedJourneyStore.save(snapshotMetroJourney(journey, snapshot))
                if (currentSelection == journey.metro && messagePath == journey.metro) saveMessage = R.string.saved_metro_saved
            } catch (_: SavedMetroJourneyLimitException) {
                if (currentSelection == journey.metro && messagePath == journey.metro) saveMessage = R.string.saved_metro_limit
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                if (currentSelection == journey.metro && messagePath == journey.metro) saveMessage = R.string.saved_metro_error
            } finally {
                savingJourney = false
            }
        }
    }

    fun saveMessageFor(path: MetroPath?): Int? = saveMessage.takeIf { path == messagePath }
}

internal fun selectedPlannerJourney(
    plan: LocationJourneyPlan?,
    chosenPath: MetroPath?,
    ordered: List<LocationJourney>,
): LocationJourney? = plan?.allJourneys?.firstOrNull { it.metro == chosenPath } ?: ordered.firstOrNull()

@Composable
internal fun rememberPlannerUiState(
    originMapPointState: MutableState<String?>,
    destinationMapPointState: MutableState<String?>,
    originStationIdState: MutableState<String?>,
    destinationStationIdState: MutableState<String?>,
    searchRequestedState: MutableState<Boolean>,
    walkingRequestTokenState: MutableIntState,
    chosenPathState: MutableState<MetroPath?>,
    savedResultPageState: MutableState<String>,
    routeOrderState: MutableState<LocationJourneyOrder>,
    travelTimeTextState: MutableState<String>,
    holidayState: MutableState<Boolean>,
    saveScope: CoroutineScope,
    savedJourneyStore: SavedMetroJourneyStore,
): PlannerUiState = remember(
    originMapPointState, destinationMapPointState, originStationIdState, destinationStationIdState,
    searchRequestedState, walkingRequestTokenState, chosenPathState, savedResultPageState,
    routeOrderState, travelTimeTextState, holidayState, saveScope, savedJourneyStore,
) {
    PlannerUiState(
        originMapPointState, destinationMapPointState, originStationIdState, destinationStationIdState,
        searchRequestedState, walkingRequestTokenState, chosenPathState, savedResultPageState,
        routeOrderState, travelTimeTextState, holidayState, saveScope, savedJourneyStore,
    )
}
