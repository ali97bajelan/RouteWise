package com.example.routewise.routing

enum class TimingKind { ACCESS_WALK, INITIAL_WAIT, METRO_RIDE, TRANSFER_WALK, TRANSFER_WAIT, EGRESS_WALK }
enum class TimingEvidence { UNSPECIFIED, SOURCED, ESTIMATE, SYNTHETIC }

/** Waiting values require a source or an explicit description of the estimation assumption. */
data class WaitDuration(val seconds: Double, val evidence: TimingEvidence, val description: String) {
    init {
        require(seconds.isFinite() && seconds >= 0)
        require(evidence in setOf(TimingEvidence.SOURCED, TimingEvidence.ESTIMATE, TimingEvidence.SYNTHETIC))
        require(description.isNotBlank())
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
)

data class JourneyTiming(val components: List<TimingComponent>) {
    val missing: List<TimingComponent> get() = components.filter { it.seconds == null }
    val knownSeconds: Double get() = components.sumOf { it.seconds ?: 0.0 }
    val totalSeconds: Double? get() = if (missing.isEmpty()) knownSeconds else null
}

/** No wait or Tehran-specific duration is inferred when its source is unavailable. */
fun calculateJourneyTiming(journey: PlannedMetroJourney, waits: WaitingTimes = journey.waits): JourneyTiming {
    require(waits.transfers.keys.all { it < journey.metro.transfers }) { "Wait refers to a nonexistent transfer" }
    val components = mutableListOf(
        TimingComponent(TimingKind.ACCESS_WALK, journey.access.walking.durationSeconds, TimingEvidence.UNSPECIFIED),
        TimingComponent(TimingKind.INITIAL_WAIT, waits.initial?.seconds, waits.initial?.evidence ?: TimingEvidence.UNSPECIFIED, waits.initial?.description),
    )
    var transferIndex = 0
    for (edge in journey.metro.edges) {
        when (edge) {
            is MetroEdge.Ride -> components += TimingComponent(TimingKind.METRO_RIDE, edge.durationSeconds?.toDouble(), TimingEvidence.UNSPECIFIED)
            is MetroEdge.Transfer -> {
                components += TimingComponent(TimingKind.TRANSFER_WALK, edge.durationSeconds?.toDouble(), TimingEvidence.UNSPECIFIED)
                val wait = waits.transfers[transferIndex++]
                components += TimingComponent(TimingKind.TRANSFER_WAIT, wait?.seconds, wait?.evidence ?: TimingEvidence.UNSPECIFIED, wait?.description)
            }
        }
    }
    components += TimingComponent(TimingKind.EGRESS_WALK, journey.egress.walking.durationSeconds, TimingEvidence.UNSPECIFIED)
    return JourneyTiming(components)
}
