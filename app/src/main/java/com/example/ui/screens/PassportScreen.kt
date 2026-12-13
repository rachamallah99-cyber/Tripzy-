package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.IndiaTravelCatalog
import com.example.data.YatraStrings
import com.example.model.IndianRegion
import com.example.model.InterestCategory
import com.example.model.PassportEntry
import com.example.model.PlaceDetail
import com.example.model.UiState
import com.example.ui.components.AddPassportStampDialog
import com.example.ui.components.IndiaPassportMapCard
import com.example.ui.components.PassportBookSection
import com.example.ui.components.PassportMemoryDialog
import com.example.ui.components.PlacePhotoVerificationDialog
import com.example.viewmodel.YatraViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PassportScreen(
    strings: YatraStrings,
    viewModel: YatraViewModel,
    onExploreState: (String) -> Unit,
    onOpenPlaceDetail: (PlaceDetail) -> Unit = {}
) {
    val context = LocalContext.current
    val profileState by viewModel.userProfileState.collectAsStateWithLifecycle()
    val entriesState by viewModel.passportEntriesState.collectAsStateWithLifecycle()
    val allPlaces by viewModel.allPlaces.collectAsStateWithLifecycle()
    val verificationState by viewModel.photoVerificationState.collectAsStateWithLifecycle()

    val profile = (profileState as? UiState.Success)?.data
    val visitedStates = profile?.visitedStates ?: emptyList()
    val wishlistStates = profile?.wishlistStates ?: emptyList()
    val entries = (entriesState as? UiState.Success)?.data ?: emptyList()

    var selectedRegion by remember { mutableStateOf(IndiaTravelCatalog.allRegions.first()) }
    var showAddStampDialog by remember { mutableStateOf(false) }
    var activeMemoryEntry by remember { mutableStateOf<PassportEntry?>(null) }
    var placeVerifyTarget by remember { mutableStateOf<PlaceDetail?>(null) }
    var stateVerifyTarget by remember { mutableStateOf<IndianRegion?>(null) }

    val totalRegions = IndiaTravelCatalog.allRegions.size // 36 States & UTs
    val progressPct = ((visitedStates.size.toFloat() / totalRegions.toFloat()) * 100f).toInt()

    val earnedBadges = remember(visitedStates, entries) {
        buildList {
            if ("TN" in visitedStates) add("Dravidian Trail")
            if ("AN" in visitedStates || "LD" in visitedStates) add("Island Voyager")
            if (visitedStates.count { it in setOf("TN", "KL", "KA", "AP", "TG", "PY") } >= 3) add("South India Explorer")
            if (visitedStates.count { it in setOf("UK", "HP", "JK", "LA", "SK", "AR") } >= 2) add("Himalayan Voyager")
            if (entries.size >= 4) add("First Paper Filled (4/4)")
            if (visitedStates.size >= 10) add("Pan-India Yatri")
            if (isEmpty()) add("First Stamp Ready")
        }
    }

    val exploreNext = remember(visitedStates) {
        IndiaTravelCatalog.allRegions.filter { it.code !in visitedStates }.take(6)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Passport Banner + Progress
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(155.dp)
                    .clip(MaterialTheme.shapes.large)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_passport_banner),
                    contentDescription = "Tripzy Travel Passport",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.25f), Color.Black.copy(alpha = 0.82f))
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        strings.passportProgressTitle,
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White
                    )
                    Text(
                        "${visitedStates.size} of $totalRegions States & UTs ($progressPct%) • ${entries.size} Passport Stamps • ${allPlaces.size} Destinations Mapped",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.92f)
                    )
                }
            }
        }

        // Exact Divided India State & UT Map with User Zoom & Photo-Verified Green/Red Marks
        item {
            IndiaPassportMapCard(
                regions = IndiaTravelCatalog.allRegions,
                allPlaces = allPlaces,
                visitedStates = visitedStates,
                wishlistStates = wishlistStates,
                passportEntries = entries,
                selectedRegion = selectedRegion,
                onSelectRegion = { selectedRegion = it },
                onToggleVisited = { region ->
                    if (region.code in visitedStates) {
                        viewModel.unmarkStateVisited(region.code)
                    } else {
                        viewModel.resetPhotoVerification()
                        stateVerifyTarget = region
                    }
                },
                onToggleWishlist = { viewModel.toggleWishlistState(it.code) },
                onMarkPlaceVisited = { spot ->
                    val alreadyStamped = entries.any {
                        it.placeId == spot.id || it.placeName.equals(spot.name, ignoreCase = true)
                    }
                    if (alreadyStamped) {
                        viewModel.notifyMessage("${spot.name} is already verified & stamped!")
                    } else {
                        viewModel.resetPhotoVerification()
                        placeVerifyTarget = spot
                    }
                },
                onMarkPlaceUnvisited = { viewModel.markPlaceUnvisited(it) },
                onExplore = { onExploreState(selectedRegion.code) },
                onSelectPlace = onOpenPlaceDetail
            )
        }

        // Tactile Multi-Page Passport Book (4 Compartments per Paper)
        item {
            PassportBookSection(
                entries = entries,
                allPlaces = allPlaces,
                onStampHereClick = {
                    viewModel.resetPhotoVerification()
                    showAddStampDialog = true
                },
                onOpenMemory = { activeMemoryEntry = it }
            )
        }

        // Earned Badges
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Badges Unlocked", style = MaterialTheme.typography.titleMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    earnedBadges.forEach { badge ->
                        AssistChip(
                            onClick = {},
                            leadingIcon = {
                                Icon(
                                    Icons.Default.MilitaryTech,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            },
                            label = { Text(badge) }
                        )
                    }
                }
            }
        }

        // What to Explore Next
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(strings.whatToExploreNext, style = MaterialTheme.typography.titleLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(exploreNext, key = { it.code }) { region ->
                        Surface(
                            modifier = Modifier
                                .width(185.dp)
                                .clickable { onExploreState(region.code) },
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    "${region.code} • ${region.zone}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                Text(region.name, style = MaterialTheme.typography.titleSmall)
                                Text(region.highlightTag, style = MaterialTheme.typography.bodySmall, maxLines = 2)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddStampDialog) {
        AddPassportStampDialog(
            defaultStateCode = selectedRegion.code,
            allPlaces = allPlaces,
            verificationState = verificationState,
            onVerifyPhoto = { uri, placeName, city, stateName, categoryLabel ->
                viewModel.verifyPlacePhoto(context, uri, placeName, city, stateName, categoryLabel)
            },
            onResetVerification = { viewModel.resetPhotoVerification() },
            onDismiss = {
                viewModel.resetPhotoVerification()
                showAddStampDialog = false
            },
            onSave = { placeId, placeName, stateCode, visitDate, note, photoLabel ->
                viewModel.logPassportVisit(placeId, placeName, stateCode, visitDate, note, photoLabel)
                viewModel.resetPhotoVerification()
                showAddStampDialog = false
            }
        )
    }

    placeVerifyTarget?.let { spot ->
        PlacePhotoVerificationDialog(
            title = "Verify Photo to Mark Visited",
            subtitle = "Upload a photo of ${spot.name}. Only verified photos unlock marking visited and creating a Passport stamp.",
            initialPlace = spot,
            selectablePlaces = listOf(spot),
            verificationState = verificationState,
            confirmButtonLabel = "Create Stamp & Mark Visited ✓",
            onVerifyPhoto = { uri, target ->
                viewModel.verifyPlacePhoto(
                    context = context,
                    photoUri = uri,
                    placeName = target.name,
                    city = target.city,
                    stateName = target.stateName,
                    categoryLabel = target.category.label
                )
            },
            onResetVerification = { viewModel.resetPhotoVerification() },
            onDismiss = {
                viewModel.resetPhotoVerification()
                placeVerifyTarget = null
            },
            onConfirmVerified = { selectedSpot, visitDate, note, verifiedPhotoLabel ->
                viewModel.markPlaceVisitedVerified(selectedSpot, visitDate, note, verifiedPhotoLabel)
                viewModel.resetPhotoVerification()
                placeVerifyTarget = null
            }
        )
    }

    stateVerifyTarget?.let { region ->
        val regionPlaces = remember(allPlaces, region.code) {
            val matches = allPlaces.filter { it.stateCode == region.code }
            if (matches.isNotEmpty()) {
                matches
            } else {
                listOf(
                    PlaceDetail(
                        id = "${region.code.lowercase()}_landmark",
                        name = "${region.capital} Landmark",
                        city = region.capital,
                        stateCode = region.code,
                        stateName = region.name,
                        category = InterestCategory.HERITAGE,
                        lat = 20.5,
                        lng = 78.9,
                        photoRes = R.drawable.img_hero_yatra,
                        photoCredit = "Wikipedia / Wikimedia Commons",
                        sourceLabel = "State Verification",
                        lastUpdated = "2026-12-13",
                        historySummary = region.highlightTag,
                        legendNote = null,
                        timings = "Open",
                        bestTimeToVisit = "Anytime",
                        entryFeeInr = 0,
                        entryFeeNote = "",
                        bestSeason = region.bestSeason,
                        timeNeededMins = 90,
                        distanceFromHubKm = 0,
                        howToReach = "",
                        safetyTips = ""
                    )
                )
            }
        }
        PlacePhotoVerificationDialog(
            title = "Verify State Visit: ${region.name}",
            subtitle = "To mark ${region.name} (${region.code}) completely visited, upload and verify a photo of one landmark in this state.",
            initialPlace = regionPlaces.first(),
            selectablePlaces = regionPlaces,
            verificationState = verificationState,
            confirmButtonLabel = "Mark State Completed ✓",
            onVerifyPhoto = { uri, target ->
                viewModel.verifyPlacePhoto(
                    context = context,
                    photoUri = uri,
                    placeName = target.name,
                    city = target.city,
                    stateName = target.stateName,
                    categoryLabel = target.category.label
                )
            },
            onResetVerification = { viewModel.resetPhotoVerification() },
            onDismiss = {
                viewModel.resetPhotoVerification()
                stateVerifyTarget = null
            },
            onConfirmVerified = { selectedSpot, visitDate, note, verifiedPhotoLabel ->
                viewModel.markStateVisitedVerified(
                    stateCode = region.code,
                    verifiedPlace = selectedSpot,
                    visitDate = visitDate,
                    note = note,
                    verifiedPhotoLabel = verifiedPhotoLabel
                )
                viewModel.resetPhotoVerification()
                stateVerifyTarget = null
            }
        )
    }

    activeMemoryEntry?.let { entry ->
        PassportMemoryDialog(
            entry = entry,
            allPlaces = allPlaces,
            onDismiss = { activeMemoryEntry = null },
            onOpenPlaceGuide = { place ->
                activeMemoryEntry = null
                onOpenPlaceDetail(place)
            }
        )
    }
}

