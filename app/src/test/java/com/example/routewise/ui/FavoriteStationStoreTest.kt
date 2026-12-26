package com.example.routewise.ui

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class FavoriteStationStoreTest {
    @get:Rule val temporaryFolder = TemporaryFolder()

    @Test fun favoritesPersistAndConcurrentUpdatesDoNotOverwriteOneAnother() = runBlocking {
        val file = File(temporaryFolder.root, "favorites.preferences_pb")
        val firstJob = Job()
        val firstStore = FavoriteStationStore(PreferenceDataStoreFactory.create(
            scope = CoroutineScope(Dispatchers.IO + firstJob), produceFile = { file },
        ))
        val first = async { firstStore.setFavorite("node/1", true) }
        val second = async { firstStore.setFavorite("way/2", true) }
        first.await()
        second.await()
        assertEquals(FavoriteStationState.Ready(setOf("node/1", "way/2")), firstStore.state.first())
        firstJob.cancelAndJoin()

        val secondJob = Job()
        try {
            val reopened = FavoriteStationStore(PreferenceDataStoreFactory.create(
                scope = CoroutineScope(Dispatchers.IO + secondJob), produceFile = { file },
            ))
            assertEquals(FavoriteStationState.Ready(setOf("node/1", "way/2")), reopened.state.first())
            reopened.setFavorite("node/1", false)
            assertEquals(FavoriteStationState.Ready(setOf("way/2")), reopened.state.first())
        } finally {
            secondJob.cancelAndJoin()
        }
    }
}
