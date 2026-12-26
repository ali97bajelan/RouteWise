package com.example.routewise.data

import java.time.Instant
import java.time.ZoneId

/** A match reflects recorded timing data, not verified operation or an actual departure. */
sealed interface ServiceWindowAssessment {
    data class WithinRecordedWindow(val matches: List<DatasetServiceTiming>) : ServiceWindowAssessment
    data object OutsideRecordedWindows : ServiceWindowAssessment
    data object Unknown : ServiceWindowAssessment
}

private enum class WindowMatch { WITHIN, OUTSIDE, UNKNOWN }
private val TEHRAN = ZoneId.of("Asia/Tehran")

/**
 * Evaluate structurally valid staging records. Unknown bounds never become unrestricted service.
 * Window ends are exclusive; an overnight window belongs to its starting service date.
 * OutsideRecordedWindows does not assert that the records cover every service.
 */
fun assessServiceWindows(
    patternId: String,
    instant: Instant,
    timings: List<DatasetServiceTiming>,
): ServiceWindowAssessment {
    val relevant = timings.filter { it.patternId == patternId }
    if (relevant.isEmpty()) return ServiceWindowAssessment.Unknown
    val local = instant.atZone(TEHRAN)

    fun match(timing: DatasetServiceTiming): WindowMatch {
        val window = timing.window ?: return WindowMatch.UNKNOWN
        require(window.start != window.end) { "Ambiguous service window" }
        require(timing.validFrom == null || timing.validUntil == null || timing.validFrom <= timing.validUntil)
        require(timing.daysOfWeek == null || timing.daysOfWeek.isNotEmpty())
        val time = local.toLocalTime()
        val overnight = window.end < window.start
        val serviceDate = when {
            !overnight && time >= window.start && time < window.end -> local.toLocalDate()
            overnight && time >= window.start -> local.toLocalDate()
            overnight && time < window.end -> local.toLocalDate().minusDays(1)
            else -> return WindowMatch.OUTSIDE
        }
        if (timing.validFrom != null && serviceDate < timing.validFrom) return WindowMatch.OUTSIDE
        if (timing.validUntil != null && serviceDate > timing.validUntil) return WindowMatch.OUTSIDE
        if (timing.daysOfWeek != null && serviceDate.dayOfWeek !in timing.daysOfWeek) return WindowMatch.OUTSIDE
        return if (timing.validFrom == null || timing.validUntil == null || timing.daysOfWeek == null) {
            WindowMatch.UNKNOWN
        } else WindowMatch.WITHIN
    }

    val results = relevant.map { it to match(it) }
    val matches = results.filter { it.second == WindowMatch.WITHIN }.map { it.first }
    return when {
        matches.isNotEmpty() -> ServiceWindowAssessment.WithinRecordedWindow(matches)
        results.any { it.second == WindowMatch.UNKNOWN } -> ServiceWindowAssessment.Unknown
        else -> ServiceWindowAssessment.OutsideRecordedWindows
    }
}
