package com.example.routewise.data

import com.example.routewise.routing.CandidateStation
import com.example.routewise.routing.MetroEdge
import com.example.routewise.routing.MetroPath
import com.example.routewise.routing.MetroState
import com.example.routewise.routing.PlannedMetroJourney
import com.example.routewise.routing.SelectedStation
import com.example.routewise.routing.ServiceWindowStatus
import com.example.routewise.routing.StationAccess
import com.example.routewise.routing.TimingEvidence
import com.example.routewise.routing.TimingProvenance
import com.example.routewise.routing.TimingSourceReference
import com.example.routewise.routing.WaitDuration
import com.example.routewise.routing.WaitingTimes
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MetroDatasetRoutingTest {
    private val source = DatasetSource("operator", "https://operator.example/data", "terms pending", Instant.parse("2026-01-01T00:00:00Z"))

    private fun dataset(): MetroDataset {
        val origin = DatasetStation(
            "A", "الف", "Alpha", DatasetCoordinate(35.0, 51.0), OperationalStatus.OPERATIONAL, listOf("operator"),
        )
        val transfer = DatasetStation(
            "B", "ب", "Beta", DatasetCoordinate(35.1, 51.1), OperationalStatus.OPERATIONAL, listOf("operator"),
        )
        val planned = DatasetStation(
            "C", "ج", "Gamma", DatasetCoordinate(35.2, 51.2), OperationalStatus.PLANNED, listOf("operator"),
        )
        return MetroDataset(
            metadata = DatasetMetadata(1, "fixture-v1", Instant.parse("2026-01-02T00:00:00Z")),
            sources = listOf(source),
            stations = listOf(origin, transfer, planned),
            entrances = emptyList(),
            lines = listOf(DatasetLine("L1", "خط یک", "Line 1", null, listOf("operator"))),
            patterns = listOf(
                DatasetPattern("p-active", "L1", "به شرق", "Eastbound", listOf("A", "B"), listOf("operator")),
                DatasetPattern("p-planned", "L1", "به شمال", "Northbound", listOf("B", "C"), listOf("operator")),
            ),
            rides = listOf(
                DatasetRide("p-active", "A", "B", DatasetDuration(90, DurationKind.SOURCED, listOf("operator")), listOf("operator")),
                DatasetRide("p-planned", "B", "C", DatasetDuration(120, DurationKind.SYNTHETIC, listOf("operator")), listOf("operator")),
            ),
            transfers = emptyList(),
            timings = listOf(
                DatasetServiceTiming(
                    "p-active",
                    DatasetServiceWindow(LocalTime.of(8, 0), LocalTime.of(22, 0)),
                    null,
                    LocalDate.of(2026, 1, 1),
                    LocalDate.of(2026, 12, 31),
                    listOf("operator"),
                    setOf(DayOfWeek.THURSDAY),
                )
            ),
        )
    }

    @Test fun graphUsesOnlyOperationalPatternsAndPreservesDurationEvidence() {
        val graph = dataset().toRoutingGraph()
        assertEquals(setOf("p-active"), graph.patterns.keys)
        assertEquals(setOf("A", "B"), graph.states.map { it.stationId }.toSet())
        val ride = graph.outgoing.values.flatten().single() as MetroEdge.Ride
        assertEquals(90, ride.durationSeconds)
        assertEquals(TimingEvidence.SOURCED, ride.timingProvenance?.evidence)
        assertEquals("operator", ride.timingProvenance?.sources?.single()?.id)
        assertEquals("fixture-v1", ride.timingProvenance?.datasetVersion)
    }

    @Test fun plannerCanAssessRecordedTehranServiceWindowsWithoutInventingUnknownWaits() {
        val dataset = dataset()
        val provenance = TimingProvenance(
            TimingEvidence.SOURCED,
            listOf(TimingSourceReference("operator", source.url, source.license, source.extractedAt)),
            datasetVersion = "fixture-v1",
        )
        fun selected(id: String): SelectedStation {
            val coordinate = com.example.routewise.routing.Coordinate(35.0, 51.0)
            val station = CandidateStation(id, coordinate)
            return SelectedStation(station, StationAccess(id, coordinate, false),
                com.example.routewise.routing.WalkingLeg(0.0, 0.0, provenance))
        }
        val journey = PlannedMetroJourney(
            selected("A"),
            MetroPath(listOf(MetroEdge.Ride(MetroState("A", "p-active"), MetroState("B", "p-active"), 90, 1, provenance))),
            selected("B"),
            WaitingTimes(initial = WaitDuration(0.0, TimingEvidence.SOURCED, "recorded departure", provenance)),
        )

        val assessment = dataset.assessServiceWindows(journey, Instant.parse("2026-01-01T04:30:00Z"))
        assertEquals(ServiceWindowStatus.WITHIN_RECORDED_WINDOWS, assessment.status)
        assertEquals("p-active", assessment.boardings.single().patternId)
    }

    @Test fun rejectsStructurallyInvalidDatasetInsteadOfCreatingAUsableGraph() {
        val invalid = dataset().copy(metadata = dataset().metadata.copy(schemaVersion = 2))
        val error = try {
            invalid.toRoutingGraph()
            null
        } catch (exception: IllegalArgumentException) {
            exception.message
        }
        assertTrue(error.orEmpty().contains("Unsupported schema version"))
    }
}
