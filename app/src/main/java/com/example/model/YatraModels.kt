package com.example.model

import androidx.annotation.DrawableRes
import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class AppLanguage(
    val code: String,
    val nativeLabel: String,
    val englishName: String,
    val isPrimaryQuickBar: Boolean = false
) {
    // Top 3 Quick-Bar Languages (kept pinned on Home bar)
    EN("EN", "English", "English", isPrimaryQuickBar = true),
    HI("HI", "हिन्दी", "Hindi", isPrimaryQuickBar = true),
    TE("TE", "తెలుగు", "Telugu", isPrimaryQuickBar = true),

    // All remaining 20 Eighth-Schedule Indian Languages (accessible via "All Indian Languages" key)
    TA("TA", "தமிழ்", "Tamil"),
    KN("KN", "ಕನ್ನಡ", "Kannada"),
    ML("ML", "മലയാളം", "Malayalam"),
    MR("MR", "मराठी", "Marathi"),
    BN("BN", "বাংলা", "Bengali"),
    GU("GU", "ગુજરાતી", "Gujarati"),
    PA("PA", "ਪੰਜਾਬੀ", "Punjabi"),
    OR("OR", "ଓଡ଼ିଆ", "Odia"),
    AS("AS", "অসমীয়া", "Assamese"),
    UR("UR", "اردو", "Urdu"),
    SA("SA", "संस्कृतम्", "Sanskrit"),
    KS("KS", "कॉशुर / کٲشُر", "Kashmiri"),
    SD("SD", "सिन्धी / سنڌي", "Sindhi"),
    NE("NE", "नेपाली", "Nepali"),
    KOK("KOK", "कोंकणी", "Konkani"),
    MNI("MNI", "মৈতৈলোন্", "Manipuri (Meitei)"),
    BRX("BRX", "बड़ो", "Bodo"),
    DOI("DOI", "डोगरी", "Dogri"),
    MAI("MAI", "मैथिली", "Maithili"),
    SAT("SAT", "ᱥᱟᱱᱛᱟᱲᱤ", "Santali");

    companion object {
        val quickBarLanguages: List<AppLanguage> get() = entries.filter { it.isPrimaryQuickBar }
        val otherIndianLanguages: List<AppLanguage> get() = entries.filterNot { it.isPrimaryQuickBar }
    }
}

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark")
}

enum class InterestCategory(val label: String) {
    TEMPLES("Temples"),
    MYTHOLOGICAL("Mythological Sites"),
    HERITAGE("Heritage"),
    HISTORY("History"),
    FORTS("Forts"),
    HILL_STATIONS("Hill Stations"),
    WATERFALLS("Waterfalls"),
    DAMS("Dams"),
    BEACHES("Beaches"),
    LAKES_SEA("Sea & Lakes"),
    FORESTS("Forests"),
    CAVES("Caves"),
    ADVENTURE("Adventure"),
    FOOD("Food")
}

enum class TravelMode(val label: String) {
    TRAIN("Train"),
    BUS("Bus"),
    FLIGHT("Flight"),
    CAB("Cab"),
    OWN_VEHICLE("Own Vehicle"),
    MIXED("Mixed")
}

enum class RouteComparisonMode(val label: String) {
    FASTEST("Fastest"),
    CHEAPEST("Cheapest"),
    MOST_SCENIC("Most Scenic")
}

data class IndianRegion(
    val code: String,
    val name: String,
    val capital: String,
    val regionType: String,
    val zone: String,
    val mapX: Float,
    val mapY: Float,
    val highlightTag: String,
    val bestSeason: String
)

data class PlaceDetail(
    val id: String,
    val name: String,
    val city: String,
    val stateCode: String,
    val stateName: String,
    val category: InterestCategory,
    val lat: Double,
    val lng: Double,
    @DrawableRes val photoRes: Int,
    val photoCredit: String,
    val sourceLabel: String,
    val lastUpdated: String,
    val historySummary: String,
    val legendNote: String?,
    val timings: String, // Opening & Closing times
    val bestTimeToVisit: String, // Advisory best window (sunrise, morning, evening, etc.)
    val entryFeeInr: Int,
    val entryFeeNote: String,
    val bestSeason: String,
    val timeNeededMins: Int,
    val distanceFromHubKm: Int,
    val howToReach: String,
    val safetyTips: String,
    val communityContributed: Boolean = false,
    val authorUid: String = ""
)

data class TransportLeg(
    val stepOrder: Int,
    val modeLabel: String,
    val carrierOrRoute: String,
    val codeOrNumber: String,
    val fromPoint: String,
    val toPoint: String,
    val departure: String,
    val arrival: String,
    val durationMins: Int,
    val runningDays: String,
    val classesOrType: String,
    val indicativeFareInr: Int,
    val sourceLabel: String,
    val lastUpdated: String,
    val bookingUrl: String,
    val bookingLabel: String
)

data class RouteWaypoint(
    val label: String,
    val lat: Double,
    val lng: Double
)

data class ScenicRoadAdvisory(
    val routeName: String,
    val roadType: String,
    val closureTimings: String,
    val permitOrEPass: String,
    val permitUrl: String,
    val viewpoints: List<String>,
    val safetyNotes: String
)

