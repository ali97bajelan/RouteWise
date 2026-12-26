package com.example.routewise.routing

import com.example.routewise.data.DatasetServiceTiming
import com.example.routewise.data.ServiceWindowAssessment
import com.example.routewise.data.assessServiceWindows
import java.time.Instant

enum class TimingKind { ACCESS_WALK, INITIAL_WAIT, METRO_RIDE, TRANSFER_WALK, TRANSFER_WAIT, EGRESS_WALK }
enum class TimingEvidence { UNSPECIFIED, SOURCED, ESTIMATE, SYNTHETIC }

/** These labels describe recorded evidence; SOURCED does not establish current service or accuracy. */
enum class TimingConfidence { INCOMPLETE, UNATTRIBUTED, SYNTHETIC, ESTIMATED, SOURCE_RECORDED }

data class TimingSourceReference(
    val id: String,
    val url: String,
    val license: String? = null,
    val extractedAt: Instant? = null,
) {
    init {
        require(id.isNotBlank() && url.isNotBlank())
        require(license == null || license.isNotBlank())
    }
}

data class TimingProvenance(
    val evidence: TimingEvidence,
    val sources: List<TimingSourceReference> = emptyList(),
    val explanation: String? = null,
    val datasetVersion: String? = null,
    val recordedAt: Instant? = null,
) {
    init {
        require(evidence != TimingEvidence.UNSPECIFIED)
        require(sources.map { it.id }.distinct().size == sources.size)
        require(evidence !in setOf(TimingEvidence.SOURCED, TimingEvidence.ESTIMATE) || sources.isNotEmpty())
        require(evidence != TimingEvidence.ESTIMATE || !explanation.isNullOrBlank())
        require(evidence != TimingEvidence.SYNTHETIC || !explanation.isNullOrBlank())
        require(datasetVersion == null || datasetVersion.isNotBlank())
    }
}

/** Waiting values require a source or an explicit description of the estimation assumption. */
data class WaitDuration(
    val seconds: Double,
    val evidence: TimingEvidence,
    val description: String,
    val provenance: TimingProvenance? = null,
) {
    init {
        require(seconds.isFinite() && seconds >= 0)
        require(evidence in setOf(TimingEvidence.SOURCED, TimingEvidence.ESTIMATE, TimingEvidence.SYNTHETIC))
        require(description.isNotBlank())
        require(provenance == null || provenance.evidence == evidence)
    }
}

/** Transfer waits are keyed by their zero-based transfer order in the path. Missing entries are unknown. */
data class WaitingTimes(
    val initial: WaitDuration? = null,
    val transfers: Map<Int, WaitDuration> = emptyMap(),
) {
    init { require(transfers.keys.all { it >= 0 }) }
}

data class TimingComponent(
    val kind: TimingKind,
    val seconds: Double?,
    val evidence: TimingEvidence,
    val description: String? = null,
    val provenance: TimingProvenance? = null,
)

data class JourneyTiming(val components: List<TimingComponent>) {
    val missing: List<TimingComponent> get() = components.filter { it.seconds == null }
    val unattributed: List<TimingComponent> get() = components.filter {
        it.seconds != null && it.evidence == TimingEvidence.UNSPECIFIED
    }
    val knownSeconds: Double get() = components.sumOf { it.seconds ?: 0.0 }
    val totalSeconds: Double? get() =
        if (missing.isEmpty() && unattributed.isEmpty()) knownSeconds else null
    val confidence: TimingConfidence
        get() = when {
            missing.isNotEmpty() -> TimingConfidence.INCOMPLETE
            unattributed.isNotEmpty() -> TimingConfidence.UNATTRIBUTED
            components.any { it.evidence == TimingEvidence.SYNTHETIC } -> TimingConfidence.SYNTHETIC
            components.any { it.evidence == TimingEvidence.ESTIMATE } -> TimingConfidence.ESTIMATED
            else -> TimingConfidence.SOURCE_RECORDED
        }
}

