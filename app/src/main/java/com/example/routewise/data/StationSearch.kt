package com.example.routewise.data

import java.util.Locale

/** Searches current names and aliases, preserving input order. */
fun searchStations(stations: List<DatasetStation>, query: String): List<DatasetStation> {
    val needle = normalizeStationSearch(query)
    if (needle.isEmpty()) return emptyList()
    return stations.filter { station ->
        (listOfNotNull(station.nameFa, station.nameEn) + station.aliases).any {
            normalizeStationSearch(it).contains(needle)
        }
    }
}

internal fun normalizeStationSearch(value: String): String = value
    .lowercase(Locale.ROOT)
    .replace('ي', 'ی')
    .replace('ى', 'ی')
    .replace('ك', 'ک')
    .filterNot { it.isWhitespace() || it == '\u200c' || it == '\u0640' || it in '\u064b'..'\u065f' }
