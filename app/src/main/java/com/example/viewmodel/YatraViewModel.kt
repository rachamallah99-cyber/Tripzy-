package com.example.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.IndiaTravelCatalog
import com.example.data.NearbyDiscoverySummary
import com.example.data.RoutePlannerEngine
import com.example.firebase.PhotoVerificationUiState
import com.example.firebase.PlacePhotoVerifier
import com.example.firebase.YatraRepository
import com.example.model.*
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class YatraViewModel(
    private val repository: YatraRepository,
    val currentUserId: String,
    val currentUserName: String,
    val currentUserEmail: String,
    private val appContext: Context? = null
) : ViewModel() {

    private val _themeMode = MutableStateFlow(ThemeMode.SYSTEM)
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _language = MutableStateFlow(AppLanguage.EN)
    val language: StateFlow<AppLanguage> = _language.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _photoVerificationState = MutableStateFlow<PhotoVerificationUiState>(PhotoVerificationUiState.Idle)
    val photoVerificationState: StateFlow<PhotoVerificationUiState> = _photoVerificationState.asStateFlow()
    private var verificationJob: Job? = null

    private val _catalogPlaces = MutableStateFlow(IndiaTravelCatalog.allPlaces)

    // --- Community Unidentified Places ---
    val communityPlacesState: StateFlow<UiState<List<CommunityPlace>>> = repository.observeCommunityPlaces()
        .map<List<CommunityPlace>, UiState<List<CommunityPlace>>> { UiState.Success(it) }
        .catch { error -> emit(handleFlowError("CommunityPlaces", error)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val allPlaces: StateFlow<List<PlaceDetail>> = combine(communityPlacesState, _catalogPlaces) { state, basePlaces ->
        val community = (state as? UiState.Success)?.data.orEmpty().map { cp ->
            val cat = InterestCategory.entries.firstOrNull {
                it.label.equals(cp.category, ignoreCase = true) || it.name.equals(cp.category, ignoreCase = true)
            } ?: InterestCategory.HERITAGE
            val regionName = IndiaTravelCatalog.allRegions
                .firstOrNull { it.code.equals(cp.stateCode, ignoreCase = true) }?.name ?: cp.stateCode
            val fallbackImg = when (cat) {
                InterestCategory.BEACHES, InterestCategory.LAKES_SEA -> R.drawable.img_coastal_heritage
                InterestCategory.WATERFALLS, InterestCategory.DAMS, InterestCategory.HILL_STATIONS, InterestCategory.FORESTS -> R.drawable.img_scenic_ghats
                else -> R.drawable.img_hero_yatra
            }
            PlaceDetail(
                id = cp.id,
                name = cp.name,
                city = cp.city,
                stateCode = cp.stateCode,
                stateName = regionName,
                category = cat,
                lat = cp.lat,
                lng = cp.lng,
                photoRes = fallbackImg,
                photoCredit = "Community Contributor: ${cp.authorName} (Original photo fetched via Wikipedia when available)",
                sourceLabel = "Community Spot • Added by ${cp.authorName}",
                lastUpdated = "User Updated",
                historySummary = cp.historySummary,
                legendNote = null,
                timings = cp.timings,
                bestTimeToVisit = cp.bestTimeToVisit,
                entryFeeInr = cp.entryFeeInr.toInt(),
                entryFeeNote = if (cp.entryFeeInr <= 0L) "Free / Community listed" else "₹${cp.entryFeeInr} (Community reported)",
                bestSeason = "Check local weather / year-round",
                timeNeededMins = 90,
                distanceFromHubKm = 0,
                howToReach = cp.howToReach,
                safetyTips = cp.safetyTips.ifBlank { "Verify local timings before sunset." },
                communityContributed = true,
                authorUid = cp.authorUid
            )
        }
        (community + basePlaces).distinctBy { it.id }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), IndiaTravelCatalog.allPlaces)

    // --- Trip Planner State ---
    private val _tripInput = MutableStateFlow(TripDraftInput())
    val tripInput: StateFlow<TripDraftInput> = _tripInput.asStateFlow()

    private val _routeOptions = MutableStateFlow(RoutePlannerEngine.buildAllRouteOptions(_tripInput.value))
    val routeOptions: StateFlow<Map<RouteComparisonMode, RouteBundle>> = _routeOptions.asStateFlow()

    private val _selectedComparisonMode = MutableStateFlow(RouteComparisonMode.MOST_SCENIC)
    val selectedComparisonMode: StateFlow<RouteComparisonMode> = _selectedComparisonMode.asStateFlow()

    private val _addedNearbyPlaceIds = MutableStateFlow<Set<String>>(emptySet())
    val addedNearbyPlaceIds: StateFlow<Set<String>> = _addedNearbyPlaceIds.asStateFlow()

    private val _itineraryBlocks = MutableStateFlow(
        RoutePlannerEngine.generateItinerary(
            _tripInput.value,
            _routeOptions.value.getValue(RouteComparisonMode.MOST_SCENIC),
            IndiaTravelCatalog.allPlaces
        )
    )
    val itineraryBlocks: StateFlow<List<ItineraryBlock>> = _itineraryBlocks.asStateFlow()

    val nearbyDiscovery: StateFlow<NearbyDiscoverySummary> = combine(_tripInput, allPlaces) { input, places ->
        RoutePlannerEngine.findNearbyPlacesForTrip(
            toCity = input.toCity,
            toStateCode = input.toStateCode,
            days = input.days,
            interests = input.interests,
            allAvailablePlaces = places,
            travelers = input.totalTravelers
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000L),
        RoutePlannerEngine.findNearbyPlacesForTrip(
            toCity = _tripInput.value.toCity,
            toStateCode = _tripInput.value.toStateCode,
            days = _tripInput.value.days,
            interests = _tripInput.value.interests,
            allAvailablePlaces = IndiaTravelCatalog.allPlaces,
            travelers = _tripInput.value.totalTravelers
        )
    )

    val recommendedStays: StateFlow<List<StayOption>> = _tripInput
        .map { input ->
            val cityStays = IndiaTravelCatalog.stayCatalog.filter {
                it.city.contains(input.toCity, ignoreCase = true) ||
                    input.toCity.contains(it.city, ignoreCase = true)
            }
            val stateStays = IndiaTravelCatalog.stayCatalog.filter { it.stateCode == input.toStateCode }
            (cityStays + stateStays + IndiaTravelCatalog.stayCatalog.filter { it.stateCode == "IN" }).distinctBy { it.id }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), IndiaTravelCatalog.stayCatalog.take(3))

    val budgetBreakdown: StateFlow<BudgetBreakdown> = combine(
        _tripInput,
        _routeOptions,
        _selectedComparisonMode,
        recommendedStays,
        _itineraryBlocks
    ) { input, routes, mode, stays, blocks ->
        val bundle = routes[mode] ?: routes.values.first()
        RoutePlannerEngine.calculateBudget(input, bundle, stays, blocks)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000L),
        RoutePlannerEngine.calculateBudget(
            _tripInput.value,
            _routeOptions.value.getValue(RouteComparisonMode.MOST_SCENIC),
            IndiaTravelCatalog.stayCatalog.take(2),
            _itineraryBlocks.value
        )
    )

    // --- Firestore Realtime Streams ---
    val userProfileState: StateFlow<UiState<UserProfile?>> = repository.observeUserProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { error -> emit(handleFlowError("UserProfile", error)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val passportEntriesState: StateFlow<UiState<List<PassportEntry>>> = repository.observePassportEntries(currentUserId)
        .map<List<PassportEntry>, UiState<List<PassportEntry>>> { UiState.Success(it) }
        .catch { error -> emit(handleFlowError("PassportEntries", error)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val myTripsState: StateFlow<UiState<List<TripPlan>>> = repository.observeMyTrips(currentUserId)
        .map<List<TripPlan>, UiState<List<TripPlan>>> { UiState.Success(it) }
        .catch { error -> emit(handleFlowError("MyTrips", error)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val myErrorReportsState: StateFlow<UiState<List<ErrorReport>>> = repository.observeMyErrorReports(currentUserId)
        .map<List<ErrorReport>, UiState<List<ErrorReport>>> { UiState.Success(it) }
        .catch { error -> emit(handleFlowError("ErrorReports", error)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val _selectedGroupTripId = MutableStateFlow<String?>(null)
    val selectedGroupTripId: StateFlow<String?> = _selectedGroupTripId.asStateFlow()

    val selectedTripVotes: StateFlow<UiState<List<PlaceVote>>> = _selectedGroupTripId
        .flatMapLatest { tripId ->
            if (tripId.isNullOrBlank()) {
                flowOf(UiState.Success(emptyList()))
            } else {
                repository.observePlaceVotes(tripId, currentUserId)
                    .map<List<PlaceVote>, UiState<List<PlaceVote>>> { UiState.Success(it) }
                    .catch { error -> emit(handleFlowError("PlaceVotes", error)) }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(emptyList()))

    val selectedTripExpenses: StateFlow<UiState<List<TripExpense>>> = _selectedGroupTripId
        .flatMapLatest { tripId ->
            if (tripId.isNullOrBlank()) {
                flowOf(UiState.Success(emptyList()))
            } else {
                repository.observeTripExpenses(tripId, currentUserId)
                    .map<List<TripExpense>, UiState<List<TripExpense>>> { UiState.Success(it) }
                    .catch { error -> emit(handleFlowError("TripExpenses", error)) }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(emptyList()))

    init {
        if (appContext != null) {
            viewModelScope.launch {
                val expanded = IndiaTravelCatalog.loadAssetPlaces(appContext)
                _catalogPlaces.value = expanded
                val activeMode = _selectedComparisonMode.value
                val bundle = _routeOptions.value[activeMode]
                if (bundle != null) {
                    _itineraryBlocks.value = RoutePlannerEngine.generateItinerary(
                        _tripInput.value,
                        bundle,
                        expanded,
                        _addedNearbyPlaceIds.value
                    )
                }
            }
        }
        viewModelScope.launch {
            repository.ensureUserProfile(currentUserName, currentUserEmail)
                .onFailure { Log.w("YatraVM", "Profile init deferred: ${it.message}") }
        }
        viewModelScope.launch {
            userProfileState.collect { state ->
                if (state is UiState.Success) {
                    val langCode = state.data?.preferredLanguage ?: "EN"
                    AppLanguage.entries.firstOrNull { it.code == langCode }?.let {
                        _language.value = it
                    }
                }
            }
        }
    }

    private fun <T> handleFlowError(tag: String, error: Throwable): UiState<T> {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w("YatraVM", "Error observing $tag", rootError)
        return UiState.Error(rootError.localizedMessage ?: "Failed to load $tag")
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun notifyMessage(message: String) {
        _snackbarMessage.value = message
    }

    fun setThemeMode(mode: ThemeMode) {
        _themeMode.value = mode
    }

    fun setLanguage(lang: AppLanguage) {
        _language.value = lang
        viewModelScope.launch {
            repository.updatePassportSets(preferredLanguage = lang.code)
        }
    }

    // --- Trip Input & Route Planner Actions ---

    fun updateTripInput(transform: (TripDraftInput) -> TripDraftInput) {
        val prev = _tripInput.value
        val updated = transform(prev)
        val destinationChanged = !prev.toCity.equals(updated.toCity, ignoreCase = true) ||
            !prev.toStateCode.equals(updated.toStateCode, ignoreCase = true)
        if (destinationChanged) {
            _addedNearbyPlaceIds.value = emptySet()
        }
        _tripInput.value = updated
        val routeInputsChanged = prev.fromCity != updated.fromCity ||
            destinationChanged ||
            prev.travelMode != updated.travelMode
        val planInputsChanged = routeInputsChanged ||
            prev.days != updated.days ||
            prev.interests != updated.interests ||
            prev.adults != updated.adults ||
            prev.kids != updated.kids ||
            prev.seniors != updated.seniors
        if (routeInputsChanged) {
            _routeOptions.value = RoutePlannerEngine.buildAllRouteOptions(updated)
        }
        if (planInputsChanged) {
            val bundle = _routeOptions.value[_selectedComparisonMode.value] ?: _routeOptions.value.values.first()
            _itineraryBlocks.value = RoutePlannerEngine.generateItinerary(
                updated,
                bundle,
                allPlaces.value,
                _addedNearbyPlaceIds.value
            )
        }
    }

    fun prefillDestination(city: String, stateCode: String) {
        _addedNearbyPlaceIds.value = emptySet()
        _tripInput.update { it.copy(toCity = city, toStateCode = stateCode) }
        generateCompletePlan()
    }

    fun selectComparisonMode(mode: RouteComparisonMode) {
        _selectedComparisonMode.value = mode
        _tripInput.update { it.copy(routePreference = mode) }
        val bundle = _routeOptions.value[mode] ?: return
        _itineraryBlocks.value = RoutePlannerEngine.generateItinerary(
            _tripInput.value,
            bundle,
            allPlaces.value,
            _addedNearbyPlaceIds.value
        )
    }

    fun generateCompletePlan() {
        val input = _tripInput.value
        val routes = RoutePlannerEngine.buildAllRouteOptions(input)
        _routeOptions.value = routes
        val activeMode = input.routePreference
        _selectedComparisonMode.value = activeMode
        val bundle = routes[activeMode] ?: routes.values.first()
        _itineraryBlocks.value = RoutePlannerEngine.generateItinerary(
            input,
            bundle,
            allPlaces.value,
            _addedNearbyPlaceIds.value
        )
    }

    fun moveItineraryBlock(blockId: String, moveUp: Boolean) {
        val current = _itineraryBlocks.value.toMutableList()
        val idx = current.indexOfFirst { it.id == blockId }
        if (idx == -1) return
        val target = current[idx]
        val swapIdx = if (moveUp) idx - 1 else idx + 1
        if (swapIdx !in current.indices) return
        if (current[swapIdx].day != target.day) return
        current[idx] = current[swapIdx]
        current[swapIdx] = target
        _itineraryBlocks.value = RoutePlannerEngine.renumberDayOrder(current)
    }

    fun addPlaceToDraftPlan(place: PlaceDetail) {
        val currentBlocks = _itineraryBlocks.value.toMutableList()
        if (currentBlocks.any { it.placeId == place.id }) {
            _snackbarMessage.value = "${place.name} is already in your plan"
            return
        }
        val input = _tripInput.value
        val (centerLat, centerLng) = RoutePlannerEngine.resolveDestinationCoordinates(
            input.toCity,
            input.toStateCode,
            allPlaces.value
        )
        val lastDay = currentBlocks.maxOfOrNull { it.day } ?: 1
        val newBlock = RoutePlannerEngine.createPlaceItineraryBlock(
            id = "custom_${place.id}_${System.currentTimeMillis()}",
            place = place,
            destinationCity = input.toCity,
            centerLat = centerLat,
            centerLng = centerLng,
            day = lastDay,
            orderInDay = currentBlocks.count { it.day == lastDay } + 1,
            travelers = input.totalTravelers,
            isUserAdded = true
        )
        // Insert just before the return departure block on the final day if present
        val returnIdx = currentBlocks.indexOfFirst { it.day == lastDay && it.blockType == "transit" && it.title.contains("Return", ignoreCase = true) }
        if (returnIdx >= 0) {
            currentBlocks.add(returnIdx, newBlock)
        } else {
            currentBlocks.add(newBlock)
        }
        _addedNearbyPlaceIds.update { it + place.id }
        _itineraryBlocks.value = RoutePlannerEngine.renumberDayOrder(currentBlocks)
        val addedTotalEst = newBlock.sideTripTransportInr + newBlock.costInr
        _snackbarMessage.value = if (newBlock.roundTripDistanceKm > 0) {
            "Added ${place.name} (${newBlock.roundTripDistanceKm} km round trip • +₹$addedTotalEst est.) to Day $lastDay & Budget"
        } else {
            "Added ${place.name} to Day $lastDay plan & Budget"
        }
    }

    fun removePlaceFromDraftPlan(placeId: String) {
        val currentBlocks = _itineraryBlocks.value
        val removed = currentBlocks.firstOrNull { it.placeId == placeId } ?: return
        _addedNearbyPlaceIds.update { it - placeId }
        _itineraryBlocks.value = RoutePlannerEngine.renumberDayOrder(currentBlocks.filterNot { it.placeId == placeId })
        _snackbarMessage.value = "Removed ${removed.title} from plan & budget"
    }

    fun saveCommunityPlace(
        editingPlaceId: String?,
        name: String,
        city: String,
        stateCode: String,
        category: InterestCategory,
        timings: String,
        bestTimeToVisit: String,
        howToReach: String,
        historySummary: String,
        entryFeeInr: Int,
        safetyTips: String,
        lat: Double,
        lng: Double
    ) {
        viewModelScope.launch {
            if (editingPlaceId != null) {
                repository.updateCommunityPlace(
                    placeId = editingPlaceId,
                    name = name,
                    city = city,
                    stateCode = stateCode,
                    category = category.label,
                    lat = lat,
                    lng = lng,
                    timings = timings,
                    bestTimeToVisit = bestTimeToVisit,
                    howToReach = howToReach,
                    historySummary = historySummary,
                    entryFeeInr = entryFeeInr,
                    safetyTips = safetyTips
                ).onSuccess {
                    _snackbarMessage.value = "Updated '$name' in Explore catalog"
                }.onFailure { err ->
                    _snackbarMessage.value = err.localizedMessage ?: "Failed to update spot"
                }
            } else {
                repository.addCommunityPlace(
                    authorName = currentUserName,
                    name = name,
                    city = city,
                    stateCode = stateCode,
                    category = category.label,
                    lat = lat,
                    lng = lng,
                    timings = timings,
                    bestTimeToVisit = bestTimeToVisit,
                    howToReach = howToReach,
                    historySummary = historySummary,
                    entryFeeInr = entryFeeInr,
                    safetyTips = safetyTips
                ).onSuccess {
                    _snackbarMessage.value = "Added '$name' to Tripzy Explore!"
                }.onFailure { err ->
                    _snackbarMessage.value = err.localizedMessage ?: "Failed to add spot"
                }
            }
        }
    }

    fun saveCurrentTripToCloud(status: String = "upcoming") {
        viewModelScope.launch {
            repository.saveTripPlan(
                input = _tripInput.value,
                blocks = _itineraryBlocks.value,
                ownerName = currentUserName,
                status = status
            ).onSuccess { inviteCode ->
                _snackbarMessage.value = "Trip saved! Share invite code: $inviteCode"
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "Failed to save trip"
            }
        }
    }

    fun buildShareSummaryText(): String {
        val input = _tripInput.value
        val bundle = _routeOptions.value[_selectedComparisonMode.value]
        val budget = budgetBreakdown.value
        val sb = StringBuilder()
        sb.appendLine("TRIPZY INDIA TRIP PLAN")
        sb.appendLine("${input.fromCity} -> ${input.toCity} (${input.toStateCode}) | ${input.days} Days")
        sb.appendLine("Start: ${input.startDate} | Travelers: ${input.adults}A ${input.kids}K ${input.seniors}S")
        sb.appendLine("Budget Estimate: ₹${budget.totalInr} total (₹${budget.perPerson(input.totalTravelers)}/person)")
        sb.appendLine("Includes Main Round Trip (₹${budget.travelInr}) + Nearby Excursions (${budget.totalSideTripKm} km round trip, ₹${budget.sideTripTravelInr})")
        if (bundle != null) {
            sb.appendLine("\nROUTE (${bundle.comparisonMode.label} • ${input.travelMode.label}):")
            bundle.onwardLegs.forEach { leg ->
                sb.appendLine("• ${leg.stepOrder}. ${leg.modeLabel}: ${leg.fromPoint} -> ${leg.toPoint} (${leg.departure} - ${leg.arrival}) | ~₹${leg.indicativeFareInr}")
            }
            sb.appendLine("\nSCHEDULED TRAINS:")
            bundle.scheduledTrains.forEach { t ->
                sb.appendLine("• ${t.codeOrNumber} ${t.carrierOrRoute}: ${t.departure}–${t.arrival} (${t.runningDays}) | ${t.classesOrType}")
            }
            sb.appendLine("\nSCHEDULED BUSES:")
            bundle.scheduledBuses.forEach { b ->
                sb.appendLine("• ${b.carrierOrRoute}: ${b.fromPoint} -> ${b.toPoint} (${b.departure}) | ~₹${b.indicativeFareInr}")
            }
            sb.appendLine("Google Maps Route: ${bundle.googleMapsDirectionsUrl}")
            sb.appendLine("Backup: ${bundle.backupOptionTitle}")
            sb.appendLine("Note: ${bundle.dataStatusNote}")
        }
        val nearby = nearbyDiscovery.value
        sb.appendLine("\nNEARBY SURROUNDING PLACES (50 km: ${nearby.placesWithin50Km.size} • 100 km: ${nearby.placesWithin100Km.size} • 200 km: ${nearby.placesWithin200Km.size}):")
        nearby.placesWithin200Km.take(12).forEach { stop ->
            sb.appendLine("• ${stop.place.name} (${stop.distanceKm} km away / ${stop.roundTripKm} km round trip • Est. +₹${stop.estimatedRoundTripCabInr}) | Open: ${stop.place.timings}")
        }
        sb.appendLine("\nPLACES & OPENING HOURS:")
        _itineraryBlocks.value.groupBy { it.day }.forEach { (day, dayBlocks) ->
            sb.appendLine("Day $day:")
            dayBlocks.forEach { b ->
                sb.appendLine("  #${b.orderInDay} ${b.title}")
                sb.appendLine("     Open/Close: ${b.openCloseHours}")
                sb.appendLine("     Best Time: ${b.bestTimeToVisit}")
                sb.appendLine("     How to Visit: ${b.howToVisit}")
            }
        }
        return sb.toString()
    }

    // --- Group Trips, Voting, Expenses ---

    fun selectGroupTrip(tripId: String?) {
        _selectedGroupTripId.value = tripId
    }

    fun updateTripStatus(tripId: String, status: String) {
        if (status == "completed") {
            _snackbarMessage.value = "Please upload and verify a destination photo to complete & stamp this trip."
            return
        }
        viewModelScope.launch {
            repository.updateTripStatus(tripId, status)
                .onSuccess { _snackbarMessage.value = "Trip marked as $status" }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Update failed" }
        }
    }

    fun completeTripWithVerifiedPhoto(
        trip: TripPlan,
        verifiedPlace: PlaceDetail,
        visitDate: String,
        note: String,
        verifiedPhotoLabel: String
    ) {
        viewModelScope.launch {
            repository.updateTripStatus(trip.id, "completed")
                .onSuccess {
                    val cleanNote = note.trim().ifBlank {
                        "Completed '${trip.title}' (${trip.travelMode}) — Verified at ${verifiedPlace.name}."
                    }
                    repository.addPassportEntry(
                        placeId = verifiedPlace.id,
                        placeName = verifiedPlace.name,
                        stateCode = verifiedPlace.stateCode.ifBlank { trip.toStateCode.ifBlank { "TN" } },
                        visitDate = visitDate,
                        note = cleanNote,
                        photoLabel = verifiedPhotoLabel
                    )
                    val currentProfile = (userProfileState.value as? UiState.Success)?.data
                    val stateCode = verifiedPlace.stateCode.ifBlank { trip.toStateCode }.trim().uppercase()
                    if (currentProfile != null && stateCode.isNotBlank() && stateCode !in currentProfile.visitedStates) {
                        repository.updatePassportSets(
                            visitedStates = (currentProfile.visitedStates + stateCode).distinct(),
                            wishlistStates = currentProfile.wishlistStates - stateCode
                        )
                    }
                    _snackbarMessage.value = "Verified photo & stamped '${verifiedPlace.name}'!"
                }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Failed to complete trip" }
        }
    }

    fun joinTripByCode(code: String) {
        viewModelScope.launch {
            repository.joinTripByInviteCode(code, currentUserName)
                .onSuccess { title -> _snackbarMessage.value = "Joined group trip: $title" }
                .onFailure { err -> _snackbarMessage.value = err.localizedMessage ?: "Could not join trip" }
        }
    }

    fun voteOnPlace(trip: TripPlan, placeId: String, placeName: String, upvote: Boolean) {
        viewModelScope.launch {
            repository.togglePlaceVote(trip, placeId, placeName, upvote)
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Vote failed" }
        }
    }

    fun addExpense(trip: TripPlan, title: String, category: String, amountInr: Int) {
        viewModelScope.launch {
            repository.addTripExpense(trip, currentUserName, title, category, amountInr)
                .onSuccess { _snackbarMessage.value = "Expense ₹$amountInr logged" }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Failed to add expense" }
        }
    }

    // --- Gemini Vision Photo Verification ---

    fun resetPhotoVerification() {
        verificationJob?.cancel()
        verificationJob = null
        _photoVerificationState.value = PhotoVerificationUiState.Idle
    }

    fun verifyPlacePhoto(
        context: Context,
        photoUri: Uri,
        placeName: String,
        city: String,
        stateName: String,
        categoryLabel: String
    ) {
        val cleanName = placeName.trim()
        if (cleanName.isBlank()) {
            _photoVerificationState.value = PhotoVerificationUiState.Error(
                "Please enter or select a destination name before uploading a photo."
            )
            return
        }
        verificationJob?.cancel()
        verificationJob = viewModelScope.launch {
            _photoVerificationState.value = PhotoVerificationUiState.Verifying(cleanName)
            try {
                val result = PlacePhotoVerifier.verifyUploadedPhoto(
                    context = context.applicationContext,
                    photoUri = photoUri,
                    placeName = cleanName,
                    city = city,
                    stateName = stateName,
                    categoryLabel = categoryLabel
                )
                _photoVerificationState.value = if (result.matches) {
                    PhotoVerificationUiState.Verified(result)
                } else {
                    PhotoVerificationUiState.Mismatch(result)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e("YatraViewModel", "Photo verification timed out", e)
                _photoVerificationState.value = PhotoVerificationUiState.Error(
                    "Photo verification timed out. Please try again."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("YatraViewModel", "Photo verification failed", e)
                _photoVerificationState.value = PhotoVerificationUiState.Error(
                    e.localizedMessage ?: "Failed to verify photo. Please try again."
                )
            }
        }
    }

    // --- Passport & Wishlist ---

    fun unmarkStateVisited(stateCode: String) {
        val current = (userProfileState.value as? UiState.Success)?.data ?: return
        if (stateCode !in current.visitedStates) return
        val updatedVisited = current.visitedStates - stateCode
        viewModelScope.launch {
            repository.updatePassportSets(
                visitedStates = updatedVisited,
                wishlistStates = current.wishlistStates
            ).onSuccess {
                _snackbarMessage.value = "Removed $stateCode from visited states"
            }
        }
    }

    fun markStateVisitedVerified(
        stateCode: String,
        verifiedPlace: PlaceDetail,
        visitDate: String,
        note: String,
        verifiedPhotoLabel: String
    ) {
        if (verifiedPhotoLabel.isBlank()) return
        val cleanNote = note.trim().ifBlank {
            "Verified state visit at ${verifiedPlace.name} (${verifiedPlace.city}, ${verifiedPlace.stateName})."
        }
        viewModelScope.launch {
            val existingEntries = (passportEntriesState.value as? UiState.Success)?.data.orEmpty()
            val alreadyStamped = existingEntries.any {
                it.placeId == verifiedPlace.id || it.placeName.equals(verifiedPlace.name, ignoreCase = true)
            }
            if (!alreadyStamped) {
                repository.addPassportEntry(
                    placeId = verifiedPlace.id,
                    placeName = verifiedPlace.name,
                    stateCode = stateCode,
                    visitDate = visitDate,
                    note = cleanNote,
                    photoLabel = verifiedPhotoLabel
                )
            }
            val current = (userProfileState.value as? UiState.Success)?.data
            if (current != null) {
                repository.updatePassportSets(
                    visitedStates = (current.visitedStates + stateCode).distinct(),
                    wishlistStates = current.wishlistStates - stateCode
                ).onSuccess {
                    _snackbarMessage.value = "Photo verified & ${verifiedPlace.stateName} ($stateCode) marked visited!"
                }.onFailure {
                    _snackbarMessage.value = it.localizedMessage ?: "Could not mark state visited"
                }
            }
        }
    }

    fun toggleWishlistState(stateCode: String) {
        val current = (userProfileState.value as? UiState.Success)?.data ?: return
        val updatedWishlist = if (stateCode in current.wishlistStates) {
            current.wishlistStates - stateCode
        } else {
            (current.wishlistStates + stateCode).distinct()
        }
        viewModelScope.launch {
            repository.updatePassportSets(wishlistStates = updatedWishlist)
        }
    }

    fun toggleWishlistPlace(placeId: String) {
        val current = (userProfileState.value as? UiState.Success)?.data ?: return
        val updated = if (placeId in current.wishlistPlaceIds) {
            current.wishlistPlaceIds - placeId
        } else {
            (current.wishlistPlaceIds + placeId).distinct()
        }
        viewModelScope.launch {
            repository.updatePassportSets(wishlistPlaceIds = updated)
                .onSuccess {
                    val added = placeId in updated
                    _snackbarMessage.value = if (added) "Saved to Wishlist" else "Removed from Wishlist"
                }
        }
    }

    fun logPassportVisit(placeId: String, placeName: String, stateCode: String, visitDate: String, note: String, photoLabel: String) {
        if (photoLabel.isBlank()) {
            _snackbarMessage.value = "Please upload and verify a photo of $placeName before creating a stamp."
            return
        }
        viewModelScope.launch {
            repository.addPassportEntry(placeId, placeName, stateCode, visitDate, note, photoLabel)
                .onSuccess {
                    val current = (userProfileState.value as? UiState.Success)?.data
                    if (current != null && stateCode !in current.visitedStates) {
                        repository.updatePassportSets(
                            visitedStates = (current.visitedStates + stateCode).distinct(),
                            wishlistStates = current.wishlistStates - stateCode
                        )
                    }
                    _snackbarMessage.value = "Photo verified, marked visited & stamped $placeName!"
                }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Could not save passport entry" }
        }
    }

    fun markPlaceVisitedVerified(
        place: PlaceDetail,
        visitDate: String,
        note: String,
        verifiedPhotoLabel: String
    ) {
        if (verifiedPhotoLabel.isBlank()) return
        val cleanNote = note.trim().ifBlank {
            "Verified visit at ${place.name}, ${place.city}, ${place.stateName} (${place.category.label})."
        }
        logPassportVisit(
            placeId = place.id,
            placeName = place.name,
            stateCode = place.stateCode,
            visitDate = visitDate,
            note = cleanNote,
            photoLabel = verifiedPhotoLabel
        )
    }

    fun markPlaceUnvisited(place: PlaceDetail) {
        val existingEntries = (passportEntriesState.value as? UiState.Success)?.data.orEmpty()
        val matching = existingEntries.filter {
            it.placeId == place.id || it.placeName.equals(place.name, ignoreCase = true)
        }
        if (matching.isEmpty()) {
            _snackbarMessage.value = "${place.name} is already marked unvisited."
            return
        }
        viewModelScope.launch {
            var deletedAny = false
            matching.forEach { entry ->
                if (entry.id.isNotBlank() && repository.deletePassportEntry(entry.id).isSuccess) {
                    deletedAny = true
                }
            }
            _snackbarMessage.value = if (deletedAny) {
                "${place.name} marked unvisited"
            } else {
                "Could not update visited status for ${place.name}"
            }
        }
    }

    // --- Error Reporting & Admin ---

    fun submitDataErrorReport(targetType: String, targetId: String, targetName: String, issueType: String, details: String) {
        viewModelScope.launch {
            repository.submitErrorReport(targetType, targetId, targetName, issueType, details)
                .onSuccess { _snackbarMessage.value = "Thank you! Data report submitted for review." }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Failed to submit report" }
        }
    }

    fun updateReportStatus(reportId: String, newStatus: String) {
        viewModelScope.launch {
            repository.updateErrorReportStatus(reportId, newStatus)
                .onSuccess { _snackbarMessage.value = "Report marked $newStatus" }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Admin privileges required" }
        }
    }
}
