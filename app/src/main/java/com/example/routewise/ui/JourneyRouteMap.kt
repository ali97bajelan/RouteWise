package com.example.routewise.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.routewise.R
import com.example.routewise.data.TehranMetroStation
import com.example.routewise.routing.Coordinate
import com.example.routewise.routing.WalkingRoute
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.Style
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
    showPlanningLegend: Boolean = false,
) {
    val accessColor = MaterialTheme.colorScheme.primary.toArgb()
    val egressColor = MaterialTheme.colorScheme.secondary.toArgb()
    val metroColor = RouteWiseMetroSchematicColor.toArgb()
    val markerHaloColor = MaterialTheme.colorScheme.onSurface.toArgb()
    var mapState by remember { mutableStateOf<MapLibreMap?>(null) }
    var styleState by remember { mutableStateOf<Style?>(null) }
    val mapView = rememberRouteWiseMapView()

    Box(modifier = modifier.clip(MaterialTheme.shapes.large)) {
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
                                CircleLayer("metro-stations-halo", "metro-stations-source").withProperties(
                                    circleColor(markerHaloColor.toHexColor()),
                                    circleRadius(6.5f),
                                ),
                            )
                            style.addLayer(
                                CircleLayer("origin-marker-halo", "origin-marker-source").withProperties(
                                    circleColor(markerHaloColor.toHexColor()),
                                    circleRadius(11.5f),
                                ),
                            )
                            style.addLayer(
                                CircleLayer("destination-marker-halo", "destination-marker-source").withProperties(
                                    circleColor(markerHaloColor.toHexColor()),
                                    circleRadius(11.5f),
                                ),
                            )
                            style.addLayer(
                                CircleLayer("metro-stations-layer", "metro-stations-source").withProperties(
                                    circleColor(metroColor.toHexColor()),
                                    circleRadius(4f),
                                    circleStrokeColor(routeWiseOnAccent(Color(metroColor)).toArgb().toHexColor()),
                                    circleStrokeWidth(1.5f),
                                ),
                            )
                            style.addLayer(
                                CircleLayer("origin-marker-layer", "origin-marker-source").withProperties(
                                    circleColor(accessColor.toHexColor()),
                                    circleRadius(8f),
                                    circleStrokeColor(routeWiseOnAccent(Color(accessColor)).toArgb().toHexColor()),
                                    circleStrokeWidth(3f),
                                ),
                            )
                            style.addLayer(
                                CircleLayer("destination-marker-layer", "destination-marker-source").withProperties(
                                    circleColor(egressColor.toHexColor()),
                                    circleRadius(8f),
                                    circleStrokeColor(routeWiseOnAccent(Color(egressColor)).toArgb().toHexColor()),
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

        MapZoomControls(mapState, Modifier.align(androidx.compose.ui.Alignment.TopEnd).padding(8.dp))

        Column(
            modifier = Modifier.padding(RouteWiseSpacing.md),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (showPlanningLegend) {
                MapLegend(stringResource(R.string.map_access_legend), Color(accessColor))
                MapLegend(stringResource(R.string.map_egress_legend), Color(egressColor))
                MapLegend(stringResource(R.string.map_metro_schematic), Color(metroColor))
            } else {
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
        }

        RouteWiseMapOverlay(
            modifier = Modifier.align(androidx.compose.ui.Alignment.BottomEnd).padding(8.dp),
        ) {
            Text(
                stringResource(R.string.map_route_attribution),
                modifier = Modifier.padding(horizontal = RouteWiseSpacing.sm, vertical = RouteWiseSpacing.xs),
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }

    LaunchedEffect(styleState, accessColor, egressColor, metroColor, markerHaloColor) {
        val style = styleState ?: return@LaunchedEffect
        style.getLayer("metro-route-line")?.setProperties(lineColor(metroColor.toHexColor()))
        style.getLayer("access-route-line")?.setProperties(lineColor(accessColor.toHexColor()))
        style.getLayer("egress-route-line")?.setProperties(lineColor(egressColor.toHexColor()))
        style.getLayer("metro-stations-halo")?.setProperties(circleColor(markerHaloColor.toHexColor()))
        style.getLayer("origin-marker-halo")?.setProperties(circleColor(markerHaloColor.toHexColor()))
        style.getLayer("destination-marker-halo")?.setProperties(circleColor(markerHaloColor.toHexColor()))
        style.getLayer("metro-stations-layer")?.setProperties(
            circleColor(metroColor.toHexColor()),
            circleStrokeColor(routeWiseOnAccent(Color(metroColor)).toArgb().toHexColor()),
        )
        style.getLayer("origin-marker-layer")?.setProperties(
            circleColor(accessColor.toHexColor()),
            circleStrokeColor(routeWiseOnAccent(Color(accessColor)).toArgb().toHexColor()),
        )
        style.getLayer("destination-marker-layer")?.setProperties(
            circleColor(egressColor.toHexColor()),
            circleStrokeColor(routeWiseOnAccent(Color(egressColor)).toArgb().toHexColor()),
        )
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
}

@Composable
private fun MapLegend(label: String, color: Color) {
    RouteWiseMapOverlay {
        Row(
            modifier = Modifier.padding(horizontal = RouteWiseSpacing.sm, vertical = 6.dp),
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
