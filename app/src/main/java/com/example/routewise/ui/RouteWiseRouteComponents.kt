package com.example.routewise.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextAlign
import androidx.core.graphics.toColorInt
import com.example.routewise.R
import com.example.routewise.data.ScheduledTrip
import com.example.routewise.data.TehranMetroLine
import com.example.routewise.routing.WalkingRoute
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

@Composable
internal fun WalkingLegChip(route: WalkingRoute, accentColor: Color) {
    Surface(
        shape = MaterialTheme.shapes.extraSmall,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.55f)),
    ) {
        Text(
            stringResource(R.string.walking_leg_chip, walkingDistanceLabel(route.leg.distanceMeters)),
            modifier = Modifier.padding(horizontal = RouteWiseSpacing.sm, vertical = 6.dp),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
internal fun RouteLineChip(line: TehranMetroLine) {
    val lineColor = metroLineColor(line)
    Surface(
        shape = CircleShape,
        color = lineColor.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, lineColor.copy(alpha = 0.55f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = RouteWiseSpacing.sm, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(7.dp).background(lineColor, CircleShape))
            Text(
                stringResource(R.string.metro_line_chip, line.code),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
internal fun TransferLegChip(station: String) {
    Surface(
        shape = MaterialTheme.shapes.extraSmall,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Text(
            stringResource(R.string.metro_transfer_chip, station),
            modifier = Modifier.padding(horizontal = RouteWiseSpacing.sm, vertical = 6.dp),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
internal fun walkingDistanceLabel(distanceMeters: Double): String =
    if (distanceMeters >= 1_000.0) {
        stringResource(R.string.walking_distance_km, distanceMeters / 1_000.0)
    } else {
        stringResource(R.string.walking_distance_m, distanceMeters.roundToInt())
    }

@Composable
internal fun metroLineColor(line: TehranMetroLine): Color {
    val fallback = MaterialTheme.colorScheme.primary
    return remember(line.colorHex, fallback) {
        line.colorHex?.let { value -> runCatching { Color(value.toColorInt()) }.getOrNull() } ?: fallback
    }
}

@Composable
internal fun RouteTimetableSummary(scheduled: ScheduledTrip?, firstTrip: ScheduledTrip?, transfers: Int, entryMinutes: Long, exitMinutes: Long, alignStart: Boolean = false) {
    val textModifier = if (alignStart) Modifier.fillMaxWidth() else Modifier
    val textAlignment = if (alignStart) TextAlign.Start else TextAlign.Unspecified
    val format = remember { DateTimeFormatter.ofPattern("HH:mm") }
    if (scheduled != null) {
        Text(
            stringResource(R.string.timetable_train_times, scheduled.boardAt.format(format), scheduled.alightAt.format(format)),
            modifier = textModifier, textAlign = textAlignment,
            style = MaterialTheme.typography.bodyMedium,
        )
        if (transfers > 0) {
            Text(stringResource(R.string.timetable_transfer_estimate), modifier = textModifier, textAlign = textAlignment, style = MaterialTheme.typography.bodySmall)
        }
    } else {
        firstTrip?.let { trip ->
            Text(
                stringResource(R.string.timetable_first_train_times, trip.boardAt.format(format), trip.alightAt.format(format)),
                modifier = textModifier, textAlign = textAlignment,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
    if (scheduled != null || firstTrip != null) {
        Text(stringResource(R.string.timetable_station_access_estimate, entryMinutes, exitMinutes), modifier = textModifier, textAlign = textAlignment, style = MaterialTheme.typography.bodySmall)
    }
}
