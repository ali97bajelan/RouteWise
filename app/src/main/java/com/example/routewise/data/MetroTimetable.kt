package com.example.routewise.data

import com.example.routewise.routing.DEFAULT_TRANSFER_SECONDS
import com.example.routewise.routing.MetroEdge
import com.example.routewise.routing.MetroPath
import com.google.gson.JsonElement
import com.google.gson.JsonParser
import java.io.InputStream
import java.math.BigDecimal
import java.time.DayOfWeek
import java.time.LocalDateTime
import kotlin.math.ceil

internal data class TimetableSchedule(val routeId: String, val dayType: String, val stations: List<String>, val trips: List<List<Int>>)
internal data class StationInterval(val routeId: String, val from: String, val to: String)

internal data class MetroTimetable(val schedules: List<TimetableSchedule>) {
    // Use the median observed duration across trips and day types. Direction and route matter.
    val stationIntervals: Map<StationInterval, Int> by lazy {
        val samples = mutableMapOf<StationInterval, MutableList<Int>>()
        for (schedule in schedules) {
            for (index in 0 until schedule.stations.lastIndex) {
                val key = StationInterval(schedule.routeId, schedule.stations[index], schedule.stations[index + 1])
                for (trip in schedule.trips) {
                    if (trip.size != schedule.stations.size) continue
                    val duration = trip[index + 1] - trip[index]
                    if (duration > 0) samples.getOrPut(key) { mutableListOf() }.add(duration)
                }
            }
        }
        samples.mapValues { (_, values) -> values.sorted()[values.size / 2] }
    }

    fun intervalSeconds(edge: MetroEdge.Ride): Int? {
        val routeId = edge.from.patternId.substringBefore(":active-", missingDelimiterValue = "")
        if (routeId.isEmpty() || edge.from.patternId != edge.to.patternId) return null
        return stationIntervals[StationInterval(routeId, edge.from.stationId, edge.to.stationId)]
    }
}
internal data class ScheduledTrip(val boardAt: LocalDateTime, val alightAt: LocalDateTime)

internal fun readMetroTimetable(json: String): MetroTimetable {
    require(json.length <= TehranMetroSnapshotReader.MAX_ASSET_BYTES)
    return decodeMetroTimetable(JsonParser.parseString(json))
}

/** Reads a bounded UTF-8 timetable from a caller-owned stream. */
internal fun readMetroTimetable(input: InputStream): MetroTimetable =
    decodeMetroTimetable(TehranMetroSnapshotReader.readJson(input))

private fun decodeMetroTimetable(root: JsonElement): MetroTimetable {
    fun text(value: JsonElement?): String {
        require(value != null && value.isJsonPrimitive && value.asJsonPrimitive.isString)
        return value.asString.also { require(it.isNotBlank()) }
    }
    fun integer(value: JsonElement): Int {
        require(value.isJsonPrimitive && value.asJsonPrimitive.isNumber)
        return BigDecimal(value.asString).intValueExact()
    }

    val schedules = root.asJsonObject.getAsJsonArray("schedules").map { item ->
        val schedule = item.asJsonObject
        val routeId = text(schedule.get("routeId"))
        val dayType = text(schedule.get("dayType"))
        require(dayType in setOf("WEEKDAY", "THURSDAY", "HOLIDAY"))
        val stations = schedule.getAsJsonArray("stations").map(::text)
        require(stations.size >= 2 && stations.distinct().size == stations.size)
        val trips = schedule.getAsJsonArray("trips").map { tripElement ->
            val trip = tripElement.asJsonArray.map(::integer)
            require(trip.size == stations.size && trip.all { it in 0 until 172_800 })
            require(trip.first() < 86_400 && trip.zipWithNext().all { (first, second) -> first <= second })
            trip
        }
        TimetableSchedule(routeId, dayType, stations, trips)
    }
    return MetroTimetable(schedules)
}

// Estimated time between the station entrance and platform, in either direction.
private val stationAccessMinutes = mapOf(
    "tehran:station:tajrish" to 5L,
    "tehran:station:teatr-e-shahr" to 4L,
    "tehran:station:meydan-e-hazrat-vali-asr" to 4L,
)
internal fun stationAccessMinutes(stationId: String): Long = stationAccessMinutes[stationId] ?: 2L

