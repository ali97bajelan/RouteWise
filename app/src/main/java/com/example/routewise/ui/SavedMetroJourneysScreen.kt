package com.example.routewise.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.routewise.R
import java.io.IOException
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@Composable
internal fun SavedMetroJourneysScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val english = LocalConfiguration.current.locales[0].language == "en"
    val store = remember(context) { SavedMetroJourneyStore(context) }
    var reloadVersion by remember { mutableIntStateOf(0) }
    val state by key(reloadVersion) { store.state.collectAsState(initial = SavedMetroJourneyState.Loading) }
    val scope = rememberCoroutineScope()
    var removing by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(modifier = Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.saved_metro_title), style = MaterialTheme.typography.headlineMedium)
                        Text(stringResource(R.string.saved_metro_description), style = MaterialTheme.typography.bodyMedium)
                        TextButton(onClick = onBack, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(stringResource(R.string.back_to_planner))
                        }
                        if (failed) Text(stringResource(R.string.saved_metro_error), color = MaterialTheme.colorScheme.error)
                    }
                }
                when (val current = state) {
                    SavedMetroJourneyState.Loading -> item { Text(stringResource(R.string.saved_metro_loading)) }
                    SavedMetroJourneyState.Unavailable -> item {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(stringResource(R.string.saved_metro_error), color = MaterialTheme.colorScheme.error)
                            TextButton(onClick = { failed = false; reloadVersion++ }, enabled = !removing,
                                modifier = Modifier.heightIn(min = 48.dp)) {
                                Text(stringResource(R.string.saved_metro_retry))
                            }
                            TextButton(onClick = { confirmClear = true }, enabled = !removing,
                                modifier = Modifier.heightIn(min = 48.dp)) {
                                Text(stringResource(R.string.saved_metro_clear))
                            }
                        }
                    }
                    is SavedMetroJourneyState.Ready -> {
                        if (current.journeys.isEmpty()) item { Text(stringResource(R.string.saved_metro_empty)) }
                        items(current.journeys.reversed(), key = { it.id }) { journey ->
                            SavedMetroJourneyCard(journey, english, !removing) {
                                removing = true
                                failed = false
                                scope.launch {
                                    try { store.remove(journey.id) } catch (_: IOException) { failed = true }
                                    finally { removing = false }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(stringResource(R.string.saved_metro_clear_title)) },
            text = { Text(stringResource(R.string.saved_metro_clear_confirmation)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    removing = true
                    failed = false
                    scope.launch {
                        try {
                            store.clear()
                            reloadVersion++
                        } catch (_: IOException) {
                            failed = true
                        } finally {
                            removing = false
                        }
                    }
                }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.saved_metro_clear)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.map_picker_cancel))
                }
            },
        )
    }
}

private fun SavedStationName.display(english: Boolean): String = if (english && !en.isNullOrBlank()) en else fa

@Composable
private fun SavedMetroJourneyCard(journey: SavedMetroJourney, english: Boolean, enabled: Boolean, onRemove: () -> Unit) {
    val date = remember(journey.savedAtMillis) {
        Instant.ofEpochMilli(journey.savedAtMillis).atZone(ZoneId.of("Asia/Tehran"))
            .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
    }
    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.route_stations, journey.origin.display(english), journey.destination.display(english)),
                style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.saved_metro_date, date), style = MaterialTheme.typography.bodySmall)
            Text(stringResource(R.string.metro_route_counts, journey.stopCount, journey.transferCount), style = MaterialTheme.typography.bodyMedium)
            Text(journey.walkingSeconds?.let { stringResource(R.string.metro_walking_time, ceil(it / 60).toInt()) }
                ?: stringResource(R.string.metro_walking_time_unknown), style = MaterialTheme.typography.bodyMedium)
            journey.walkingMeters?.let {
                Text(stringResource(R.string.saved_metro_walking_distance, it.roundToInt()), style = MaterialTheme.typography.bodyMedium)
            }
            journey.walkingLegs?.let { legs ->
                SavedWalkingLegSummary(stringResource(R.string.walking_access_title, journey.origin.display(english)), legs.access)
            }
            journey.steps.forEach { step ->
                if (step.kind == "ride") {
                    Text(stringResource(R.string.metro_ride_step, step.line), style = MaterialTheme.typography.labelLarge)
                    Text(step.stations.joinToString("  →  ") { it.display(english) }, style = MaterialTheme.typography.bodySmall)
                } else {
                    val from = step.stations.first().display(english)
                    val to = step.stations.last().display(english)
                    Text(if (step.stations.first().id == step.stations.last().id) {
                        stringResource(R.string.metro_transfer_step, from, step.line, step.nextLine.orEmpty())
                    } else stringResource(R.string.metro_transfer_between_stations, step.line, from, step.nextLine.orEmpty(), to),
                        style = MaterialTheme.typography.bodyMedium)
                }
            }
            journey.walkingLegs?.let { legs ->
                SavedWalkingLegSummary(stringResource(R.string.walking_egress_title, journey.destination.display(english)), legs.egress)
            }
            val removeDescription = stringResource(R.string.saved_metro_remove_description,
                journey.origin.display(english), journey.destination.display(english))
            TextButton(onClick = onRemove, enabled = enabled,
                modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = removeDescription }) {
                Text(stringResource(R.string.saved_metro_remove))
            }
        }
    }
}

@Composable
private fun SavedWalkingLegSummary(label: String, leg: SavedWalkingLeg?) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Text(
            leg?.let { stringResource(R.string.walking_route_measure, ceil(it.seconds / 60).toInt(), it.meters.roundToInt()) }
                ?: stringResource(R.string.saved_metro_walking_leg_unknown),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
