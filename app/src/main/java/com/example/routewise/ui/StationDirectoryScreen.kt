package com.example.routewise.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.routewise.R
import com.example.routewise.data.DirectoryStation
import com.example.routewise.data.StationDirectory
import com.example.routewise.data.parseStationDirectory
import com.example.routewise.data.searchDirectory
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun StationDirectoryScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val uri = LocalUriHandler.current
    val english = LocalConfiguration.current.locales[0].language == "en"
    var directory by remember { mutableStateOf<StationDirectory?>(null) }
    var failed by remember { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var expandedId by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        try {
            directory = withContext(Dispatchers.IO) {
                context.assets.open("metro/station-directory.json").bufferedReader(Charsets.UTF_8).use {
                    parseStationDirectory(it.readText())
                }
            }
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            failed = true
        }
    }
    val stations = remember(directory, query) { directory?.let { searchDirectory(it.stations, query) }.orEmpty() }
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(modifier = Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.directory_title), style = MaterialTheme.typography.headlineMedium)
                        Text(stringResource(R.string.directory_description), style = MaterialTheme.typography.bodyLarge)
                        Surface(shape = RoundedCornerShape(16.dp), color = Color(0xFF451A03),
                            border = BorderStroke(1.dp, Color(0xFF92400E))) {
                            Text(stringResource(R.string.directory_uncertainty), modifier = Modifier.fillMaxWidth().padding(16.dp),
                                style = MaterialTheme.typography.bodyMedium, color = Color(0xFFFDE68A))
                        }
                        TextButton(onClick = onBack, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.back_to_planner)) }
                    }
                }
                item {
                    OutlinedTextField(value = query, onValueChange = { query = it }, modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.directory_search)) }, singleLine = true)
                }
                if (failed) item { Text(stringResource(R.string.directory_error), color = MaterialTheme.colorScheme.error) }
                else if (directory == null) item { Text(stringResource(R.string.directory_loading)) }
                else {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(stringResource(R.string.directory_count, stations.size), style = MaterialTheme.typography.bodyMedium)
                            Text(stringResource(R.string.directory_source_date, directory!!.snapshot), style = MaterialTheme.typography.bodyMedium)
                            TextButton(onClick = { uri.openUri(directory!!.licenseUrl) }) {
                                Text(directory!!.attribution + " · ODbL")
                            }
                        }
                    }
                    if (stations.isEmpty()) item { Text(stringResource(R.string.directory_empty)) }
                    items(stations, key = { it.id }) { station ->
                        DirectoryStationCard(station, english, expandedId == station.id) {
                            expandedId = if (expandedId == station.id) null else station.id
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DirectoryStationCard(station: DirectoryStation, english: Boolean, expanded: Boolean, onToggle: () -> Unit) {
    val uri = LocalUriHandler.current
    val name = if (english && station.nameEn.isNotBlank()) station.nameEn else station.nameFa
    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(name, style = MaterialTheme.typography.titleMedium)
            if (station.aliases.isNotEmpty()) Text(stringResource(R.string.directory_aliases, station.aliases.joinToString("، ")),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick = onToggle) {
                Text(stringResource(if (expanded) R.string.directory_hide_entrances else R.string.directory_show_entrances, station.entrances.size))
            }
            if (expanded) {
                if (station.entrances.isEmpty()) Text(stringResource(R.string.directory_no_entrance), style = MaterialTheme.typography.bodyMedium)
                station.entrances.forEach { entrance ->
                    val label = if (english && entrance.nameEn.isNotBlank()) entrance.nameEn else entrance.nameFa
                    val coordinates = String.format(Locale.US, "%.7f, %.7f", entrance.latitude, entrance.longitude)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(label.ifBlank { stringResource(R.string.directory_unnamed_entrance) }, style = MaterialTheme.typography.labelLarge)
                        Text(stringResource(R.string.directory_coordinates, "\u2066$coordinates\u2069"), style = MaterialTheme.typography.bodyMedium)
                    }
                }
                TextButton(onClick = { uri.openUri("https://www.openstreetmap.org/${station.id}") }) {
                    Text(stringResource(R.string.directory_view_osm))
                }
            }
        }
    }
}