internal fun platformReadyAt(departure: LocalDateTime, walkingSeconds: Double?, stationId: String): LocalDateTime? =
    walkingSeconds?.let { departure.plusSeconds(ceil(it).toLong()).plusMinutes(stationAccessMinutes(stationId)) }

internal fun destinationArrivalAt(alightAt: LocalDateTime, walkingSeconds: Double?, stationId: String): LocalDateTime? =
    walkingSeconds?.let { alightAt.plusMinutes(stationAccessMinutes(stationId)).plusSeconds(ceil(it).toLong()) }

internal const val ESTIMATED_TRANSFER_MINUTES = DEFAULT_TRANSFER_SECONDS / 60

/** Returns the first uninterrupted ride even when later connections are unavailable. */
internal fun MetroTimetable.findFirstTrip(path: MetroPath, readyAt: LocalDateTime, holiday: Boolean): ScheduledTrip? {
    val firstRide = path.edges.takeWhile { it is MetroEdge.Ride }
    return findTrip(MetroPath(firstRide), readyAt, holiday)
}

/** Finds a same-day connection using an estimated four minutes for each transfer. */
internal fun MetroTimetable.findTrip(path: MetroPath, readyAt: LocalDateTime, holiday: Boolean): ScheduledTrip? {
    val edges = path.edges
    if (edges.isEmpty() || edges.first() !is MetroEdge.Ride || edges.last() !is MetroEdge.Ride ||
        edges.zipWithNext().any { (a, b) -> a.to != b.from || (a is MetroEdge.Transfer && b is MetroEdge.Transfer) }) return null
    var nextReady = readyAt
    var firstBoard: LocalDateTime? = null
    var lastArrival: LocalDateTime? = null
    val rides = mutableListOf<MetroEdge>()
    fun finishRide(): Boolean {
        if (rides.isEmpty() || nextReady.toLocalDate() != readyAt.toLocalDate()) return false
        val trip = findUninterruptedTrip(MetroPath(rides.toList()), nextReady, holiday) ?: return false
        if (firstBoard == null) firstBoard = trip.boardAt
        lastArrival = trip.alightAt
        rides.clear()
        return true
    }
    for (edge in edges) {
        when (edge) {
            is MetroEdge.Ride -> rides += edge
            is MetroEdge.Transfer -> {
                if (!finishRide()) return null
                nextReady = lastArrival!!.plusMinutes(ESTIMATED_TRANSFER_MINUTES)
            }
        }
    }
    if (!finishRide()) return null
    return ScheduledTrip(firstBoard!!, lastArrival!!)
}

private fun MetroTimetable.findUninterruptedTrip(path: MetroPath, readyAt: LocalDateTime, holiday: Boolean): ScheduledTrip? {
    if (path.edges.isEmpty() || path.edges.any { it !is MetroEdge.Ride }) return null
    val rides = path.edges.map { it as MetroEdge.Ride }
    if (rides.any { it.from.patternId != rides.first().from.patternId } ||
        rides.zipWithNext().any { (a, b) -> a.to != b.from }) return null
    val stations = listOf(rides.first().from.stationId) + rides.map { it.to.stationId }
    val dayType = when {
        holiday || readyAt.dayOfWeek == DayOfWeek.FRIDAY -> "HOLIDAY"
        readyAt.dayOfWeek == DayOfWeek.THURSDAY -> "THURSDAY"
        else -> "WEEKDAY"
    }
    return schedules.asSequence().filter { it.dayType == dayType && rides.first().from.patternId.startsWith(it.routeId + ":active-") }.flatMap { schedule ->
        val start = schedule.stations.indexOf(stations.first())
        val end = schedule.stations.indexOf(stations.last())
        if (start < 0 || end < start) emptySequence()
        else {
            val scheduledStops = schedule.stations.subList(start, end + 1)
            val scheduledStopSet = scheduledStops.toHashSet()
            if (stations.filter { it in scheduledStopSet } != scheduledStops) emptySequence()
            else schedule.trips.asSequence().mapNotNull { trip ->
                if (trip.size != schedule.stations.size || trip[start] !in 0 until 86400 || trip[end] !in 0 until 172800) null
                else {
                    val midnight = readyAt.toLocalDate().atStartOfDay()
                    val board = midnight.plusSeconds(trip[start].toLong())
                    val alight = midnight.plusSeconds(trip[end].toLong())
                    if (board < readyAt || alight < board) null else ScheduledTrip(board, alight)
                }
            }
        }
    }.minByOrNull { it.boardAt }
}
