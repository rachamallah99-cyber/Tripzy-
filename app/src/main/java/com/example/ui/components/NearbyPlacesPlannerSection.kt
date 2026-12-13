package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.NearbyDiscoverySummary
import com.example.model.BudgetBreakdown
import com.example.model.PlaceDetail
import com.example.model.TripDraftInput
import com.example.ui.theme.VisitedEmerald

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NearbyPlanPreviewCard(
    input: TripDraftInput,
    summary: NearbyDiscoverySummary,
    budget: BudgetBreakdown,
    plannedPlaceIds: Set<String>,
    onAddToPlan: (PlaceDetail) -> Unit,
    onRemoveFromPlan: (String) -> Unit,
    onOpenPlace: (String) -> Unit
) {
    var previewRadiusKm by remember(input.days) {
        mutableIntStateOf(if (input.days <= 2) 50 else 200)
    }

    val displayedStops = remember(previewRadiusKm, summary) {
        when (previewRadiusKm) {
            50 -> summary.placesWithin50Km
            100 -> summary.placesWithin100Km
            else -> summary.placesWithin200Km
        }
    }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.3f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("nearby_plan_preview_card")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Nearby Spots Around ${input.toCity} (Up to 200 km)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.CenterVertically)
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.primary
                ) {
                    Text(
                        text = "Est. Total: ₹${budget.totalInr} • ${budget.totalSideTripKm} km Local RT",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }

            Text(
                text = "Found ${summary.placesWithin50Km.size} spots ≤50 km, ${summary.placesWithin100Km.size} spots ≤100 km, and ${summary.placesWithin200Km.size} spots ≤200 km. Tap + Add to include any spot—its round-trip distance & budget updates automatically.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    FilterChip(
                        selected = previewRadiusKm == 50,
                        onClick = { previewRadiusKm = 50 },
                        label = { Text("≤50 km (${summary.placesWithin50Km.size})") },
                        modifier = Modifier.testTag("preview_filter_50km")
                    )
                }
                item {
                    FilterChip(
                        selected = previewRadiusKm == 100,
                        onClick = { previewRadiusKm = 100 },
                        label = { Text("≤100 km (${summary.placesWithin100Km.size})") },
                        modifier = Modifier.testTag("preview_filter_100km")
                    )
                }
                item {
                    FilterChip(
                        selected = previewRadiusKm == 200,
                        onClick = { previewRadiusKm = 200 },
                        label = { Text("≤200 km (${summary.placesWithin200Km.size})") },
                        modifier = Modifier.testTag("preview_filter_200km")
                    )
                }
            }

            if (displayedStops.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(displayedStops.take(25), key = { it.place.id }) { stop ->
                        val isInPlan = stop.place.id in plannedPlaceIds
                        val ticketTotal = stop.place.entryFeeInr * input.totalTravelers
                        val estAddedInr = stop.estimatedRoundTripCabInr + ticketTotal
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 1.dp,
                            modifier = Modifier.width(210.dp)
                        ) {
                            Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(74.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                ) {
                                    PlacePhotoImage(
                                        place = stop.place,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Surface(
                                        color = Color.Black.copy(alpha = 0.72f),
                                        shape = RoundedCornerShape(5.dp),
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(5.dp)
                                    ) {
                                        Text(
                                            text = "${stop.distanceKm} km (${stop.roundTripKm} km RT)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = stop.place.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (estAddedInr > 0) "+₹$estAddedInr est. round-trip • ${stop.place.category.label}"
                                    else "In ${input.toCity} • ${stop.place.category.label}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Button(
                                        onClick = {
                                            if (isInPlan) onRemoveFromPlan(stop.place.id)
                                            else onAddToPlan(stop.place)
                                        },
                                        colors = if (isInPlan) ButtonDefaults.buttonColors(
                                            containerColor = VisitedEmerald,
                                            contentColor = Color.White
                                        ) else ButtonDefaults.buttonColors(),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("preview_add_to_plan_${stop.place.id}")
                                    ) {
                                        Icon(
                                            if (isInPlan) Icons.Default.Check else Icons.Default.Add,
                                            contentDescription = null,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            if (isInPlan) "In Plan ✓" else "Add to Plan",
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = { onOpenPlace(stop.place.id) },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Text("Info", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NearbySurroundingPlacesPlannerSection(
    input: TripDraftInput,
    summary: NearbyDiscoverySummary,
    budget: BudgetBreakdown,
    plannedPlaceIds: Set<String>,
    onAddToPlan: (PlaceDetail) -> Unit,
    onRemoveFromPlan: (String) -> Unit,
    onOpenPlace: (String) -> Unit
) {
    var selectedRadiusKm by remember(input.days) {
        mutableIntStateOf(200)
    }

    val displayedStops = remember(selectedRadiusKm, summary) {
        when (selectedRadiusKm) {
            50 -> summary.placesWithin50Km
            100 -> summary.placesWithin100Km
            else -> summary.placesWithin200Km
        }
    }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("nearby_surrounding_planner_section")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Nearby Places Up to 200 km",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.CenterVertically)
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = VisitedEmerald.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = "${displayedStops.size} Spots • ≤$selectedRadiusKm km",
                        style = MaterialTheme.typography.labelSmall,
                        color = VisitedEmerald,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }

            Text(
                text = "From ${input.toCity}: ${summary.placesWithin50Km.size} spots ≤50 km, ${summary.placesWithin100Km.size} spots ≤100 km, ${summary.placesWithin200Km.size} spots ≤200 km. Plan Total: ₹${budget.totalInr} (incl. ${budget.totalSideTripKm} km round-trip excursions = ₹${budget.sideTripTravelInr}).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = selectedRadiusKm == 50,
                        onClick = { selectedRadiusKm = 50 },
                        leadingIcon = { Icon(Icons.Default.NearMe, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("≤50 km (${summary.placesWithin50Km.size})") },
                        modifier = Modifier.testTag("nearby_filter_50km")
                    )
                }
                item {
                    FilterChip(
                        selected = selectedRadiusKm == 100,
                        onClick = { selectedRadiusKm = 100 },
                        leadingIcon = { Icon(Icons.Default.Explore, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("≤100 km (${summary.placesWithin100Km.size})") },
                        modifier = Modifier.testTag("nearby_filter_100km")
                    )
                }
                item {
                    FilterChip(
                        selected = selectedRadiusKm == 200,
                        onClick = { selectedRadiusKm = 200 },
                        leadingIcon = { Icon(Icons.Default.DirectionsCar, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("≤200 km (${summary.placesWithin200Km.size})") },
                        modifier = Modifier.testTag("nearby_filter_200km")
                    )
                }
            }

            if (displayedStops.isEmpty()) {
                Text(
                    text = "No extra catalog spots within $selectedRadiusKm km of ${input.toCity}. Try the 200 km range or add a spot in Explore.",
                    style = MaterialTheme.typography.bodySmall
                )
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(displayedStops, key = { it.place.id }) { stop ->
                        val isInPlan = stop.place.id in plannedPlaceIds
                        val ticketTotal = stop.place.entryFeeInr * input.totalTravelers
                        val estAddedInr = stop.estimatedRoundTripCabInr + ticketTotal
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 2.dp,
                            modifier = Modifier.width(255.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(100.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                ) {
                                    PlacePhotoImage(
                                        place = stop.place,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Surface(
                                        color = Color.Black.copy(alpha = 0.72f),
                                        shape = RoundedCornerShape(6.dp),
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(6.dp)
                                    ) {
                                        Text(
                                            text = "${stop.distanceKm} km (${stop.roundTripKm} km RT)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    Surface(
                                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.94f),
                                        shape = RoundedCornerShape(6.dp),
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(6.dp)
                                    ) {
                                        Text(
                                            text = stop.bandLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }

                                Text(
                                    text = stop.place.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${stop.place.city} • ${stop.place.category.label}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                    maxLines = 1
                                )
                                Text(
                                    text = if (estAddedInr > 0) {
                                        "Round trip: ${stop.roundTripKm} km • Est. +₹${stop.estimatedRoundTripCabInr} cab" +
                                            if (ticketTotal > 0) " + ₹$ticketTotal entry" else ""
                                    } else {
                                        "Inside ${input.toCity} • ₹$ticketTotal entry"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 2
                                )
                                Text(
                                    text = "Open: ${stop.place.timings}",
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )

                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Button(
                                        onClick = {
                                            if (isInPlan) onRemoveFromPlan(stop.place.id)
                                            else onAddToPlan(stop.place)
                                        },
                                        colors = if (isInPlan) ButtonDefaults.buttonColors(
                                            containerColor = VisitedEmerald,
                                            contentColor = Color.White
                                        ) else ButtonDefaults.buttonColors(),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("nearby_add_to_plan_${stop.place.id}")
                                    ) {
                                        Icon(
                                            if (isInPlan) Icons.Default.Check else Icons.Default.Add,
                                            contentDescription = null,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            if (isInPlan) "Added ✓" else "Add to Plan",
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = { onOpenPlace(stop.place.id) },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Text("Details", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
