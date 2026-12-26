package com.example.routewise.data

import com.example.routewise.routing.MetroEdge
import com.example.routewise.routing.MetroPath
import com.google.gson.Gson
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.LocalTime

internal data class TimetableSchedule(val routeId: String, val dayType: String, val stations: List<String>, val trips: List<List<Int>>)
internal data class MetroTimetable(val schedules: List<TimetableSchedule>)
internal data class ScheduledTrip(val boardAt: LocalDateTime, val alightAt: LocalDateTime)

internal fun readMetroTimetable(json: String): MetroTimetable = Gson().fromJson(json, MetroTimetable::class.java)

/** Only whole, uninterrupted rides covered by a timetable can have a scheduled arrival. */
internal fun MetroTimetable.findTrip(path: MetroPath, readyAt: LocalDateTime, holiday: Boolean): ScheduledTrip? {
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
        if (start < 0 || schedule.stations.drop(start).take(stations.size) != stations) emptySequence()
        else schedule.trips.asSequence().mapNotNull { trip ->
            val end = start + stations.lastIndex
            if (trip.size != schedule.stations.size || trip[start] !in 0 until 86400 || trip[end] !in 0 until 86400) null
            else {
                val board = readyAt.toLocalDate().atTime(LocalTime.ofSecondOfDay(trip[start].toLong()))
                val alight = readyAt.toLocalDate().atTime(LocalTime.ofSecondOfDay(trip[end].toLong()))
                if (board < readyAt || alight < board) null else ScheduledTrip(board, alight)
            }
        }
    }.minByOrNull { it.boardAt }
}
