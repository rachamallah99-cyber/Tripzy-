package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.IndiaTravelCatalog
import com.example.data.YatraStrings
import com.example.model.*
import com.example.ui.components.PlacePhotoVerificationDialog
import com.example.ui.components.shareTextViaChooser
import com.example.viewmodel.YatraViewModel
import kotlin.math.roundToInt

@Composable
fun TripsScreen(
    strings: YatraStrings,
    viewModel: YatraViewModel,
    onOpenReportDialog: () -> Unit
) {
    val context = LocalContext.current
    val tripsState by viewModel.myTripsState.collectAsState()
    val reportsState by viewModel.myErrorReportsState.collectAsState()
    val selectedTripId by viewModel.selectedGroupTripId.collectAsState()
    val votesState by viewModel.selectedTripVotes.collectAsState()
    val expensesState by viewModel.selectedTripExpenses.collectAsState()
    val allPlaces by viewModel.allPlaces.collectAsStateWithLifecycle()
    val verificationState by viewModel.photoVerificationState.collectAsStateWithLifecycle()

    var activeFilter by remember { mutableStateOf("upcoming") } // upcoming, completed, wishlist, reports
    var inviteCodeInput by remember { mutableStateOf("") }

    // Expense dialog state
    var expenseTargetTrip by remember { mutableStateOf<TripPlan?>(null) }
    var verifyCompleteTrip by remember { mutableStateOf<TripPlan?>(null) }

    val isAdminUser = viewModel.currentUserEmail.equals("rachamalla.h99@gmail.com", ignoreCase = true)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(strings.groupTripsTitle, style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = inviteCodeInput,
                    onValueChange = { inviteCodeInput = it.uppercase().take(16) },
                    label = { Text("Enter Group Invite Code") },
                    placeholder = { Text("e.g. YTR48A2B") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("join_invite_code_input")
                )
                Button(
                    onClick = {
                        viewModel.joinTripByCode(inviteCodeInput)
                        inviteCodeInput = ""
                    },
                    enabled = inviteCodeInput.trim().length >= 4,
                    modifier = Modifier
                        .align(Alignment.CenterVertically)
                        .testTag("join_invite_code_button")
                ) {
                    Text(strings.joinTripBtn)
                }
            }
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(
                    listOf(
                        "upcoming" to "Upcoming",
                        "completed" to "Completed",
                        "wishlist" to "Wishlist",
                        "reports" to "Reports & Admin"
                    )
                ) { (key, label) ->
                    FilterChip(
                        selected = activeFilter == key,
                        onClick = { activeFilter = key },
                        label = { Text(label) },
                        modifier = Modifier.testTag("trips_filter_$key")
                    )
                }
            }
        }

        if (activeFilter == "reports") {
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Data Error Reports", style = MaterialTheme.typography.titleLarge)
                    Button(onClick = onOpenReportDialog) {
                        Text("New Report")
                    }
                }
            }
            when (val rState = reportsState) {
                is UiState.Loading -> item { CircularProgressIndicator() }
                is UiState.Error -> item {
                    Text(rState.message, color = MaterialTheme.colorScheme.error)
                }
                is UiState.Success -> {
                    if (rState.data.isEmpty()) {
                        item {
                            Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("No error reports submitted yet", style = MaterialTheme.typography.titleSmall)
                                    Text("Spot wrong train timings, fees, or road closures? Report them from any place or route.", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                    items(rState.data, key = { it.id }) { report ->
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 2.dp
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(report.targetName, style = MaterialTheme.typography.titleSmall)
                                    AssistChip(onClick = {}, label = { Text(report.status.uppercase()) })
                                }
                                Text("${report.issueType} (${report.targetType})", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                Text(report.details, style = MaterialTheme.typography.bodySmall)
                                if (isAdminUser) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        TextButton(onClick = { viewModel.updateReportStatus(report.id, "reviewed") }) { Text("Mark Reviewed") }
                                        TextButton(onClick = { viewModel.updateReportStatus(report.id, "resolved") }) { Text("Mark Resolved") }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            when (val tState = tripsState) {
                is UiState.Loading -> item { CircularProgressIndicator() }
                is UiState.Error -> item {
                    Text(tState.message, color = MaterialTheme.colorScheme.error)
                }
                is UiState.Success -> {
                    val filteredTrips = tState.data.filter { it.status == activeFilter }
                    if (filteredTrips.isEmpty()) {
                        item {
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(22.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Default.Luggage, contentDescription = null, modifier = Modifier.size(36.dp))
                                    Text("No $activeFilter trips yet", style = MaterialTheme.typography.titleMedium)
                                    Text("Build a plan in the Plan tab and tap 'Save Trip to Cloud' or join a friend's trip using their invite code.", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                    items(filteredTrips, key = { it.id }) { trip ->
                        val isExpanded = selectedTripId == trip.id
                        val votes = (votesState as? UiState.Success)?.data ?: emptyList()
                        val expenses = (expensesState as? UiState.Success)?.data ?: emptyList()

                        Card(
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(trip.title, style = MaterialTheme.typography.titleLarge)
                                        Text("${trip.startDate} • ${trip.days} Days • ${trip.travelMode}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.primaryContainer) {
                                        Text(
                                            text = trip.inviteCode,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }

                                Text("Members (${trip.memberNames.size}): ${trip.memberNames.joinToString(", ")}", style = MaterialTheme.typography.bodySmall)

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = {
                                            shareTextViaChooser(
                                                context,
                                                "Join my Tripzy group trip",
                                                "Join '${trip.title}' on Tripzy using invite code: ${trip.inviteCode}"
                                            )
                                        }
                                    ) {
                                        Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Invite")
                                    }
                                    if (trip.status != "completed") {
                                        OutlinedButton(
                                            onClick = {
                                                viewModel.resetPhotoVerification()
                                                verifyCompleteTrip = trip
                                            },
                                            modifier = Modifier.testTag("complete_and_stamp_trip_${trip.id}")
                                        ) {
                                            Icon(Icons.Default.Approval, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Complete & Stamp")
                                        }
                                    }
                                    Button(
                                        onClick = { viewModel.selectGroupTrip(if (isExpanded) null else trip.id) },
                                        modifier = Modifier.testTag("trip_collab_toggle_${trip.id}")
                                    ) {
                                        Text(if (isExpanded) "Hide Group" else "Vote & Split")
                                    }
                                }

                                if (isExpanded) {
                                    HorizontalDivider()
                                    GroupCollaborationPanel(
                                        trip = trip,
                                        currentUid = viewModel.currentUserId,
                                        votes = votes,
                                        expenses = expenses,
                                        onVote = { placeId, placeName, up -> viewModel.voteOnPlace(trip, placeId, placeName, up) },
                                        onAddExpenseClick = { expenseTargetTrip = trip }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    expenseTargetTrip?.let { trip ->
        AddExpenseDialog(
            onDismiss = { expenseTargetTrip = null },
            onAdd = { title, cat, amount ->
                viewModel.addExpense(trip, title, cat, amount)
                expenseTargetTrip = null
            }
        )
    }

    verifyCompleteTrip?.let { trip ->
        val tripPlaces = remember(allPlaces, trip.id) {
            val blockIds = trip.itineraryBlocks
                .filter { (it["blockType"] as? String) == "place" }
                .mapNotNull { (it["placeId"] as? String)?.takeIf { id -> id.isNotBlank() } }
                .toSet()
            val byBlocks = allPlaces.filter { it.id in blockIds }
            val byCityOrState = allPlaces.filter {
                it.city.contains(trip.toCity, ignoreCase = true) ||
                    it.stateCode.equals(trip.toStateCode, ignoreCase = true)
            }
            val combined = (byBlocks + byCityOrState).distinctBy { it.id }.take(12)
            if (combined.isNotEmpty()) {
                combined
            } else {
                val regionName = IndiaTravelCatalog.allRegions
                    .firstOrNull { it.code.equals(trip.toStateCode, ignoreCase = true) }?.name ?: trip.toStateCode
                listOf(
                    PlaceDetail(
                        id = "${trip.toCity.lowercase().replace(" ", "_")}_spot",
                        name = "${trip.toCity} Landmark",
                        city = trip.toCity,
                        stateCode = trip.toStateCode,
                        stateName = regionName,
                        category = InterestCategory.HERITAGE,
                        lat = 20.5,
                        lng = 78.9,
                        photoRes = R.drawable.img_hero_yatra,
                        photoCredit = "Wikipedia / Wikimedia Commons",
                        sourceLabel = "Trip Verification",
                        lastUpdated = trip.startDate,
                        historySummary = "Destination of ${trip.title}",
                        legendNote = null,
                        timings = "Open",
                        bestTimeToVisit = "Anytime",
                        entryFeeInr = 0,
                        entryFeeNote = "",
                        bestSeason = "",
                        timeNeededMins = 90,
                        distanceFromHubKm = 0,
                        howToReach = "",
                        safetyTips = ""
                    )
                )
            }
        }
        PlacePhotoVerificationDialog(
            title = "Verify Photo to Complete Trip",
            subtitle = "Upload a photo from ${trip.toCity} (${trip.toStateCode}) to verify your visit, complete '${trip.title}', and paste your stamp.",
            initialPlace = tripPlaces.first(),
            selectablePlaces = tripPlaces,
            verificationState = verificationState,
            confirmButtonLabel = "Complete & Stamp ✓",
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
                verifyCompleteTrip = null
            },
            onConfirmVerified = { selectedSpot, visitDate, note, verifiedPhotoLabel ->
                viewModel.completeTripWithVerifiedPhoto(trip, selectedSpot, visitDate, note, verifiedPhotoLabel)
                viewModel.resetPhotoVerification()
                verifyCompleteTrip = null
            }
        )
    }
}

@Composable
private fun GroupCollaborationPanel(
    trip: TripPlan,
    currentUid: String,
    votes: List<PlaceVote>,
    expenses: List<TripExpense>,
    onVote: (placeId: String, placeName: String, upvote: Boolean) -> Unit,
    onAddExpenseClick: () -> Unit
) {
    val candidatePlaces = remember(trip.toStateCode) {
        val stateMatches = IndiaTravelCatalog.allPlaces.filter { it.stateCode == trip.toStateCode }
        if (stateMatches.isNotEmpty()) stateMatches.take(4) else IndiaTravelCatalog.allPlaces.take(4)
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Vote on Places", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        candidatePlaces.forEach { place ->
            val voteDoc = votes.firstOrNull { it.placeId == place.id }
            val upCount = voteDoc?.upvoterUids?.size ?: 0
            val downCount = voteDoc?.downvoterUids?.size ?: 0
            val iUpvoted = voteDoc?.upvoterUids?.contains(currentUid) == true
            val iDownvoted = voteDoc?.downvoterUids?.contains(currentUid) == true

            Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.surfaceVariant) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(place.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { onVote(place.id, place.name, true) }) {
                            Icon(
                                Icons.Default.ThumbUp,
                                contentDescription = "Upvote",
                                tint = if (iUpvoted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text("$upCount", style = MaterialTheme.typography.labelMedium)
                        IconButton(onClick = { onVote(place.id, place.name, false) }) {
                            Icon(
                                Icons.Default.ThumbDown,
                                contentDescription = "Downvote",
                                tint = if (iDownvoted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text("$downCount", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Split Expenses", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            TextButton(onClick = onAddExpenseClick) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Add Expense")
            }
        }

        val totalSpent = expenses.sumOf { it.amountInr }
        val memberCount = trip.memberUids.size.coerceAtLeast(1)
        val perPersonShare = (totalSpent.toDouble() / memberCount).roundToInt()

        Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Total Group Spend: ₹$totalSpent • Equal Split ($memberCount members): ₹$perPersonShare / person", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                val paidByUidMap = expenses.groupBy { it.paidByUid }
                trip.memberUids.forEachIndexed { idx, uid ->
                    val name = trip.memberNames.getOrNull(idx) ?: "Member"
                    val paid = paidByUidMap[uid]?.sumOf { it.amountInr } ?: 0L
                    val net = paid - perPersonShare
                    val statusText = when {
                        net > 0 -> "gets back ₹$net"
                        net < 0 -> "owes ₹${-net}"
                        else -> "settled"
                    }
                    Text("• $name paid ₹$paid ($statusText)", style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        expenses.forEach { exp ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("${exp.title} (${exp.category}) • by ${exp.paidByName}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                Text("₹${exp.amountInr}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun AddExpenseDialog(
    onDismiss: () -> Unit,
    onAdd: (title: String, category: String, amountInr: Int) -> Unit
) {
    val categories = listOf("Travel", "Stay", "Food", "Tickets", "Other")
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Food") }
    var amountText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Log Shared Expense") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 100) title = it },
                    label = { Text("Expense Title") },
                    placeholder = { Text("e.g., Madurai Cab / Lunch") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { ch -> ch.isDigit() }.take(7) },
                    label = { Text("Amount (₹)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(categories) { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            val amt = amountText.toIntOrNull() ?: 0
            Button(
                onClick = { onAdd(title, category, amt) },
                enabled = title.trim().isNotEmpty() && amt > 0
            ) { Text("Add") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
