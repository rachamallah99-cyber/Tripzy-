package com.example.ui.components

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.IndiaTravelCatalog
import com.example.firebase.PhotoVerificationUiState
import com.example.model.InterestCategory
import com.example.model.PassportEntry
import com.example.model.PlaceDetail
import com.example.ui.theme.VisitedEmerald
import java.io.File

@Composable
fun PassportStampPhoto(
    entry: PassportEntry,
    allPlaces: List<PlaceDetail>,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val localFile = remember(entry.photoLabel, context) {
        if (entry.photoLabel.startsWith("local:")) {
            val fileName = entry.photoLabel.removePrefix("local:").trim()
            val candidate = File(File(context.filesDir, "passport_photos"), fileName)
            if (candidate.exists()) candidate else null
        } else {
            null
        }
    }

    if (localFile != null) {
        AsyncImage(
            model = localFile,
            contentDescription = entry.placeName,
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
    } else {
        val matchedPlace = remember(entry.placeId, entry.placeName, entry.stateCode, allPlaces) {
            allPlaces.firstOrNull { it.id == entry.placeId }
                ?: allPlaces.firstOrNull { it.name.equals(entry.placeName, ignoreCase = true) }
                ?: PlaceDetail(
                    id = entry.placeId.ifBlank { entry.placeName.lowercase() },
                    name = entry.placeName,
                    city = IndiaTravelCatalog.allRegions.firstOrNull { it.code == entry.stateCode }?.capital ?: "India",
                    stateCode = entry.stateCode,
                    stateName = IndiaTravelCatalog.allRegions.firstOrNull { it.code == entry.stateCode }?.name ?: "India",
                    category = InterestCategory.HERITAGE,
                    lat = 20.5,
                    lng = 78.9,
                    photoRes = R.drawable.img_hero_yatra,
                    photoCredit = "Wikipedia / Wikimedia Commons",
                    sourceLabel = "Passport Memory",
                    lastUpdated = entry.visitDate,
                    historySummary = entry.note,
                    legendNote = null,
                    timings = "Open",
                    bestTimeToVisit = "Anytime",
                    entryFeeInr = 0,
                    entryFeeNote = "",
                    bestSeason = "",
                    timeNeededMins = 60,
                    distanceFromHubKm = 0,
                    howToReach = "",
                    safetyTips = ""
                )
        }
        PlacePhotoImage(
            place = matchedPlace,
            modifier = modifier
        )
    }
}

@Composable
fun PassportMemoryDialog(
    entry: PassportEntry,
    allPlaces: List<PlaceDetail>,
    onDismiss: () -> Unit,
    onOpenPlaceGuide: (PlaceDetail) -> Unit
) {
    val context = LocalContext.current
    BackHandler(onBack = onDismiss)
    val stateName = remember(entry.stateCode) {
        IndiaTravelCatalog.allRegions.firstOrNull { it.code == entry.stateCode }?.name ?: entry.stateCode
    }
    val matchedPlace = remember(entry.placeId, entry.placeName, allPlaces) {
        allPlaces.firstOrNull { it.id == entry.placeId }
            ?: allPlaces.firstOrNull { it.name.equals(entry.placeName, ignoreCase = true) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.Approval, contentDescription = null, tint = VisitedEmerald)
                Text(entry.placeName, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                        .clip(RoundedCornerShape(14.dp))
                ) {
                    PassportStampPhoto(
                        entry = entry,
                        allPlaces = allPlaces,
                        modifier = Modifier.fillMaxSize()
                    )
                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.92f),
                        border = BorderStroke(2.5.dp, VisitedEmerald),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(10.dp)
                            .rotate(-10f)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                "STAMPED",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = VisitedEmerald
                            )
                            Text(
                                "${entry.stateCode} • ${entry.visitDate}",
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = VisitedEmerald
                            )
                        }
                    }
                }

                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            "State / UT: $stateName (${entry.stateCode})",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            "Completion Date: ${entry.visitDate}",
                            style = MaterialTheme.typography.labelMedium,
                            color = VisitedEmerald,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = entry.note.ifBlank { "A treasured Tripzy stop pasted into your India Travel Passport." },
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (matchedPlace != null) {
                        OutlinedButton(
                            onClick = { onOpenPlaceGuide(matchedPlace) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Explore, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Place Guide")
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            shareTextViaChooser(
                                context,
                                "My Tripzy Passport Stamp",
                                "Passport Stamp Unlocked!\nPlace: ${entry.placeName} ($stateName)\nCompleted: ${entry.visitDate}\nMemory: ${entry.note}"
                            )
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Share")
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun AddPassportStampDialog(
    defaultStateCode: String,
    allPlaces: List<PlaceDetail>,
    verificationState: PhotoVerificationUiState,
    onVerifyPhoto: (uri: Uri, placeName: String, city: String, stateName: String, categoryLabel: String) -> Unit,
    onResetVerification: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (placeId: String, placeName: String, stateCode: String, visitDate: String, note: String, photoLabel: String) -> Unit
) {
    BackHandler(onBack = onDismiss)

    var searchQuery by remember { mutableStateOf("") }
    var selectedPlaceId by remember { mutableStateOf("") }
    var placeName by remember { mutableStateOf("") }
    var stateCode by remember { mutableStateOf(defaultStateCode) }
    var visitDate by remember { mutableStateOf(todayIsoDate()) }
    var note by remember { mutableStateOf("") }
    var pickedPhotoUri by remember { mutableStateOf<Uri?>(null) }

    val quickSuggestions = remember(allPlaces, stateCode, searchQuery) {
        val q = searchQuery.trim()
        if (q.isNotBlank()) {
            allPlaces.filter {
                it.name.contains(q, ignoreCase = true) ||
                    it.city.contains(q, ignoreCase = true) ||
                    it.stateCode.equals(q, ignoreCase = true)
            }.take(12)
        } else {
            allPlaces.filter { it.stateCode == stateCode }.take(12)
        }
    }

    val matchedRegion = remember(stateCode) {
        IndiaTravelCatalog.allRegions.firstOrNull { it.code.equals(stateCode.trim(), ignoreCase = true) }
    }

    val targetPlace = remember(selectedPlaceId, placeName, stateCode, matchedRegion, allPlaces) {
        allPlaces.firstOrNull { it.id == selectedPlaceId }
            ?: allPlaces.firstOrNull { it.name.equals(placeName.trim(), ignoreCase = true) }
            ?: PlaceDetail(
                id = selectedPlaceId.ifBlank {
                    placeName.trim().lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "custom_place" }
                },
                name = placeName.trim().ifBlank { "Destination" },
                city = matchedRegion?.capital ?: "India",
                stateCode = stateCode.trim().ifBlank { "TN" },
                stateName = matchedRegion?.name ?: stateCode.trim().ifBlank { "India" },
                category = InterestCategory.HERITAGE,
                lat = 20.5,
                lng = 78.9,
                photoRes = R.drawable.img_hero_yatra,
                photoCredit = "Wikipedia / Wikimedia Commons",
                sourceLabel = "Passport Verification",
                lastUpdated = visitDate,
                historySummary = note,
                legendNote = null,
                timings = "Open",
                bestTimeToVisit = "Anytime",
                entryFeeInr = 0,
                entryFeeNote = "",
                bestSeason = "",
                timeNeededMins = 60,
                distanceFromHubKm = 0,
                howToReach = "",
                safetyTips = ""
            )
    }

    val verifiedResult = (verificationState as? PhotoVerificationUiState.Verified)?.result

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            pickedPhotoUri = uri
            onVerifyPhoto(
                uri,
                targetPlace.name,
                targetPlace.city,
                targetPlace.stateName,
                targetPlace.category.label
            )
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Verify & Paste Stamp") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 490.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("Search ${allPlaces.size} India Spots") },
                    placeholder = { Text("e.g., Taj Mahal, Hampi, Madurai...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (quickSuggestions.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(quickSuggestions, key = { it.id }) { spot ->
                            FilterChip(
                                selected = selectedPlaceId == spot.id,
                                onClick = {
                                    if (selectedPlaceId != spot.id) {
                                        pickedPhotoUri = null
                                        onResetVerification()
                                    }
                                    selectedPlaceId = spot.id
                                    placeName = spot.name
                                    stateCode = spot.stateCode
                                    if (note.isBlank()) {
                                        note = "Explored ${spot.city}, ${spot.stateName} (${spot.category.label})."
                                    }
                                },
                                label = { Text("${spot.name} (${spot.stateCode})", maxLines = 1) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = placeName,
                    onValueChange = {
                        if (it.length <= 120) {
                            placeName = it
                            selectedPlaceId = ""
                            pickedPhotoUri = null
                            onResetVerification()
                        }
                    },
                    label = { Text("Destination Name *") },
                    placeholder = { Text("e.g., Meenakshi Amman Temple") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("stamp_place_name_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = stateCode,
                        onValueChange = {
                            stateCode = it.uppercase().take(3)
                            pickedPhotoUri = null
                            onResetVerification()
                        },
                        label = { Text("State") },
                        singleLine = true,
                        modifier = Modifier.weight(0.9f)
                    )
                    OutlinedTextField(
                        value = visitDate,
                        onValueChange = { if (it.length <= 30) visitDate = it },
                        label = { Text("Completion Date") },
                        singleLine = true,
                        modifier = Modifier.weight(1.5f)
                    )
                }

                if (placeName.trim().isNotEmpty()) {
                    pickedPhotoUri?.let { uri ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Your Uploaded Photo",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            AsyncImage(
                                model = uri,
                                contentDescription = "Uploaded stamp photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(120.dp)
                                    .clip(RoundedCornerShape(10.dp))
                            )
                        }
                    }

                    PlaceVerificationStatusCard(
                        targetPlace = targetPlace,
                        verificationState = verificationState,
                        onRetrySamePhoto = {
                            pickedPhotoUri?.let { uri ->
                                onVerifyPhoto(
                                    uri,
                                    targetPlace.name,
                                    targetPlace.city,
                                    targetPlace.stateName,
                                    targetPlace.category.label
                                )
                            }
                        }
                    )
                }

                OutlinedButton(
                    onClick = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    enabled = placeName.trim().isNotEmpty() && verificationState !is PhotoVerificationUiState.Verifying,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("stamp_upload_verify_photo_button")
                ) {
                    Icon(Icons.Default.AddAPhoto, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        when {
                            placeName.trim().isEmpty() -> "Enter Destination Name First"
                            verificationState is PhotoVerificationUiState.Mismatch -> "Upload Matching Photo *"
                            verifiedResult != null -> "Verified ✓ (Change Photo)"
                            verificationState is PhotoVerificationUiState.Verifying -> "Verifying Photo..."
                            else -> "Upload Place Photo to Verify *"
                        }
                    )
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { if (it.length <= 500) note = it },
                    label = { Text("Memorable Moment / Travel Notes") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (verifiedResult != null) {
                        val slug = selectedPlaceId.ifBlank {
                            placeName.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "custom" }
                        }
                        onSave(
                            slug,
                            placeName.trim(),
                            stateCode.trim().ifBlank { "TN" },
                            visitDate.trim().ifBlank { todayIsoDate() },
                            note.trim(),
                            verifiedResult.savedPhotoLabel
                        )
                    }
                },
                enabled = placeName.trim().isNotEmpty() && verifiedResult != null,
                colors = ButtonDefaults.buttonColors(
                    containerColor = VisitedEmerald,
                    contentColor = Color.White
                ),
                modifier = Modifier.testTag("confirm_paste_stamp_button")
            ) { Text("Paste Verified Stamp") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

