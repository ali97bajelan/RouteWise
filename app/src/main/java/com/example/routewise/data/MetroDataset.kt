package com.example.routewise.data

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

/**
 * Version 1 is a staging contract, not proof that a dataset is operational or safe to route.
 * Null means unknown; source identifiers refer to records in [MetroDataset.sources].
 */
data class MetroDataset(
    val metadata: DatasetMetadata,
    val sources: List<DatasetSource>,
    val stations: List<DatasetStation>,
    val entrances: List<DatasetEntrance>,
    val lines: List<DatasetLine>,
    val patterns: List<DatasetPattern>,
    val rides: List<DatasetRide>,
    val transfers: List<DatasetTransfer>,
    val timings: List<DatasetServiceTiming>,
)

data class DatasetMetadata(
    val schemaVersion: Int,
    val datasetVersion: String,
    val generatedAt: Instant,
)

data class DatasetSource(
    val id: String,
    val url: String,
    val license: String,
    val extractedAt: Instant,
)

enum class OperationalStatus { OPERATIONAL, CLOSED, PLANNED, UNKNOWN }
enum class Accessibility { ACCESSIBLE, INACCESSIBLE, UNKNOWN }
enum class DurationKind { SOURCED, ESTIMATED, SYNTHETIC }

/** An estimate's explanation records its assumption; a synthetic value is never operational evidence. */
data class DatasetDuration(
    val seconds: Int,
    val kind: DurationKind,
    val sourceIds: List<String>,
    val explanation: String? = null,
)

data class DatasetCoordinate(val latitude: Double, val longitude: Double)

data class DatasetStation(
    val id: String,
    val nameFa: String,
    val nameEn: String?,
    val coordinate: DatasetCoordinate,
    val status: OperationalStatus,
    val sourceIds: List<String>,
    val aliases: List<String> = emptyList(),
)

data class DatasetEntrance(
    val id: String,
    val stationId: String,
    val coordinate: DatasetCoordinate,
    val accessibility: Accessibility,
    val sourceIds: List<String>,
)

data class DatasetLine(
    val id: String,
    val nameFa: String,
    val nameEn: String?,
    val colorHex: String?,
    val sourceIds: List<String>,
)

data class DatasetPattern(
    val id: String,
    val lineId: String,
    val directionFa: String?,
    val directionEn: String?,
    val orderedStationIds: List<String>,
    val sourceIds: List<String>,
)

data class DatasetRide(
    val patternId: String,
    val fromStationId: String,
    val toStationId: String,
    val duration: DatasetDuration?,
    val sourceIds: List<String>,
)

data class DatasetState(val stationId: String, val patternId: String)

data class DatasetTransfer(
    val from: DatasetState,
    val to: DatasetState,
    val duration: DatasetDuration?,
    val accessibility: Accessibility,
    val sourceIds: List<String>,
)

/** Local times are in Asia/Tehran. An end before start denotes a window crossing midnight. */
data class DatasetServiceWindow(val start: LocalTime, val end: LocalTime)

data class DatasetServiceTiming(
    val patternId: String,
    val window: DatasetServiceWindow?,
    val headway: DatasetDuration?,
    val validFrom: LocalDate?,
    val validUntil: LocalDate?,
    val sourceIds: List<String>,
    val daysOfWeek: Set<DayOfWeek>? = null,
)

/**
 * Checks structural integrity only. It does not establish source rights, current operation,
 * full graph coverage, valid transfers, connectivity, or suitability for production routing.
 */
