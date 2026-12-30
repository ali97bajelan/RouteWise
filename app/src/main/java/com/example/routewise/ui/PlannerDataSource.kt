package com.example.routewise.ui

import android.content.Context
import com.example.routewise.data.MetroTimetable
import com.example.routewise.data.TehranMetroSnapshot
import com.example.routewise.data.TehranMetroSnapshotReader
import com.example.routewise.data.matchedDirectoryStations
import com.example.routewise.data.readMetroTimetable
import com.example.routewise.data.readStationDirectory
import com.example.routewise.data.routingStations
import com.example.routewise.routing.CandidateStation
import com.example.routewise.routing.Coordinate
import com.example.routewise.routing.LocationJourneyPlan
import com.example.routewise.routing.LocationJourneyPlanner
import com.example.routewise.routing.MetroRouter
import com.example.routewise.routing.WalkingProvider
import com.example.routewise.routing.StationSelector
import com.example.routewise.routing.LOCATION_CANDIDATE_LIMIT
import com.example.routewise.routing.directionalWalkingMatrix
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal sealed interface MetroSnapshotUiState {
    data object Loading : MetroSnapshotUiState
    data class Ready(
        val snapshot: TehranMetroSnapshot,
        val stations: List<CandidateStation>,
        val directoryStationIds: Map<String, String>,
    ) : MetroSnapshotUiState
    data object Failed : MetroSnapshotUiState
}

internal class PlannerDataSource(private val context: Context) {
    suspend fun loadSnapshot(): MetroSnapshotUiState.Ready = withContext(Dispatchers.IO) {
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

    suspend fun loadTimetable(): MetroTimetable = withContext(Dispatchers.IO) {
        val schedules = listOf(
            "line-1.json", "line-2.json", "line-3.json", "line-4.json",
            "line-5.json", "line-6.json", "line-7.json",
        ).flatMap { filename ->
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

internal class PlannerSearchController(private val walkingProvider: WalkingProvider, private val useMatrices: Boolean = false) {
    suspend fun prefetchWalkingEstimates(endpoint: Coordinate, stations: List<CandidateStation>, boarding: Boolean) {
        withContext(Dispatchers.Default) {
            val shortlist = StationSelector(shortlistLimit = LOCATION_CANDIDATE_LIMIT).shortlist(endpoint, stations)
            directionalWalkingMatrix(
                walkingProvider, endpoint, endpoint,
                origins = if (boarding) shortlist else emptyList(),
                destinations = if (boarding) emptyList() else shortlist,
            )
        }
    }

    suspend fun search(
        router: MetroRouter,
        origin: Coordinate,
        destination: Coordinate,
        stations: List<CandidateStation>,
        originStationId: String?,
        destinationStationId: String?,
        onProgress: suspend (LocationJourneyPlan) -> Unit,
    ): LocationJourneyPlan = LocationJourneyPlanner(walkingProvider, useMatrices, router::estimatedDurationSeconds) { from, to, limit ->
        router.rankedRoutes(from, to, limit)
    }.plan(origin, destination, stations, originStationId, destinationStationId, onProgress)
}
