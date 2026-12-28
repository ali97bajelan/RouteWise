package com.example.routewise.ui

import com.example.routewise.routing.LocationJourney
import com.example.routewise.routing.LocationJourneyPlan

// Keep the persisted values stable for state saved by previous app versions.
internal enum class RoutePage(val savedValue: String) {
    EDIT("edit"),
    COMPARE("compare"),
    STEPS("steps"),
    MAP("map");

    companion object {
        fun fromSavedValue(value: String): RoutePage = entries.firstOrNull { it.savedValue == value } ?: EDIT
    }

    fun resolve(hasResult: Boolean, hasSelection: Boolean): RoutePage = when {
        (!hasResult) || (this == EDIT) -> EDIT
        this == COMPARE || !hasSelection -> COMPARE
        else -> this
    }

    fun content(plan: LocationJourneyPlan?, selected: LocationJourney?): RoutePageContent =
        when (resolve(plan != null, selected != null)) {
            EDIT -> RoutePageContent.Planner
            COMPARE -> RoutePageContent.Compare(requireNotNull(plan), selected)
            STEPS, MAP -> RoutePageContent.Details(this, requireNotNull(selected), requireNotNull(plan))
        }
}

internal sealed interface RoutePageContent {
    data object Planner : RoutePageContent
    data class Compare(val plan: LocationJourneyPlan, val selected: LocationJourney?) : RoutePageContent
    data class Details(
        val page: RoutePage,
        val journey: LocationJourney,
        val plan: LocationJourneyPlan,
    ) : RoutePageContent
}
