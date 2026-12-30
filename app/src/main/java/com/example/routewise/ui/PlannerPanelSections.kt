package com.example.routewise.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.PinDrop
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Subway
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import com.example.routewise.R
import com.example.routewise.data.TehranMetroStation
import com.example.routewise.routing.Coordinate
import com.example.routewise.routing.WalkingRoute
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

@Composable
internal fun PlannerHeaderSection(
    onSettings: () -> Unit,
    onBrowseStations: () -> Unit,
    onBrowseSavedJourneys: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RouteWiseSpacing.xs),
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(MaterialTheme.shapes.small)
                .background(MaterialTheme.colorScheme.primary),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "R",
                modifier = Modifier.clearAndSetSemantics { },
                color = MaterialTheme.colorScheme.onPrimary,
                style = MaterialTheme.typography.titleMedium,
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text("RouteWise", style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(R.string.planner_brand_subtitle),
                style = RouteWiseMonoSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        PlannerHeaderAction("☼", R.string.settings_title, onSettings)
        PlannerHeaderOverflowMenu(
            onBrowseStations = onBrowseStations,
            onBrowseSavedJourneys = onBrowseSavedJourneys,
        )
    }
}

@Composable
private fun PlannerHeaderOverflowMenu(
    onBrowseStations: () -> Unit,
    onBrowseSavedJourneys: () -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(value = false) }
    Box {
        PlannerHeaderAction("⋮", R.string.planner_more_options) { expanded = true }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.metro_browse_directory)) },
                onClick = {
                    expanded = false
                    onBrowseStations()
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.saved_metro_title)) },
                onClick = {
                    expanded = false
                    onBrowseSavedJourneys()
                },
            )
        }
    }
}

@Composable
private fun PlannerHeaderAction(glyph: String, label: Int, onClick: () -> Unit) {
    val description = stringResource(label)
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(RouteWiseMinimumTouchTarget)
            .semantics { contentDescription = description },
    ) {
        Text(
            glyph,
            modifier = Modifier.clearAndSetSemantics { },
            color = MaterialTheme.colorScheme.secondary,
            style = MaterialTheme.typography.titleMedium,
        )
    }
}

