package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.IndiaTravelCatalog
import com.example.data.YatraStrings
import com.example.model.InterestCategory
import com.example.model.PlaceDetail
import com.example.ui.components.PlacePhotoImage
import kotlin.math.*

@Composable
fun ExploreScreen(
    strings: YatraStrings,
    allPlaces: List<PlaceDetail>,
    initialStateFilter: String?,
    onClearInitialStateFilter: () -> Unit,
    onOpenPlaceDetail: (PlaceDetail) -> Unit,
    onAddCommunitySpot: (defaultStateCode: String) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedStateCode by remember { mutableStateOf(initialStateFilter ?: "ALL") }
    var selectedCategory by remember { mutableStateOf<InterestCategory?>(null) }
    var showNearbyMap by remember { mutableStateOf(false) }
    var selectedHub by remember { mutableStateOf("Chennai") }
    var radiusKm by remember { mutableIntStateOf(350) }

    LaunchedEffect(initialStateFilter) {
        if (initialStateFilter != null) {
            selectedStateCode = initialStateFilter
            onClearInitialStateFilter()
        }
    }

    val hubCoords = remember(selectedHub) { IndiaTravelCatalog.hubCoordinates(selectedHub) }

    val placesWithDistance = remember(
        allPlaces,
        searchQuery,
        selectedStateCode,
        selectedCategory,
        showNearbyMap,
        hubCoords,
        radiusKm
    ) {
        allPlaces
            .map { place ->
                val dist = IndiaTravelCatalog.haversineKm(hubCoords.first, hubCoords.second, place.lat, place.lng)
                place to dist
            }
            .filter { (place, dist) ->
                val matchesSearch = searchQuery.isBlank() ||
                    place.name.contains(searchQuery, ignoreCase = true) ||
                    place.city.contains(searchQuery, ignoreCase = true) ||
                    place.stateName.contains(searchQuery, ignoreCase = true) ||
                    place.category.label.contains(searchQuery, ignoreCase = true)
                val matchesState = selectedStateCode == "ALL" || place.stateCode == selectedStateCode
                val matchesCat = selectedCategory == null || place.category == selectedCategory
                val matchesRadius = !showNearbyMap || dist <= radiusKm
                matchesSearch && matchesState && matchesCat && matchesRadius
            }
            .sortedWith(
                compareBy<Pair<PlaceDetail, Int>> { if (showNearbyMap) it.second else 0 }
                    .thenByDescending { it.first.communityContributed }
            )
    }

    val stateCounts = remember(allPlaces) {
        allPlaces.groupingBy { it.stateCode }.eachCount()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(strings.exploreIndiaTitle, style = MaterialTheme.typography.headlineMedium)
                        Text(
                            text = "${placesWithDistance.size} of ${allPlaces.size} places across 36 States & UTs (Wikipedia photos + community spots)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    FilterChip(
                        selected = showNearbyMap,
                        onClick = { showNearbyMap = !showNearbyMap },
                        leadingIcon = {
                            Icon(
                                if (showNearbyMap) Icons.AutoMirrored.Filled.FormatListBulleted else Icons.Default.Radar,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text(if (showNearbyMap) strings.listToggle else strings.nearbyToggle) },
                        modifier = Modifier.testTag("explore_nearby_toggle")
                    )
                }
            }

            // Search Bar
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search temples, dams, waterfalls, sea, beaches, forts...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search") },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("explore_search_input")
                )
            }

            // State / UT Selector (All 36)
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedStateCode == "ALL",
                            onClick = { selectedStateCode = "ALL" },
                            label = { Text("All India (${allPlaces.size})") }
                        )
                    }
                    items(IndiaTravelCatalog.allRegions) { region ->
                        val count = stateCounts[region.code] ?: 0
                        FilterChip(
                            selected = selectedStateCode == region.code,
                            onClick = { selectedStateCode = region.code },
                            label = { Text("${region.code} • ${region.name} ($count)") },
                            modifier = Modifier.testTag("state_chip_${region.code.lowercase()}")
                        )
                    }
                }
            }

            // Category Chips (including Dams, Waterfalls, Beaches, Sea & Lakes, Temples, etc.)
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedCategory == null,
                            onClick = { selectedCategory = null },
                            label = { Text("All Categories") }
                        )
                    }
                    items(InterestCategory.entries) { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
                            label = { Text(cat.label) },
                            modifier = Modifier.testTag("cat_chip_${cat.name.lowercase()}")
                        )
                    }
                }
            }

            // Nearby Radar Map View
            if (showNearbyMap) {
                item {
                    NearbyRadarCard(
                        selectedHub = selectedHub,
                        hubCoords = hubCoords,
                        radiusKm = radiusKm,
                        nearbyPlaces = placesWithDistance,
                        onHubChange = { selectedHub = it },
                        onRadiusChange = { radiusKm = it },
                        onSelectPlace = onOpenPlaceDetail
                    )
                }
            }

            if (placesWithDistance.isEmpty()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.TravelExplore, contentDescription = null, modifier = Modifier.size(40.dp))
                            Text("No places match the current filters.", style = MaterialTheme.typography.titleMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = {
                                    searchQuery = ""
                                    selectedStateCode = "ALL"
                                    selectedCategory = null
                                    radiusKm = 800
                                }) { Text("Reset Filters") }
                                Button(onClick = { onAddCommunitySpot(selectedStateCode) }) {
                                    Text("Add Unidentified Spot")
                                }
                            }
                        }
                    }
                }
            }

            items(placesWithDistance, key = { it.first.id }) { (place, distKm) ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenPlaceDetail(place) }
                        .testTag("place_card_${place.id}"),
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column {
                        Box {
                            PlacePhotoImage(
                                place = place,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(160.dp)
                            )
                            Surface(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(10.dp),
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
                            ) {
                                Text(
                                    text = "${place.stateCode} • ${place.category.label}",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            if (place.communityContributed) {
                                Surface(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(10.dp),
                                    shape = MaterialTheme.shapes.small,
                                    color = MaterialTheme.colorScheme.secondaryContainer
                                ) {
                                    Text(
                                        text = "Community Spot",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            } else if (place.legendNote != null) {
                                Surface(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(10.dp),
                                    shape = MaterialTheme.shapes.small,
                                    color = MaterialTheme.colorScheme.tertiaryContainer
                                ) {
                                    Text(
                                        text = "History + Legend",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(place.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                Text(
                                    text = if (showNearbyMap) "$distKm km" else if (place.entryFeeInr == 0) "Free" else "₹${place.entryFeeInr}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Text("${place.city}, ${place.stateName} • Hours: ${place.timings}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                            Text("Best time: ${place.bestTimeToVisit}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                            Text(place.historySummary, style = MaterialTheme.typography.bodySmall, maxLines = 2)
                        }
                    }
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = { onAddCommunitySpot(selectedStateCode) },
            icon = { Icon(Icons.Default.AddLocationAlt, contentDescription = null) },
            text = { Text("Add Spot") },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("add_unidentified_spot_fab")
        )
    }
}

@Composable
private fun NearbyRadarCard(
    selectedHub: String,
    hubCoords: Pair<Double, Double>,
    radiusKm: Int,
    nearbyPlaces: List<Pair<PlaceDetail, Int>>,
    onHubChange: (String) -> Unit,
    onRadiusChange: (Int) -> Unit,
    onSelectPlace: (PlaceDetail) -> Unit
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val ringColor = MaterialTheme.colorScheme.outline

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Nearby Radar & Distance Filter", style = MaterialTheme.typography.titleMedium)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(IndiaTravelCatalog.popularHubs.take(8)) { hub ->
                    FilterChip(
                        selected = selectedHub == hub,
                        onClick = { onHubChange(hub) },
                        label = { Text(hub) }
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(50, 150, 350, 800).forEach { r ->
                    FilterChip(
                        selected = radiusKm == r,
                        onClick = { onRadiusChange(r) },
                        label = { Text("${r}km") }
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
                    .clip(MaterialTheme.shapes.medium)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val maxR = min(cx, cy) * 0.85f

                    listOf(0.33f, 0.66f, 1.0f).forEach { frac ->
                        drawCircle(
                            color = ringColor.copy(alpha = 0.5f),
                            radius = maxR * frac,
                            center = Offset(cx, cy),
                            style = Stroke(width = 2f)
                        )
                    }
                    drawCircle(color = secondaryColor, radius = 10f, center = Offset(cx, cy))

                    nearbyPlaces.take(80).forEach { (place, distKm) ->
                        val ratio = (distKm.toFloat() / radiusKm.toFloat()).coerceIn(0.08f, 0.95f)
                        val dLat = place.lat - hubCoords.first
                        val dLon = place.lng - hubCoords.second
                        val angle = atan2(-dLat, dLon)
                        val px = cx + (maxR * ratio * cos(angle)).toFloat()
                        val py = cy + (maxR * ratio * sin(angle)).toFloat()
                        drawCircle(color = primaryColor, radius = 8f, center = Offset(px, py))
                    }
                }
                Text(
                    text = "Hub: $selectedHub (${nearbyPlaces.size} places within $radiusKm km)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(8.dp)
                )
            }

            if (nearbyPlaces.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(nearbyPlaces.take(5)) { (place, dist) ->
                        AssistChip(
                            onClick = { onSelectPlace(place) },
                            label = { Text("${place.city}: $dist km") }
                        )
                    }
                }
            }
        }
    }
}
