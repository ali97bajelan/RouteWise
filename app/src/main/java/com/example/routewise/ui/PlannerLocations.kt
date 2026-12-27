package com.example.routewise.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.example.routewise.R
import com.example.routewise.data.TehranMetroStation

@Composable
internal fun MapPointSummary(point: String?, selectedStationName: String?, endpointLabel: String) {
    if (point == null) return
    val stationName = selectedStationName
    if (stationName != null) {
        Text(
            stringResource(R.string.station_point_summary, endpointLabel, stationName),
            modifier = Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    val coordinate = decodeMapCoordinate(point) ?: return
    Text(
        stringResource(R.string.map_point_summary, endpointLabel, formatMapCoordinate(coordinate)),
        modifier = Modifier.fillMaxWidth(),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

internal fun MapCoordinate.encodeMapCoordinate(): String = "$latitude,$longitude"

internal fun decodeMapCoordinate(value: String): MapCoordinate? {
    val latitude = value.substringBefore(',').toDoubleOrNull() ?: return null
    val longitude = value.substringAfter(',', "").toDoubleOrNull() ?: return null
    if (!latitude.isFinite() || latitude !in -90.0..90.0) return null
    if (!longitude.isFinite() || longitude !in -180.0..180.0) return null
    return MapCoordinate(latitude, longitude)
}

internal fun stationName(station: TehranMetroStation, english: Boolean): String =
    if (english && !station.nameEn.isNullOrBlank()) station.nameEn else station.nameFa

