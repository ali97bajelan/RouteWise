package com.example.routewise.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.routewise.R
import com.example.routewise.routing.MetroEdge
import com.example.routewise.routing.PlannedMetroJourney
import com.example.routewise.routing.RankingMetric
import com.example.routewise.routing.explainRanking
import com.example.routewise.routing.RankingPreset
import com.example.routewise.routing.RankingResult
import com.example.routewise.routing.TimingConfidence
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private val Amber = Color(0xFFF59E0B)
private val Cyan = Color(0xFF06B6D4)
private val WarningBackground = Color(0xFF451A03)
private val WarningText = Color(0xFFFDE68A)
private val DarkColors = darkColorScheme(
    primary = Amber, onPrimary = Color(0xFF111827), secondary = Cyan,
    background = Color(0xFF0C0F14), onBackground = Color(0xFFF8FAFC),
    surface = Color(0xFF0C0F14), onSurface = Color(0xFFF8FAFC),
    surfaceContainerLow = Color(0xFF151A22), surfaceContainer = Color(0xFF1D2430),
    onSurfaceVariant = Color(0xFF94A3B8), outline = Color(0xFF64748B), outlineVariant = Color(0xFF2A3342),
)
private val LightColors = lightColorScheme(
    primary = Color(0xFFB45309), onPrimary = Color.White, secondary = Color(0xFF0E7490),
    background = Color(0xFFF8FAFC), onBackground = Color(0xFF0C0F14),
    surface = Color(0xFFF8FAFC), onSurface = Color(0xFF0C0F14),
    surfaceContainerLow = Color(0xFFF1F5F9), surfaceContainer = Color(0xFFE2E8F0),
    onSurfaceVariant = Color(0xFF475569), outline = Color(0xFF64748B), outlineVariant = Color(0xFFCBD5E1),
)
private val Space = FontFamily(Font(R.font.space_grotesk))
private val Inter = FontFamily(Font(R.font.inter))
private val Mono = FontFamily(Font(R.font.ibm_plex_mono))
private val AppTypography = Typography(
    headlineMedium = TextStyle(fontFamily = Space, fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 30.sp),
    titleLarge = TextStyle(fontFamily = Space, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, lineHeight = 24.sp),
    titleMedium = TextStyle(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
    bodyLarge = TextStyle(fontFamily = Inter, fontSize = 15.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontFamily = Inter, fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
    labelSmall = TextStyle(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 16.sp),
)

@Composable
fun RouteWiseApp() {
    val locale = LocalConfiguration.current.locales[0]
    val direction = if (locale.language == "en") LayoutDirection.Ltr else LayoutDirection.Rtl
    CompositionLocalProvider(LocalLayoutDirection provides direction) {
        MaterialTheme(colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors, typography = AppTypography) {
            var showDemo by rememberSaveable { mutableStateOf(false) }
            if (showDemo) {
                BackHandler { showDemo = false }
                FixtureScreen(onBack = { showDemo = false })
            } else StationDirectoryScreen(onShowDemo = { showDemo = true })
        }
    }
}

@Composable
private fun FixtureScreen(onBack: () -> Unit) {
    val session = remember { FixtureNetwork.createSession() }
    val context = LocalContext.current
    val savedStore = remember(context) { SavedJourneyStore(context) }
    val savedIds by savedStore.savedIds.collectAsState(initial = emptySet())
    val fixtureJourneys = remember(session) {
        session.journeys.associate { it.identity.stableId() to it.journey }
    }
    val savedJourneys = fixtureJourneys.filterKeys { it in savedIds }.toList()
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var showResults by rememberSaveable { mutableStateOf(false) }
    var showAllResults by rememberSaveable { mutableStateOf(false) }
    var showSavedRoutes by rememberSaveable { mutableStateOf(false) }
    var selectedJourneyId by rememberSaveable { mutableStateOf<String?>(null) }
    var returnToSavedRoutes by rememberSaveable { mutableStateOf(false) }
    var presetName by rememberSaveable { mutableStateOf(RankingPreset.BALANCED.name) }
    val preset = RankingPreset.valueOf(presetName)
    val ranking = remember(session, preset) { session.rerank(preset) }
    val results = (ranking.result as? RankingResult.Available)?.candidates.orEmpty()
    val fastestAvailable = session.journeys.isNotEmpty() && session.journeys.all { it.journey.totalDurationSeconds != null }
    val explanation = remember(ranking) { explainRanking(ranking.result) }
    LaunchedEffect(showResults) {
        if (showResults) listState.scrollToItem(6)
    }

    val activeJourneyId = selectedJourneyId
    if (activeJourneyId != null) {
        fixtureJourneys[activeJourneyId]?.let { journey ->
            val rankedIndex = results.indexOfFirst { it.candidate.id == activeJourneyId } + 1
            FixtureJourneyDetailsScreen(
                index = rankedIndex.coerceAtLeast(1),
                journey = journey,
                onBack = {
                    selectedJourneyId = null
                    showSavedRoutes = returnToSavedRoutes
                },
            )
        }
        return
    }
    if (showSavedRoutes) {
        SavedJourneyListScreen(
            journeys = savedJourneys,
            onBack = { showSavedRoutes = false },
            onOpen = { id ->
                returnToSavedRoutes = true
                selectedJourneyId = id
                showSavedRoutes = false
            },
            onToggleSaved = { id -> scope.launch { savedStore.toggle(id) } },
        )
        return
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(modifier = Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxHeight().widthIn(max = 640.dp).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item { TextButton(onClick = onBack) { Text(stringResource(R.string.back_to_directory)) } }
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("ROUTEWISE", fontFamily = Space, fontWeight = FontWeight.Bold, fontSize = 18.sp, letterSpacing = 1.sp)
                        Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = CircleShape) {
                            Text(stringResource(R.string.demo_badge), modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                item {
                    TextButton(onClick = { showSavedRoutes = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.saved_sample_routes))
                    }
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                        Text(stringResource(R.string.hero_title), style = MaterialTheme.typography.headlineMedium)
                        Text(stringResource(R.string.hero_subtitle), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                item { DemoWarning() }
                item {
                    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                        Column(modifier = Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(stringResource(R.string.journey_heading), style = MaterialTheme.typography.titleLarge)
                                Text(stringResource(R.string.journey_description), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Endpoint(label = stringResource(R.string.origin_label), value = stringResource(R.string.origin_name), color = MaterialTheme.colorScheme.secondary)
                            Endpoint(label = stringResource(R.string.destination_label), value = stringResource(R.string.destination_name), color = MaterialTheme.colorScheme.primary)
                            Button(onClick = {
                                if (showResults) scope.launch { listState.scrollToItem(6) } else showResults = true
                            }, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)) {
                                Text(stringResource(R.string.show_samples), style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
                if (showResults) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 8.dp)) {
                            Text(stringResource(R.string.results_heading), style = MaterialTheme.typography.titleLarge)
                            Text(stringResource(R.string.results_caption), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    item {
                        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PresetChip(R.string.balanced, RankingPreset.BALANCED, preset) { presetName = it.name }
                            PresetChip(R.string.least_walk, RankingPreset.LEAST_WALKING, preset) { presetName = it.name }
                            PresetChip(R.string.fewest_transfers, RankingPreset.FEWEST_TRANSFERS, preset) { presetName = it.name }
                            PresetChip(R.string.fastest, RankingPreset.FASTEST, preset, enabled = fastestAvailable) { presetName = it.name }
                        }
                    }
                    explanation?.let { details ->
                        item {
                            val metricNames = RankingMetric.entries.filter { it in details.comparedMetrics }.map { metric ->
                                when (metric) {
                                    RankingMetric.TOTAL_DURATION -> stringResource(R.string.ranking_metric_total)
                                    RankingMetric.WALKING_DURATION -> stringResource(R.string.ranking_metric_walking)
                                    RankingMetric.TRANSFERS -> stringResource(R.string.ranking_metric_transfers)
                                }
                            }
                            val leaderMetricNames = RankingMetric.entries.filter { it in details.leaderBestMetrics }.map { metric ->
                                when (metric) {
                                    RankingMetric.TOTAL_DURATION -> stringResource(R.string.ranking_metric_total)
                                    RankingMetric.WALKING_DURATION -> stringResource(R.string.ranking_metric_walking)
                                    RankingMetric.TRANSFERS -> stringResource(R.string.ranking_metric_transfers)
                                }
                            }
                            val tradeoffMetricNames = RankingMetric.entries.filter { it in details.leaderTradeoffMetrics }.map { metric ->
                                when (metric) {
                                    RankingMetric.TOTAL_DURATION -> stringResource(R.string.ranking_metric_total)
                                    RankingMetric.WALKING_DURATION -> stringResource(R.string.ranking_metric_walking)
                                    RankingMetric.TRANSFERS -> stringResource(R.string.ranking_metric_transfers)
                                }
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(stringResource(if (preset == RankingPreset.BALANCED) R.string.ranking_weighted_metrics else R.string.ranking_metrics,
                                    metricNames.joinToString(stringResource(R.string.ranking_separator))),
                                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (leaderMetricNames.isNotEmpty()) {
                                    Text(stringResource(R.string.ranking_leader_best,
                                        leaderMetricNames.joinToString(stringResource(R.string.ranking_separator))),
                                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (details.leaderTradeoffMetrics.isNotEmpty()) {
                                    Text(stringResource(
                                        R.string.ranking_leader_tradeoff,
                                        tradeoffMetricNames.joinToString(stringResource(R.string.ranking_separator)),
                                    ), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(stringResource(if (details.firstScoreTied) R.string.ranking_tied else R.string.ranking_first),
                                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    if (!fastestAvailable) item { Text(stringResource(R.string.fastest_unavailable), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    if (session.hasPartialWalkingCoverage) item { Text(stringResource(R.string.partial_coverage), color = MaterialTheme.colorScheme.error) }
                    if (session.hasTruncatedMetroSearch) item { Text(stringResource(R.string.truncated_search), color = MaterialTheme.colorScheme.error) }
                    val visibleResults = if (showAllResults) results else results.take(5)
                    itemsIndexed(visibleResults, key = { _, result -> result.candidate.id }) { index, result ->
                        val journeyId = result.candidate.id
                        ranking.journeys[journeyId]?.let { journey ->
                            FixtureJourneyCard(
                                index = index + 1,
                                journey = journey,
                                recommended = index == 0,
                                saved = journeyId in savedIds,
                                onView = {
                                    returnToSavedRoutes = false
                                    selectedJourneyId = journeyId
                                },
                                onToggleSaved = { scope.launch { savedStore.toggle(journeyId) } },
                            )
                        }
                    }
                    if (results.size > 5) {
                        item {
                            TextButton(
                                onClick = { showAllResults = !showAllResults },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            ) {
                                Text(stringResource(if (showAllResults) R.string.show_fewer_routes else R.string.show_more_routes))
                            }
                        }
                    }
                }
                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }
    }
}

@Composable
private fun DemoWarning() {
    Surface(color = WarningBackground, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, Color(0xFF92400E))) {
        Row(modifier = Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
            Text("!", color = WarningText, fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.demo_warning_title), color = WarningText, style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.demo_warning_body), color = WarningText, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun Endpoint(label: String, value: String, color: Color) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(12.dp).background(color, CircleShape))
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun PresetChip(
    label: Int,
    item: RankingPreset,
    selected: RankingPreset,
    enabled: Boolean = true,
    onSelected: (RankingPreset) -> Unit,
) {
    FilterChip(
        selected = item == selected,
        onClick = { onSelected(item) },
        enabled = enabled,
        modifier = Modifier.heightIn(min = 48.dp),
        label = { Text(stringResource(label)) },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FixtureJourneyCard(
    index: Int,
    journey: PlannedMetroJourney,
    recommended: Boolean,
    saved: Boolean,
    onView: () -> Unit,
    onToggleSaved: () -> Unit,
) {
    val from = stringResource(R.string.station_name, journey.access.station.id)
    val to = stringResource(R.string.station_name, journey.egress.station.id)
    val lines = journey.metro.edges.filterIsInstance<MetroEdge.Ride>().map { it.from.patternId }.distinct()
    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.route_number, index), style = MaterialTheme.typography.titleMedium)
                val totalMinutes = journey.totalDurationSeconds?.div(60.0)?.roundToInt()
                Text(
                    if (totalMinutes == null) stringResource(R.string.unknown_total)
                    else stringResource(R.string.total_minutes, totalMinutes),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(stringResource(if (recommended) R.string.recommended_demo_route else R.string.other_demo_route),
                style = MaterialTheme.typography.labelSmall,
                color = if (recommended) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
            Text(stringResource(R.string.route_stations, from, to), style = MaterialTheme.typography.bodyLarge)
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                lines.forEach { line ->
                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainer, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                        Text(stringResource(R.string.line_badge, line), modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), fontFamily = Mono, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            FlowRow(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.walk_minutes, (journey.walkingSeconds / 60).roundToInt()), style = MaterialTheme.typography.bodyMedium)
                Text(stringResource(R.string.stop_count, journey.metro.stops), style = MaterialTheme.typography.bodyMedium)
                Text(stringResource(R.string.transfer_count, journey.metro.transfers), style = MaterialTheme.typography.bodyMedium)
            }
            Text(stringResource(R.string.unknown_wait), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            val confidenceLabel = when (journey.timing.confidence) {
                TimingConfidence.INCOMPLETE -> R.string.timing_confidence_incomplete
                TimingConfidence.UNATTRIBUTED -> R.string.timing_confidence_unattributed
                TimingConfidence.SYNTHETIC -> R.string.timing_confidence_synthetic
                TimingConfidence.ESTIMATED -> R.string.timing_confidence_estimated
                TimingConfidence.SOURCE_RECORDED -> R.string.timing_confidence_source_recorded
            }
            Text(stringResource(confidenceLabel), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(0.dp),
            ) {
                TextButton(onClick = onView, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.view_journey_steps))
                }
                TextButton(onClick = onToggleSaved, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(if (saved) R.string.remove_saved_route else R.string.save_sample_route))
                }
            }
        }
    }
}

@Composable
private fun SavedJourneyListScreen(
    journeys: List<Pair<String, PlannedMetroJourney>>,
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
    onToggleSaved: (String) -> Unit,
) {
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(modifier = Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item {
                    TextButton(onClick = onBack, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.close_details))
                    }
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.saved_routes_title), style = MaterialTheme.typography.headlineMedium)
                        Text(stringResource(R.string.saved_routes_description), style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        DemoWarning()
                    }
                }
                if (journeys.isEmpty()) {
                    item { Text(stringResource(R.string.saved_routes_empty), style = MaterialTheme.typography.bodyLarge) }
                } else {
                    itemsIndexed(journeys, key = { _, entry -> entry.first }) { index, (id, journey) ->
                        FixtureJourneyCard(
                            index = index + 1,
                            journey = journey,
                            recommended = false,
                            saved = true,
                            onView = { onOpen(id) },
                            onToggleSaved = { onToggleSaved(id) },
                        )
                    }
                }
            }
        }
    }
}

private sealed interface FixtureMetroStep {
    data class Ride(val lineId: String, val directionId: String, val stationIds: List<String>, val seconds: Int?) : FixtureMetroStep
    data class Transfer(val stationId: String, val fromLineId: String, val toLineId: String, val seconds: Int?) : FixtureMetroStep
}

@Composable
private fun FixtureJourneyDetailsScreen(index: Int, journey: PlannedMetroJourney, onBack: () -> Unit) {
    val from = stringResource(R.string.station_name, journey.access.station.id)
    val to = stringResource(R.string.station_name, journey.egress.station.id)
    val totalMinutes = journey.totalDurationSeconds?.div(60.0)?.roundToInt()
    val metroSteps = remember(journey) {
        val steps = mutableListOf<FixtureMetroStep>()
        var edgeIndex = 0
        val edges = journey.metro.edges
        while (edgeIndex < edges.size) {
            when (val edge = edges[edgeIndex]) {
                is MetroEdge.Ride -> {
                    val lineId = edge.from.patternId
                    val stationIds = mutableListOf(edge.from.stationId)
                    var totalSeconds = 0
                    var hasUnknownDuration = false
                    while (edgeIndex < edges.size) {
                        val next = edges[edgeIndex] as? MetroEdge.Ride ?: break
                        if (next.from.patternId != lineId) break
                        stationIds += next.to.stationId
                        if (next.durationSeconds == null) hasUnknownDuration = true else totalSeconds += next.durationSeconds
                        edgeIndex++
                    }
                    val directionId = when (lineId) {
                        "L1" -> "X"
                        "L2" -> "Y"
                        "L3" -> "N"
                        else -> "Z"
                    }
                    steps += FixtureMetroStep.Ride(lineId, directionId, stationIds, totalSeconds.takeUnless { hasUnknownDuration })
                }
                is MetroEdge.Transfer -> {
                    steps += FixtureMetroStep.Transfer(
                        edge.from.stationId,
                        edge.from.patternId,
                        edge.to.patternId,
                        edge.durationSeconds,
                    )
                    edgeIndex++
                }
            }
        }
        steps
    }
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(modifier = Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item {
                    TextButton(onClick = onBack, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.close_details))
                    }
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.journey_details_title, index), style = MaterialTheme.typography.headlineMedium)
                        Text(stringResource(R.string.journey_details_description), style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        DemoWarning()
                    }
                }
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(stringResource(R.string.route_stations, from, to), style = MaterialTheme.typography.titleMedium)
                            Text(
                                if (totalMinutes == null) stringResource(R.string.unknown_total)
                                else stringResource(R.string.total_minutes, totalMinutes),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Text(stringResource(R.string.timing_confidence_synthetic), style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                item {
                    JourneyStep(
                        title = stringResource(R.string.detail_access_walk, from),
                        detail = stringResource(
                            R.string.detail_walk_measure,
                            (journey.access.walking.durationSeconds / 60).roundToInt(),
                            journey.access.walking.distanceMeters.roundToInt(),
                        ),
                    )
                }
                item { Text(stringResource(R.string.detail_no_metro_geometry), style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant) }
                metroSteps.forEachIndexed { stepIndex, step ->
                    item(key = "metro-step-$stepIndex") {
                        when (step) {
                            is FixtureMetroStep.Ride -> {
                                val stopNames = mutableListOf<String>()
                                for (stationId in step.stationIds) {
                                    stopNames += stringResource(R.string.station_name, stationId)
                                }
                                JourneyStep(
                                    title = stringResource(R.string.detail_ride_line, step.lineId, step.directionId),
                                    description = stopNames.joinToString(" → "),
                                    detail = step.seconds?.let { seconds ->
                                        stringResource(R.string.detail_ride_measure, step.stationIds.size - 1, (seconds / 60.0).roundToInt())
                                    } ?: stringResource(R.string.unknown_total),
                                )
                            }
                            is FixtureMetroStep.Transfer -> {
                                val station = stringResource(R.string.station_name, step.stationId)
                                JourneyStep(
                                    title = stringResource(R.string.detail_transfer, station, step.fromLineId, step.toLineId),
                                    detail = step.seconds?.let { seconds ->
                                        stringResource(R.string.detail_transfer_measure, (seconds / 60.0).roundToInt())
                                    } ?: stringResource(R.string.unknown_wait),
                                )
                            }
                        }
                    }
                }
                item {
                    JourneyStep(
                        title = stringResource(R.string.detail_egress_walk, to),
                        detail = stringResource(
                            R.string.detail_walk_measure,
                            (journey.egress.walking.durationSeconds / 60).roundToInt(),
                            journey.egress.walking.distanceMeters.roundToInt(),
                        ),
                    )
                }
                item {
                    Text(stringResource(R.string.detail_geometry_unavailable), style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun JourneyStep(title: String, description: String? = null, detail: String) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (description != null) Text(description, style = MaterialTheme.typography.bodyMedium)
            Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun FixturePreview() { RouteWiseApp() }

@Preview(name = "Illustrative journey details", showBackground = true)
@Composable
private fun FixtureJourneyDetailsPreview() {
    val journey = remember { FixtureNetwork.createSession().journeys.first().journey }
    MaterialTheme(colorScheme = DarkColors, typography = AppTypography) {
        FixtureJourneyDetailsScreen(index = 1, journey = journey, onBack = {})
    }
}
