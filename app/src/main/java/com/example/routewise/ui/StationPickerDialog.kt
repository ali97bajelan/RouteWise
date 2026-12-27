package com.example.routewise.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.text.input.ImeAction
import com.example.routewise.R
import com.example.routewise.data.TehranMetroSnapshot
import com.example.routewise.data.TehranMetroStation

@Composable
internal fun StationPickerDialog(
    title: String,
    snapshot: TehranMetroSnapshot,
    directoryStationIds: Map<String, String>,
    english: Boolean,
    onDismiss: () -> Unit,
    onSelect: (TehranMetroStation) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var favoritesOnly by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val favoriteStore = remember(context) { FavoriteStationStore(context) }
    val favoriteState by favoriteStore.state.collectAsState(initial = FavoriteStationState.Loading)
    val favoriteIds = (favoriteState as? FavoriteStationState.Ready)?.ids.orEmpty()
    val stations = remember(snapshot, query, english, favoritesOnly, favoriteIds, directoryStationIds) {
        val matching = if (query.isBlank()) {
            snapshot.graph.states.asSequence()
                .map { (stationId, _) -> stationId }
                .distinct()
                .mapNotNull(snapshot.stations::get)
                .sortedBy { displayStationName(it, english) }
                .toList()
        } else {
            snapshot.searchStations(query)
        }
        matching.filter { !favoritesOnly || directoryStationIds[it.id]?.let { id -> id in favoriteIds } == true }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.86f),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(title, style = MaterialTheme.typography.titleLarge)
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.heightIn(min = RouteWiseMinimumTouchTarget),
                    ) {
                        Text(stringResource(R.string.map_picker_cancel))
                    }
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text(stringResource(R.string.station_picker_search_hint)) },
                    shape = MaterialTheme.shapes.small,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                )
                RouteWiseFilterChip(
                    selected = favoritesOnly,
                    onClick = { favoritesOnly = !favoritesOnly },
                    enabled = favoriteState is FavoriteStationState.Ready || favoritesOnly,
                    label = { Text(stringResource(R.string.directory_favorites_only)) },
                    modifier = Modifier.heightIn(min = RouteWiseMinimumTouchTarget),
                )
                if (favoriteState is FavoriteStationState.Unavailable) {
                    Text(stringResource(R.string.station_picker_favorites_error), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error)
                } else if (favoritesOnly && favoriteState is FavoriteStationState.Ready) {
                    Text(stringResource(R.string.station_picker_favorites_note), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (stations.isEmpty()) {
                    Text(
                        stringResource(if (favoritesOnly && favoriteState is FavoriteStationState.Loading) {
                            R.string.directory_loading
                        } else R.string.station_picker_no_results),
                        modifier = Modifier.weight(1f).padding(top = 8.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(stations, key = TehranMetroStation::id) { station ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = RouteWiseMinimumTouchTarget)
                                    .clickable(role = Role.Button) { onSelect(station) },
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        displayStationName(station, english),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    val secondaryName = if (english) station.nameFa else station.nameEn
                                    if (!secondaryName.isNullOrBlank()) {
                                        Text(
                                            secondaryName,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun displayStationName(station: TehranMetroStation, english: Boolean): String =
    if (english && !station.nameEn.isNullOrBlank()) station.nameEn else station.nameFa
