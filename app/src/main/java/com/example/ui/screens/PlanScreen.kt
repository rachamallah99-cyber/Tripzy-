package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.IndiaTravelCatalog
import com.example.data.NearbyDiscoverySummary
import com.example.data.YatraStrings
import com.example.model.*
import com.example.ui.components.DataSourceNoticeBanner
import com.example.ui.components.NearbyPlanPreviewCard
import com.example.ui.components.NearbySurroundingPlacesPlannerSection
import com.example.ui.components.exportSummaryAsPdf
import com.example.ui.components.openExternalUrl
import com.example.ui.components.shareTextViaChooser
import com.example.viewmodel.YatraViewModel
import kotlin.math.max

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlanScreen(
    strings: YatraStrings,
    viewModel: YatraViewModel,
    onOpenPlaceById: (String) -> Unit,
    onReportRouteError: (routeName: String) -> Unit
) {
    val context = LocalContext.current
    val input by viewModel.tripInput.collectAsStateWithLifecycle()
    val routes by viewModel.routeOptions.collectAsStateWithLifecycle()
    val selectedMode by viewModel.selectedComparisonMode.collectAsStateWithLifecycle()
    val itinerary by viewModel.itineraryBlocks.collectAsStateWithLifecycle()
    val nearbyDiscovery by viewModel.nearbyDiscovery.collectAsStateWithLifecycle()
    val stays by viewModel.recommendedStays.collectAsStateWithLifecycle()
    val budget by viewModel.budgetBreakdown.collectAsStateWithLifecycle()

    var activeStep by remember { mutableIntStateOf(0) }
    var showReturnLegs by remember { mutableStateOf(false) }

    val stepTitles = listOf(
        strings.tripInputStep,
        strings.routesStep,
        strings.itineraryStep,
        strings.budgetStep
    )

    Column(modifier = Modifier.fillMaxSize()) {
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            stepTitles.forEachIndexed { idx, title ->
                SegmentedButton(
                    selected = activeStep == idx,
                    onClick = { activeStep = idx },
                    shape = SegmentedButtonDefaults.itemShape(index = idx, count = stepTitles.size),
                    modifier = Modifier.testTag("plan_step_tab_$idx")
                ) {
                    Text(title, maxLines = 1, style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        val plannedPlaceIds = remember(itinerary) {
            itinerary.mapNotNull { it.placeId.takeIf(String::isNotBlank) }.toSet()
        }

        when (activeStep) {
            0 -> TripInputSection(
                strings = strings,
                input = input,
                nearbySummary = nearbyDiscovery,
                budget = budget,
                plannedPlaceIds = plannedPlaceIds,
                onUpdate = { viewModel.updateTripInput(it) },
                onAddNearbyPlace = { viewModel.addPlaceToDraftPlan(it) },
                onRemoveNearbyPlace = { viewModel.removePlaceFromDraftPlan(it) },
                onOpenPlace = onOpenPlaceById,
                onGenerate = {
                    viewModel.generateCompletePlan()
                    activeStep = 1
                }
            )
            1 -> RoutePlannerSection(
                strings = strings,
                days = input.days,
                nearbySummary = nearbyDiscovery,
                selectedTravelMode = input.travelMode,
                routes = routes,
                selectedMode = selectedMode,
                showReturnLegs = showReturnLegs,
                onSelectMode = { viewModel.selectComparisonMode(it) },
                onToggleReturn = { showReturnLegs = it },
                onReportRouteError = onReportRouteError,
                onGoToItinerary = { activeStep = 2 }
            )
            2 -> ItinerarySection(
                strings = strings,
                input = input,
                blocks = itinerary,
                budget = budget,
                nearbySummary = nearbyDiscovery,
                onAddNearbyPlace = { viewModel.addPlaceToDraftPlan(it) },
                onRemoveNearbyPlace = { viewModel.removePlaceFromDraftPlan(it) },
                onMoveBlock = { id, up -> viewModel.moveItineraryBlock(id, up) },
                onOpenPlace = onOpenPlaceById,
                onSaveCloud = { viewModel.saveCurrentTripToCloud("upcoming") },
                onShareText = {
                    shareTextViaChooser(
                        context,
                        "Share ${input.toCity} Tripzy Plan",
                        viewModel.buildShareSummaryText()
                    )
                },
                onExportPdf = {
                    exportSummaryAsPdf(
                        context,
                        "Tripzy_${input.fromCity}_to_${input.toCity}",
                        viewModel.buildShareSummaryText()
                    )
                }
            )
            3 -> StayAndBudgetSection(
                input = input,
                stays = stays,
                budget = budget,
                onSaveWishlist = { viewModel.saveCurrentTripToCloud("wishlist") }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TripInputSection(
    strings: YatraStrings,
    input: TripDraftInput,
    nearbySummary: NearbyDiscoverySummary,
    budget: BudgetBreakdown,
    plannedPlaceIds: Set<String>,
    onUpdate: ((TripDraftInput) -> TripDraftInput) -> Unit,
    onAddNearbyPlace: (PlaceDetail) -> Unit,
    onRemoveNearbyPlace: (String) -> Unit,
    onOpenPlace: (String) -> Unit,
    onGenerate: () -> Unit
) {
    val quickDestinations = listOf(
        Triple("Madurai", "TN", "Temples & Food"),
        Triple("Ooty", "TN", "Toy Train & Dams"),
        Triple("Mahabalipuram", "TN", "Sea & UNESCO"),
        Triple("Rameswaram", "TN", "Island & Bridge"),
        Triple("Kodaikanal", "TN", "Forest & Falls"),
        Triple("Hampi", "KA", "Ruins & Dam"),
        Triple("Munnar", "KL", "Tea Hills & Dam"),
        Triple("Jaipur", "RJ", "Forts & Lakes"),
        Triple("Varanasi", "UP", "Ghats"),
        Triple("Leh", "LA", "Himalayan")
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text("Plan Your Trip Once", style = MaterialTheme.typography.headlineMedium)
            Text(
                "Enter origin, destination, travelers, budget, and interests to get scheduled trains, bus lists, Google Maps routes, stays, and opening-hour sightseeing.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = input.fromCity,
                    onValueChange = { v -> onUpdate { it.copy(fromCity = v) } },
                    label = { Text("From City") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("input_from_city")
                )
                OutlinedTextField(
                    value = input.toCity,
                    onValueChange = { v -> onUpdate { it.copy(toCity = v) } },
                    label = { Text("To Destination") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("input_to_city")
                )
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Destination State / UT (All 36)", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(IndiaTravelCatalog.allRegions) { region ->
                        FilterChip(
                            selected = input.toStateCode == region.code,
                            onClick = {
                                onUpdate {
                                    it.copy(
                                        toStateCode = region.code,
                                        toCity = if (it.toStateCode != region.code) region.capital else it.toCity
                                    )
                                }
                            },
                            label = { Text("${region.code} • ${region.name}") }
                        )
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Quick Destination Presets", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(quickDestinations) { (city, code, note) ->
                        AssistChip(
                            onClick = {
                                onUpdate { it.copy(toCity = city, toStateCode = code) }
                            },
                            label = { Text("$city ($code) • $note") },
                            modifier = Modifier.testTag("preset_dest_${city.lowercase()}")
                        )
                    }
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = input.startDate,
                    onValueChange = { v -> onUpdate { it.copy(startDate = v) } },
                    label = { Text("Start Date") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("${input.days} Days", style = MaterialTheme.typography.titleSmall)
                        Row {
                            IconButton(onClick = { onUpdate { it.copy(days = (it.days - 1).coerceAtLeast(1)) } }) {
                                Icon(Icons.Default.Remove, contentDescription = "Fewer days")
                            }
                            IconButton(onClick = { onUpdate { it.copy(days = (it.days + 1).coerceAtMost(15)) } }) {
                                Icon(Icons.Default.Add, contentDescription = "More days")
                            }
                        }
                    }
                }
            }
        }

        // Travelers Stepper
        item {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Travelers (${input.totalTravelers} Total)", style = MaterialTheme.typography.titleSmall)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        TravelerCounter("Adults", input.adults, min = 1) { n -> onUpdate { it.copy(adults = n) } }
                        TravelerCounter("Kids", input.kids, min = 0) { n -> onUpdate { it.copy(kids = n) } }
                        TravelerCounter("Seniors", input.seniors, min = 0) { n -> onUpdate { it.copy(seniors = n) } }
                    }
                }
            }
        }

        // Budget Slider
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Target Budget", style = MaterialTheme.typography.titleSmall)
                    Text("₹${input.budgetInr}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                }
                Slider(
                    value = input.budgetInr.toFloat(),
                    onValueChange = { v -> onUpdate { it.copy(budgetInr = (v / 1000).toInt() * 1000) } },
                    valueRange = 3000f..150000f,
                    modifier = Modifier.testTag("budget_slider")
                )
            }
        }

        // Travel Mode
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Preferred Travel Mode", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    TravelMode.entries.forEach { mode ->
                        FilterChip(
                            selected = input.travelMode == mode,
                            onClick = { onUpdate { it.copy(travelMode = mode) } },
                            label = { Text(mode.label) },
                            modifier = Modifier.testTag("travel_mode_${mode.name.lowercase()}")
                        )
                    }
                }
            }
        }

        // 14 Interest Categories
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Interests (Waterfalls, Dams, Sea, Beaches, Temples...)", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    InterestCategory.entries.forEach { cat ->
                        val selected = cat in input.interests
                        FilterChip(
                            selected = selected,
                            onClick = {
                                onUpdate {
                                    val next = if (selected) it.interests - cat else it.interests + cat
                                    it.copy(interests = next)
                                }
                            },
                            label = { Text(cat.label) }
                        )
                    }
                }
            }
        }

        item {
            NearbyPlanPreviewCard(
                input = input,
                summary = nearbySummary,
                budget = budget,
                plannedPlaceIds = plannedPlaceIds,
                onAddToPlan = onAddNearbyPlace,
                onRemoveFromPlan = onRemoveNearbyPlace,
                onOpenPlace = onOpenPlace
            )
        }

        item {
            Button(
                onClick = onGenerate,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("generate_plan_button")
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(strings.generatePlanBtn, style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

@Composable
private fun TravelerCounter(label: String, count: Int, min: Int, onChange: (Int) -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelMedium)
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { if (count > min) onChange(count - 1) }, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Default.RemoveCircleOutline, contentDescription = "Decrease $label", modifier = Modifier.size(18.dp))
            }
            Text("$count", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 4.dp))
            IconButton(onClick = { if (count < 20) onChange(count + 1) }, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Default.AddCircleOutline, contentDescription = "Increase $label", modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun RoutePlannerSection(
    strings: YatraStrings,
    days: Int,
    nearbySummary: NearbyDiscoverySummary,
    selectedTravelMode: TravelMode,
    routes: Map<RouteComparisonMode, RouteBundle>,
    selectedMode: RouteComparisonMode,
    showReturnLegs: Boolean,
    onSelectMode: (RouteComparisonMode) -> Unit,
    onToggleReturn: (Boolean) -> Unit,
    onReportRouteError: (String) -> Unit,
    onGoToItinerary: () -> Unit
) {
    val context = LocalContext.current
    val bundle = routes[selectedMode] ?: routes.values.first()
    val displayedLegs = if (showReturnLegs) bundle.returnLegs else bundle.onwardLegs
    var scheduleFilter by remember(selectedTravelMode) {
        mutableStateOf(
            when (selectedTravelMode) {
                TravelMode.TRAIN -> "ALL"
                TravelMode.BUS -> "ALL"
                else -> "ALL"
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            DataSourceNoticeBanner(
                text = bundle.dataStatusNote,
                lastUpdated = bundle.lastUpdated
            )
        }

        // Interactive Corridor Route Map + Google Maps Button
        item {
            RouteCorridorMapCard(
                bundle = bundle,
                onOpenGoogleMapsRoute = {
                    openExternalUrl(context, bundle.googleMapsDirectionsUrl)
                },
                onOpenWaypointMap = { wp ->
                    openExternalUrl(context, "https://maps.google.com/?q=${wp.lat},${wp.lng}")
                }
            )
        }

        // Compare Fastest / Cheapest / Most Scenic
        item {
            Text("Compare Routes: ${bundle.fromCity} -> ${bundle.toCity}", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RouteComparisonMode.entries.forEach { mode ->
                    val option = routes[mode]
                    val isSelected = mode == selectedMode
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onSelectMode(mode) }
                            .testTag("route_compare_${mode.name.lowercase()}"),
                        shape = MaterialTheme.shapes.medium,
                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                        tonalElevation = if (isSelected) 3.dp else 0.dp
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(mode.label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            if (option != null) {
                                Text("₹${option.estimatedCostPerPersonInr}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                                Text("${option.totalDurationMins / 60}h ${option.totalDurationMins % 60}m", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }

        // Scheduled Trains & Bus List Header + Filter
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Scheduled Trains & Bus List (${bundle.fromCity} -> ${bundle.toCity})",
                    style = MaterialTheme.typography.titleLarge
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = scheduleFilter == "ALL",
                        onClick = { scheduleFilter = "ALL" },
                        label = { Text("Trains & Buses") }
                    )
                    FilterChip(
                        selected = scheduleFilter == "TRAINS",
                        onClick = { scheduleFilter = "TRAINS" },
                        label = { Text("Trains (${bundle.scheduledTrains.size})") },
                        modifier = Modifier.testTag("filter_scheduled_trains")
                    )
                    FilterChip(
                        selected = scheduleFilter == "BUSES",
                        onClick = { scheduleFilter = "BUSES" },
                        label = { Text("Buses (${bundle.scheduledBuses.size})") },
                        modifier = Modifier.testTag("filter_scheduled_buses")
                    )
                }
            }
        }

        // Show Scheduled Trains & Buses (prioritize opted mode first when ALL is selected)
        val showTrainsFirst = selectedTravelMode != TravelMode.BUS
        if (showTrainsFirst && (scheduleFilter == "ALL" || scheduleFilter == "TRAINS")) {
            item {
                Text(
                    text = "Scheduled Trains (${bundle.fromCity} -> ${bundle.toCity})",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            items(bundle.scheduledTrains, key = { "train_${it.codeOrNumber}_${it.stepOrder}" }) { train ->
                ScheduleTransitCard(leg = train, icon = Icons.Default.Train)
            }
        }

        if (scheduleFilter == "ALL" || scheduleFilter == "BUSES") {
            item {
                Text(
                    text = "Bus List (${bundle.fromCity} -> ${bundle.toCity})",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            items(bundle.scheduledBuses, key = { "bus_${it.codeOrNumber}_${it.stepOrder}" }) { bus ->
                ScheduleTransitCard(leg = bus, icon = Icons.Default.DirectionsBus)
            }
        }

        if (!showTrainsFirst && scheduleFilter == "ALL") {
            item {
                Text(
                    text = "Scheduled Trains (${bundle.fromCity} -> ${bundle.toCity})",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            items(bundle.scheduledTrains, key = { "train_alt_${it.codeOrNumber}_${it.stepOrder}" }) { train ->
                ScheduleTransitCard(leg = train, icon = Icons.Default.Train)
            }
        }

        // Onward vs Return Door-to-Destination Legs
        item {
            Spacer(Modifier.height(4.dp))
            Text("Door-to-Destination Steps", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !showReturnLegs,
                    onClick = { onToggleReturn(false) },
                    label = { Text("Onward Journey") }
                )
                FilterChip(
                    selected = showReturnLegs,
                    onClick = { onToggleReturn(true) },
                    label = { Text(strings.returnJourneyLabel) }
                )
            }
        }

        items(displayedLegs) { leg ->
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.secondaryContainer) {
                            Text(
                                text = "Leg ${leg.stepOrder} • ${leg.modeLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        Text("₹${leg.indicativeFareInr}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    }
                    Text("${leg.carrierOrRoute} (${leg.codeOrNumber})", style = MaterialTheme.typography.titleSmall)
                    Text("${leg.fromPoint}  ->  ${leg.toPoint}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    Text(
                        "${leg.departure} – ${leg.arrival} (${leg.durationMins / 60}h ${leg.durationMins % 60}m) • ${leg.runningDays}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text("Class/Type: ${leg.classesOrType}", style = MaterialTheme.typography.labelSmall)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(leg.sourceLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                        TextButton(onClick = { openExternalUrl(context, leg.bookingUrl) }) {
                            Text(leg.bookingLabel)
                            Spacer(Modifier.width(4.dp))
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp))
                        }
                    }
                }
            }
        }

        // Backup Option Card
        item {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(bundle.backupOptionTitle, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.secondary)
                    Text(bundle.backupOptionDetail, style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        // Scenic Route, Closures & e-Pass Advisory
        bundle.scenicAdvisory?.let { adv ->
            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Scenic Corridor & Permits: ${adv.routeName}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                        Text("Type: ${adv.roadType}", style = MaterialTheme.typography.labelMedium)
                        Text("Closure Timings: ${adv.closureTimings}", style = MaterialTheme.typography.bodySmall)
                        Text("Permit / e-Pass: ${adv.permitOrEPass}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                        Text("Viewpoints: ${adv.viewpoints.joinToString(" • ")}", style = MaterialTheme.typography.bodySmall)
                        Text("Safety: ${adv.safetyNotes}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { openExternalUrl(context, adv.permitUrl) }) {
                                Text("Official Permit / e-Pass")
                            }
                            TextButton(onClick = { onReportRouteError("${bundle.fromCity} -> ${bundle.toCity} (${adv.routeName})") }) {
                                Text("Report Route Error")
                            }
                        }
                    }
                }
            }
        }

        item {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${nearbySummary.placesWithin200Km.size} Nearby Places Up to 200 km (${days}-Day Plan)",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Around ${bundle.toCity}: ${nearbySummary.placesWithin50Km.size} spots ≤50 km • ${nearbySummary.placesWithin100Km.size} spots ≤100 km • ${nearbySummary.placesWithin200Km.size} spots ≤200 km. Add any spot to include its round-trip distance & budget.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Button(
                        onClick = onGoToItinerary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("view_itinerary_nearby_button")
                    ) {
                        Text("View Planner & Add Nearby Spots (≤200 km)")
                    }
                }
            }
        }
    }
}

