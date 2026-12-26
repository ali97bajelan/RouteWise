package com.example.routewise.routing

internal sealed interface MetroRouteStep {
    data class Ride(val pattern: ServicePattern, val stationIds: List<String>) : MetroRouteStep
    data class Transfer(
        val fromStationId: String,
        val toStationId: String,
        val fromLineId: String,
        val toLineId: String,
    ) : MetroRouteStep
}

/** Groups consecutive rides and preserves both endpoints of each explicit transfer. */
internal fun buildRouteSteps(path: MetroPath, graph: MetroGraph): List<MetroRouteStep> {
    val result = mutableListOf<MetroRouteStep>()
    var activePattern: ServicePattern? = null
    var activeStations = mutableListOf<String>()

    fun finishRide() {
        activePattern?.let { result += MetroRouteStep.Ride(it, activeStations.toList()) }
        activePattern = null
        activeStations = mutableListOf()
    }

    path.edges.forEach { edge ->
        when (edge) {
            is MetroEdge.Ride -> {
                val pattern = graph.patterns.getValue(edge.from.patternId)
                if (activePattern?.id != pattern.id) {
                    finishRide()
                    activePattern = pattern
                    activeStations += edge.from.stationId
                }
                activeStations += edge.to.stationId
            }
            is MetroEdge.Transfer -> {
                finishRide()
                result += MetroRouteStep.Transfer(
                    edge.from.stationId,
                    edge.to.stationId,
                    graph.patterns.getValue(edge.from.patternId).lineId,
                    graph.patterns.getValue(edge.to.patternId).lineId,
                )
            }
        }
    }
    finishRide()
    return result
}
