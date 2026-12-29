package com.example.routewise.ui

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SavedPlacesStoreTest {
    @get:Rule val folder = TemporaryFolder()

    @Test fun placesPersistAndCanBeRemoved() = runBlocking {
        val file = File(folder.root, "places.preferences_pb")
        val firstJob = Job()
        val store = SavedPlacesStore(PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + firstJob), produceFile = { file }))
        store.save("Home", MapCoordinate(35.7, 51.4))
        val saved = store.places.first()!!.single()
        assertEquals("Home", saved.name)
        assertEquals(MapCoordinate(35.7, 51.4), decodeMapCoordinate(saved.coordinate))
        firstJob.cancelAndJoin()
        val secondJob = Job()
        try {
            val reopened = SavedPlacesStore(PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + secondJob), produceFile = { file }))
            assertEquals(listOf(saved), reopened.places.first())
            reopened.remove(saved.id)
            assertEquals(emptyList<SavedPlace>(), reopened.places.first())
        } finally { secondJob.cancelAndJoin() }
    }
}
