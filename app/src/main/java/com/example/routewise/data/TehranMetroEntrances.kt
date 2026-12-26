package com.example.routewise.data

import com.example.routewise.routing.CandidateStation
import com.example.routewise.routing.Coordinate
import com.example.routewise.routing.StationAccess
import com.example.routewise.routing.haversineMeters

private const val STATION_MATCH_RADIUS_METERS = 200.0

// Alternate names found in the bundled metro snapshot and OpenStreetMap directory.
private val directoryAliases = mapOf(
    "tehran:station:payaneh-jonoub-jonoub-terminal" to "پایانه جنوب",
    "tehran:station:namayeshgah-e-shahr-e-aftab" to "شهر آفتاب",
    "tehran:station:shahid-bagheri" to "شهیدان باقری",
    "tehran:station:tehran-sadeghiyeh" to "صادقیه",
    "tehran:station:mehrabad-airport-terminal-4-6" to "فرودگاه مهرآباد ترمینال‌های ۴ و ۶",
    "tehran:station:shahid-sepahbod-qasem-soleimani" to "شهید قاسم سلیمانی",
    "tehran:station:sarbaz" to "سرباز وطن",
    "tehran:station:milad-tower" to "برج میلاد تهران",
)

// User-supplied coordinates are tied directly to the metro station ID.
private val suppliedEntrances = mapOf(
    "tehran:station:bustan-e-laleh" to StationAccess(
        id = "supplied:bustan-e-laleh",
        coordinate = Coordinate(35.70851789948351, 51.395163195080215),
        isEntrance = true,
    ),
)

private val persianHonorific = Regex("""\s*\((ره|ع|عج|س)\)$""")

private fun entranceMatchName(name: String): String =
    normalizeStationSearch(name.trim().replace(persianHonorific, ""))
        .removePrefix("ایستگاهمترو")
        .removeSuffix("metrostation")

/** Maps only one-to-one, nearby directory matches to routable snapshot stations. */
internal fun TehranMetroSnapshot.matchedDirectoryStations(directory: StationDirectory?): Map<String, DirectoryStation> {
    val entriesByName = directory?.stations.orEmpty().flatMap { entry ->
        (listOf(entry.nameFa, entry.nameEn) + entry.aliases)
            .map(::entranceMatchName)
            .filter(String::isNotEmpty)
            .distinct()
            .map { it to entry }
    }.groupBy({ it.first }, { it.second })

    val routableStations = graph.states.map { it.stationId }.distinct().map(stations::getValue)
    val matches = routableStations.associateWith { station ->
        val center = Coordinate(station.latitude, station.longitude)
        listOfNotNull(station.nameFa, station.nameEn, directoryAliases[station.id])
            .flatMap { entriesByName[entranceMatchName(it)].orEmpty() }
            .distinctBy { it.id }
            .filter { entry ->
                entry.entrances.any { entrance ->
                    haversineMeters(center, Coordinate(entrance.latitude, entrance.longitude)) <= STATION_MATCH_RADIUS_METERS
                }
            }
            .singleOrNull()
    }
    val matchCounts = matches.values.filterNotNull().groupingBy { it.id }.eachCount()
    return matches.entries.mapNotNull { (station, match) ->
        match?.takeIf { matchCounts[it.id] == 1 }?.let { station.id to it }
    }.toMap()
}

internal fun TehranMetroSnapshot.routingStations(directory: StationDirectory?): List<CandidateStation> {
    val matches = matchedDirectoryStations(directory)
    val routableStations = graph.states.map { it.stationId }.distinct().map(stations::getValue)
    return routableStations.map { station ->
        val entrances = matches[station.id]
            ?.entrances.orEmpty()
            .map { StationAccess(it.id, Coordinate(it.latitude, it.longitude), isEntrance = true) }
        CandidateStation(
            station.id,
            Coordinate(station.latitude, station.longitude),
            entrances + listOfNotNull(suppliedEntrances[station.id]),
        )
    }
}