/** Unknown values and unattributed values keep a complete-duration comparison unavailable. */
fun calculateJourneyTiming(journey: PlannedMetroJourney, waits: WaitingTimes = journey.waits): JourneyTiming {
    require(waits.transfers.keys.all { it < journey.metro.transfers }) { "Wait refers to a nonexistent transfer" }
    val components = mutableListOf(
        TimingComponent(
            TimingKind.ACCESS_WALK,
            journey.access.walking.durationSeconds,
            journey.access.walking.timingProvenance?.evidence ?: TimingEvidence.UNSPECIFIED,
            journey.access.walking.timingProvenance?.explanation,
            journey.access.walking.timingProvenance,
        ),
        TimingComponent(
            TimingKind.INITIAL_WAIT,
            waits.initial?.seconds,
            waits.initial?.evidence ?: TimingEvidence.UNSPECIFIED,
            waits.initial?.description,
            waits.initial?.provenance,
        ),
    )
    var transferIndex = 0
    for (edge in journey.metro.edges) {
        when (edge) {
            is MetroEdge.Ride -> components += TimingComponent(
                TimingKind.METRO_RIDE,
                edge.durationSeconds?.toDouble(),
                edge.timingProvenance?.evidence ?: TimingEvidence.UNSPECIFIED,
                edge.timingProvenance?.explanation,
                edge.timingProvenance,
            )
            is MetroEdge.Transfer -> {
                components += TimingComponent(
                    TimingKind.TRANSFER_WALK,
                    edge.durationSeconds?.toDouble(),
                    edge.timingProvenance?.evidence ?: TimingEvidence.UNSPECIFIED,
                    edge.timingProvenance?.explanation,
                    edge.timingProvenance,
                )
                val wait = waits.transfers[transferIndex++]
                components += TimingComponent(
                    TimingKind.TRANSFER_WAIT,
                    wait?.seconds,
                    wait?.evidence ?: TimingEvidence.UNSPECIFIED,
                    wait?.description,
                    wait?.provenance,
                )
            }
        }
    }
    components += TimingComponent(
        TimingKind.EGRESS_WALK,
        journey.egress.walking.durationSeconds,
        journey.egress.walking.timingProvenance?.evidence ?: TimingEvidence.UNSPECIFIED,
        journey.egress.walking.timingProvenance?.explanation,
        journey.egress.walking.timingProvenance,
    )
    return JourneyTiming(components)
}

enum class ServiceWindowStatus { WITHIN_RECORDED_WINDOWS, OUTSIDE_RECORDED_WINDOWS, UNKNOWN, NO_RIDES }

data class PatternServiceWindowCheck(
    val boardingIndex: Int,
    val patternId: String,
    val expectedBoardingAt: Instant?,
    val assessment: ServiceWindowAssessment,
)

data class JourneyServiceWindowAssessment(val boardings: List<PatternServiceWindowCheck>) {
    val status: ServiceWindowStatus
        get() = when {
            boardings.isEmpty() -> ServiceWindowStatus.NO_RIDES
            boardings.any { it.assessment == ServiceWindowAssessment.OutsideRecordedWindows } ->
                ServiceWindowStatus.OUTSIDE_RECORDED_WINDOWS
            boardings.any { it.assessment == ServiceWindowAssessment.Unknown } -> ServiceWindowStatus.UNKNOWN
            else -> ServiceWindowStatus.WITHIN_RECORDED_WINDOWS
        }
}

/**
 * Applies only recorded Asia/Tehran windows. A boarding time becomes unknown as soon as a required
 * wait or preceding leg lacks sourced or estimated timing; no service availability is inferred.
 */
fun assessJourneyServiceWindows(
    journey: PlannedMetroJourney,
    departureAt: Instant,
    serviceTimings: List<DatasetServiceTiming>,
): JourneyServiceWindowAssessment {
    fun usableForClock(evidence: TimingEvidence): Boolean =
        evidence == TimingEvidence.SOURCED || evidence == TimingEvidence.ESTIMATE

    var boardingAt: Instant? = journey.waits.initial
        ?.takeIf { usableForClock(it.evidence) }
        ?.let { departureAt.plusMillis((it.seconds * 1000.0).toLong()) }
    var transferIndex = 0
    var boardingIndex = 0
    val checks = mutableListOf<PatternServiceWindowCheck>()

    for (edge in journey.metro.edges) {
        when (edge) {
            is MetroEdge.Ride -> {
                val assessment = boardingAt?.let { assessServiceWindows(edge.from.patternId, it, serviceTimings) }
                    ?: ServiceWindowAssessment.Unknown
                checks += PatternServiceWindowCheck(boardingIndex++, edge.from.patternId, boardingAt, assessment)
                boardingAt = boardingAt?.takeIf { edge.durationSeconds != null && usableForClock(edge.timingProvenance?.evidence ?: TimingEvidence.UNSPECIFIED) }
                    ?.plusSeconds(requireNotNull(edge.durationSeconds).toLong())
            }
            is MetroEdge.Transfer -> {
                val walkEvidence = edge.timingProvenance?.evidence ?: TimingEvidence.UNSPECIFIED
                boardingAt = boardingAt?.takeIf { edge.durationSeconds != null && usableForClock(walkEvidence) }
                    ?.plusSeconds(requireNotNull(edge.durationSeconds).toLong())
                val wait = journey.waits.transfers[transferIndex++]
                boardingAt = boardingAt?.takeIf { wait != null && usableForClock(wait.evidence) }
                    ?.plusMillis(((wait?.seconds ?: 0.0) * 1000.0).toLong())
            }
        }
    }
    return JourneyServiceWindowAssessment(checks)
}
