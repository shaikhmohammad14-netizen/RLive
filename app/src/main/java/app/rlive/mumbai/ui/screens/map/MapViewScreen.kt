package app.rlive.mumbai.ui.screens.map

import android.Manifest
import android.graphics.Color as AndroidColor
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import app.rlive.mumbai.R
import app.rlive.mumbai.core.model.Station
import app.rlive.mumbai.core.model.TransitLine
import app.rlive.mumbai.core.util.GeoUtils
import app.rlive.mumbai.ui.RLiveViewModel
import app.rlive.mumbai.ui.theme.FilterPillChip
import app.rlive.mumbai.ui.theme.GlassCard
import app.rlive.mumbai.ui.theme.GlassIconButton
import app.rlive.mumbai.ui.theme.LineBadgeChip
import app.rlive.mumbai.ui.theme.RLiveTheme
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.sources.GeoJsonSource

@Composable
fun MapViewScreen(
    viewModel: RLiveViewModel,
    onBack: () -> Unit
) {
    val c = RLiveTheme.colors
    val lines by viewModel.lines.collectAsState()
    val stations by viewModel.stations.collectAsState()
    val routeStations by viewModel.mapRouteStations.collectAsState()
    val focusStationId by viewModel.mapFocusStationId.collectAsState()
    val deviceLoc by viewModel.deviceLocation.collectAsState()

    var offlineSchematic by remember { mutableStateOf(false) }

    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.onLocationPermissionChanged()
    }

    val focusStation = remember(focusStationId, stations) {
        stations.firstOrNull { it.id == focusStationId }
            ?: routeStations.firstOrNull()
    }

    val initialTarget = remember(focusStation) {
        if (focusStation != null) LatLng(focusStation.lat, focusStation.lon)
        else LatLng(19.0760, 72.8777) // Mumbai center
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (offlineSchematic) {
            OfflineGeoSchematicCanvas(
                lines = lines,
                stations = stations,
                routeStations = routeStations,
                userLat = deviceLoc.lat,
                userLon = deviceLoc.lon,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            MapLibreNetworkMap(
                lines = lines,
                stations = stations,
                routeStations = routeStations,
                userLat = deviceLoc.lat,
                userLon = deviceLoc.lon,
                initialTarget = initialTarget,
                isLightTheme = c.isLight,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Top overlay bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                GlassIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.back),
                    onClick = onBack
                )
                Spacer(Modifier.width(8.dp))
                GlassCard(
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = if (routeStations.isNotEmpty()) "Journey Route Map"
                        else if (offlineSchematic) "Offline Geo Schematic"
                        else "Mumbai Rail & Metro Map",
                        style = MaterialTheme.typography.labelLarge,
                        color = c.textPrimary
                    )
                }
                Spacer(Modifier.width(8.dp))
                GlassIconButton(
                    icon = Icons.Rounded.Layers,
                    contentDescription = "Toggle offline schematic",
                    onClick = { offlineSchematic = !offlineSchematic }
                )
                Spacer(Modifier.width(6.dp))
                GlassIconButton(
                    icon = Icons.Rounded.MyLocation,
                    contentDescription = "Locate me",
                    onClick = {
                        permLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        )
                    }
                )
            }
        }

        // Bottom legend + OpenStreetMap attribution
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GlassCard(contentPadding = PaddingValues(12.dp), shape = RoundedCornerShape(20.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterPillChip(
                            label = if (offlineSchematic) "MapLibre Tiles" else "Offline Schematic",
                            selected = offlineSchematic
                        ) { offlineSchematic = !offlineSchematic }
                    }
                    items(lines, key = { it.id }) { ln ->
                        LineBadgeChip(
                            code = ln.shortName,
                            colorHex = ln.colorHex,
                            textColorHex = ln.textColorHex
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "© OpenStreetMap contributors (ODbL 1.0) • MapLibre GL • OpenFreeMap tiles. Toggle Offline Schematic when without internet.",
                    style = MaterialTheme.typography.labelSmall,
                    color = c.textSecondary
                )
            }
        }
    }
}