fun MetroDataset.validateStructure(): List<String> {
    val errors = mutableListOf<String>()
    fun check(ok: Boolean, message: String) { if (!ok) errors += message }
    fun ids(kind: String, values: List<String>) {
        check(values.all { it.isNotBlank() }, "$kind has a blank ID")
        check(values.distinct().size == values.size, "$kind has duplicate IDs")
    }
    check(metadata.schemaVersion == 1, "Unsupported schema version")
    check(metadata.datasetVersion.isNotBlank(), "Missing dataset version")
    ids("Source", sources.map { it.id })
    ids("Station", stations.map { it.id })
    ids("Entrance", entrances.map { it.id })
    ids("Line", lines.map { it.id })
    ids("Pattern", patterns.map { it.id })
    val sourceIds = sources.map { it.id }.toSet()
    val stationIds = stations.map { it.id }.toSet()
    val lineIds = lines.map { it.id }.toSet()
    val patternsById = patterns.associateBy { it.id }
    fun sourcesValid(refs: List<String>, owner: String) {
        check(refs.isNotEmpty() && refs.distinct().size == refs.size && refs.all { it in sourceIds }, "$owner has missing or invalid sources")
    }
    fun coordinateValid(c: DatasetCoordinate, owner: String) {
        check(c.latitude.isFinite() && c.latitude in -90.0..90.0 && c.longitude.isFinite() && c.longitude in -180.0..180.0, "$owner has invalid coordinate")
    }
    fun durationValid(value: DatasetDuration?, owner: String) {
        if (value == null) return
        check(value.seconds >= 0, "$owner has negative duration")
        sourcesValid(value.sourceIds, "$owner duration")
        if (value.kind == DurationKind.ESTIMATED) check(!value.explanation.isNullOrBlank(), "$owner estimate lacks an explanation")
    }
    sources.forEach { check(it.url.isNotBlank() && it.license.isNotBlank(), "Source ${it.id} lacks URL or license") }
    stations.forEach {
        check(it.nameFa.isNotBlank(), "Station ${it.id} lacks a Persian name")
        check(it.aliases.all { alias -> alias.isNotBlank() } && it.aliases.distinct().size == it.aliases.size, "Station ${it.id} has blank or duplicate aliases")
        coordinateValid(it.coordinate, "Station ${it.id}")
        sourcesValid(it.sourceIds, "Station ${it.id}")
    }
    entrances.forEach {
        check(it.stationId in stationIds, "Entrance ${it.id} references an unknown station")
        coordinateValid(it.coordinate, "Entrance ${it.id}")
        sourcesValid(it.sourceIds, "Entrance ${it.id}")
    }
    lines.forEach {
        check(it.nameFa.isNotBlank(), "Line ${it.id} lacks a Persian name")
        check(it.colorHex == null || it.colorHex.matches(Regex("#[0-9a-fA-F]{6}")), "Line ${it.id} has invalid color")
        sourcesValid(it.sourceIds, "Line ${it.id}")
    }
    patterns.forEach {
        check(it.lineId in lineIds, "Pattern ${it.id} references an unknown line")
        check(it.orderedStationIds.size >= 2 && it.orderedStationIds.distinct().size == it.orderedStationIds.size && it.orderedStationIds.all { id -> id in stationIds }, "Pattern ${it.id} has invalid ordered stations")
        sourcesValid(it.sourceIds, "Pattern ${it.id}")
    }
    val rideKeys = rides.map { Triple(it.patternId, it.fromStationId, it.toStationId) }
    check(rideKeys.distinct().size == rideKeys.size, "Duplicate ride")
    rides.forEach {
        val stops = patternsById[it.patternId]?.orderedStationIds.orEmpty()
        check(stops.zipWithNext().any { pair -> pair.first == it.fromStationId && pair.second == it.toStationId }, "Ride ${it.patternId} does not follow consecutive directed stops")
        durationValid(it.duration, "Ride ${it.patternId}")
        sourcesValid(it.sourceIds, "Ride ${it.patternId}")
    }
    fun stateValid(state: DatasetState): Boolean = state.stationId in patternsById[state.patternId]?.orderedStationIds.orEmpty()
    val transferKeys = transfers.map { it.from to it.to }
    check(transferKeys.distinct().size == transferKeys.size, "Duplicate transfer")
    transfers.forEach {
        check(stateValid(it.from) && stateValid(it.to) && it.from.patternId != it.to.patternId, "Transfer has invalid states")
        durationValid(it.duration, "Transfer")
        sourcesValid(it.sourceIds, "Transfer")
    }
    timings.forEach {
        check(it.patternId in patternsById, "Timing references an unknown pattern")
        check(it.validFrom == null || it.validUntil == null || !it.validFrom.isAfter(it.validUntil), "Timing has invalid validity dates")
        check(it.daysOfWeek == null || it.daysOfWeek.isNotEmpty(), "Timing has empty service days")
        check(it.window == null || it.window.start != it.window.end, "Timing has ambiguous service window")
        check(it.headway == null || it.headway.seconds > 0, "Headway must be positive")
        durationValid(it.headway, "Timing ${it.patternId}")
        sourcesValid(it.sourceIds, "Timing ${it.patternId}")
    }
    return errors
}
