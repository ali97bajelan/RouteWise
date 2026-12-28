package com.example.routewise.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.routewise.R
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

@Composable
internal fun PlannerHeaderSection(
    onSettings: () -> Unit,
    onBrowseStations: () -> Unit,
    onBrowseSavedJourneys: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(RouteWiseSpacing.xs)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("ROUTEWISE", style = MaterialTheme.typography.titleLarge)
                Text(
                    stringResource(R.string.metro_planner_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            RouteWiseTextButton(onClick = onSettings) { Text(stringResource(R.string.settings_title)) }
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(RouteWiseSpacing.xs),
        ) {
            RouteWiseTextButton(onClick = onBrowseStations) { Text(stringResource(R.string.metro_browse_directory)) }
            RouteWiseTextButton(onClick = onBrowseSavedJourneys) { Text(stringResource(R.string.saved_metro_title)) }
        }
    }
}

@Composable
internal fun PlannerEndpointPickerActions(
    originMapPoint: String?,
    destinationMapPoint: String?,
    originStationId: String?,
    destinationStationId: String?,
    onPickOriginMap: () -> Unit,
    onPickDestinationMap: () -> Unit,
    onPickOriginAddress: () -> Unit,
    onPickDestinationAddress: () -> Unit,
    onPickOriginStation: () -> Unit,
    onPickDestinationStation: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(RouteWiseSpacing.xs)) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(RouteWiseSpacing.sm),
        ) {
            RouteWiseTextButton(onClick = onPickOriginMap) {
                Text(stringResource(if (originMapPoint == null) R.string.map_pick_origin else R.string.map_update_origin))
            }
            RouteWiseTextButton(onClick = onPickDestinationMap) {
                Text(stringResource(if (destinationMapPoint == null) R.string.map_pick_destination else R.string.map_update_destination))
            }
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(RouteWiseSpacing.sm),
        ) {
            RouteWiseTextButton(onClick = onPickOriginAddress) { Text(stringResource(R.string.address_pick_origin)) }
            RouteWiseTextButton(onClick = onPickDestinationAddress) { Text(stringResource(R.string.address_pick_destination)) }
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(RouteWiseSpacing.sm),
        ) {
            RouteWiseTextButton(onClick = onPickOriginStation) {
                Text(stringResource(if (originStationId == null) R.string.station_pick_origin else R.string.station_update_origin))
            }
            RouteWiseTextButton(onClick = onPickDestinationStation) {
                Text(stringResource(if (destinationStationId == null) R.string.station_pick_destination else R.string.station_update_destination))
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
    Column(verticalArrangement = Arrangement.spacedBy(RouteWiseSpacing.xs)) {
        Text(stringResource(R.string.timetable_departure), style = MaterialTheme.typography.titleMedium)
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(RouteWiseSpacing.sm),
        ) {
            RouteWiseTextButton(onClick = {
                DatePickerDialog(context, { _, year, month, day ->
                    onTravelTimeChange(travelTime.toLocalTime().atDate(LocalDate.of(year, month + 1, day)).toString())
                }, travelTime.year, travelTime.monthValue - 1, travelTime.dayOfMonth).show()
            }) {
                Text(travelTime.toLocalDate().toString())
            }
            RouteWiseTextButton(onClick = {
                TimePickerDialog(context, { _, hour, minute ->
                    onTravelTimeChange(travelTime.toLocalDate().atTime(hour, minute).toString())
                }, travelTime.hour, travelTime.minute, true).show()
            }) {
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

@Composable
internal fun PlannerSearchActions(
    canSearch: Boolean,
    canSwap: Boolean,
    onSearch: () -> Unit,
    onSwap: () -> Unit,
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(RouteWiseSpacing.sm),
        verticalArrangement = Arrangement.spacedBy(RouteWiseSpacing.xs),
    ) {
        RouteWisePrimaryButton(
            onClick = onSearch,
            enabled = canSearch,
            modifier = Modifier.weight(1f).heightIn(min = 52.dp),
        ) {
            Text(stringResource(R.string.metro_find_routes))
        }
        RouteWiseTextButton(onClick = onSwap, enabled = canSwap) {
            Text(stringResource(R.string.metro_swap))
        }
    }
}
