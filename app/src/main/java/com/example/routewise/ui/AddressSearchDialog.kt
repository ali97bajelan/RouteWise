package com.example.routewise.ui

import android.location.Geocoder
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.routewise.R
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal data class AddressResult(val label: String, val coordinate: MapCoordinate)

internal fun validAddressResult(label: String, latitude: Double, longitude: Double): AddressResult? {
    if (label.isBlank() || !latitude.isFinite() || !longitude.isFinite() || latitude !in -90.0..90.0 || longitude !in -180.0..180.0) return null
    return AddressResult(label, MapCoordinate(latitude, longitude))
}

@Composable
internal fun AddressSearchDialog(
    title: String,
    onDismiss: () -> Unit,
    onMap: () -> Unit,
    onConfirm: (MapCoordinate) -> Unit,
) {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<AddressResult>>(emptyList()) }
    var selected by remember { mutableStateOf<AddressResult?>(null) }
    var status by remember { mutableStateOf<Int?>(null) }
    var searching by remember { mutableStateOf(false) }
    var job by remember { mutableStateOf<Job?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.address_disclosure))
                OutlinedTextField(
                    value = query,
                    onValueChange = {
                        query = it.take(200)
                        job?.cancel()
                        searching = false
                        selected = null
                        results = emptyList()
                        status = null
                    },
                    label = { Text(stringResource(R.string.address_query)) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = MaterialTheme.shapes.small,
                )
                TextButton(
                    enabled = query.isNotBlank() && !searching,
                    modifier = Modifier.heightIn(min = RouteWiseMinimumTouchTarget),
                    onClick = {
                        val submitted = query.trim()
                        selected = null
                        results = emptyList()
                        status = null
                        searching = true
                        job = scope.launch {
                            try {
                                val found = withContext(Dispatchers.IO) {
                                    if (!Geocoder.isPresent()) throw IOException("No geocoder")
                                    @Suppress("DEPRECATION")
                                    val addresses = Geocoder(context, locale).getFromLocationName(submitted, 5).orEmpty()
                                    addresses.mapNotNull { address ->
                                        if (!address.hasLatitude() || !address.hasLongitude()) null
                                        else validAddressResult(
                                            (0..address.maxAddressLineIndex).mapNotNull { address.getAddressLine(it) }.joinToString(", "),
                                            address.latitude, address.longitude,
                                        )
                                    }.distinct()
                                }
                                results = found
                                if (found.isEmpty()) status = R.string.address_no_results
                                searching = false
                            } catch (error: CancellationException) {
                                throw error
                            } catch (_: Exception) {
                                status = R.string.address_unavailable
                                searching = false
                            }
                        }
                    },
                ) { Text(stringResource(R.string.address_search)) }
                if (searching) Text(stringResource(R.string.address_searching))
                status?.let { Text(stringResource(it)) }
                results.forEach { result ->
                    RouteWiseFilterChip(
                        selected = selected == result,
                        onClick = { selected = result },
                        label = { Text(result.label) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = RouteWiseMinimumTouchTarget),
                    )
                }
                TextButton(onClick = onMap, modifier = Modifier.heightIn(min = RouteWiseMinimumTouchTarget)) {
                    Text(stringResource(R.string.address_use_map))
                }
            }
        },
        confirmButton = {
            RouteWisePrimaryButton(onClick = { selected?.let { onConfirm(it.coordinate) } }, enabled = selected != null,
                modifier = Modifier.heightIn(min = RouteWiseMinimumTouchTarget)) { Text(stringResource(R.string.address_confirm)) }
        },
        dismissButton = { TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = RouteWiseMinimumTouchTarget)) { Text(stringResource(R.string.map_picker_cancel)) } },
    )
}