@Composable
private fun RouteCorridorMapCard(
    bundle: RouteBundle,
    onOpenGoogleMapsRoute: () -> Unit,
    onOpenWaypointMap: (RouteWaypoint) -> Unit
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 3.dp
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Route Map & Google Maps", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${bundle.fromCity} -> ${bundle.toCity} (${bundle.routeWaypoints.size} corridor waypoints)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = onOpenGoogleMapsRoute,
                    modifier = Modifier.testTag("open_google_maps_route_button")
                ) {
                    Icon(Icons.Default.Map, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Google Maps")
                }
            }

            if (bundle.routeWaypoints.size >= 2) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                        .clip(MaterialTheme.shapes.medium)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val steps = 4
                        for (i in 1 until steps) {
                            val gx = size.width * (i.toFloat() / steps)
                            val gy = size.height * (i.toFloat() / steps)
                            drawLine(gridColor, Offset(gx, 0f), Offset(gx, size.height), strokeWidth = 1.5f)
                            drawLine(gridColor, Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1.5f)
                        }

                        val lats = bundle.routeWaypoints.map { it.lat }
                        val lngs = bundle.routeWaypoints.map { it.lng }
                        val minLat = lats.min()
                        val maxLat = lats.max()
                        val minLng = lngs.min()
                        val maxLng = lngs.max()
                        val latSpan = max(0.35, maxLat - minLat)
                        val lngSpan = max(0.35, maxLng - minLng)

                        val padX = size.width * 0.14f
                        val padY = size.height * 0.18f
                        val drawW = size.width - padX * 2
                        val drawH = size.height - padY * 2

                        val points = bundle.routeWaypoints.map { wp ->
                            val nx = ((wp.lng - minLng) / lngSpan).toFloat().coerceIn(0f, 1f)
                            val ny = (1f - ((wp.lat - minLat) / latSpan).toFloat()).coerceIn(0f, 1f)
                            Offset(padX + nx * drawW, padY + ny * drawH)
                        }

                        for (i in 0 until points.lastIndex) {
                            drawLine(
                                color = primaryColor,
                                start = points[i],
                                end = points[i + 1],
                                strokeWidth = 7f,
                                cap = StrokeCap.Round,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(16f, 10f), 0f)
                            )
                        }
                        points.forEachIndexed { idx, pt ->
                            val dotColor = when (idx) {
                                0 -> secondaryColor
                                points.lastIndex -> tertiaryColor
                                else -> primaryColor
                            }
                            drawCircle(color = dotColor, radius = 14f, center = pt)
                        }
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(bundle.routeWaypoints) { wp ->
                        AssistChip(
                            onClick = { onOpenWaypointMap(wp) },
                            leadingIcon = { Icon(Icons.Default.Place, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text(wp.label) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ScheduleTransitCard(
    leg: TransportLeg,
    icon: androidx.compose.ui.graphics.vector.ImageVector
) {
    val context = LocalContext.current
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    Text("${leg.codeOrNumber} • ${leg.carrierOrRoute}", style = MaterialTheme.typography.titleSmall)
                }
                Text("~₹${leg.indicativeFareInr}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            }
            Text("${leg.fromPoint} -> ${leg.toPoint}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(
                "${leg.departure} – ${leg.arrival} (${leg.durationMins / 60}h ${leg.durationMins % 60}m) • Runs: ${leg.runningDays}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text("Classes/Coach: ${leg.classesOrType}", style = MaterialTheme.typography.labelSmall)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(leg.sourceLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = { openExternalUrl(context, leg.bookingUrl) }) {
                        Text(leg.bookingLabel)
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun ItinerarySection(
    strings: YatraStrings,
    input: TripDraftInput,
    blocks: List<ItineraryBlock>,
    budget: BudgetBreakdown,
    nearbySummary: NearbyDiscoverySummary,
    onAddNearbyPlace: (PlaceDetail) -> Unit,
    onRemoveNearbyPlace: (String) -> Unit,
    onMoveBlock: (String, Boolean) -> Unit,
    onOpenPlace: (String) -> Unit,
    onSaveCloud: () -> Unit,
    onShareText: () -> Unit,
    onExportPdf: () -> Unit
) {
    val context = LocalContext.current
    val grouped = remember(blocks) { blocks.groupBy { it.day }.toSortedMap() }
    val plannedPlaceIds = remember(blocks) {
        blocks.mapNotNull { it.placeId.takeIf(String::isNotBlank) }.toSet()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onSaveCloud,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("save_trip_cloud_button")
                ) {
                    Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.saveTripBtn, maxLines = 1)
                }
                OutlinedButton(
                    onClick = onShareText,
                    modifier = Modifier.testTag("share_trip_button")
                ) {
                    Icon(Icons.Default.Share, contentDescription = strings.shareTripBtn, modifier = Modifier.size(16.dp))
                }
                OutlinedButton(
                    onClick = onExportPdf,
                    modifier = Modifier.testTag("export_pdf_button")
                ) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = strings.exportPdfBtn, modifier = Modifier.size(16.dp))
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Est. Plan Total: ₹${budget.totalInr} • Includes ${budget.totalSideTripKm} km local round-trip excursions (₹${budget.sideTripTravelInr}) + stays & transit.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Medium
            )
        }

        item {
            NearbySurroundingPlacesPlannerSection(
                input = input,
                summary = nearbySummary,
                budget = budget,
                plannedPlaceIds = plannedPlaceIds,
                onAddToPlan = onAddNearbyPlace,
                onRemoveFromPlan = onRemoveNearbyPlace,
                onOpenPlace = onOpenPlace
            )
        }

        grouped.forEach { (day, dayBlocks) ->
            item(key = "header_$day") {
                Text(
                    text = "Day $day • ${input.toCity}",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
            items(dayBlocks, key = { it.id }) { block ->
                val idxInDay = dayBlocks.indexOf(block)
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = block.placeId.isNotBlank()) { onOpenPlace(block.placeId) },
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "Stop #${block.orderInDay}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(block.title, style = MaterialTheme.typography.titleSmall)
                            Text(block.subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                            Text(
                                text = "Open / Close: ${block.openCloseHours}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Best time to visit: ${block.bestTimeToVisit}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                text = "How to visit: ${block.howToVisit}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "~${block.durationMins / 60}h ${block.durationMins % 60}m",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (block.roundTripDistanceKm > 0 && block.oneWayDistanceKm > 5) {
                                    Text(
                                        "Round trip: ${block.roundTripDistanceKm} km (+₹${block.sideTripTransportInr})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                if (block.costInr > 0) {
                                    Text("Tickets ₹${block.costInr}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                                }
                                if (block.lat != 0.0 && block.lng != 0.0) {
                                    TextButton(
                                        onClick = { openExternalUrl(context, "https://maps.google.com/?q=${block.lat},${block.lng}") },
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                    ) {
                                        Icon(Icons.Default.Map, contentDescription = "Open in Google Maps", modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Maps", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                        Column {
                            IconButton(
                                onClick = { onMoveBlock(block.id, true) },
                                enabled = idxInDay > 0,
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Move up")
                            }
                            IconButton(
                                onClick = { onMoveBlock(block.id, false) },
                                enabled = idxInDay < dayBlocks.lastIndex,
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Move down")
                            }
                            if (block.blockType == "place" && block.placeId.isNotBlank()) {
                                IconButton(
                                    onClick = { onRemoveNearbyPlace(block.placeId) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "Remove stop from plan",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StayAndBudgetSection(
    input: TripDraftInput,
    stays: List<StayOption>,
    budget: BudgetBreakdown,
    onSaveWishlist: () -> Unit
) {
    val context = LocalContext.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Budget Card
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("Estimated Total", style = MaterialTheme.typography.labelMedium)
                            Text("₹${budget.totalInr}", style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.primary)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Per Person (${input.totalTravelers})", style = MaterialTheme.typography.labelMedium)
                            Text("₹${budget.perPerson(input.totalTravelers)}", style = MaterialTheme.typography.headlineMedium)
                        }
                    }
                    val totalSafe = budget.totalInr.coerceAtLeast(1).toFloat()
                    BudgetBarRow("Main Transit (${input.fromCity} ↔ ${input.toCity})", budget.travelInr, budget.travelInr / totalSafe)
                    BudgetBarRow("Nearby Excursions (${budget.totalSideTripKm} km round trip)", budget.sideTripTravelInr, budget.sideTripTravelInr / totalSafe)
                    BudgetBarRow("Stay (${(input.days - 1).coerceAtLeast(1)} nights)", budget.stayInr, budget.stayInr / totalSafe)
                    BudgetBarRow("Food & Local Meals", budget.foodInr, budget.foodInr / totalSafe)
                    BudgetBarRow("Monument & Entry Tickets", budget.ticketsInr, budget.ticketsInr / totalSafe)
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Hotels & Homestays", style = MaterialTheme.typography.titleLarge)
                TextButton(onClick = onSaveWishlist) { Text("Save to Wishlist") }
            }
        }

        items(stays) { stay ->
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(stay.stayType, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                            Text(stay.name, style = MaterialTheme.typography.titleMedium)
                        }
                        Text("₹${stay.pricePerNightInr}/night", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    }
                    Text("★ ${stay.rating} • ${stay.locationNote}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("${stay.sourceLabel} • ${stay.lastUpdated}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Button(onClick = { openExternalUrl(context, stay.bookingUrl) }) {
                            Text(stay.bookingLabel)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BudgetBarRow(label: String, amountInr: Int, fraction: Float) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodySmall)
            Text("₹$amountInr", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        }
        LinearProgressIndicator(
            progress = { fraction.coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(MaterialTheme.shapes.small)
        )
    }
}
