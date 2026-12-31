package app.rlive.mumbai.ui.screens.map

import android.Manifest
import android.graphics.Color as AndroidColor
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.rlive.mumbai.R
import app.rlive.mumbai.core.model.ActiveTrain
import app.rlive.mumbai.core.model.Station
import app.rlive.mumbai.core.model.TrackingSourceType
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
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.sources.GeoJsonSource
import kotlin.math.hypot

@Composable
fun MapViewScreen(
    viewModel: RLiveViewModel,
    onBack: () -> Unit,
    onSelectTrain: (trainNumber: String, lineId: String) -> Unit
) {
    val c = RLiveTheme.colors
    val isOnline by viewModel.isOnline.collectAsState()
    val lines by viewModel.lines.collectAsState()
    val stations by viewModel.stations.collectAsState()
    val activeTrains by viewModel.activeTrains.collectAsState()
    val routeStations by viewModel.mapRouteStations.collectAsState()
    val focusStationId by viewModel.mapFocusStationId.collectAsState()
    val deviceLoc by viewModel.deviceLocation.collectAsState()

    var offlineSchematic by remember(isOnline) { mutableStateOf(!isOnline) }

    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.onLocationPermissionChanged()
    }

    val focusStation = remember(focusStationId, stations) {
        stations.firstOrNull { it.id == focusStationId } ?: routeStations.firstOrNull()
    }

    val initialTarget = remember(focusStation) {
        if (focusStation != null) LatLng(focusStation.lat, focusStation.lon)
        else LatLng(19.0760, 72.8777)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (offlineSchematic) {
            OfflineGeoSchematicCanvas(
                lines = lines,
                stations = stations,
                activeTrains = activeTrains,
                routeStations = routeStations,
                userLat = deviceLoc.lat,
                userLon = deviceLoc.lon,
                onTrainSelected = { onSelectTrain(it.trainNumber, it.lineId) },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            MapLibreNetworkMap(
                lines = lines,
                stations = stations,
                activeTrains = activeTrains,
                routeStations = routeStations,
                userLat = deviceLoc.lat,
                userLon = deviceLoc.lon,
                initialTarget = initialTarget,
                isLightTheme = c.isLight,
                onTrainSelected = onSelectTrain,
                modifier = Modifier.fillMaxSize()
            )
        }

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
                        text = when {
                            routeStations.isNotEmpty() -> "Train / Journey Route (${activeTrains.size})"
                            !isOnline -> "Offline Schematic (${activeTrains.size} active)"
                            offlineSchematic -> "Geo Schematic (${activeTrains.size} active)"
                            else -> "Mumbai Map (${activeTrains.size} active)"
                        },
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
                    text = "Tap any train dot to open live running-status timeline. © OpenStreetMap contributors (ODbL 1.0) • MapLibre GL • OpenFreeMap.",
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
    activeTrains: List<ActiveTrain>,
    routeStations: List<Station>,
    userLat: Double?,
    userLon: Double?,
    initialTarget: LatLng,
    isLightTheme: Boolean,
    onTrainSelected: (trainNumber: String, lineId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val mapView = remember { MapView(context) }

    var mapRef by remember { mutableStateOf<MapLibreMap?>(null) }
    var loadedStyle by remember { mutableStateOf<Style?>(null) }
    var loadedStyleUrl by remember { mutableStateOf<String?>(null) }
    var cameraInitialized by remember { mutableStateOf(false) }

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
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val styleUrl = if (isLightTheme) {
        "https://tiles.openfreemap.org/styles/positron"
    } else {
        "https://tiles.openfreemap.org/styles/dark"
    }

    val linesGeoJson = remember(lines, stations) { buildLinesGeoJson(lines, stations) }
    val stationsGeoJson = remember(stations) { buildStationsGeoJson(stations) }
    val routeGeoJson = remember(routeStations) { buildRouteGeoJson(routeStations) }
    val trainsGeoJson = remember(activeTrains, lines) { buildTrainsGeoJson(activeTrains, lines) }
    val userGeoJson = remember(userLat, userLon) {
        if (userLat != null && userLon != null) {
            """{"type":"FeatureCollection","features":[{"type":"Feature","geometry":{"type":"Point","coordinates":[$userLon,$userLat]},"properties":{}}]}"""
        } else {
            """{"type":"FeatureCollection","features":[]}"""
        }
    }

    // Wire marker click listener so tapping any train marker opens TrainRunningStatusScreen!
    LaunchedEffect(mapRef) {
        val map = mapRef ?: return@LaunchedEffect
        map.addOnMapClickListener { latLng ->
            val point = map.projection.toScreenLocation(latLng)
            val hitFeatures = map.queryRenderedFeatures(point, "rlive-trains-layer")
            val feat = hitFeatures.firstOrNull()
            val num = feat?.getStringProperty("num")
            val lineId = feat?.getStringProperty("lineId")
            if (!num.isNullOrBlank() && !lineId.isNullOrBlank()) {
                onTrainSelected(num, lineId)
                true
            } else {
                false
            }
        }
    }

    LaunchedEffect(mapRef, styleUrl) {
        val map = mapRef ?: return@LaunchedEffect
        if (!cameraInitialized) {
            map.cameraPosition = CameraPosition.Builder()
                .target(initialTarget)
                .zoom(if (routeStations.isNotEmpty()) 11.5 else 10.6)
                .build()
            cameraInitialized = true
        }
        if (loadedStyleUrl != styleUrl) {
            loadedStyleUrl = styleUrl
            map.setStyle(Style.Builder().fromUri(styleUrl)) { style ->
                loadedStyle = style
                ensureGeoLayers(style, linesGeoJson, stationsGeoJson, routeGeoJson, trainsGeoJson, userGeoJson, isLightTheme)
            }
        }
    }

    LaunchedEffect(loadedStyle, linesGeoJson, stationsGeoJson, routeGeoJson, trainsGeoJson, userGeoJson) {
        val style = loadedStyle ?: return@LaunchedEffect
        style.getSourceAs<GeoJsonSource>("rlive-lines")?.setGeoJson(linesGeoJson)
        style.getSourceAs<GeoJsonSource>("rlive-stations")?.setGeoJson(stationsGeoJson)
        style.getSourceAs<GeoJsonSource>("rlive-route")?.setGeoJson(routeGeoJson)
        style.getSourceAs<GeoJsonSource>("rlive-trains")?.setGeoJson(trainsGeoJson)
        style.getSourceAs<GeoJsonSource>("rlive-user")?.setGeoJson(userGeoJson)
    }

    AndroidView(
        factory = {
            mapView.apply {
                getMapAsync { map -> mapRef = map }
            }
        },
        modifier = modifier
    )
}

private fun ensureGeoLayers(
    style: Style,
    linesJson: String,
    stationsJson: String,
    routeJson: String,
    trainsJson: String,
    userJson: String,
    isLight: Boolean
) {
    style.removeLayer("rlive-user-dot")
    style.removeLayer("rlive-trains-layer")
    style.removeLayer("rlive-route-line")
    style.removeLayer("rlive-stations-layer")
    style.removeLayer("rlive-lines-layer")
    style.removeSource("rlive-user")
    style.removeSource("rlive-trains")
    style.removeSource("rlive-route")
    style.removeSource("rlive-stations")
    style.removeSource("rlive-lines")

    style.addSource(GeoJsonSource("rlive-lines", linesJson))
    style.addLayer(
        LineLayer("rlive-lines-layer", "rlive-lines").withProperties(
            PropertyFactory.lineColor(Expression.get("color")),
            PropertyFactory.lineWidth(3.0f),
            PropertyFactory.lineOpacity(0.86f),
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
            PropertyFactory.circleRadius(3.3f),
            PropertyFactory.circleColor(if (isLight) AndroidColor.WHITE else AndroidColor.parseColor("#181C24")),
            PropertyFactory.circleStrokeWidth(1.5f),
            PropertyFactory.circleStrokeColor(if (isLight) AndroidColor.parseColor("#232428") else AndroidColor.WHITE)
        )
    )

    style.addSource(GeoJsonSource("rlive-trains", trainsJson))
    style.addLayer(
        CircleLayer("rlive-trains-layer", "rlive-trains").withProperties(
            PropertyFactory.circleRadius(6.8f),
            PropertyFactory.circleColor(Expression.get("color")),
            PropertyFactory.circleStrokeWidth(2.2f),
            PropertyFactory.circleStrokeColor(AndroidColor.WHITE)
        )
    )

    style.addSource(GeoJsonSource("rlive-user", userJson))
    style.addLayer(
        CircleLayer("rlive-user-dot", "rlive-user").withProperties(
            PropertyFactory.circleRadius(7.5f),
            PropertyFactory.circleColor(AndroidColor.parseColor("#23A559")),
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

private fun buildTrainsGeoJson(activeTrains: List<ActiveTrain>, lines: List<TransitLine>): String {
    val colorMap = lines.associate { it.id to it.colorHex }
    val features = activeTrains.joinToString(",") { tr ->
        val color = if (tr.trackingSource == TrackingSourceType.COMMUNITY_GPS) "#5865F2"
        else colorMap[tr.lineId] ?: "#F0B232"
        """{"type":"Feature","properties":{"color":"$color","num":"${tr.trainNumber}","lineId":"${tr.lineId}","source":"${tr.trackingSource.name}"},"geometry":{"type":"Point","coordinates":[${tr.lon},${tr.lat}]}}"""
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
    activeTrains: List<ActiveTrain>,
    routeStations: List<Station>,
    userLat: Double?,
    userLon: Double?,
    onTrainSelected: (ActiveTrain) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = RLiveTheme.colors
    var zoom by remember { mutableFloatStateOf(1.1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    var lastSize by remember { mutableStateOf(Size(1f, 1f)) }

    val stationMap = remember(stations) { stations.associateBy { it.id } }
    val lineColorMap = remember(lines) { lines.associate { it.id to Color(GeoUtils.parseColorHex(it.colorHex)) } }

    val minLat = 18.86
    val maxLat = 19.65
    val minLon = 72.74
    val maxLon = 73.36

    fun project(lat: Double, lon: Double, w: Float, h: Float): Offset {
        val nx = ((lon - minLon) / (maxLon - minLon)).toFloat()
        val ny = (1.0 - (lat - minLat) / (maxLat - minLat)).toFloat()
        val cx = w / 2f
        val cy = h / 2f
        val baseX = nx * w * 0.88f + w * 0.06f
        val baseY = ny * h * 0.78f + h * 0.11f
        return Offset(cx + (baseX - cx) * zoom + offsetX, cy + (baseY - cy) * zoom + offsetY)
    }

    Box(
        modifier = modifier
            .background(if (c.isDiscordLight) Color(0xFFF2F3F5) else if (c.isLight) Color(0xFFF1F4F9) else Color(0xFF0E1117))
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, z, _ ->
                    zoom = (zoom * z).coerceIn(0.8f, 6.0f)
                    offsetX += pan.x
                    offsetY += pan.y
                }
            }
            .pointerInput(activeTrains, zoom, offsetX, offsetY) {
                detectTapGestures { tap ->
                    val hit = activeTrains.minByOrNull { tr ->
                        val p = project(tr.lat, tr.lon, lastSize.width, lastSize.height)
                        hypot((tap.x - p.x).toDouble(), (tap.y - p.y).toDouble())
                    }
                    if (hit != null) {
                        val p = project(hit.lat, hit.lon, lastSize.width, lastSize.height)
                        if (hypot((tap.x - p.x).toDouble(), (tap.y - p.y).toDouble()) < 44.0) {
                            onTrainSelected(hit)
                        }
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            lastSize = size
            val w = size.width
            val h = size.height

            for (ln in lines) {
                val col = Color(GeoUtils.parseColorHex(ln.colorHex))
                for (seg in ln.segments) {
                    val pts = seg.mapNotNull { stationMap[it] }
                    for (i in 0 until pts.size - 1) {
                        drawLine(
                            color = col.copy(alpha = if (routeStations.isEmpty()) 0.9f else 0.4f),
                            start = project(pts[i].lat, pts[i].lon, w, h),
                            end = project(pts[i + 1].lat, pts[i + 1].lon, w, h),
                            strokeWidth = if (ln.network == "METRO") 4.5f else 5.5f,
                            cap = StrokeCap.Round
                        )
                    }
                }
            }

            for (i in 0 until routeStations.size - 1) {
                drawLine(
                    color = Color(0xFF5865F2),
                    start = project(routeStations[i].lat, routeStations[i].lon, w, h),
                    end = project(routeStations[i + 1].lat, routeStations[i + 1].lon, w, h),
                    strokeWidth = 10f,
                    cap = StrokeCap.Round
                )
            }

            for (st in stations) {
                val p = project(st.lat, st.lon, w, h)
                drawCircle(
                    color = if (c.isLight) Color(0xFF232428) else Color(0xFFF1F5F9),
                    radius = if (st.lines.size > 1) 6.5f else 3.8f,
                    center = p
                )
                drawCircle(
                    color = if (c.isLight) Color.White else Color(0xFF151921),
                    radius = if (st.lines.size > 1) 3.4f else 1.8f,
                    center = p
                )
            }

            for (tr in activeTrains) {
                val p = project(tr.lat, tr.lon, w, h)
                val isComm = tr.trackingSource == TrackingSourceType.COMMUNITY_GPS
                val col = if (isComm) Color(0xFF5865F2) else (lineColorMap[tr.lineId] ?: Color(0xFFF0B232))
                drawCircle(col.copy(alpha = 0.28f), radius = if (isComm) 16f else 11f, center = p)
                drawCircle(Color.White, radius = if (isComm) 8.5f else 6.5f, center = p)
                drawCircle(col, radius = if (isComm) 6.0f else 4.2f, center = p)
            }

            if (userLat != null && userLon != null) {
                val up = project(userLat, userLon, w, h)
                drawCircle(Color(0x5523A559), radius = 18f, center = up)
                drawCircle(Color(0xFF23A559), radius = 8f, center = up)
                drawCircle(Color.White, radius = 3.5f, center = up)
            }
        }
    }
}
