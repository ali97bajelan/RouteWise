package com.example.routewise.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.Modifier
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.example.routewise.R
import com.example.routewise.routing.LocationJourneyOrder

@Composable
internal fun RouteOrderSelector(
    selected: LocationJourneyOrder,
    onSelect: (LocationJourneyOrder) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(RouteWiseSpacing.xs)) {
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(RouteWiseSpacing.sm)) {
            LocationJourneyOrder.entries.forEach { order ->
                RouteWiseFilterChip(
                    selected = selected == order,
                    onClick = { onSelect(order) },
                    label = {
                        Text(stringResource(when (order) {
                            LocationJourneyOrder.ESTIMATED_EFFORT -> R.string.metro_sort_estimated
                            LocationJourneyOrder.LEAST_WALKING -> R.string.metro_sort_walking
                            LocationJourneyOrder.FEWEST_TRANSFERS -> R.string.metro_sort_transfers
                            LocationJourneyOrder.BALANCED -> R.string.metro_sort_balanced
                        }))
                    },
                )
            }
        }
    }
}