@Composable
internal fun PlannerMapPreview(
    origin: Coordinate?,
    destination: Coordinate?,
    metroStations: List<TehranMetroStation>,
    metroLineSegments: List<MetroMapLineSegment>,
    accessRoute: WalkingRoute?,
    egressRoute: WalkingRoute?,
) {
    RouteWiseCard {
        Column(modifier = Modifier.fillMaxWidth()) {
            JourneyRouteMap(
                origin = origin,
                destination = destination,
                metroStations = metroStations,
                accessRoute = accessRoute,
                egressRoute = egressRoute,
                showPlanningLegend = true,
                metroLineSegments = metroLineSegments,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .padding(horizontal = RouteWiseSpacing.md, vertical = RouteWiseSpacing.sm),
                horizontalArrangement = Arrangement.spacedBy(RouteWiseSpacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .border(1.dp, MaterialTheme.colorScheme.secondary, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "✓",
                        modifier = Modifier.clearAndSetSemantics { },
                        color = MaterialTheme.colorScheme.secondary,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
                Text(
                    stringResource(R.string.planner_station_matching_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
internal fun PlannerEndpointPickerActions(
    originValue: String?,
    destinationValue: String?,
    canSwap: Boolean,
    onSwap: () -> Unit,
    onPickOriginMap: () -> Unit,
    onPickDestinationMap: () -> Unit,
    onPickOriginAddress: () -> Unit,
    onPickDestinationAddress: () -> Unit,
    onPickOriginStation: () -> Unit,
    onPickDestinationStation: () -> Unit,
    onSavedOrigin: () -> Unit,
    onSavedDestination: () -> Unit,
    promptSaveOrigin: Boolean,
    promptSaveDestination: Boolean,
    onClearOrigin: () -> Unit,
    onClearDestination: () -> Unit,
    originCoordinate: String?,
    destinationCoordinate: String?,
    originSource: String?,
    destinationSource: String?,
) {
    RouteWiseCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(RouteWiseSpacing.md),
            verticalArrangement = Arrangement.spacedBy(RouteWiseSpacing.xs),
        ) {
            PlannerEndpointField(
                title = stringResource(R.string.planner_from_station),
                value = originValue,
                accent = MaterialTheme.colorScheme.primary,
                onPickMap = onPickOriginMap,
                onPickAddress = onPickOriginAddress,
                onPickStation = onPickOriginStation,
                onSaved = onSavedOrigin,
                promptSave = promptSaveOrigin,
                onClear = onClearOrigin,
                coordinate = originCoordinate,
                source = originSource,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(RouteWiseSpacing.xs),
            ) {
                Box(Modifier.weight(1f).height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainer, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                    RouteWiseTextButton(onClick = onSwap, enabled = canSwap) {
                        Icon(Icons.Outlined.SwapVert, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(stringResource(R.string.metro_swap))
                    }
                }
                Box(Modifier.weight(1f).height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
            }
            PlannerEndpointField(
                title = stringResource(R.string.planner_to_station),
                value = destinationValue,
                accent = MaterialTheme.colorScheme.secondary,
                onPickMap = onPickDestinationMap,
                onPickAddress = onPickDestinationAddress,
                onPickStation = onPickDestinationStation,
                onSaved = onSavedDestination,
                promptSave = promptSaveDestination,
                onClear = onClearDestination,
                coordinate = destinationCoordinate,
                source = destinationSource,
            )
        }
    }
}

@Composable
private fun PlannerEndpointField(
    title: String,
    value: String?,
    accent: Color,
    onPickMap: () -> Unit,
    onPickAddress: () -> Unit,
    onPickStation: () -> Unit,
    onSaved: () -> Unit,
    promptSave: Boolean,
    onClear: () -> Unit,
    coordinate: String?,
    source: String?,
) {
    Column(verticalArrangement = Arrangement.spacedBy(RouteWiseSpacing.xs)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title, style = RouteWiseMonoSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (coordinate != null) Text(coordinate, style = RouteWiseMonoSmall, color = accent)
        }
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = RouteWiseMinimumTouchTarget).padding(start = RouteWiseSpacing.md, end = RouteWiseSpacing.xs),
                horizontalArrangement = Arrangement.spacedBy(RouteWiseSpacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(endpointSourceIcon(source), contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                Text(
                    if (value == null) stringResource(R.string.planner_choose_location)
                    else if (source == "map") stringResource(R.string.planner_map_pin)
                    else if (source == "address") stringResource(R.string.planner_address)
                    else value,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (value == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                )
                if (promptSave) {
                    Surface(shape = MaterialTheme.shapes.extraSmall, color = MaterialTheme.colorScheme.surfaceContainer, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                        RouteWiseTextButton(onClick = onSaved, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = RouteWiseSpacing.sm)) {
                            Icon(Icons.Outlined.BookmarkAdd, contentDescription = null, modifier = Modifier.size(15.dp))
                            Text(stringResource(R.string.saved_place_save_short), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                if (value != null) {
                    val clearLabel = stringResource(R.string.planner_clear_endpoint, title)
                    IconButton(onClick = onClear, modifier = Modifier.size(RouteWiseMinimumTouchTarget).semantics { contentDescription = clearLabel }) {
                        Text("×", modifier = Modifier.clearAndSetSemantics { }, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
            Row(modifier = Modifier.fillMaxWidth().padding(RouteWiseSpacing.xs), horizontalArrangement = Arrangement.spacedBy(RouteWiseSpacing.xs)) {
                PlannerEndpointAction(stringResource(R.string.planner_map), Icons.Outlined.PinDrop, source == "map", accent, onPickMap, Modifier.weight(1f))
                PlannerEndpointAction(stringResource(R.string.planner_address), Icons.Outlined.Search, source == "address", accent, onPickAddress, Modifier.weight(1f))
                PlannerEndpointAction(stringResource(R.string.planner_station), Icons.Outlined.Subway, source == "station", accent, onPickStation, Modifier.weight(1f))
                PlannerEndpointAction(stringResource(R.string.saved_places_button), Icons.Outlined.Bookmark, source == "saved", accent, onSaved, Modifier.weight(1f))
            }
        }
    }
}

private fun endpointSourceIcon(source: String?): ImageVector = when (source) {
    "address" -> Icons.Outlined.Search
    "station" -> Icons.Outlined.Subway
    "saved" -> Icons.Outlined.Bookmark
    else -> Icons.Outlined.PinDrop
}

@Composable
private fun PlannerEndpointAction(label: String, icon: ImageVector, selected: Boolean, accent: Color, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.extraSmall,
        color = if (selected) MaterialTheme.colorScheme.surfaceContainerLowest else Color.Transparent,
        border = if (selected) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant) else null,
    ) {
        Box(
            modifier = Modifier.fillMaxWidth().heightIn(min = RouteWiseMinimumTouchTarget)
                .clickable(role = Role.Button, onClick = onClick).semantics { this.selected = selected }.padding(horizontal = 2.dp),
            contentAlignment = Alignment.Center,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(14.dp), tint = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant)
                Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis, color = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
internal fun PlannerDepartureSection(
    travelTime: LocalDateTime,
    holiday: Boolean,
    onTravelTimeChange: (String) -> Unit,
    onHolidayChange: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    var expanded by rememberSaveable { mutableStateOf(value = false) }
    val toggleDescription = stringResource(
        if (expanded) R.string.planner_collapse_departure else R.string.planner_expand_departure,
    )

    RouteWiseCard {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button) { expanded = !expanded }
                    .semantics { contentDescription = toggleDescription }
                    .padding(RouteWiseSpacing.md),
                horizontalArrangement = Arrangement.spacedBy(RouteWiseSpacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(RouteWiseSpacing.xs),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(RouteWiseSpacing.xs),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(stringResource(R.string.timetable_departure), style = MaterialTheme.typography.titleSmall)
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainer,
                        ) {
                            Text(
                                stringResource(R.string.planner_optional),
                                modifier = Modifier.padding(horizontal = RouteWiseSpacing.sm, vertical = RouteWiseSpacing.xs),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Text(
                        stringResource(R.string.planner_departure_summary),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    if (expanded) "⌃" else "⌄",
                    modifier = Modifier
                        .size(RouteWiseMinimumTouchTarget)
                        .clearAndSetSemantics { },
                    color = MaterialTheme.colorScheme.secondary,
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            if (expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = RouteWiseSpacing.md, end = RouteWiseSpacing.md, bottom = RouteWiseSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(RouteWiseSpacing.xs),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(RouteWiseSpacing.sm),
                    ) {
                        RouteWiseTextButton(
                            onClick = {
                                DatePickerDialog(
                                    context,
                                    { _, year, month, day ->
                                        onTravelTimeChange(
                                            travelTime.toLocalTime()
                                                .atDate(LocalDate.of(year, month + 1, day))
                                                .toString(),
                                        )
                                    },
                                    travelTime.year,
                                    travelTime.monthValue - 1,
                                    travelTime.dayOfMonth,
                                ).show()
                            },
                        ) {
                            Text(travelTime.toLocalDate().toString())
                        }
                        RouteWiseTextButton(
                            onClick = {
                                TimePickerDialog(
                                    context,
                                    { _, hour, minute ->
                                        onTravelTimeChange(
                                            travelTime.toLocalDate().atTime(hour, minute).toString(),
                                        )
                                    },
                                    travelTime.hour,
                                    travelTime.minute,
                                    true,
                                ).show()
                            },
                        ) {
                            Text(travelTime.format(DateTimeFormatter.ofPattern("HH:mm")))
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = holiday, onCheckedChange = onHolidayChange)
                        Text(stringResource(R.string.timetable_holiday), style = MaterialTheme.typography.bodyMedium)
                    }
                    Text(
                        stringResource(R.string.timetable_notice),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
internal fun PlannerSearchActions(
    canSearch: Boolean,
    onSearch: () -> Unit,
) {
    RouteWisePrimaryButton(
        onClick = onSearch,
        enabled = canSearch,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp),
    ) {
        Text(stringResource(R.string.metro_find_routes))
    }
}
