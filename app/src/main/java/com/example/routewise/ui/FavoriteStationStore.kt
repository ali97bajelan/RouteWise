package com.example.routewise.ui

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.favoriteStationDataStore by preferencesDataStore(name = "favorite_stations")

internal sealed interface FavoriteStationState {
    data object Loading : FavoriteStationState
    data object Unavailable : FavoriteStationState
    data class Ready(val ids: Set<String>) : FavoriteStationState
}

/** Stores only directory station IDs, not trip endpoints or location history. */
internal class FavoriteStationStore internal constructor(private val dataStore: DataStore<Preferences>) {
    constructor(context: Context) : this(context.applicationContext.favoriteStationDataStore)
    private val key = stringSetPreferencesKey("station_ids")

    val state: Flow<FavoriteStationState> = dataStore.data
        .map<Preferences, FavoriteStationState> { FavoriteStationState.Ready(it[key].orEmpty()) }
        .catch { error ->
            if (error is IOException) emit(FavoriteStationState.Unavailable) else throw error
        }

    suspend fun setFavorite(stationId: String, favorite: Boolean) {
        require(stationId.isNotBlank())
        dataStore.edit { preferences ->
            val updated = preferences[key].orEmpty().toMutableSet()
            if (favorite) updated.add(stationId) else updated.remove(stationId)
            preferences[key] = updated
        }
    }
}
