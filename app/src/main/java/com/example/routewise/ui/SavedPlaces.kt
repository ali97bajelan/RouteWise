package com.example.routewise.ui

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.routewise.R
import com.google.gson.Gson
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private val Context.savedPlacesDataStore by preferencesDataStore(name = "saved_places")
internal data class SavedPlace(val id: String, val name: String, val coordinate: String)
private data class SavedPlacesCollection(val version: Int, val places: List<SavedPlace>)

internal class SavedPlacesStore(private val store: DataStore<Preferences>) {
    constructor(context: Context) : this(context.applicationContext.savedPlacesDataStore)
    private val key = stringPreferencesKey("places_v1")
    private val gson = Gson()
    private fun decode(raw: String?): List<SavedPlace> {
        if (raw == null) return emptyList()
        try {
            require(raw.length <= 50000)
            val data = requireNotNull(gson.fromJson(raw, SavedPlacesCollection::class.java))
            require(data.version == 1 && data.places.size <= 50)
            require(data.places.map { it.id }.distinct().size == data.places.size)
            data.places.forEach { require(it.id.isNotBlank() && it.name.isNotBlank() && it.name.length <= 100 && decodeMapCoordinate(it.coordinate) != null) }
            return data.places
        } catch (e: RuntimeException) { throw IOException("Invalid saved places", e) }
    }
    val places = store.data.map { decode(it[key]) as List<SavedPlace>? }.catch { if (it is IOException) emit(null) else throw it }
    suspend fun save(name: String, coordinate: MapCoordinate) {
        store.edit { prefs ->
            val places = decode(prefs[key])
            if (places.size >= 50) throw IOException("Saved place limit reached")
            prefs[key] = gson.toJson(SavedPlacesCollection(1, places + SavedPlace(UUID.randomUUID().toString(), name, coordinate.encodeMapCoordinate())))
        }
    }
    suspend fun remove(id: String) { store.edit { prefs -> prefs[key] = gson.toJson(SavedPlacesCollection(1, decode(prefs[key]).filterNot { it.id == id })) } }
}

@Composable
internal fun SavedPlacesDialog(current: MapCoordinate?, currentLabel: String?, onDismiss: () -> Unit, onSelect: (MapCoordinate, String) -> Unit, onSaved: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val store = remember(context) { SavedPlacesStore(context) }
    val places by store.places.collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.saved_places_title)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(RouteWiseSpacing.sm)) {
                if (current != null) {
                    Text(stringResource(R.string.saved_place_save_heading), style = MaterialTheme.typography.titleSmall)
                    Text(stringResource(R.string.saved_place_instructions), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    RouteWiseCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(RouteWiseSpacing.md)) {
                            Text(stringResource(R.string.saved_place_selected), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(currentLabel ?: formatMapCoordinate(current), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    OutlinedTextField(value = name, onValueChange = { name = it.take(100); saved = false }, label = { Text(stringResource(R.string.saved_place_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    RouteWisePrimaryButton(modifier = Modifier.fillMaxWidth(), onClick = {
                        busy = true
                        scope.launch {
                            try { store.save(name.trim(), current); name = ""; error = false; saved = true; onSaved() }
                            catch (e: CancellationException) { throw e }
                            catch (_: IOException) { error = true }
                            finally { busy = false }
                        }
                    }, enabled = name.isNotBlank() && !busy && places != null) { Text(stringResource(R.string.saved_place_save)) }
                } else Text(stringResource(R.string.saved_place_select_first), style = MaterialTheme.typography.bodySmall)
                if (saved) RouteWiseStatusText(stringResource(R.string.saved_place_success))
                if (error || places == null) RouteWiseErrorText(stringResource(R.string.saved_places_error))
                Text(stringResource(R.string.saved_place_list_heading), style = MaterialTheme.typography.titleSmall)
                if (places != null && places!!.isEmpty()) Text(stringResource(R.string.saved_places_empty), style = MaterialTheme.typography.bodySmall)
                Column(verticalArrangement = Arrangement.spacedBy(RouteWiseSpacing.xs)) {
                    places.orEmpty().forEach { place ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            RouteWiseTextButton(onClick = { decodeMapCoordinate(place.coordinate)?.let { onSelect(it, place.name) } }, modifier = Modifier.weight(1f)) { Text(place.name) }
                            val removeDescription = stringResource(R.string.saved_place_remove_named, place.name)
                            RouteWiseTextButton(modifier = Modifier.semantics { contentDescription = removeDescription }, onClick = {
                                scope.launch {
                                    try { store.remove(place.id); error = false }
                                    catch (e: CancellationException) { throw e }
                                    catch (_: IOException) { error = true }
                                }
                            }) { Text(stringResource(R.string.saved_place_remove)) }
                        }
                    }
                }
            }
        },
        confirmButton = { RouteWiseTextButton(onClick = onDismiss) { Text(stringResource(R.string.saved_places_close)) } },
    )
}
