package com.example.routewise.data

import android.content.Context
import com.example.routewise.routing.MetroEdge
import com.example.routewise.routing.MetroGraph
import com.example.routewise.routing.MetroState
import com.example.routewise.routing.ServicePattern
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets

data class TehranMetroStation(
    val id: String,
    val nameFa: String,
    val nameEn: String?,
    val status: String,
    val latitude: Double,
    val longitude: Double,
)

data class NearestTehranMetroStation(
    val station: TehranMetroStation,
    val distanceMeters: Int,
)

data class TehranMetroLine(
    val id: String,
    val code: String,
    val nameFa: String,
    val nameEn: String?,
    val colorHex: String?,
)

data class TehranMetroSnapshot(
    val version: String,
    val generatedAt: String,
    val stations: Map<String, TehranMetroStation>,
    val lines: Map<String, TehranMetroLine>,
    val graph: MetroGraph,
) {
    fun searchStations(query: String): List<TehranMetroStation> {
        val needle = normalizeStationSearch(query)
        if (needle.isEmpty()) return emptyList()
        val routableStationIds = graph.states.map(MetroState::stationId).toSet()
        return stations.values.asSequence()
            .filter { it.id in routableStationIds }
            .filter { station ->
                listOfNotNull(station.nameFa, station.nameEn).any {
                    normalizeStationSearch(it).contains(needle)
                }
            }
            .sortedWith(
                compareBy<TehranMetroStation>(
                    { station -> if (listOfNotNull(station.nameFa, station.nameEn).any { normalizeStationSearch(it).startsWith(needle) }) 0 else 1 },
                    { station -> normalizeStationSearch(station.nameEn.orEmpty()) },
                )
            )
            .toList()
    }

    fun nearestRoutableStation(latitude: Double, longitude: Double): NearestTehranMetroStation? {
        require(latitude.isFinite() && latitude in -90.0..90.0)
        require(longitude.isFinite() && longitude in -180.0..180.0)
        val routableStationIds = graph.states.asSequence().map(MetroState::stationId).toSet()
        return stations.values.asSequence()
            .filter { it.id in routableStationIds }
            .map { station ->
                NearestTehranMetroStation(
                    station = station,
                    distanceMeters = haversineDistanceMeters(
                        latitude,
                        longitude,
                        station.latitude,
                        station.longitude,
                    ).toInt(),
                )
            }
            .minByOrNull(NearestTehranMetroStation::distanceMeters)
    }
}

private fun haversineDistanceMeters(
    firstLatitude: Double,
    firstLongitude: Double,
    secondLatitude: Double,
    secondLongitude: Double,
): Double {
    val earthRadiusMeters = 6_371_000.0
    val latitudeDelta = Math.toRadians(secondLatitude - firstLatitude)
    val longitudeDelta = Math.toRadians(secondLongitude - firstLongitude)
    val firstLatitudeRadians = Math.toRadians(firstLatitude)
    val secondLatitudeRadians = Math.toRadians(secondLatitude)
    val chord = kotlin.math.sin(latitudeDelta / 2).let { it * it } +
        kotlin.math.cos(firstLatitudeRadians) *
        kotlin.math.cos(secondLatitudeRadians) *
        kotlin.math.sin(longitudeDelta / 2).let { it * it }
    return 2 * earthRadiusMeters * kotlin.math.asin(kotlin.math.sqrt(chord.coerceIn(0.0, 1.0)))
}

/** Loads the pinned, bundled community snapshot. The source is mapped data, not a live feed. */
object TehranMetroSnapshotReader {
    internal const val MAX_ASSET_BYTES = 2_000_000

    /** Reads a bounded UTF-8 JSON asset. The caller owns the stream. */
    internal fun readJson(input: InputStream, maxBytes: Int = MAX_ASSET_BYTES): JsonElement {
        require(maxBytes in 1..MAX_ASSET_BYTES)
        val output = ByteArrayOutputStream(minOf(maxBytes, 8192))
        val buffer = ByteArray(8192)
        var total = 0
        while (true) {
            val count = input.read(buffer, 0, minOf(buffer.size, maxBytes - total + 1))
            if (count < 0) break
            if (count == 0) {
                val byte = input.read()
                if (byte < 0) break
                require(total < maxBytes) { "Metro data asset exceeds byte limit" }
                output.write(byte)
                total++
            } else {
                require(count <= maxBytes - total) { "Metro data asset exceeds byte limit" }
                output.write(buffer, 0, count)
                total += count
            }
        }
        val decoder = StandardCharsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
        val json = decoder.decode(ByteBuffer.wrap(output.toByteArray())).toString()
        return JsonParser.parseString(json)
    }

