package com.example.routewise.data

import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayInputStream
import java.nio.charset.CharacterCodingException

class StationDirectoryTest {
    private fun input(): String = requireNotNull(javaClass.getResourceAsStream("/metro/station-directory.json"))
        .bufferedReader(Charsets.UTF_8).use { it.readText() }

    @Test fun bundledDirectoryContainsReviewedStationsAndEntranceCoordinates() {
        val directory = parseStationDirectory(input())
        assertEquals("2026-12-23T21:21:27Z", directory.snapshot)
        assertEquals(148, directory.stations.size)
        val karaj = searchDirectory(directory.stations, "شهيد سلطاني").single()
        assertEquals("node/5607263132", karaj.id)
        assertTrue(karaj.entrances.any { it.id == "14118531905" && it.latitude == 35.787222 && it.longitude == 51.0035026 })
        assertEquals(1, directory.stations.count { it.id == "node/5607263132" })
        assertTrue(directory.stations.none { it.id == "node/13127975089" || it.id == "way/1574727404" })
        assertEquals("node/14059828792", searchDirectory(directory.stations, "ميدان شهيد محلاتي").single().id)
    }

    @Test fun searchSupportsEnglishPersianAndEmptyQuery() {
        val stations = parseStationDirectory(input()).stations
        assertEquals(stations, searchDirectory(stations, "  "))
        assertTrue(searchDirectory(stations, "Azadegan").any { it.nameFa == "آزادگان" })
        assertTrue(searchDirectory(stations, "NOT A STATION").isEmpty())
    }

    @Test fun invalidDirectoryCannotBeReadAsAValidDataset() {
        val json = input()
        assertThrows(Exception::class.java) { parseStationDirectory("{") }
        assertThrows(IllegalArgumentException::class.java) { parseStationDirectory(json.replace("35.787222", "999.0")) }
        assertThrows(IllegalArgumentException::class.java) { parseStationDirectory(json.replace("https://www.openstreetmap.org/copyright", "https://example.invalid")) }
    }

    @Test fun streamReaderHonorsByteLimitAndLeavesInputOpen() {
        val bytes = input().toByteArray(Charsets.UTF_8)
        var closed = false
        val input = object : ByteArrayInputStream(bytes) {
            override fun close() { closed = true; super.close() }
        }
        assertEquals(148, readStationDirectory(input, bytes.size).stations.size)
        assertFalse(closed)

        val oversized = ByteArrayInputStream(bytes)
        assertThrows(IllegalArgumentException::class.java) { readStationDirectory(oversized, bytes.size - 2) }
        assertEquals(1, oversized.available())
    }

    @Test fun streamReaderRejectsInvalidUtf8() {
        assertThrows(CharacterCodingException::class.java) {
            readStationDirectory(ByteArrayInputStream(byteArrayOf(0xc3.toByte(), 0x28)))
        }
    }
}
