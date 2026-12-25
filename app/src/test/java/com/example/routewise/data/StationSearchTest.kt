package com.example.routewise.data

import org.junit.Assert.assertEquals
import org.junit.Test

class StationSearchTest {
    private val station = DatasetStation(
        id = "a",
        nameFa = "مدافعان سلامت",
        nameEn = "Modafean Salamat",
        coordinate = DatasetCoordinate(0.0, 0.0),
        status = OperationalStatus.UNKNOWN,
        sourceIds = listOf("fixture"),
        aliases = listOf("باقرخان", "Baqerkhan"),
    )

    @Test fun currentAndOldNamesFindTheSameStation() {
        listOf("مدافعان", "باقر خان", "باقرخان", "baqerkhan", "MODAFEAN").forEach {
            assertEquals(listOf(station), searchStations(listOf(station), it))
        }
    }

    @Test fun sharedHistoricalAndCurrentNameReturnsBothStations() {
        val formerName = station.copy(id = "a", nameFa = "پالایشگاه", aliases = listOf("باقرشهر"))
        val currentName = station.copy(id = "b", nameFa = "شاهد - باقرشهر", aliases = emptyList())
        assertEquals(listOf(formerName, currentName), searchStations(listOf(formerName, currentName), "باقرشهر"))
    }

    @Test fun normalizesPersianAndArabicVariantsAndRejectsEmptyQuery() {
        assertEquals(listOf(station), searchStations(listOf(station), "باقر\u200cخان"))
        val variant = station.copy(aliases = listOf("کریم"))
        assertEquals(listOf(variant), searchStations(listOf(variant), "كريم"))
        assertEquals(emptyList<DatasetStation>(), searchStations(listOf(station), " \u200c "))
        assertEquals(emptyList<DatasetStation>(), searchStations(listOf(station), "missing"))
    }
}
