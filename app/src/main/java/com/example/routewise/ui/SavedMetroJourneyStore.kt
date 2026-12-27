package com.example.routewise.ui

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.routewise.data.TehranMetroSnapshot
import com.example.routewise.routing.LocationJourney
import com.example.routewise.routing.MetroRouteStep
import com.example.routewise.routing.buildRouteSteps
import com.google.gson.Gson
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.savedMetroJourneysDataStore by preferencesDataStore(name = "saved_metro_journeys")
private const val SAVED_JOURNEY_LIMIT = 25
private const val SAVED_DATA_LIMIT = 256_000

internal data class SavedStationName(val id: String, val fa: String, val en: String?)
internal data class SavedMetroStep(
    val kind: String,
    val line: String,
    val nextLine: String?,
    val stations: List<SavedStationName>,
)
internal data class SavedWalkingLeg(val seconds: Double, val meters: Double)
internal data class SavedWalkingLegs(val access: SavedWalkingLeg?, val egress: SavedWalkingLeg?)
internal data class SavedMetroJourney(
    val id: String,
    val savedAtMillis: Long,
    val origin: SavedStationName,
    val destination: SavedStationName,
    val steps: List<SavedMetroStep>,
    val stopCount: Int,
    val transferCount: Int,
    val walkingSeconds: Double?,
    val walkingMeters: Double?,
    val walkingLegs: SavedWalkingLegs? = null,
)
private data class SavedMetroCollection(val version: Int, val journeys: List<SavedMetroJourney>)

internal sealed interface SavedMetroJourneyState {
    data object Loading : SavedMetroJourneyState
    data object Unavailable : SavedMetroJourneyState
    data class Ready(val journeys: List<SavedMetroJourney>) : SavedMetroJourneyState
}

internal class SavedMetroJourneyLimitException : IOException("Saved route limit reached")

/** A user-initiated snapshot of metro steps and walking totals; no endpoint coordinates are retained. */
internal fun snapshotMetroJourney(journey: LocationJourney, snapshot: TehranMetroSnapshot): SavedMetroJourney {
    fun name(id: String): SavedStationName = snapshot.stations.getValue(id).let { SavedStationName(id, it.nameFa, it.nameEn) }
    val steps = buildRouteSteps(journey.metro, snapshot.graph).map { step ->
        when (step) {
            is MetroRouteStep.Ride -> SavedMetroStep(
                "ride", snapshot.lines.getValue(step.pattern.lineId).code, null, step.stationIds.map(::name),
            )
            is MetroRouteStep.Transfer -> SavedMetroStep(
                "transfer", snapshot.lines.getValue(step.fromLineId).code, snapshot.lines.getValue(step.toLineId).code,
                listOf(name(step.fromStationId), name(step.toStationId)),
            )
        }
    }
    return SavedMetroJourney(
        UUID.randomUUID().toString(), System.currentTimeMillis(), name(journey.pair.originId), name(journey.pair.destinationId),
        steps, journey.metroStops, journey.metro.transfers, journey.walkingSeconds, journey.walkingMeters,
        SavedWalkingLegs(
            journey.accessRoute?.leg?.let { SavedWalkingLeg(it.durationSeconds, it.distanceMeters) },
            journey.egressRoute?.leg?.let { SavedWalkingLeg(it.durationSeconds, it.distanceMeters) },
        ),
    )
}

internal class SavedMetroJourneyStore internal constructor(private val dataStore: DataStore<Preferences>) {
    constructor(context: Context) : this(context.applicationContext.savedMetroJourneysDataStore)

    private val key = stringPreferencesKey("journeys_v1")
    private val gson = Gson()

    val state: Flow<SavedMetroJourneyState> = dataStore.data
        .map<Preferences, SavedMetroJourneyState> { SavedMetroJourneyState.Ready(decode(it[key])) }
        .catch { error -> if (error is IOException) emit(SavedMetroJourneyState.Unavailable) else throw error }

    suspend fun save(journey: SavedMetroJourney) {
        dataStore.edit { preferences ->
            val journeys = decode(preferences[key])
            if (journeys.size >= SAVED_JOURNEY_LIMIT) throw SavedMetroJourneyLimitException()
            val updated = journeys + journey
            validate(updated)
            val encoded = gson.toJson(SavedMetroCollection(1, updated))
            if (encoded.length > SAVED_DATA_LIMIT) throw SavedMetroJourneyLimitException()
            preferences[key] = encoded
        }
    }

    suspend fun remove(id: String) {
        dataStore.edit { preferences ->
            val remaining = decode(preferences[key]).filterNot { it.id == id }
            preferences[key] = gson.toJson(SavedMetroCollection(1, remaining))
        }
    }

    /** Explicit recovery action; does not parse damaged route data or alter other preferences. */
    suspend fun clear() {
        dataStore.edit { preferences -> preferences.remove(key) }
    }

    private fun decode(raw: String?): List<SavedMetroJourney> {
        if (raw == null) return emptyList()
        try {
            require(raw.length <= SAVED_DATA_LIMIT)
            val collection = requireNotNull(gson.fromJson(raw, SavedMetroCollection::class.java))
            require(collection.version == 1)
            validate(collection.journeys)
            return collection.journeys
        } catch (error: RuntimeException) {
            throw IOException("Invalid saved routes", error)
        }
    }

    private fun validate(journeys: List<SavedMetroJourney>) {
        fun name(value: SavedStationName) {
            require(value.id.isNotBlank() && value.id.length <= 300 && value.fa.isNotBlank() && value.fa.length <= 300 &&
                (value.en == null || value.en.length <= 300))
        }
        require(journeys.size <= SAVED_JOURNEY_LIMIT && journeys.map { it.id }.distinct().size == journeys.size)
        journeys.forEach { journey ->
            require(journey.id.isNotBlank() && journey.id.length <= 100 && journey.savedAtMillis >= 0)
            name(journey.origin)
            name(journey.destination)
            require(journey.stopCount >= 0 && journey.transferCount >= 0 && journey.steps.size <= 100)
            require(journey.walkingSeconds == null || (journey.walkingSeconds.isFinite() && journey.walkingSeconds >= 0))
            require(journey.walkingMeters == null || (journey.walkingMeters.isFinite() && journey.walkingMeters >= 0))
            journey.walkingLegs?.let { legs ->
                listOfNotNull(legs.access, legs.egress).forEach { leg ->
                    require(leg.seconds.isFinite() && leg.seconds >= 0 && leg.meters.isFinite() && leg.meters >= 0)
                }
            }
            journey.steps.forEach { step ->
                require(step.kind in setOf("ride", "transfer") && step.line.isNotBlank() && step.line.length <= 100)
                require(step.stations.size in 2..200 && (step.nextLine == null || step.nextLine.length <= 100))
                require(if (step.kind == "ride") step.nextLine == null else !step.nextLine.isNullOrBlank() && step.stations.size == 2)
                step.stations.forEach(::name)
            }
        }
    }
}