data class RouteBundle(
    val id: String,
    val fromCity: String,
    val toCity: String,
    val toStateCode: String,
    val comparisonMode: RouteComparisonMode,
    val totalDurationMins: Int,
    val estimatedCostPerPersonInr: Int,
    val onwardLegs: List<TransportLeg>,
    val scheduledTrains: List<TransportLeg>,
    val scheduledBuses: List<TransportLeg>,
    val routeWaypoints: List<RouteWaypoint>,
    val googleMapsDirectionsUrl: String,
    val returnSummary: String,
    val returnLegs: List<TransportLeg>,
    val backupOptionTitle: String,
    val backupOptionDetail: String,
    val scenicAdvisory: ScenicRoadAdvisory?,
    val dataStatusNote: String,
    val lastUpdated: String
)

data class StayOption(
    val id: String,
    val name: String,
    val city: String,
    val stateCode: String,
    val stayType: String,
    val pricePerNightInr: Int,
    val rating: Double,
    val locationNote: String,
    val bookingUrl: String,
    val bookingLabel: String,
    val sourceLabel: String,
    val lastUpdated: String
)

data class ItineraryBlock(
    val id: String,
    val day: Int,
    val orderInDay: Int,
    val durationMins: Int,
    val title: String,
    val openCloseHours: String,
    val bestTimeToVisit: String,
    val howToVisit: String,
    val subtitle: String,
    val blockType: String, // "place", "meal", "transit", "rest"
    val placeId: String = "",
    val lat: Double = 0.0,
    val lng: Double = 0.0,
    val costInr: Int = 0,
    val oneWayDistanceKm: Int = 0,
    val roundTripDistanceKm: Int = 0,
    val sideTripTransportInr: Int = 0,
    val isUserAddedNearby: Boolean = false
)

data class BudgetBreakdown(
    val travelInr: Int,
    val sideTripTravelInr: Int = 0,
    val totalSideTripKm: Int = 0,
    val stayInr: Int,
    val foodInr: Int,
    val ticketsInr: Int
) {
    val totalInr: Int get() = travelInr + sideTripTravelInr + stayInr + foodInr + ticketsInr
    fun perPerson(totalPeople: Int): Int =
        if (totalPeople <= 0) totalInr else (totalInr / totalPeople)
}

data class TripDraftInput(
    val fromCity: String = "Chennai",
    val toCity: String = "Madurai",
    val toStateCode: String = "TN",
    val startDate: String = "2026-12-20",
    val days: Int = 3,
    val adults: Int = 2,
    val kids: Int = 0,
    val seniors: Int = 0,
    val budgetInr: Int = 18000,
    val travelMode: TravelMode = TravelMode.TRAIN,
    val routePreference: RouteComparisonMode = RouteComparisonMode.MOST_SCENIC,
    val interests: Set<InterestCategory> = setOf(
        InterestCategory.TEMPLES,
        InterestCategory.WATERFALLS,
        InterestCategory.DAMS,
        InterestCategory.BEACHES
    )
) {
    val totalTravelers: Int get() = (adults + kids + seniors).coerceAtLeast(1)
}

data class DataSourceInfo(
    val domain: String,
    val provider: String,
    val apiStatus: String,
    val estimatedCost: String,
    val complianceNote: String
)

data class EmergencyContact(
    val label: String,
    val number: String,
    val scope: String
)

// --- Firestore Models ---

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val visitedStates: List<String> = emptyList(),
    val wishlistStates: List<String> = emptyList(),
    val wishlistPlaceIds: List<String> = emptyList(),
    val preferredLanguage: String = "EN",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PassportEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val placeId: String = "",
    val placeName: String = "",
    val stateCode: String = "",
    val visitDate: String = "",
    val note: String = "",
    val photoLabel: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TripPlan(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val memberNames: List<String> = emptyList(),
    val inviteCode: String = "",
    val title: String = "",
    val fromCity: String = "",
    val toCity: String = "",
    val toStateCode: String = "TN",
    val startDate: String = "",
    val days: Long = 3L,
    val adults: Long = 2L,
    val kids: Long = 0L,
    val seniors: Long = 0L,
    val budgetInr: Long = 15000L,
    val travelMode: String = "Train",
    val routePreference: String = "Most Scenic",
    val status: String = "upcoming",
    val interests: List<String> = emptyList(),
    val itineraryBlocks: List<Map<String, Any>> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PlaceVote(
    @DocumentId val id: String = "",
    val tripId: String = "",
    val placeId: String = "",
    val placeName: String = "",
    val memberUids: List<String> = emptyList(),
    val upvoterUids: List<String> = emptyList(),
    val downvoterUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TripExpense(
    @DocumentId val id: String = "",
    val tripId: String = "",
    val memberUids: List<String> = emptyList(),
    val paidByUid: String = "",
    val paidByName: String = "",
    val title: String = "",
    val category: String = "Food",
    val amountInr: Long = 0L,
    val splitCount: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ErrorReport(
    @DocumentId val id: String = "",
    val userId: String = "",
    val targetType: String = "place",
    val targetId: String = "",
    val targetName: String = "",
    val issueType: String = "Wrong Timing",
    val details: String = "",
    val status: String = "open",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CommunityPlace(
    @DocumentId val id: String = "",
    val authorUid: String = "",
    val authorName: String = "",
    val visibility: String = "public",
    val name: String = "",
    val city: String = "",
    val stateCode: String = "TN",
    val category: String = "Temples",
    val lat: Double = 11.0,
    val lng: Double = 78.0,
    val timings: String = "",
    val bestTimeToVisit: String = "",
    val howToReach: String = "",
    val historySummary: String = "",
    val entryFeeInr: Long = 0L,
    val safetyTips: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