@Composable
private fun MapLibreNetworkMap(
    lines: List<TransitLine>,
    stations: List<Station>,
    routeStations: List<Station>,
    userLat: Double?,
    userLon: Double?,
    initialTarget: LatLng,
    isLightTheme: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val mapView = remember { MapView(context) }

    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                Lifecycle.Event.ON_DESTROY -> mapView.onDestroy()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val styleUrl = if (isLightTheme) {
        "https://tiles.openfreemap.org/styles/positron"
    } else {
        "https://tiles.openfreemap.org/styles/dark"
    }

    val linesGeoJson = remember(lines, stations) { buildLinesGeoJson(lines, stations) }
    val stationsGeoJson = remember(stations) { buildStationsGeoJson(stations) }
    val routeGeoJson = remember(routeStations) { buildRouteGeoJson(routeStations) }
    val userGeoJson = remember(userLat, userLon) {
        if (userLat != null && userLon != null) {
            """{"type":"FeatureCollection","features":[{"type":"Feature","geometry":{"type":"Point","coordinates":[$userLon,$userLat]},"properties":{}}]}"""
        } else {
            """{"type":"FeatureCollection","features":[]}"""
        }
    }

    AndroidView(
        factory = { mapView },
        modifier = modifier,
        update = { mv ->
            mv.getMapAsync { map ->
                map.cameraPosition = CameraPosition.Builder()
                    .target(initialTarget)
                    .zoom(if (routeStations.isNotEmpty()) 11.5 else 10.6)
                    .build()

                map.setStyle(Style.Builder().fromUri(styleUrl)) { style ->
                    addGeoLayers(style, linesGeoJson, stationsGeoJson, routeGeoJson, userGeoJson, isLightTheme)
                }
            }
        }
    )
}

private fun addGeoLayers(
    style: Style,
    linesJson: String,
    stationsJson: String,
    routeJson: String,
    userJson: String,
    isLight: Boolean
) {
    style.removeLayer("rlive-user-dot")
    style.removeLayer("rlive-route-line")
    style.removeLayer("rlive-stations-layer")
    style.removeLayer("rlive-lines-layer")
    style.removeSource("rlive-user")
    style.removeSource("rlive-route")
    style.removeSource("rlive-stations")
    style.removeSource("rlive-lines")

    style.addSource(GeoJsonSource("rlive-lines", linesJson))
    style.addLayer(
        LineLayer("rlive-lines-layer", "rlive-lines").withProperties(
            PropertyFactory.lineColor(org.maplibre.android.style.expressions.Expression.get("color")),
            PropertyFactory.lineWidth(3.0f),
            PropertyFactory.lineOpacity(0.85f),
            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND)
        )
    )

    style.addSource(GeoJsonSource("rlive-route", routeJson))
    style.addLayer(
        LineLayer("rlive-route-line", "rlive-route").withProperties(
            PropertyFactory.lineColor(AndroidColor.parseColor("#5865F2")),
            PropertyFactory.lineWidth(6.0f),
            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND)
        )
    )

    style.addSource(GeoJsonSource("rlive-stations", stationsJson))
    style.addLayer(
        CircleLayer("rlive-stations-layer", "rlive-stations").withProperties(
            PropertyFactory.circleRadius(3.5f),
            PropertyFactory.circleColor(if (isLight) AndroidColor.WHITE else AndroidColor.parseColor("#181C24")),
            PropertyFactory.circleStrokeWidth(1.6f),
            PropertyFactory.circleStrokeColor(if (isLight) AndroidColor.parseColor("#1F2937") else AndroidColor.WHITE)
        )
    )

    style.addSource(GeoJsonSource("rlive-user", userJson))
    style.addLayer(
        CircleLayer("rlive-user-dot", "rlive-user").withProperties(
            PropertyFactory.circleRadius(7.0f),
            PropertyFactory.circleColor(AndroidColor.parseColor("#5865F2")),
            PropertyFactory.circleStrokeWidth(2.5f),
            PropertyFactory.circleStrokeColor(AndroidColor.WHITE)
        )
    )
}

private fun buildLinesGeoJson(lines: List<TransitLine>, stations: List<Station>): String {
    val map = stations.associateBy { it.id }
    val features = mutableListOf<String>()
    for (ln in lines) {
        for (seg in ln.segments) {
            val coords = seg.mapNotNull { map[it] }.joinToString(",") { "[${it.lon},${it.lat}]" }
            if (coords.isNotEmpty()) {
                features.add("""{"type":"Feature","properties":{"color":"${ln.colorHex}","id":"${ln.id}"},"geometry":{"type":"LineString","coordinates":[$coords]}}""")
            }
        }
    }
    return """{"type":"FeatureCollection","features":[${features.joinToString(",")}]}"""
}

