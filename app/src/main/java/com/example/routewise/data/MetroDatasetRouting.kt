package com.example.routewise.data

import com.example.routewise.routing.JourneyServiceWindowAssessment
import com.example.routewise.routing.MetroEdge
import com.example.routewise.routing.MetroGraph
import com.example.routewise.routing.PlannedMetroJourney
import com.example.routewise.routing.ServicePattern
import com.example.routewise.routing.TimingEvidence
import com.example.routewise.routing.TimingProvenance
import com.example.routewise.routing.TimingSourceReference
import com.example.routewise.routing.assessJourneyServiceWindows
import java.time.Instant

/** Search costs are path-search units, not inferred seconds. */
data class DatasetGraphSearchCosts(val ride: Int = 1, val transfer: Int = 2) {
    init { require(ride > 0 && transfer > 0) }
}

/**
 * Converts only structurally valid data and excludes patterns containing stations that are not
 * explicitly marked operational. This does not turn OSM or staged records into verified service.
 */
fun MetroDataset.toRoutingGraph(searchCosts: DatasetGraphSearchCosts = DatasetGraphSearchCosts()): MetroGraph {
    val issues = validateStructure()
    require(issues.isEmpty()) { "Dataset is structurally invalid: ${issues.joinToString()}" }

    val operationalStationIds = stations.asSequence()
        .filter { it.status == OperationalStatus.OPERATIONAL }
        .map { it.id }
        .toSet()
    val activePatterns = patterns.filter { pattern -> pattern.orderedStationIds.all { it in operationalStationIds } }
    val activePatternIds = activePatterns.map { it.id }.toSet()
    val graphPatterns = activePatterns.map { pattern ->
        ServicePattern(
            id = pattern.id,
            lineId = pattern.lineId,
            direction = pattern.directionEn?.takeIf(String::isNotBlank)
                ?: pattern.directionFa?.takeIf(String::isNotBlank)
                ?: "Direction unknown",
            stationIds = pattern.orderedStationIds,
        )
    }
    val graphEdges = buildList {
        rides.filter { it.patternId in activePatternIds }.forEach { ride ->
            add(
                MetroEdge.Ride(
                    from = com.example.routewise.routing.MetroState(ride.fromStationId, ride.patternId),
                    to = com.example.routewise.routing.MetroState(ride.toStationId, ride.patternId),
                    durationSeconds = ride.duration?.seconds,
                    searchCost = searchCosts.ride,
                    timingProvenance = ride.duration?.toTimingProvenance(this@toRoutingGraph),
                )
            )
        }
        transfers.filter { it.from.patternId in activePatternIds && it.to.patternId in activePatternIds }.forEach { transfer ->
            add(
                MetroEdge.Transfer(
                    from = com.example.routewise.routing.MetroState(transfer.from.stationId, transfer.from.patternId),
                    to = com.example.routewise.routing.MetroState(transfer.to.stationId, transfer.to.patternId),
                    durationSeconds = transfer.duration?.seconds,
                    searchCost = searchCosts.transfer,
                    timingProvenance = transfer.duration?.toTimingProvenance(this@toRoutingGraph),
                )
            )
        }
    }
    return MetroGraph(graphPatterns, graphEdges)
}

fun MetroDataset.assessServiceWindows(
    journey: PlannedMetroJourney,
    departureAt: Instant,
): JourneyServiceWindowAssessment = assessJourneyServiceWindows(journey, departureAt, timings)

fun DatasetDuration.toTimingProvenance(dataset: MetroDataset): TimingProvenance {
    val sourcesById = dataset.sources.associateBy { it.id }
    val sourceReferences = sourceIds.map { sourceId ->
        val source = requireNotNull(sourcesById[sourceId]) { "Missing timing source '$sourceId'" }
        TimingSourceReference(source.id, source.url, source.license, source.extractedAt)
    }
    val evidence = when (kind) {
        DurationKind.SOURCED -> TimingEvidence.SOURCED
        DurationKind.ESTIMATED -> TimingEvidence.ESTIMATE
        DurationKind.SYNTHETIC -> TimingEvidence.SYNTHETIC
    }
    return TimingProvenance(
        evidence = evidence,
        sources = sourceReferences,
        explanation = explanation ?: if (kind == DurationKind.SYNTHETIC) "Synthetic staging value." else null,
        datasetVersion = dataset.metadata.datasetVersion,
        recordedAt = dataset.metadata.generatedAt,
    )
}
