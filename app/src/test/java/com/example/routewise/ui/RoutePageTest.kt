package com.example.routewise.ui

import com.example.routewise.routing.LocationJourney
import com.example.routewise.routing.LocationJourneyPlan
import com.example.routewise.routing.MetroPath
import com.example.routewise.routing.StationPair
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class RoutePageTest {
    @Test fun savedValuesRemainCompatible() {
        val persistedPages = mapOf(
            "edit" to RoutePage.EDIT,
            "compare" to RoutePage.COMPARE,
            "steps" to RoutePage.STEPS,
            "map" to RoutePage.MAP,
        )
        assertEquals(RoutePage.entries.size, persistedPages.size)
        persistedPages.forEach { (saved, page) ->
            assertEquals(page, RoutePage.fromSavedValue(saved))
            assertEquals(saved, page.savedValue)
        }
    }

    @Test fun unknownSavedValueFallsBackToEdit() {
        listOf("", "unknown", "MAP").forEach { saved ->
            assertEquals(RoutePage.EDIT, RoutePage.fromSavedValue(saved))
        }
    }

    @Test fun routePageResolutionMakesInvalidCombinationsExplicit() {
        assertEquals(RoutePage.EDIT, RoutePage.STEPS.resolve(hasResult = false, hasSelection = true))
        assertEquals(RoutePage.EDIT, RoutePage.MAP.resolve(hasResult = false, hasSelection = false))
        assertEquals(RoutePage.EDIT, RoutePage.EDIT.resolve(hasResult = true, hasSelection = true))
        assertEquals(RoutePage.COMPARE, RoutePage.STEPS.resolve(hasResult = true, hasSelection = false))
        assertEquals(RoutePage.COMPARE, RoutePage.MAP.resolve(hasResult = true, hasSelection = false))
        assertEquals(RoutePage.COMPARE, RoutePage.COMPARE.resolve(hasResult = true, hasSelection = true))
        assertEquals(RoutePage.STEPS, RoutePage.STEPS.resolve(hasResult = true, hasSelection = true))
        assertEquals(RoutePage.MAP, RoutePage.MAP.resolve(hasResult = true, hasSelection = true))
    }

    @Test fun missingDetailsSelectionFallsBackToComparison() {
        val plan = plan()
        assertSame(RoutePageContent.Planner, RoutePage.STEPS.content(plan = null, selected = null))
        assertTrue(RoutePage.MAP.content(plan, selected = null) is RoutePageContent.Compare)
        assertTrue(RoutePage.STEPS.content(plan, selected = null) is RoutePageContent.Compare)
    }

    @Test fun selectedRouteRemainsAvailableOutsideTheVisibleList() {
        val journey = LocationJourney(StationPair("origin", "destination"), MetroPath(emptyList()), null, null)
        val plan = plan(allJourneys = listOf(journey))
        assertSame(journey, selectedPlannerJourney(plan, journey.metro, ordered = emptyList()))
    }

    @Test fun topLevelNavigationUsesOneScreenAndKeepsLegacySavedStateReadable() {
        assertEquals(SecondaryScreen.PLANNER, secondaryScreenFromSavedState(false, false))
        assertEquals(SecondaryScreen.STATIONS, secondaryScreenFromSavedState(true, false))
        assertEquals(SecondaryScreen.SAVED_JOURNEYS, secondaryScreenFromSavedState(false, true))
        assertEquals(SecondaryScreen.STATIONS, secondaryScreenFromSavedState(true, true))

        assertEquals(false to false, secondaryScreenSavedFlags(SecondaryScreen.PLANNER))
        assertEquals(true to false, secondaryScreenSavedFlags(SecondaryScreen.STATIONS))
        assertEquals(false to true, secondaryScreenSavedFlags(SecondaryScreen.SAVED_JOURNEYS))
    }

    private fun plan(allJourneys: List<LocationJourney> = emptyList()) = LocationJourneyPlan(
        journeys = emptyList(),
        hasTruncatedMetroSearch = false,
        hasIncompleteWalking = false,
        originCandidates = 1,
        destinationCandidates = 1,
        connectedOrigins = 1,
        connectedDestinations = 1,
        hasReducedShortlist = false,
        allJourneys = allJourneys,
    )
}