private fun buildStationsGeoJson(stations: List<Station>): String {
    val features = stations.joinToString(",") { st ->
        """{"type":"Feature","properties":{"name":"${st.name.replace("\"", "")}","code":"${st.code}"},"geometry":{"type":"Point","coordinates":[${st.lon},${st.lat}]}}"""
    }
    return """{"type":"FeatureCollection","features":[$features]}"""
}

private fun buildRouteGeoJson(routeStations: List<Station>): String {
    if (routeStations.size < 2) return """{"type":"FeatureCollection","features":[]}"""
    val coords = routeStations.joinToString(",") { "[${it.lon},${it.lat}]" }
    return """{"type":"FeatureCollection","features":[{"type":"Feature","properties":{},"geometry":{"type":"LineString","coordinates":[$coords]}}]}"""
}

@Composable
private fun OfflineGeoSchematicCanvas(
    lines: List<TransitLine>,
    stations: List<Station>,
    routeStations: List<Station>,
    userLat: Double?,
    userLon: Double?,
    modifier: Modifier = Modifier
) {
    val c = RLiveTheme.colors
    var zoom by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    val stationMap = remember(stations) { stations.associateBy { it.id } }

    // Bounding box covering real Mumbai suburban & metro coordinates
    val minLat = 18.86
    val maxLat = 19.65
    val minLon = 72.74
    val maxLon = 73.36

    Box(
        modifier = modifier
            .background(if (c.isLight) Color(0xFFF1F4F9) else Color(0xFF0E1117))
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, z, _ ->
                    zoom = (zoom * z).coerceIn(0.8f, 6.0f)
                    offsetX += pan.x
                    offsetY += pan.y
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            fun project(lat: Double, lon: Double): Offset {
                val nx = ((lon - minLon) / (maxLon - minLon)).toFloat()
                val ny = (1.0 - (lat - minLat) / (maxLat - minLat)).toFloat()
                val cx = w / 2f
                val cy = h / 2f
                val baseX = nx * w * 0.88f + w * 0.06f
                val baseY = ny * h * 0.78f + h * 0.11f
                return Offset(
                    cx + (baseX - cx) * zoom + offsetX,
                    cy + (baseY - cy) * zoom + offsetY
                )
            }

            // Draw real OSM line segments
            for (ln in lines) {
                val col = Color(GeoUtils.parseColorHex(ln.colorHex))
                for (seg in ln.segments) {
                    val pts = seg.mapNotNull { stationMap[it] }
                    for (i in 0 until pts.size - 1) {
                        val p1 = project(pts[i].lat, pts[i].lon)
                        val p2 = project(pts[i + 1].lat, pts[i + 1].lon)
                        drawLine(
                            color = col.copy(alpha = if (routeStations.isEmpty()) 0.9f else 0.4f),
                            start = p1,
                            end = p2,
                            strokeWidth = if (ln.network == "METRO") 4.5f else 5.5f,
                            cap = StrokeCap.Round
                        )
                    }
                }
            }

            // Draw highlighted route overlay
            for (i in 0 until routeStations.size - 1) {
                drawLine(
                    color = Color(0xFF5865F2),
                    start = project(routeStations[i].lat, routeStations[i].lon),
                    end = project(routeStations[i + 1].lat, routeStations[i + 1].lon),
                    strokeWidth = 10f,
                    cap = StrokeCap.Round
                )
            }

            // Draw station nodes
            for (st in stations) {
                val p = project(st.lat, st.lon)
                drawCircle(
                    color = if (c.isLight) Color(0xFF1E293B) else Color(0xFFF1F5F9),
                    radius = if (st.lines.size > 1) 6.5f else 4.0f,
                    center = p
                )
                drawCircle(
                    color = if (c.isLight) Color.White else Color(0xFF151921),
                    radius = if (st.lines.size > 1) 3.5f else 2.0f,
                    center = p
                )
            }

            // Draw device GPS dot if known
            if (userLat != null && userLon != null) {
                val up = project(userLat, userLon)
                drawCircle(Color(0x555865F2), radius = 18f, center = up)
                drawCircle(Color(0xFF5865F2), radius = 8f, center = up)
                drawCircle(Color.White, radius = 3.5f, center = up)
            }
        }
    }
}
