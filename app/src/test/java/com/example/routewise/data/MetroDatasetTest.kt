package com.example.routewise.data

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertTrue
import org.junit.Test

class MetroDatasetTest {
    private val source = DatasetSource("fixture", "https://example.invalid/fixture", "synthetic", Instant.parse("2026-01-01T00:00:00Z"))
    private val refs = listOf(source.id)
    private val a = DatasetStation("a", "الف", null, DatasetCoordinate(0.0, 0.0), OperationalStatus.UNKNOWN, refs)
    private val b = DatasetStation("b", "ب", null, DatasetCoordinate(0.1, 0.1), OperationalStatus.UNKNOWN, refs)
    private val p = DatasetPattern("p", "line", null, null, listOf("a", "b"), refs)
    private fun dataset() = MetroDataset(
        DatasetMetadata(1, "fixture-1", source.extractedAt), listOf(source), listOf(a, b),
        listOf(DatasetEntrance("entrance", "a", a.coordinate, Accessibility.UNKNOWN, refs)),
        listOf(DatasetLine("line", "خط", null, "#123ABC", refs)), listOf(p),
        listOf(DatasetRide("p", "a", "b", null, refs)), emptyList(),
        listOf(DatasetServiceTiming("p", DatasetServiceWindow(LocalTime.of(23, 0), LocalTime.of(1, 0)), null, null, null, refs)),
    )

    @Test fun unknownsAndOvernightWindowAreValid() {
        assertTrue(dataset().validateStructure().isEmpty())
    }

    @Test fun rejectsUnsupportedVersionDuplicateIdsAndInvalidCoordinates() {
        val data = dataset().copy(
            metadata = DatasetMetadata(2, "", source.extractedAt),
            stations = listOf(a, a.copy(coordinate = DatasetCoordinate(Double.NaN, 181.0))),
        )
        val errors = data.validateStructure()
        assertTrue(errors.any { it.contains("schema version") })
        assertTrue(errors.any { it.contains("duplicate IDs") })
        assertTrue(errors.any { it.contains("invalid coordinate") })
    }

    @Test fun rejectsUnknownReferencesAndReverseRide() {
        val data = dataset().copy(
            entrances = listOf(DatasetEntrance("e", "missing", a.coordinate, Accessibility.UNKNOWN, refs)),
            rides = listOf(DatasetRide("p", "b", "a", null, refs)),
            transfers = listOf(DatasetTransfer(DatasetState("a", "p"), DatasetState("b", "missing"), null, Accessibility.UNKNOWN, refs)),
        )
        val errors = data.validateStructure()
        assertTrue(errors.any { it.contains("unknown station") })
        assertTrue(errors.any { it.contains("consecutive directed stops") })
        assertTrue(errors.any { it.contains("invalid states") })
    }

    @Test fun rejectsUnsourcedAndUnexplainedEstimateAndInvalidDates() {
        val estimate = DatasetDuration(10, DurationKind.ESTIMATED, emptyList())
        val timing = DatasetServiceTiming("p", null, estimate, LocalDate.of(2026, 2, 1), LocalDate.of(2026, 1, 1), refs)
        val errors = dataset().copy(timings = listOf(timing)).validateStructure()
        assertTrue(errors.any { it.contains("duration has missing or invalid sources") })
        assertTrue(errors.any { it.contains("estimate lacks an explanation") })
        assertTrue(errors.any { it.contains("invalid validity dates") })
    }
}
