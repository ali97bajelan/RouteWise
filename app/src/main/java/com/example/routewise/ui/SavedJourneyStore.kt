package com.example.routewise.ui

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.routeWiseDataStore by preferencesDataStore(name = "saved_sample_journeys")

/** Stores only IDs for bundled fictional demo itineraries; no location history is retained. */
class SavedJourneyStore(context: Context) {
    private val dataStore = context.routeWiseDataStore
    private val savedIdsKey = stringSetPreferencesKey("saved_sample_journey_ids")

    val savedIds: Flow<Set<String>> = dataStore.data.map { preferences ->
        preferences[savedIdsKey].orEmpty()
    }

    suspend fun toggle(journeyId: String) {
        require(journeyId.isNotBlank())
        dataStore.edit { preferences ->
            val updated = preferences[savedIdsKey].orEmpty().toMutableSet()
            if (!updated.add(journeyId)) updated.remove(journeyId)
            preferences[savedIdsKey] = updated
        }
    }
}
