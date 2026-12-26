package com.example.routewise.data

import com.example.routewise.routing.Coordinate
import com.example.routewise.routing.MetroGraph
import com.example.routewise.routing.ServicePattern
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TehranMetroEntrancesTest {
    @Test fun matchesNearbyNamesAndAliasesWithoutUsingUnrelatedEntrances() {
        val snapshot = snapshot(listOf(
            station("one", "امام خمینی", 51.0),
            station("two", "طالقانی", 51.03),
            station("three", "سعدی", 51.06),
            station("four", "ملت", 51.09),
        ))
        val directory = StationDirectory("test", "test", "test", listOf(
            entry("near", "امام خمینی(ره)", 51.0001),
            entry("distant", "امام خمینی", 51.1),
            entry("with-alias", "چهارراه طالقانی", 51.0301, aliases = listOf("طالقاني")),
            entry("wrong-name", "فردوسی", 51.0601),
            entry("ambiguous-a", "ملت", 51.0901),
            entry("ambiguous-b", "ملت", 51.0902),
        ))

        val stations = snapshot.routingStations(directory).associateBy { it.id }

        assertEquals("near-entrance", stations.getValue("one").entrances.single().id)
        assertEquals("with-alias-entrance", stations.getValue("two").entrances.single().id)
        assertTrue(stations.getValue("three").entrances.isEmpty())
        assertTrue(stations.getValue("four").entrances.isEmpty())
        assertEquals(mapOf("one" to "near", "two" to "with-alias"),
            snapshot.matchedDirectoryStations(directory).mapValues { it.value.id })
    }

    @Test fun doesNotMatchOneDirectoryStationToMultipleRoutableStations() {
        val snapshot = snapshot(listOf(
            station("one", "Test", 51.0),
            station("two", "Test", 51.0005),
        ))
        val directory = StationDirectory("test", "test", "test", listOf(entry("shared", "Test", 51.0002)))

        assertTrue(snapshot.matchedDirectoryStations(directory).isEmpty())
        assertTrue(snapshot.routingStations(directory).all { it.entrances.isEmpty() })
        assertTrue(snapshot.matchedDirectoryStations(null).isEmpty())
    }

    @Test fun readsBothMappedSaadiEntrancesFromTheBundledDirectory() {
        val directory = requireNotNull(javaClass.getResourceAsStream("/metro/station-directory.json"))
            .bufferedReader()
            .use { parseStationDirectory(it.readText()) }
        val saadi = TehranMetroStation("tehran:station:saadi", "سعدی", "Sa'adi", "operational", 35.693335, 51.424539)
        val snapshot = snapshot(listOf(saadi, station("other", "Other", 51.2)))

        val entrances = snapshot.routingStations(directory).first { it.id == saadi.id }.entrances

        assertEquals(setOf("13202656116", "13202656117"), entrances.map { it.id }.toSet())
    }

    @Test fun usesTheSuppliedBustanELalehEntranceWithoutADirectoryMatch() {
        val laleh = TehranMetroStation(
            "tehran:station:bustan-e-laleh", "بوستان لاله", "Bustan-e Laleh", "operational", 35.708173, 51.390847,
        )
        val snapshot = snapshot(listOf(laleh, station("other", "Other", 51.4)))

        val stations = snapshot.routingStations(null).associateBy { it.id }
        val entrance = stations.getValue(laleh.id).entrances.single()

        assertEquals(Coordinate(35.70851789948351, 51.395163195080215), entrance.coordinate)
        assertTrue(entrance.isEntrance)
        assertTrue(stations.getValue("other").entrances.isEmpty())
    }

    private fun snapshot(stations: List<TehranMetroStation>) = TehranMetroSnapshot(
        "test", "test", stations.associateBy { it.id }, emptyMap(),
        MetroGraph(listOf(ServicePattern("pattern", "line", "end", stations.map { it.id })), emptyList()),
    )

    private fun station(id: String, name: String, longitude: Double) =
        TehranMetroStation(id, name, null, "operational", 35.0, longitude)

    private fun entry(id: String, name: String, longitude: Double, aliases: List<String> = emptyList()) =
        DirectoryStation(id, name, "", aliases, listOf(DirectoryEntrance("$id-entrance", "", "", 35.0, longitude)))
}
