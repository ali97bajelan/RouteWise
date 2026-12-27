package com.example.routewise.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.routewise.R
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import java.util.Locale
import kotlinx.coroutines.delay
import okhttp3.OkHttpClient
import org.maplibre.android.module.http.HttpRequestImpl

internal data class MapCoordinate(val latitude: Double, val longitude: Double)

internal fun formatMapCoordinate(coordinate: MapCoordinate): String =
    String.format(Locale.US, "%.5f, %.5f", coordinate.latitude, coordinate.longitude)

@Composable
internal fun MapPointPickerDialog(
    title: String,
    initialCoordinate: MapCoordinate,
    onDismiss: () -> Unit,
    onConfirm: (MapCoordinate) -> Unit,
) {
    var center by remember(initialCoordinate) { mutableStateOf(initialCoordinate) }
    var mapLoaded by remember { mutableStateOf(false) }
    var mapFailed by remember { mutableStateOf(false) }

    LaunchedEffect(mapLoaded) {
        if (!mapLoaded) {
            delay(15_000)
            if (!mapLoaded) mapFailed = true
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.92f)
                .widthIn(max = 640.dp),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(
                modifier = Modifier.fillMaxSize().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(title, style = MaterialTheme.typography.titleLarge)
                    TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.map_picker_cancel))
                    }
                }
                Text(
                    stringResource(R.string.map_picker_move_map),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainer),
                ) {
                    MapLibrePickerMap(
                        initialCoordinate = initialCoordinate,
                        onCenterChanged = { center = it },
                        onMapLoaded = { mapLoaded = true },
                    )
                    CenterMapPin(
                        modifier = Modifier.align(Alignment.Center),
                        description = stringResource(R.string.map_picker_pin_description),
                    )
                    Surface(
                        modifier = Modifier.align(Alignment.BottomStart).padding(8.dp),
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Text(
                            stringResource(R.string.map_picker_attribution),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                    if (!mapLoaded && !mapFailed) {
                        Surface(
                            modifier = Modifier.align(Alignment.TopCenter).padding(8.dp),
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                        ) {
                            Text(
                                stringResource(R.string.map_picker_loading),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                    if (mapFailed) {
                        Surface(
                            modifier = Modifier.align(Alignment.TopCenter).padding(8.dp),
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                        ) {
                            Text(
                                stringResource(R.string.map_picker_error),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                        }
                    }
                }
                Text(
                    stringResource(R.string.map_picker_coordinates, formatMapCoordinate(center)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    stringResource(R.string.map_picker_route_disclosure),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    stringResource(R.string.map_picker_online_note),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(
                    onClick = { onConfirm(center) },
                    enabled = mapLoaded,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                ) {
                    Text(stringResource(R.string.map_picker_use_point))
                }
            }
        }
    }
}

@Composable
private fun MapLibrePickerMap(
    initialCoordinate: MapCoordinate,
    onCenterChanged: (MapCoordinate) -> Unit,
    onMapLoaded: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnCenterChanged by rememberUpdatedState(onCenterChanged)
    val currentOnMapLoaded by rememberUpdatedState(onMapLoaded)
    var mapState by remember { mutableStateOf<MapLibreMap?>(null) }
    val mapView = remember {
        MapLibre.getInstance(context.applicationContext)
        HttpRequestImpl.setOkHttpClient(
            OkHttpClient.Builder()
                .addInterceptor { chain ->
                    val request = chain.request().newBuilder()
                        .header("User-Agent", "RouteWise/1.0 (Android)")
                        .build()
                    chain.proceed(request)
                }
                .build(),
        )
        MapView(context).apply { onCreate(null) }
    }

    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            val state = lifecycleOwner.lifecycle.currentState
            if (state.isAtLeast(Lifecycle.State.RESUMED)) mapView.onPause()
            if (state.isAtLeast(Lifecycle.State.STARTED)) mapView.onStop()
            mapView.onDestroy()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = {
                mapView.apply {
                    getMapAsync { map ->
                        map.setStyle("https://tiles.openfreemap.org/styles/liberty") {
                            map.cameraPosition = CameraPosition.Builder()
                                .target(LatLng(initialCoordinate.latitude, initialCoordinate.longitude))
                                .zoom(13.0)
                                .build()
                            map.addOnCameraIdleListener {
                                map.cameraPosition.target?.let { target ->
                                    currentOnCenterChanged(MapCoordinate(target.latitude, target.longitude))
                                }
                            }
                            mapState = map
                            currentOnMapLoaded()
                        }
                    }
                }
            },
        )
        MapZoomControls(mapState, Modifier.align(Alignment.TopEnd).padding(8.dp))
    }
}

@Composable
private fun CenterMapPin(modifier: Modifier = Modifier, description: String) {
    val amber = MaterialTheme.colorScheme.primary
    val white = MaterialTheme.colorScheme.onPrimary
    Canvas(
        modifier = modifier
            .size(44.dp)
            .semantics { contentDescription = description },
    ) {
        val centerX = size.width / 2
        val centerY = size.height / 2
        drawLine(amber, androidx.compose.ui.geometry.Offset(centerX, 0f), androidx.compose.ui.geometry.Offset(centerX, size.height), 3.dp.toPx(), cap = StrokeCap.Round)
        drawLine(amber, androidx.compose.ui.geometry.Offset(0f, centerY), androidx.compose.ui.geometry.Offset(size.width, centerY), 3.dp.toPx(), cap = StrokeCap.Round)
        drawCircle(white, radius = 6.dp.toPx(), center = androidx.compose.ui.geometry.Offset(centerX, centerY))
        drawCircle(amber, radius = 4.dp.toPx(), center = androidx.compose.ui.geometry.Offset(centerX, centerY))
    }
}

@Composable
internal fun MapZoomControls(mapState: MapLibreMap?, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        listOf(
            Triple("+", R.string.map_zoom_in, true),
            Triple("−", R.string.map_zoom_out, false),
        ).forEach { (symbol, label, zoomIn) ->
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surface,
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                val description = stringResource(label)
                IconButton(
                    onClick = {
                        mapState?.animateCamera(if (zoomIn) CameraUpdateFactory.zoomIn() else CameraUpdateFactory.zoomOut())
                    },
                    enabled = mapState != null,
                    modifier = Modifier.size(48.dp).semantics { contentDescription = description },
                ) {
                    Text(symbol, color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.headlineSmall)
                }
            }
        }
    }
}
