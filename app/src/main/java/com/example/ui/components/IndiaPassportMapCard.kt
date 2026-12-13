package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.GeoLatLng
import com.example.data.IndiaMapPolygons
import com.example.model.IndianRegion
import com.example.model.PassportEntry
import com.example.model.PlaceDetail
import com.example.ui.theme.VisitedEmerald
import kotlin.math.hypot
import kotlin.math.roundToInt

private val UnvisitedRed = Color(0xFFDC2626)
private val SelectedBlue = Color(0xFF1D4ED8)
private const val MAP_PICTURE_ASPECT_RATIO = 700f / 834f

@Composable
fun IndiaPassportMapCard(
    regions: List<IndianRegion>,
    allPlaces: List<PlaceDetail>,
    visitedStates: List<String>,
    wishlistStates: List<String>,
    passportEntries: List<PassportEntry>,
    selectedRegion: IndianRegion,
    onSelectRegion: (IndianRegion) -> Unit,
    onToggleVisited: (IndianRegion) -> Unit,
    onToggleWishlist: (IndianRegion) -> Unit,
    onMarkPlaceVisited: (PlaceDetail) -> Unit,
    onMarkPlaceUnvisited: (PlaceDetail) -> Unit,
    onExplore: () -> Unit,
    onSelectPlace: (PlaceDetail) -> Unit
) {
    var showAllIndiaSpots by remember { mutableStateOf(false) }
    var showStateColors by remember { mutableStateOf(true) }
    var selectedPlace by remember { mutableStateOf<PlaceDetail?>(null) }

    // Map picture zoom & pan state
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }

    val placesByState = remember(allPlaces) { allPlaces.groupBy { it.stateCode } }
    val selectedStatePlaces = remember(placesByState, selectedRegion.code) {
        placesByState[selectedRegion.code].orEmpty()
    }
    val visitedPlaceIds = remember(passportEntries) {
        passportEntries.map { it.placeId }.toSet()
    }
    val visitedPlaceNames = remember(passportEntries) {
        passportEntries.map { it.placeName.trim().lowercase() }.toSet()
    }

    fun isPlaceVisited(place: PlaceDetail): Boolean =
        place.id in visitedPlaceIds || place.name.trim().lowercase() in visitedPlaceNames

    val activePlace = remember(selectedPlace, selectedStatePlaces) {
        val current = selectedPlace
        if (current != null && current.stateCode == selectedRegion.code) current
        else selectedStatePlaces.firstOrNull()
    }

    val visitedInSelectedState = remember(selectedStatePlaces, visitedPlaceIds, visitedPlaceNames) {
        selectedStatePlaces.count { isPlaceVisited(it) }
    }
    val unvisitedInSelectedState = selectedStatePlaces.size - visitedInSelectedState

    fun clampPan(rawPan: Offset, scale: Float, size: IntSize): Offset {
        if (size.width <= 0 || size.height <= 0 || scale <= 1f) return Offset.Zero
        val maxX = size.width * (scale - 1f) * 0.5f
        val maxY = size.height * (scale - 1f) * 0.5f
        return Offset(rawPan.x.coerceIn(-maxX, maxX), rawPan.y.coerceIn(-maxY, maxY))
    }

    fun focusPictureOnState(stateCode: String, targetScale: Float = 2.6f) {
        val geom = IndiaMapPolygons.geometryFor(stateCode) ?: return
        val c = IndiaMapPolygons.project(geom.labelCenter)
        val w = canvasSize.width.toFloat().coerceAtLeast(1f)
        val h = canvasSize.height.toFloat().coerceAtLeast(1f)
        val clampedScale = targetScale.coerceIn(1f, 6f)
        val targetPan = Offset(
            -(c.x - 0.5f) * w * clampedScale,
            -(c.y - 0.5f) * h * clampedScale
        )
        zoomScale = clampedScale
        panOffset = clampPan(targetPan, clampedScale, canvasSize)
    }

    val currentScale by rememberUpdatedState(zoomScale)
    val currentPan by rememberUpdatedState(panOffset)
    val currentCanvasSize by rememberUpdatedState(canvasSize)
    val currentShowAll by rememberUpdatedState(showAllIndiaSpots)
    val currentSelectedRegion by rememberUpdatedState(selectedRegion)
    val currentPlaces by rememberUpdatedState(allPlaces)

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("India Travel Passport Map", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Pinch or tap + / - to zoom • Tap state or spot to mark Green / Red",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MapLegendDot(VisitedEmerald, "Visited")
                    MapLegendDot(UnvisitedRed, "Unvisited")
                }
            }

            // Map Filter & Zoom Controls Row
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = showAllIndiaSpots,
                        onClick = { showAllIndiaSpots = !showAllIndiaSpots },
                        leadingIcon = {
                            Icon(Icons.Default.Place, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = {
                            Text(
                                if (showAllIndiaSpots) "All ${allPlaces.size} Pins"
                                else "${selectedRegion.code} (${selectedStatePlaces.size}) + Visited",
                                style = MaterialTheme.typography.labelSmall
                            )
                        },
                        modifier = Modifier.testTag("map_toggle_all_pins")
                    )
                }
                item {
                    FilterChip(
                        selected = showStateColors,
                        onClick = { showStateColors = !showStateColors },
                        leadingIcon = {
                            Icon(Icons.Default.Palette, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = {
                            Text(
                                if (showStateColors) "Visited Tint On" else "Clean Picture",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    )
                }
                item {
                    FilterChip(
                        selected = zoomScale > 1.05f,
                        onClick = {
                            if (zoomScale > 1.05f) {
                                zoomScale = 1f
                                panOffset = Offset.Zero
                            } else {
                                focusPictureOnState(selectedRegion.code, 2.7f)
                            }
                        },
                        leadingIcon = {
                            Icon(
                                if (zoomScale > 1.05f) Icons.Default.ZoomOutMap else Icons.Default.ZoomIn,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = {
                            Text(
                                if (zoomScale > 1.05f) "Reset 1x (${(zoomScale * 10).roundToInt() / 10f}x)"
                                else "Focus ${selectedRegion.code}",
                                style = MaterialTheme.typography.labelSmall
                            )
                        },
                        modifier = Modifier.testTag("map_toggle_zoom")
                    )
                }
            }

            // Interactive High-Resolution India States & UTs Map Picture Layout
            Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 560.dp)
                        .aspectRatio(MAP_PICTURE_ASPECT_RATIO)
                        .align(Alignment.CenterHorizontally)
                        .clip(MaterialTheme.shapes.medium)
                        .onSizeChanged { canvasSize = it }
                        .pointerInput(regions) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                var totalDrag = 0f
                                var pastTouchSlop = false
                                var isMultiTouch = false
                                val touchSlop = viewConfiguration.touchSlop
                                var lastPos = down.position

                                do {
                                    val event = awaitPointerEvent()
                                    val pressedChanges = event.changes.filter { it.pressed }
                                    if (pressedChanges.size >= 2) {
                                        isMultiTouch = true
                                        val zoomChange = event.calculateZoom()
                                        val panChange = event.calculatePan()
                                        val centroid = event.calculateCentroid(useCurrent = true)
                                        val w = currentCanvasSize.width.toFloat().coerceAtLeast(1f)
                                        val h = currentCanvasSize.height.toFloat().coerceAtLeast(1f)
                                        val oldScale = currentScale
                                        val newScale = (oldScale * zoomChange).coerceIn(1f, 6f)
                                        val oldPan = currentPan
                                        val nx = (centroid.x - w * 0.5f - oldPan.x) / (w * oldScale) + 0.5f
                                        val ny = (centroid.y - h * 0.5f - oldPan.y) / (h * oldScale) + 0.5f
                                        val targetPan = Offset(
                                            centroid.x + panChange.x - w * 0.5f - (nx - 0.5f) * w * newScale,
                                            centroid.y + panChange.y - h * 0.5f - (ny - 0.5f) * h * newScale
                                        )
                                        zoomScale = newScale
                                        panOffset = clampPan(targetPan, newScale, currentCanvasSize)
                                        event.changes.forEach { it.consume() }
                                    } else if (pressedChanges.size == 1 && !isMultiTouch) {
                                        val ch = pressedChanges.first()
                                        val delta = ch.position - ch.previousPosition
                                        lastPos = ch.position
                                        totalDrag += delta.getDistance()
                                        if (totalDrag > touchSlop) pastTouchSlop = true
                                        if (pastTouchSlop && currentScale > 1.02f) {
                                            panOffset = clampPan(currentPan + delta, currentScale, currentCanvasSize)
                                            ch.consume()
                                        }
                                    }
                                } while (event.changes.any { it.pressed })

                                if (!pastTouchSlop && !isMultiTouch) {
                                    val w = currentCanvasSize.width.toFloat().coerceAtLeast(1f)
                                    val h = currentCanvasSize.height.toFloat().coerceAtLeast(1f)
                                    val s = currentScale
                                    val p = currentPan
                                    val nx = ((lastPos.x - w * 0.5f - p.x) / (w * s)) + 0.5f
                                    val ny = ((lastPos.y - h * 0.5f - p.y) / (h * s)) + 0.5f

                                    val candidatePins = if (currentShowAll) {
                                        currentPlaces
                                    } else {
                                        currentPlaces.filter { it.stateCode == currentSelectedRegion.code }
                                    }
                                    val nearestPin = candidatePins.minByOrNull { place ->
                                        val proj = IndiaMapPolygons.project(place.lat, place.lng)
                                        val px = (proj.x - 0.5f) * w * s + w * 0.5f + p.x
                                        val py = (proj.y - 0.5f) * h * s + h * 0.5f + p.y
                                        hypot(px - lastPos.x, py - lastPos.y)
                                    }
                                    val pinDistPx = nearestPin?.let { place ->
                                        val proj = IndiaMapPolygons.project(place.lat, place.lng)
                                        val px = (proj.x - 0.5f) * w * s + w * 0.5f + p.x
                                        val py = (proj.y - 0.5f) * h * s + h * 0.5f + p.y
                                        hypot(px - lastPos.x, py - lastPos.y)
                                    } ?: Float.MAX_VALUE

                                    if (nearestPin != null && pinDistPx <= 26f) {
                                        selectedPlace = nearestPin
                                        regions.firstOrNull { it.code == nearestPin.stateCode }?.let { onSelectRegion(it) }
                                    } else {
                                        val hitCode = IndiaMapPolygons.hitTestState(nx, ny)
                                        regions.firstOrNull { it.code == hitCode }?.let { reg ->
                                            onSelectRegion(reg)
                                            selectedPlace = currentPlaces.firstOrNull { it.stateCode == reg.code }
                                        }
                                    }
                                }
                            }
                        }
                ) {
                    // Base High-Res India Political Map Picture (scaled & panned natively)
                    Image(
                        painter = painterResource(id = R.drawable.india_passport_map),
                        contentDescription = "India States and Union Territories Map Picture",
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = zoomScale
                                scaleY = zoomScale
                                translationX = panOffset.x
                                translationY = panOffset.y
                            }
                    )

                    // Interactive Vector Overlay: Visited Green / Selected State Highlight & Place Pins
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("india_divided_map_canvas")
                    ) {
                        val w = size.width
                        val h = size.height
                        val s = zoomScale
                        val p = panOffset

                        fun mapPt(nx: Float, ny: Float): Offset =
                            Offset((nx - 0.5f) * w * s + w * 0.5f + p.x, (ny - 0.5f) * h * s + h * 0.5f + p.y)

                        fun geoPt(geo: GeoLatLng): Offset {
                            val pt = IndiaMapPolygons.project(geo)
                            return mapPt(pt.x, pt.y)
                        }

                        if (showStateColors) {
                            IndiaMapPolygons.stateGeometries.forEach { geom ->
                                val isVisited = geom.stateCode in visitedStates
                                val isSel = geom.stateCode == selectedRegion.code
                                if (isVisited || isSel) {
                                    val fillColor = when {
                                        isVisited && isSel -> VisitedEmerald.copy(alpha = 0.34f)
                                        isVisited -> VisitedEmerald.copy(alpha = 0.24f)
                                        else -> SelectedBlue.copy(alpha = 0.14f)
                                    }
                                    val strokeColor = if (isSel) SelectedBlue else VisitedEmerald
                                    val strokeWidth = if (isSel) 3.4f else 2.0f

                                    if (!geom.isSmallMarker) {
                                        geom.polygons.forEach { ring ->
                                            val path = Path().apply {
                                                ring.forEachIndexed { idx, coord ->
                                                    val off = geoPt(coord)
                                                    if (idx == 0) moveTo(off.x, off.y) else lineTo(off.x, off.y)
                                                }
                                                close()
                                            }
                                            drawPath(path = path, color = fillColor)
                                            drawPath(
                                                path = path,
                                                color = strokeColor,
                                                style = Stroke(width = strokeWidth, join = StrokeJoin.Round)
                                            )
                                        }
                                    } else {
                                        val center = geoPt(geom.labelCenter)
                                        drawCircle(color = fillColor, radius = if (isSel) 11f else 8f, center = center)
                                        drawCircle(
                                            color = strokeColor,
                                            radius = if (isSel) 11f else 8f,
                                            center = center,
                                            style = Stroke(width = strokeWidth)
                                        )
                                    }
                                }
                            }
                        }

                        val spotsToDraw = if (showAllIndiaSpots) {
                            allPlaces
                        } else {
                            allPlaces.filter { it.stateCode == selectedRegion.code || isPlaceVisited(it) }
                        }
                        val basePinR = (2.7f + (s - 1f) * 0.8f).coerceIn(2.7f, 6.0f)
                        val selPinR = (4.0f + (s - 1f) * 1.0f).coerceIn(4.0f, 8.0f)

                        spotsToDraw.forEach { place ->
                            val pt = geoPt(GeoLatLng(place.lat, place.lng))
                            if (pt.x in -10f..(w + 10f) && pt.y in -10f..(h + 10f)) {
                                val visited = isPlaceVisited(place)
                                val isActiveSpot = activePlace?.id == place.id
                                val isInSelectedState = place.stateCode == selectedRegion.code
                                val pinColor = if (visited) Color(0xFF15803D) else UnvisitedRed
                                val r = if (isActiveSpot || isInSelectedState) selPinR else basePinR

                                if (isActiveSpot) {
                                    drawCircle(
                                        color = SelectedBlue,
                                        radius = r + 4f,
                                        center = pt,
                                        style = Stroke(width = 2.6f)
                                    )
                                }
                                drawCircle(color = Color.White.copy(alpha = 0.94f), radius = r + 1.5f, center = pt)
                                drawCircle(color = pinColor, radius = r, center = pt)
                            }
                        }
                    }

                    // Top-Left: Zoom & Selected State Visited / Unvisited Counts Badge
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                        tonalElevation = 3.dp,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${(zoomScale * 10).roundToInt() / 10f}x • ${selectedRegion.name}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Surface(
                                shape = RoundedCornerShape(5.dp),
                                color = VisitedEmerald.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = "V:$visitedInSelectedState",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VisitedEmerald,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(5.dp),
                                color = UnvisitedRed.copy(alpha = 0.15f)
                            ) {
                                Text(
                                    text = "U:$unvisitedInSelectedState",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = UnvisitedRed,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }

                    // Bottom-Left (Open Arabian Sea): User Zoom In / Zoom Out / Reset Controls
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilledTonalIconButton(
                            onClick = {
                                val newScale = (zoomScale * 1.45f).coerceIn(1f, 6f)
                                if (zoomScale <= 1.05f) {
                                    focusPictureOnState(selectedRegion.code, newScale)
                                } else {
                                    zoomScale = newScale
                                    panOffset = clampPan(panOffset * 1.45f, newScale, canvasSize)
                                }
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("map_zoom_in_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Zoom In")
                        }
                        FilledTonalIconButton(
                            onClick = {
                                val newScale = (zoomScale / 1.45f).coerceIn(1f, 6f)
                                zoomScale = if (newScale < 1.08f) 1f else newScale
                                panOffset = if (zoomScale == 1f) Offset.Zero else clampPan(panOffset / 1.45f, zoomScale, canvasSize)
                            },
                            enabled = zoomScale > 1.05f,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("map_zoom_out_button")
                        ) {
                            Icon(Icons.Default.Remove, contentDescription = "Zoom Out")
                        }
                        if (zoomScale > 1.05f) {
                            FilledTonalIconButton(
                                onClick = {
                                    zoomScale = 1f
                                    panOffset = Offset.Zero
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("map_zoom_reset_button")
                            ) {
                                Icon(Icons.Default.RestartAlt, contentDescription = "Reset Map Zoom")
                            }
                        }
                    }
                }

            // Quick State Selector Chips (all 36 States & UTs)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(regions, key = { it.code }) { region ->
                    val count = placesByState[region.code]?.size ?: 0
                    val isVisited = region.code in visitedStates
                    val isSelected = region.code == selectedRegion.code
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            onSelectRegion(region)
                            selectedPlace = placesByState[region.code]?.firstOrNull()
                        },
                        leadingIcon = {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(if (isVisited) VisitedEmerald else UnvisitedRed)
                            )
                        },
                        label = {
                            Text(
                                text = "${region.code} ($count)",
                                style = MaterialTheme.typography.labelSmall
                            )
                        },
                        modifier = Modifier.testTag("map_state_chip_${region.code}")
                    )
                }
            }

            // Selected State Controls + Visited & Unvisited Counts Beside State Name
            Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceVariant) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        @OptIn(ExperimentalLayoutApi::class)
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                "${selectedRegion.name} (${selectedRegion.code})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.align(Alignment.CenterVertically)
                            )
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = VisitedEmerald.copy(alpha = 0.18f)
                            ) {
                                Text(
                                    text = "Visited: $visitedInSelectedState",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = VisitedEmerald,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = UnvisitedRed.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = "Unvisited: $unvisitedInSelectedState",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = UnvisitedRed,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Text(
                            "${selectedRegion.regionType} • Capital: ${selectedRegion.capital} • ${selectedRegion.highlightTag}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    // Active Place Pin Card: Toggle Visited (Green) or Unvisited (Red)
                    activePlace?.let { spot ->
                        val spotVisited = isPlaceVisited(spot)
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 1.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(if (spotVisited) VisitedEmerald else UnvisitedRed)
                                        )
                                        Column {
                                            Text(
                                                spot.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                "${spot.city} • ${spot.category.label}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = (if (spotVisited) VisitedEmerald else UnvisitedRed).copy(alpha = 0.14f)
                                    ) {
                                        Text(
                                            text = if (spotVisited) "VISITED" else "UNVISITED",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (spotVisited) VisitedEmerald else UnvisitedRed,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { onMarkPlaceVisited(spot) },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = VisitedEmerald,
                                            contentColor = Color.White
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("mark_place_visited_green_button")
                                    ) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Visited", maxLines = 1)
                                    }
                                    OutlinedButton(
                                        onClick = { onMarkPlaceUnvisited(spot) },
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = UnvisitedRed),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("mark_place_unvisited_red_button")
                                    ) {
                                        Icon(Icons.Default.Cancel, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Unvisited", maxLines = 1)
                                    }
                                    TextButton(
                                        onClick = { onSelectPlace(spot) },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) { Text("Guide") }
                                }
                            }
                        }
                    }

                    // All Places in Selected State with Green (Visited) / Red (Unvisited) Dots
                    if (selectedStatePlaces.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(selectedStatePlaces, key = { it.id }) { spot ->
                                val spotVisited = isPlaceVisited(spot)
                                FilterChip(
                                    selected = activePlace?.id == spot.id,
                                    onClick = { selectedPlace = spot },
                                    leadingIcon = {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(if (spotVisited) VisitedEmerald else UnvisitedRed)
                                        )
                                    },
                                    label = {
                                        Text(
                                            spot.name,
                                            maxLines = 1,
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                )
                            }
                        }
                    }

                    // Whole-State Controls
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val isVisited = selectedRegion.code in visitedStates
                        val isWish = selectedRegion.code in wishlistStates
                        Button(
                            onClick = { onToggleVisited(selectedRegion) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isVisited) VisitedEmerald else UnvisitedRed,
                                contentColor = Color.White
                            ),
                            modifier = Modifier.testTag("passport_toggle_visited")
                        ) {
                            Text(if (isVisited) "State Visited ✓" else "Mark State Visited")
                        }
                        OutlinedButton(
                            onClick = { onToggleWishlist(selectedRegion) },
                            modifier = Modifier.testTag("passport_toggle_wishlist")
                        ) {
                            Text(if (isWish) "Wishlisted" else "Wishlist")
                        }
                        TextButton(onClick = onExplore) { Text("Explore (${selectedStatePlaces.size})") }
                    }
                }
            }
        }
    }
}

@Composable
private fun MapLegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Canvas(modifier = Modifier.size(10.dp)) { drawCircle(color = color) }
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}