    fun read(context: Context): TehranMetroSnapshot {
        val meta = context.readMetroJson("metro/tehran/meta.json").asJsonObject
        val sourceLines = context.readMetroJson("metro/tehran/lines.json").asJsonArray
        val sourceStations = context.readMetroJson("metro/tehran/stations.json").asJsonArray
        val sourceGraph = context.readMetroJson("metro/tehran/graph.json").asJsonObject
        return decode(meta, sourceLines, sourceStations, sourceGraph)
    }

    internal fun decode(
        meta: JsonObject,
        sourceLines: JsonArray,
        sourceStations: JsonArray,
        sourceGraph: JsonObject,
    ): TehranMetroSnapshot {
        val stations = sourceStations.map(JsonElement::getAsJsonObject).associate { station ->
            val names = station.getAsJsonObject("names")
            val id = station.requiredString("id")
            val location = station.getAsJsonObject("location")
            val latitude = location.get("lat").asDouble
            val longitude = location.get("lng").asDouble
            require(latitude.isFinite() && latitude in -90.0..90.0)
            require(longitude.isFinite() && longitude in -180.0..180.0)
            id to TehranMetroStation(
                id = id,
                nameFa = names.requiredString("fa"),
                nameEn = names.optionalString("en"),
                status = station.requiredString("status"),
                latitude = latitude,
                longitude = longitude,
            )
        }
        require(stations.size == sourceStations.size()) { "Duplicate station IDs in metro snapshot" }

        val lines = sourceLines.map(JsonElement::getAsJsonObject).associate { line ->
            val names = line.getAsJsonObject("names")
            val id = line.requiredString("id")
            id to TehranMetroLine(
                id = id,
                code = line.requiredString("code"),
                nameFa = names.requiredString("fa"),
                nameEn = names.optionalString("en"),
                colorHex = line.optionalString("color"),
            )
        }
        require(lines.size == sourceLines.size()) { "Duplicate line IDs in metro snapshot" }

        val routes = sourceGraph.getAsJsonArray("routes").map(JsonElement::getAsJsonObject)
        val routesById = routes.associateBy { it.requiredString("id") }
        require(routesById.size == routes.size) { "Duplicate route IDs in metro snapshot" }
        val segmentList = sourceGraph.getAsJsonArray("segments").map(JsonElement::getAsJsonObject)
        val segmentIds = segmentList.map { it.requiredString("id") }
        require(segmentIds.all { it.isNotBlank() } && segmentIds.toSet().size == segmentIds.size) {
            "Missing or duplicate segment IDs in metro snapshot"
        }
        val segmentsByRoutePair = segmentList.associateBy { segment ->
            Triple(
                segment.requiredString("routeId"),
                segment.requiredString("from"),
                segment.requiredString("to"),
            )
        }
        require(segmentsByRoutePair.size == segmentList.size) { "Duplicate route segments in metro snapshot" }
        segmentList.forEach { segment ->
            val routeId = segment.requiredString("routeId")
            val route = requireNotNull(routesById[routeId]) { "Unknown segment route '$routeId' in metro snapshot" }
            require(segment.requiredString("lineId") == route.requiredString("lineId")) { "Segment line does not match route" }
            val stops = route.getAsJsonArray("stops").map { it.asJsonObject.requiredString("stationId") }
            val pair = segment.requiredString("from") to segment.requiredString("to")
            require(stops.zipWithNext().contains(pair)) { "Segment does not match adjacent route stops" }
        }
        val graphPatterns = mutableListOf<ServicePattern>()
        val routeForPattern = mutableMapOf<String, String>()
        val graphEdges = mutableListOf<MetroEdge>()

        routes.forEach { route ->
            val routeId = route.requiredString("id")
            val lineId = route.requiredString("lineId")
            require(lineId in lines) { "Unknown line '$lineId' in metro snapshot" }
            val stops = route.getAsJsonArray("stops").map(JsonElement::getAsJsonObject)
            val runs = mutableListOf<List<String>>()
            var currentRun = mutableListOf<String>()

            fun finishRun() {
                if (currentRun.size >= 2) runs += currentRun.toList()
                currentRun = mutableListOf()
            }

            stops.forEachIndexed { index, stop ->
                val stationId = stop.requiredString("stationId")
                require(stationId in stations) { "Unknown station '$stationId' in metro snapshot" }
                val stationIsOperational = stop.optionalString("status") == "operational" &&
                    stations[stationId]?.status == "operational"
                if (!stationIsOperational) {
                    finishRun()
                } else if (currentRun.isEmpty()) {
                    currentRun += stationId
                } else {
                    val segment = segmentsByRoutePair[Triple(routeId, currentRun.last(), stationId)]
                    if (segment?.optionalString("status") == "operational") {
                        currentRun += stationId
                    } else {
                        finishRun()
                        currentRun += stationId
                    }
                }
                if (index == stops.lastIndex) finishRun()
            }

            runs.forEachIndexed { runIndex, stationIds ->
                val forwardId = "$routeId:active-$runIndex:forward"
                val reverseId = "$routeId:active-$runIndex:reverse"
                val forward = ServicePattern(forwardId, lineId, "forward", stationIds)
                val reverse = ServicePattern(reverseId, lineId, "reverse", stationIds.reversed())
                graphPatterns += forward
                graphPatterns += reverse
                routeForPattern[forwardId] = routeId
                routeForPattern[reverseId] = routeId
                addRides(graphEdges, forward)
                addRides(graphEdges, reverse)
            }
        }

        val patternsAtStation = graphPatterns
            .flatMap { pattern -> pattern.stationIds.map { it to pattern } }
            .groupBy({ it.first }, { it.second })
        patternsAtStation.forEach { (stationId, patterns) ->
            for (firstIndex in patterns.indices) {
                for (secondIndex in firstIndex + 1 until patterns.size) {
                    val first = patterns[firstIndex]
                    val second = patterns[secondIndex]
                    if (routeForPattern[first.id] == routeForPattern[second.id]) continue
                    graphEdges += MetroEdge.Transfer(
                        from = MetroState(stationId, first.id),
                        to = MetroState(stationId, second.id),
                        durationSeconds = null,
                        searchCost = 2,
                    )
                    graphEdges += MetroEdge.Transfer(
                        from = MetroState(stationId, second.id),
                        to = MetroState(stationId, first.id),
                        durationSeconds = null,
                        searchCost = 2,
                    )
                }
            }
        }

        val snapshot = TehranMetroSnapshot(
            version = meta.requiredString("datasetVersion"),
            generatedAt = meta.requiredString("generatedAt"),
            stations = stations,
            lines = lines,
            graph = MetroGraph(graphPatterns, graphEdges.distinctBy { it.from to it.to }),
        )
        require(snapshot.graph.patterns.isNotEmpty()) { "Metro snapshot has no routable patterns" }
        return snapshot
    }

    private fun addRides(edges: MutableList<MetroEdge>, pattern: ServicePattern) {
        pattern.stationIds.zipWithNext().forEach { (from, to) ->
            edges += MetroEdge.Ride(
                from = MetroState(from, pattern.id),
                to = MetroState(to, pattern.id),
                durationSeconds = null,
                searchCost = 1,
            )
        }
    }
}

private fun Context.readMetroJson(path: String): JsonElement =
    assets.open(path).use { TehranMetroSnapshotReader.readJson(it) }

private fun JsonObject.requiredString(name: String): String {
    val value = get(name)
    require(value != null && value.isJsonPrimitive && value.asJsonPrimitive.isString) {
        "Missing string field '$name' in metro snapshot"
    }
    return value.asString
}

private fun JsonObject.optionalString(name: String): String? {
    val value = get(name) ?: return null
    return if (value.isJsonNull) null else value.asString
}

