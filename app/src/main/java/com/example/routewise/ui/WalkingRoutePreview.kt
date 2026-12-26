package com.example.routewise.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.routewise.routing.WalkingRoute
import okhttp3.OkHttpClient
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapView
import org.maplibre.android.module.http.HttpRequestImpl
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory.lineCap
import org.maplibre.android.style.layers.PropertyFactory.lineColor
import org.maplibre.android.style.layers.PropertyFactory.lineJoin
import org.maplibre.android.style.layers.PropertyFactory.lineWidth
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point

@Composable
internal fun WalkingRoutePreview(
    accessRoute: WalkingRoute?,
    egressRoute: WalkingRoute?,
    accessLabel: String,
    egressLabel: String,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val accessColor = MaterialTheme.colorScheme.primary.toArgb()
    val egressColor = MaterialTheme.colorScheme.secondary.toArgb()
    val mapView = remember(accessRoute, egressRoute) {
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

    Surface(
        modifier = modifier.fillMaxWidth().height(220.dp).clip(RoundedCornerShape(16.dp)),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Box(Modifier.fillMaxSize()) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = {
                    mapView.apply {
                        getMapAsync { map ->
                            map.setStyle("https://tiles.openfreemap.org/styles/dark") { style ->
                                fun addRoute(id: String, route: WalkingRoute?, color: Int) {
                                    if (route == null) return
                                    val points = route.geometry.map {
                                        Point.fromLngLat(it.longitude, it.latitude)
                                    }
                                    val sourceId = "$id-source"
                                    style.addSource(GeoJsonSource(sourceId, LineString.fromLngLats(points)))
                                    style.addLayer(
                                        LineLayer("$id-line", sourceId).withProperties(
                                            lineColor(String.format("#%06X", 0xFFFFFF and color)),
                                            lineWidth(5f),
                                            lineCap(Property.LINE_CAP_ROUND),
                                            lineJoin(Property.LINE_JOIN_ROUND),
                                        ),
                                    )
                                }

                                addRoute("access", accessRoute, accessColor)
                                addRoute("egress", egressRoute, egressColor)
                                val coordinates = listOfNotNull(accessRoute, egressRoute)
                                    .flatMap { it.geometry }
                                if (coordinates.isNotEmpty()) {
                                    val bounds = LatLngBounds.Builder().apply {
                                        coordinates.forEach { include(LatLng(it.latitude, it.longitude)) }
                                    }.build()
                                    map.moveCamera(CameraUpdateFactory.newLatLngBounds(bounds, 48))
                                }
                            }
                        }
                    }
                },
            )
            Column(
                modifier = Modifier.align(androidx.compose.ui.Alignment.TopStart).padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (accessRoute != null) WalkingRouteLegend(accessLabel, Color(accessColor))
                if (egressRoute != null) WalkingRouteLegend(egressLabel, Color(egressColor))
            }
        }
    }
}

@Composable
private fun WalkingRouteLegend(label: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        ) {
            Box(Modifier.size(8.dp).background(color, CircleShape))
            Text(label, style = MaterialTheme.typography.labelSmall)
        }
    }
}
