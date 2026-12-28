package com.example.routewise.ui

import android.location.Geocoder
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.example.routewise.R
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.time.Duration.Companion.milliseconds

internal data class AddressResult(val label: String, val coordinate: MapCoordinate)

internal fun validAddressResult(label: String, latitude: Double, longitude: Double): AddressResult? {
    if (label.isBlank() || !latitude.isFinite() || !longitude.isFinite() || latitude !in -90.0..90.0 || longitude !in -180.0..180.0) return null
    return AddressResult(label, MapCoordinate(latitude, longitude))
}

@Composable
internal fun AddressSearchDialog(
    title: String,
    initialCoordinate: MapCoordinate,
    onDismiss: () -> Unit,
    onConfirm: (MapCoordinate) -> Unit,
) {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val focusManager = LocalFocusManager.current
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<AddressResult>>(emptyList()) }
    var selected by remember { mutableStateOf<AddressResult?>(null) }
    var status by remember { mutableStateOf<Int?>(null) }
    var searching by remember { mutableStateOf(false) }

    LaunchedEffect(query, locale) {
        val submitted = query.trim()
        if (submitted.length < 2) {
            results = emptyList()
            status = null
            searching = false
            return@LaunchedEffect
        }

        delay(350.milliseconds)
        searching = true
        try {
            val found = withContext(Dispatchers.IO) {
                if (!Geocoder.isPresent()) throw IOException("No geocoder")
                @Suppress("DEPRECATION")
                val addresses = Geocoder(context, locale).getFromLocationName(submitted, 3).orEmpty()
                addresses.mapNotNull { address ->
                    if (!address.hasLatitude() || !address.hasLongitude()) null
                    else validAddressResult(
                        (0..address.maxAddressLineIndex).mapNotNull { address.getAddressLine(it) }.joinToString(", "),
                        address.latitude,
                        address.longitude,
                    )
                }.distinct().take(3)
            }
            results = found
            status = if (found.isEmpty()) R.string.address_no_results else null
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            results = emptyList()
            status = R.string.address_unavailable
        }
        searching = false
    }

    MapPointPickerDialog(
        title = title,
        initialCoordinate = initialCoordinate,
        onDismiss = onDismiss,
        onConfirm = onConfirm,
        searchContent = { modifier, onCoordinateSelected ->
            AddressMapSearchPanel(
                modifier = modifier,
                query = query,
                results = results,
                selected = selected,
                searching = searching,
                status = status,
                onQueryChange = {
                    query = it.take(200)
                    selected = null
                    results = emptyList()
                    status = null
                    searching = false
                },
                onSelect = { result ->
                    selected = result
                    focusManager.clearFocus()
                    onCoordinateSelected(result.coordinate)
                },
            )
        },
    )
}

@Composable
private fun AddressMapSearchPanel(
    modifier: Modifier,
    query: String,
    results: List<AddressResult>,
    selected: AddressResult?,
    searching: Boolean,
    status: Int?,
    onQueryChange: (String) -> Unit,
    onSelect: (AddressResult) -> Unit,
) {
    RouteWiseMapOverlay(modifier = modifier) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(RouteWiseSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(RouteWiseSpacing.xs),
        ) {
            RouteWiseSearchField(
                value = query,
                onValueChange = onQueryChange,
                label = stringResource(R.string.address_query),
            )
            if (searching) RouteWiseStatusText(stringResource(R.string.address_searching))
            status?.let {
                if (it == R.string.address_unavailable) RouteWiseErrorText(stringResource(it))
                else RouteWiseStatusText(stringResource(it))
            }
            results.take(3).forEach { result ->
                RouteWiseFilterChip(
                    selected = selected == result,
                    onClick = { onSelect(result) },
                    label = {
                        Text(result.label, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
