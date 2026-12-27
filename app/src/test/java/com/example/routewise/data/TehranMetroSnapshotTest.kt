package com.example.routewise.data

import com.google.gson.JsonParser
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.nio.charset.CharacterCodingException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class TehranMetroSnapshotTest {
    private fun json(name: String) = requireNotNull(javaClass.getResourceAsStream("/metro/tehran/$name.json"))
        .bufferedReader(Charsets.UTF_8).use { JsonParser.parseReader(it) }

    private fun decode(graph: com.google.gson.JsonObject = json("graph").asJsonObject) =
        TehranMetroSnapshotReader.decode(
            json("meta").asJsonObject,
            json("lines").asJsonArray,
            json("stations").asJsonArray,
            graph,
        )

    @Test fun assetReaderAcceptsExactLimitAndDoesNotCloseInput() {
        val bytes = """{"name":"مترو"}""".toByteArray(Charsets.UTF_8)
        var closed = false
        val input = object : ByteArrayInputStream(bytes) {
            override fun close() { closed = true; super.close() }
        }
        assertEquals("مترو", TehranMetroSnapshotReader.readJson(input, bytes.size).asJsonObject["name"].asString)
        assertTrue(!closed)
    }

    @Test fun assetReaderBoundsInputAndRejectsInvalidUtf8() {
        val input = ByteArrayInputStream("123456".toByteArray())
        assertThrows(IllegalArgumentException::class.java) { TehranMetroSnapshotReader.readJson(input, 4) }
        assertEquals(1, input.available())
        assertThrows(CharacterCodingException::class.java) {
            TehranMetroSnapshotReader.readJson(ByteArrayInputStream(byteArrayOf(0xc3.toByte(), 0x28)))
        }
        assertThrows(IllegalArgumentException::class.java) {
            TehranMetroSnapshotReader.readJson(ByteArrayInputStream(byteArrayOf()), 0)
        }
    }

    @Test fun assetReaderHandlesShortAndEmptyReads() {
        val source = ByteArrayInputStream("[1,2]".toByteArray())
        val input = object : InputStream() {
            var emptyNext = true
            override fun read() = source.read()
            override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
                if (emptyNext) { emptyNext = false; return 0 }
                emptyNext = true
                return source.read(buffer, offset, minOf(length, 2))
            }
        }
        assertEquals(2, TehranMetroSnapshotReader.readJson(input).asJsonArray.size())
    }

    @Test fun bundledSnapshotPassesStructuralChecks() {
        val snapshot = decode()
        assertEquals(151, snapshot.stations.size)
        assertEquals(7, snapshot.lines.size)
        assertTrue(snapshot.graph.patterns.isNotEmpty())
    }

    @Test fun rejectsDuplicateRoutesAndSegments() {
        val duplicateRoute = json("graph").asJsonObject
        val routes = duplicateRoute.getAsJsonArray("routes")
        routes.add(routes[0].deepCopy())
        assertThrows(IllegalArgumentException::class.java) { decode(duplicateRoute) }

        val duplicateSegment = json("graph").asJsonObject
        val segments = duplicateSegment.getAsJsonArray("segments")
        segments.add(segments[0].deepCopy())
        assertThrows(IllegalArgumentException::class.java) { decode(duplicateSegment) }
    }

    @Test fun rejectsMissingOrDuplicateSegmentIdsAcrossDifferentEdges() {
        val duplicate = json("graph").asJsonObject
        val segments = duplicate.getAsJsonArray("segments")
        segments[1].asJsonObject.addProperty("id", segments[0].asJsonObject.get("id").asString)
        assertThrows(IllegalArgumentException::class.java) { decode(duplicate) }

        val blank = json("graph").asJsonObject
        blank.getAsJsonArray("segments")[0].asJsonObject.addProperty("id", " ")
        assertThrows(IllegalArgumentException::class.java) { decode(blank) }

        val missing = json("graph").asJsonObject
        missing.getAsJsonArray("segments")[0].asJsonObject.remove("id")
        assertThrows(IllegalArgumentException::class.java) { decode(missing) }
    }

    @Test fun rejectsUnknownStopsAndInvalidSegmentReferences() {
        val unknownStop = json("graph").asJsonObject
        unknownStop.getAsJsonArray("routes")[0].asJsonObject.getAsJsonArray("stops")[0]
            .asJsonObject.addProperty("stationId", "unknown")
        unknownStop.getAsJsonArray("segments")[0].asJsonObject.addProperty("from", "unknown")
        assertThrows(IllegalArgumentException::class.java) { decode(unknownStop) }

        val unknownRoute = json("graph").asJsonObject
        unknownRoute.getAsJsonArray("segments")[0].asJsonObject.addProperty("routeId", "unknown")
        assertThrows(IllegalArgumentException::class.java) { decode(unknownRoute) }

        val wrongLine = json("graph").asJsonObject
        wrongLine.getAsJsonArray("segments")[0].asJsonObject.addProperty("lineId", "unknown")
        assertThrows(IllegalArgumentException::class.java) { decode(wrongLine) }

        val nonAdjacent = json("graph").asJsonObject
        nonAdjacent.getAsJsonArray("segments")[0].asJsonObject.addProperty("to", "unknown")
        assertThrows(IllegalArgumentException::class.java) { decode(nonAdjacent) }
    }
}
