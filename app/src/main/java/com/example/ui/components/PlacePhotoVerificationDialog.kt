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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.WikiMediaPhoto
import com.example.data.WikipediaPhotoResolver
import com.example.firebase.PhotoVerificationUiState
import com.example.model.PlaceDetail
import com.example.ui.theme.VisitedEmerald

@Composable
fun PlacePhotoVerificationDialog(
    title: String,
    subtitle: String,
    initialPlace: PlaceDetail,
    selectablePlaces: List<PlaceDetail>,
    verificationState: PhotoVerificationUiState,
    confirmButtonLabel: String,
    onVerifyPhoto: (uri: Uri, targetPlace: PlaceDetail) -> Unit,
    onResetVerification: () -> Unit,
    onDismiss: () -> Unit,
    onConfirmVerified: (selectedPlace: PlaceDetail, visitDate: String, note: String, verifiedPhotoLabel: String) -> Unit
) {
    BackHandler(onBack = onDismiss)

    val placeChoices = remember(initialPlace, selectablePlaces) {
        (listOf(initialPlace) + selectablePlaces).distinctBy { it.id }
    }
    var selectedPlace by remember(initialPlace.id) { mutableStateOf(initialPlace) }
    var pickedPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var visitDate by remember { mutableStateOf(todayIsoDate()) }
    var note by remember(selectedPlace.id) {
        mutableStateOf("Verified visit at ${selectedPlace.name}, ${selectedPlace.city}.")
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            pickedPhotoUri = uri
            onVerifyPhoto(uri, selectedPlace)
        }
    }

    val verifiedResult = (verificationState as? PhotoVerificationUiState.Verified)?.result

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    Icons.Default.VerifiedUser,
                    contentDescription = null,
                    tint = if (verifiedResult != null) VisitedEmerald else MaterialTheme.colorScheme.primary
                )
                Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 500.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (placeChoices.size > 1) {
                    Text(
                        text = "Select the place shown in your photo:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(placeChoices, key = { it.id }) { spot ->
                            FilterChip(
                                selected = selectedPlace.id == spot.id,
                                onClick = {
                                    if (selectedPlace.id != spot.id) {
                                        selectedPlace = spot
                                        pickedPhotoUri = null
                                        onResetVerification()
                                    }
                                },
                                label = { Text("${spot.name} (${spot.city})", maxLines = 1) },
                                modifier = Modifier.testTag("verify_place_chip_${spot.id}")
                            )
                        }
                    }
                }

                // Target Place Card
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = selectedPlace.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${selectedPlace.city}, ${selectedPlace.stateName} (${selectedPlace.stateCode}) • ${selectedPlace.category.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Uploaded Photo Preview (if picked)
                pickedPhotoUri?.let { uri ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Your Uploaded Photo",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        AsyncImage(
                            model = uri,
                            contentDescription = "Uploaded photo for ${selectedPlace.name}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(145.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                    }
                }

                // Live Gemini Vision Verification Status + Mismatch Reference Photo
                PlaceVerificationStatusCard(
                    targetPlace = selectedPlace,
                    verificationState = verificationState,
                    onRetrySamePhoto = {
                        pickedPhotoUri?.let { uri -> onVerifyPhoto(uri, selectedPlace) }
                    }
                )

                // Upload / Re-upload Button (Zero-permission Android Photo Picker)
                OutlinedButton(
                    onClick = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    enabled = verificationState !is PhotoVerificationUiState.Verifying,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("verify_upload_photo_button")
                ) {
                    Icon(Icons.Default.AddAPhoto, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = when (verificationState) {
                            is PhotoVerificationUiState.Mismatch -> "Upload Matching Photo"
                            is PhotoVerificationUiState.Verified -> "Choose Different Photo"
                            is PhotoVerificationUiState.Verifying -> "Verifying Photo..."
                            else -> "Upload Place Photo to Verify"
                        }
                    )
                }

                if (verifiedResult != null) {
                    OutlinedTextField(
                        value = visitDate,
                        onValueChange = { if (it.length <= 30) visitDate = it },
                        label = { Text("Visit Completion Date") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = note,
                        onValueChange = { if (it.length <= 400) note = it },
                        label = { Text("Passport Stamp Memory Note") },
                        minLines = 2,
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (verifiedResult != null) {
                        onConfirmVerified(
                            selectedPlace,
                            visitDate.trim().ifBlank { todayIsoDate() },
                            note.trim(),
                            verifiedResult.savedPhotoLabel
                        )
                    }
                },
                enabled = verifiedResult != null,
                colors = ButtonDefaults.buttonColors(
                    containerColor = VisitedEmerald,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("verify_confirm_done_button")
            ) {
                Text(confirmButtonLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun PlaceVerificationStatusCard(
    targetPlace: PlaceDetail,
    verificationState: PhotoVerificationUiState,
    onRetrySamePhoto: () -> Unit = {}
) {
    var resolvedWikiPhoto by remember(targetPlace.id, targetPlace.name) {
        mutableStateOf<WikiMediaPhoto?>(WikipediaPhotoResolver.getCached(targetPlace.id))
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        when (verificationState) {
            is PhotoVerificationUiState.Idle -> {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.PhotoCamera,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Upload a photo of ${targetPlace.name}. We will verify the landmark before marking it done or creating a stamp.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            is PhotoVerificationUiState.Verifying -> {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("photo_verifying_indicator")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.5.dp)
                        Column {
                            Text(
                                text = "Verifying photo with Gemini Vision...",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Checking if your photo matches ${verificationState.targetPlaceName}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }

            is PhotoVerificationUiState.Verified -> {
                val res = verificationState.result
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = VisitedEmerald.copy(alpha = 0.14f),
                    border = BorderStroke(1.2.dp, VisitedEmerald),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("photo_verified_match_banner")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.Verified, contentDescription = null, tint = VisitedEmerald)
                            Text(
                                text = "Verified Match (${res.confidencePercent}%)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = VisitedEmerald
                            )
                        }
                        Text(
                            text = "Detected: ${res.detectedSubject}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = res.reason,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            is PhotoVerificationUiState.Mismatch -> {
                val res = verificationState.result
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f),
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("photo_mismatch_banner")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            Text(
                                text = "Not Matching — ${targetPlace.name}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                        Text(
                            text = "Your uploaded image shows: ${res.detectedSubject}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Text(
                            text = "${res.reason} Please upload a matching photo of ${targetPlace.name} to mark it done or create a stamp.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }

                // Mandatory Reference Picture of the Correct Place when Not Matching
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary),
                    tonalElevation = 2.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("mismatch_correct_reference_picture_card")
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Default.ImageSearch,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Correct Reference Picture: ${targetPlace.name}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        PlacePhotoImage(
                            place = targetPlace,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(RoundedCornerShape(8.dp)),
                            onResolvedPhoto = { resolvedWikiPhoto = it }
                        )
                        Text(
                            text = resolvedWikiPhoto?.let {
                                "${targetPlace.city}, ${targetPlace.stateName} • Reference: ${it.articleTitle} (Wikipedia / Wikimedia)"
                            } ?: "${targetPlace.city}, ${targetPlace.stateName} • Reference view for ${targetPlace.name}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            is PhotoVerificationUiState.Error -> {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("photo_verification_error_banner")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Verification Failed",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Text(
                            text = verificationState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        TextButton(onClick = onRetrySamePhoto) {
                            Text("Retry Verification")
                        }
                    }
                }
            }
        }
    }
}
