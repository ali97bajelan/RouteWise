package com.example.routewise.data

import com.google.gson.JsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class MetroDatasetDecoderTest {
    private fun fixture(): String = requireNotNull(
        javaClass.getResource("/metro-dataset-synthetic-v1.json")
    ).readText()

    private fun changed(edit: (com.google.gson.JsonObject) -> Unit): String {
        val json = JsonParser.parseString(fixture()).asJsonObject
        edit(json)
        return json.toString()
    }

    @Test fun decodesSharedFixtureWithUnknownTimesAndOvernightWindow() {
        val result = MetroDatasetDecoder.decode(fixture())
        assertEquals("synthetic-1", result.metadata.datasetVersion)
        assertEquals(listOf("a", "b"), result.patterns.single().orderedStationIds)
        assertNull(result.rides.single().duration)
        assertNull(result.timings.single().headway)
        assertEquals(23, result.timings.single().window!!.start.hour)
        assertEquals(OperationalStatus.UNKNOWN, result.stations.first().status)
    }

    @Test fun decodesOptionalAliasesAndRejectsInvalidAliases() {
        assertTrue(MetroDatasetDecoder.decode(fixture()).stations.first().aliases.isEmpty())
        val input = changed { it.getAsJsonArray("stations")[0].asJsonObject.add("aliases", JsonParser.parseString("""["Old name", "نام قدیمی"]""")) }
        assertEquals(listOf("Old name", "نام قدیمی"), MetroDatasetDecoder.decode(input).stations.first().aliases)
        listOf("[\"\"]", "[\"same\",\"same\"]", "null").forEach { value ->
            val invalid = changed { it.getAsJsonArray("stations")[0].asJsonObject.add("aliases", JsonParser.parseString(value)) }
            assertThrows(DatasetDecodeException::class.java) { MetroDatasetDecoder.decode(invalid) }
        }
    }

    @Test fun rejectsDuplicateKeysUnknownAndMissingFields() {
        val original = fixture()
        val duplicate = original.replace("\"schemaVersion\": 1", "\"schemaVersion\": 1, \"schemaVersion\": 1")
        assertThrows(DatasetDecodeException::class.java) { MetroDatasetDecoder.decode(duplicate) }
        val missing = changed { it.getAsJsonArray("stations")[0].asJsonObject.remove("nameEn") }
        assertThrows(DatasetDecodeException::class.java) { MetroDatasetDecoder.decode(missing) }
        val extra = changed { it.addProperty("unrecognized", true) }
        assertThrows(DatasetDecodeException::class.java) { MetroDatasetDecoder.decode(extra) }
    }

    @Test fun rejectsInvalidTypesReferencesAndUnsupportedVersion() {
        val booleanVersion = changed { it.getAsJsonObject("metadata").addProperty("schemaVersion", true) }
        val newerVersion = changed { it.getAsJsonObject("metadata").addProperty("schemaVersion", 2) }
        val missingLine = changed { it.getAsJsonArray("patterns")[0].asJsonObject.addProperty("lineId", "missing") }
        listOf(booleanVersion, newerVersion, missingLine).forEach {
            assertThrows(DatasetDecodeException::class.java) { MetroDatasetDecoder.decode(it) }
        }
    }

    @Test fun rejectsMalformedJsonAndTrailingValues() {
        listOf("{", fixture() + " {}", fixture().replace("0.01", "NaN")).forEach {
            assertThrows(DatasetDecodeException::class.java) { MetroDatasetDecoder.decode(it) }
        }
    }

    @Test fun rejectsDuplicateServiceDaysAndEqualTimes() {
        val duplicates = changed {
            it.getAsJsonArray("timings")[0].asJsonObject.add("daysOfWeek",
                JsonParser.parseString("[\"MONDAY\", \"MONDAY\"]"))
        }
        val sameTime = changed {
            it.getAsJsonArray("timings")[0].asJsonObject.getAsJsonObject("window").addProperty("end", "23:00:00")
        }
        listOf(duplicates, sameTime).forEach {
            assertThrows(DatasetDecodeException::class.java) { MetroDatasetDecoder.decode(it) }
        }
    }

    @Test fun decodesPopulatedEntrancesTransfersAndEvidence() {
        val input = changed { root ->
            val source = """["fixture"]"""
            val duration = """{"seconds":42,"kind":"ESTIMATED","sourceIds":$source,"explanation":"fictional"}"""
            root.getAsJsonArray("entrances").add(JsonParser.parseString(
                """{"id":"e","stationId":"a","coordinate":{"latitude":0,"longitude":0},"accessibility":"UNKNOWN","sourceIds":$source}"""
            ))
            root.getAsJsonArray("patterns").add(JsonParser.parseString(
                """{"id":"q","lineId":"line","directionFa":null,"directionEn":null,"orderedStationIds":["a","b"],"sourceIds":$source}"""
            ))
            root.getAsJsonArray("transfers").add(JsonParser.parseString(
                """{"from":{"stationId":"a","patternId":"p"},"to":{"stationId":"a","patternId":"q"},"duration":$duration,"accessibility":"UNKNOWN","sourceIds":$source}"""
            ))
            root.getAsJsonArray("rides")[0].asJsonObject.add("duration", JsonParser.parseString(duration))
            val timing = root.getAsJsonArray("timings")[0].asJsonObject
            timing.add("headway", JsonParser.parseString(duration))
            timing.addProperty("validFrom", "2026-01-01")
            timing.add("daysOfWeek", JsonParser.parseString("""["MONDAY"]"""))
        }
        val result = MetroDatasetDecoder.decode(input)
        assertEquals("e", result.entrances.single().id)
        assertEquals(42, result.transfers.single().duration!!.seconds)
        assertEquals(DurationKind.ESTIMATED, result.rides.single().duration!!.kind)
        assertEquals(setOf(java.time.DayOfWeek.MONDAY), result.timings.single().daysOfWeek)
    }

    @Test fun rejectsUnrepresentableTimestampPrecisionAndOffsets() {
        listOf("2026-01-01T00:00:00.1234567890Z", "2026-01-01T00:00:00+18:01", "0000-01-01T00:00:00Z").forEach { timestamp ->
            val input = changed { it.getAsJsonObject("metadata").addProperty("generatedAt", timestamp) }
            assertThrows(DatasetDecodeException::class.java) { MetroDatasetDecoder.decode(input) }
        }
        val badDate = changed { it.getAsJsonArray("timings")[0].asJsonObject.addProperty("validFrom", "0000-01-01") }
        assertThrows(DatasetDecodeException::class.java) { MetroDatasetDecoder.decode(badDate) }
    }

    @Test fun rejectsOversizedInput() {
        val error = assertThrows(DatasetDecodeException::class.java) { MetroDatasetDecoder.decode(" ".repeat(5_000_001)) }
        assertTrue(error.message!!.contains("size"))
    }
}
