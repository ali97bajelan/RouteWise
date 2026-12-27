package com.example.routewise.ui

import org.junit.Assert.assertEquals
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
}
