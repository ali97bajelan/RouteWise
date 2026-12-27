package com.example.routewise.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.routewise.R
import com.example.routewise.data.TehranMetroStation
import com.example.routewise.routing.Coordinate
import com.example.routewise.routing.WalkingRoute
import okhttp3.OkHttpClient
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.module.http.HttpRequestImpl
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory.circleColor
import org.maplibre.android.style.layers.PropertyFactory.circleRadius
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeColor
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeWidth
import org.maplibre.android.style.layers.PropertyFactory.lineCap
import org.maplibre.android.style.layers.PropertyFactory.lineColor
import org.maplibre.android.style.layers.PropertyFactory.lineJoin
import org.maplibre.android.style.layers.PropertyFactory.lineWidth
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point
import java.util.Locale

@Composable
internal fun JourneyRouteMap(
    origin: Coordinate?,
    destination: Coordinate?,
    metroStations: List<TehranMetroStation>,
    accessRoute: WalkingRoute?,
    egressRoute: WalkingRoute?,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val accessColor = MaterialTheme.colorScheme.primary.toArgb()
    val egressColor = MaterialTheme.colorScheme.secondary.toArgb()
    val metroColor = MaterialTheme.colorScheme.tertiary.toArgb()
    var mapState by remember { mutableStateOf<MapLibreMap?>(null) }
    var styleState by remember { mutableStateOf<Style?>(null) }
    val mapView = remember {
        MapLibre.getInstance(context.applicationContext)
        HttpRequestImpl.setOkHttpClient(
            OkHttpClient.Builder()
                .addInterceptor { chain ->
                    chain.proceed(
                        chain.request().newBuilder()
                            .header("User-Agent", "RouteWise/1.0 (Android)")
                            .build(),
                    )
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

    Box(modifier = modifier.clip(RoundedCornerShape(20.dp))) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = {
                mapView.apply {
                    getMapAsync { map ->
                        map.setStyle("https://tiles.openfreemap.org/styles/liberty") { style ->
                            val empty = FeatureCollection.fromFeatures(emptyArray<Feature>())
                            style.addSource(GeoJsonSource("metro-route-source", empty))
                            style.addSource(GeoJsonSource("access-route-source", empty))
                            style.addSource(GeoJsonSource("egress-route-source", empty))
                            style.addSource(GeoJsonSource("metro-stations-source", empty))
                            style.addSource(GeoJsonSource("origin-marker-source", empty))
                            style.addSource(GeoJsonSource("destination-marker-source", empty))

                            style.addLayer(
                                LineLayer("metro-route-line", "metro-route-source").withProperties(
                                    lineColor(metroColor.toHexColor()),
                                    lineWidth(4f),
                                    lineCap(Property.LINE_CAP_ROUND),
                                    lineJoin(Property.LINE_JOIN_ROUND),
                                ),
                            )
                            style.addLayer(
                                LineLayer("access-route-line", "access-route-source").withProperties(
                                    lineColor(accessColor.toHexColor()),
                                    lineWidth(5f),
                                    lineCap(Property.LINE_CAP_ROUND),
                                    lineJoin(Property.LINE_JOIN_ROUND),
                                ),
                            )
                            style.addLayer(
                                LineLayer("egress-route-line", "egress-route-source").withProperties(
                                    lineColor(egressColor.toHexColor()),
                                    lineWidth(5f),
                                    lineCap(Property.LINE_CAP_ROUND),
                                    lineJoin(Property.LINE_JOIN_ROUND),
                                ),
                            )
                            style.addLayer(
                                CircleLayer("metro-stations-layer", "metro-stations-source").withProperties(
                                    circleColor(metroColor.toHexColor()),
                                    circleRadius(4f),
                                    circleStrokeColor("#0C0F14"),
                                    circleStrokeWidth(1.5f),
                                ),
                            )
                            style.addLayer(
                                CircleLayer("origin-marker-layer", "origin-marker-source").withProperties(
                                    circleColor(accessColor.toHexColor()),
                                    circleRadius(8f),
                                    circleStrokeColor("#F8FAFC"),
                                    circleStrokeWidth(3f),
                                ),
                            )
                            style.addLayer(
                                CircleLayer("destination-marker-layer", "destination-marker-source").withProperties(
                                    circleColor(egressColor.toHexColor()),
                                    circleRadius(8f),
                                    circleStrokeColor("#F8FAFC"),
                                    circleStrokeWidth(3f),
                                ),
                            )
                            mapState = map
                            styleState = style
                        }
                    }
                }
            },
        )

        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (origin != null && accessRoute == null) {
                MapLegend(stringResource(R.string.map_route_origin), Color(accessColor))
            }
            if (destination != null && egressRoute == null) {
                MapLegend(stringResource(R.string.map_route_destination), Color(egressColor))
            }
            if (accessRoute != null) MapLegend(stringResource(R.string.map_access_legend), Color(accessColor))
            if (egressRoute != null) MapLegend(stringResource(R.string.map_egress_legend), Color(egressColor))
            if (metroStations.isNotEmpty()) MapLegend(stringResource(R.string.map_metro_schematic), Color(metroColor))
        }

        Surface(
            modifier = Modifier.align(androidx.compose.ui.Alignment.BottomEnd).padding(8.dp),
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Text(
                stringResource(R.string.map_route_attribution),
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }

    LaunchedEffect(styleState, mapState, origin, destination, metroStations, accessRoute, egressRoute) {
        val style = styleState ?: return@LaunchedEffect
        val map = mapState ?: return@LaunchedEffect
        style.source("metro-route-source").setGeoJson(
            lineGeometry(metroStations.map { Coordinate(it.latitude, it.longitude) }),
        )
        style.source("access-route-source").setGeoJson(lineGeometry(accessRoute?.geometry.orEmpty()))
        style.source("egress-route-source").setGeoJson(lineGeometry(egressRoute?.geometry.orEmpty()))
        style.source("metro-stations-source").setGeoJson(
            featureCollection(metroStations.map { Point.fromLngLat(it.longitude, it.latitude) }),
        )
        style.source("origin-marker-source").setGeoJson(pointGeometry(origin))
        style.source("destination-marker-source").setGeoJson(pointGeometry(destination))

        val boundsCoordinates = buildList {
            origin?.let(::add)
            destination?.let(::add)
            metroStations.forEach { add(Coordinate(it.latitude, it.longitude)) }
            accessRoute?.geometry?.let(::addAll)
            egressRoute?.geometry?.let(::addAll)
        }
        when {
            boundsCoordinates.size >= 2 -> {
                val bounds = LatLngBounds.Builder().apply {
                    boundsCoordinates.forEach { include(LatLng(it.latitude, it.longitude)) }
                }.build()
                map.moveCamera(CameraUpdateFactory.newLatLngBounds(bounds, 56))
            }
            boundsCoordinates.size == 1 -> {
                val point = boundsCoordinates.single()
                map.cameraPosition = CameraPosition.Builder()
                    .target(LatLng(point.latitude, point.longitude))
                    .zoom(14.0)
                    .build()
            }
            else -> {
                map.cameraPosition = CameraPosition.Builder()
                    .target(LatLng(35.6892, 51.3890))
                    .zoom(12.0)
                    .build()
            }
        }
    }

    Box(modifier = modifier.clip(RoundedCornerShape(20.dp))) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (origin != null && accessRoute == null) {
                MapLegend(stringResource(R.string.map_route_origin), Color(accessColor))
            }
            if (destination != null && egressRoute == null) {
                MapLegend(stringResource(R.string.map_route_destination), Color(egressColor))
            }
            if (accessRoute != null) MapLegend(stringResource(R.string.map_access_legend), Color(accessColor))
            if (egressRoute != null) MapLegend(stringResource(R.string.map_egress_legend), Color(egressColor))
            if (metroStations.isNotEmpty()) MapLegend(stringResource(R.string.map_metro_schematic), Color(metroColor))
        }

        Surface(
            modifier = Modifier.align(androidx.compose.ui.Alignment.BottomEnd).padding(8.dp),
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Text(
                stringResource(R.string.map_route_attribution),
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}

@Composable
private fun MapLegend(label: String, color: Color) {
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

private fun lineGeometry(coordinates: List<Coordinate>): FeatureCollection {
    if (coordinates.size < 2) return FeatureCollection.fromFeatures(emptyArray<Feature>())
    val line = LineString.fromLngLats(coordinates.map { Point.fromLngLat(it.longitude, it.latitude) })
    return FeatureCollection.fromFeatures(arrayOf(Feature.fromGeometry(line)))
}

private fun featureCollection(points: List<Point>): FeatureCollection =
    FeatureCollection.fromFeatures(points.map { point -> Feature.fromGeometry(point) }.toTypedArray())

private fun pointGeometry(coordinate: Coordinate?): FeatureCollection {
    val point = coordinate ?: return FeatureCollection.fromFeatures(emptyArray<Feature>())
    return FeatureCollection.fromFeatures(
        arrayOf(Feature.fromGeometry(Point.fromLngLat(point.longitude, point.latitude))),
    )
}

private fun Style.source(id: String): GeoJsonSource =
    requireNotNull(getSourceAs<GeoJsonSource>(id)) { "Missing map source: $id" }

private fun Int.toHexColor(): String = String.format(Locale.US, "#%06X", 0xFFFFFF and this)
