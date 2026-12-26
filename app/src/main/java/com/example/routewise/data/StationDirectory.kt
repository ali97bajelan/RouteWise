package com.example.routewise.data

import android.content.Context
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.io.InputStream

internal fun readStationDirectory(context: Context): StationDirectory =
    context.assets.open("metro/station-directory.json").use { readStationDirectory(it) }

/** Reads bounded UTF-8 from a caller-owned stream. */
internal fun readStationDirectory(input: InputStream, maxBytes: Int = TehranMetroSnapshotReader.MAX_ASSET_BYTES): StationDirectory =
    parseStationDirectory(TehranMetroSnapshotReader.readJson(input, maxBytes).asJsonObject)

/** A mapped observation, not a guarantee of current service or public access. */
data class DirectoryEntrance(val id: String, val nameFa: String, val nameEn: String, val latitude: Double, val longitude: Double)
data class DirectoryStation(val id: String, val nameFa: String, val nameEn: String, val aliases: List<String>, val entrances: List<DirectoryEntrance>)
data class StationDirectory(val snapshot: String, val attribution: String, val licenseUrl: String, val stations: List<DirectoryStation>)

/** Parse the bundled, generated directory. Rejected input must not be displayed as an empty network. */
fun parseStationDirectory(json: String): StationDirectory {
    require(json.length <= 2_000_000)
    return parseStationDirectory(JsonParser.parseString(json).asJsonObject)
}

private fun parseStationDirectory(root: JsonObject): StationDirectory {
    val snapshot = root["snapshot"].asString
    val attribution = root["attribution"].asString
    val licenseUrl = root["licenseUrl"].asString
    require(snapshot.isNotBlank() && attribution.isNotBlank() && licenseUrl == "https://www.openstreetmap.org/copyright")
    val stations = root["stations"].asJsonArray.map { value ->
        val station = value.asJsonObject
        val entrances = station["entrances"].asJsonArray.map { item ->
            val entrance = item.asJsonObject
            val id = entrance["id"].asString
            val lat = entrance["latitude"].asDouble
            val lon = entrance["longitude"].asDouble
            require(id.isNotBlank() && lat.isFinite() && lat in -90.0..90.0 && lon.isFinite() && lon in -180.0..180.0)
            DirectoryEntrance(id, entrance["nameFa"].asString, entrance["nameEn"].asString, lat, lon)
        }
        val id = station["id"].asString
        val name = station["nameFa"].asString
        require(id.isNotBlank() && name.isNotBlank() && entrances.map { it.id }.distinct().size == entrances.size)
        DirectoryStation(id, name, station["nameEn"].asString, station["aliases"].asJsonArray.map { it.asString }, entrances)
    }
    require(stations.isNotEmpty() && stations.map { it.id }.distinct().size == stations.size)
    return StationDirectory(snapshot, attribution, licenseUrl, stations.sortedBy { it.nameFa })
}

fun searchDirectory(stations: List<DirectoryStation>, query: String): List<DirectoryStation> {
    val normalized = normalizeStationSearch(query)
    if (normalized.isEmpty()) return stations
    return stations.filter { station ->
        (listOf(station.nameFa, station.nameEn) + station.aliases).any { normalizeStationSearch(it).contains(normalized) }
    }
}
