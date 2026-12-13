package com.example.data

import com.example.model.*
import java.net.URLEncoder
import kotlin.math.roundToInt

data class NearbyDestinationStop(
    val place: PlaceDetail,
    val distanceKm: Int,
    val roundTripKm: Int,
    val estimatedRoundTripCabInr: Int,
    val bandLabel: String
)

data class NearbyDiscoverySummary(
    val destinationLabel: String,
    val destinationCenterLat: Double,
    val destinationCenterLng: Double,
    val recommendedRadiusKm: Int,
    val placesWithin50Km: List<NearbyDestinationStop>,
    val placesWithin100Km: List<NearbyDestinationStop>,
    val placesWithin200Km: List<NearbyDestinationStop>,
    val activeRadiusPlaces: List<NearbyDestinationStop>
)

object RoutePlannerEngine {

    fun recommendedRadiusKmForDays(days: Int): Int = if (days <= 2) 50 else 100

    fun estimateSideTripRoundTripInr(oneWayKm: Int, travelers: Int = 2): Int {
        if (oneWayKm <= 5) return 0
        val roundTripKm = oneWayKm * 2
        val vehiclesNeeded = ((travelers.coerceAtLeast(1) + 3) / 4).coerceAtLeast(1)
        val ratePerKm = if (oneWayKm <= 25) 18 else 14
        return (roundTripKm * ratePerKm * vehiclesNeeded).coerceAtLeast(300)
    }

    fun resolveDestinationCoordinates(
        toCity: String,
        toStateCode: String,
        allAvailablePlaces: List<PlaceDetail> = IndiaTravelCatalog.allPlaces
    ): Pair<Double, Double> {
        val cleanCity = toCity.trim()
        val statePool = allAvailablePlaces.filter { it.stateCode.equals(toStateCode, ignoreCase = true) }
        val directStateMatch = statePool.firstOrNull {
            it.city.equals(cleanCity, ignoreCase = true) ||
                it.name.equals(cleanCity, ignoreCase = true) ||
                it.city.contains(cleanCity, ignoreCase = true) ||
                cleanCity.contains(it.city, ignoreCase = true)
        }
        if (directStateMatch != null) return directStateMatch.lat to directStateMatch.lng

        val anyCatalogMatch = allAvailablePlaces.firstOrNull {
            it.city.equals(cleanCity, ignoreCase = true) ||
                it.name.equals(cleanCity, ignoreCase = true)
        }
        if (anyCatalogMatch != null) return anyCatalogMatch.lat to anyCatalogMatch.lng

        if (statePool.isNotEmpty()) return statePool.first().lat to statePool.first().lng
        return IndiaTravelCatalog.hubCoordinates(cleanCity)
    }

    fun findNearbyPlacesForTrip(
        toCity: String,
        toStateCode: String,
        days: Int,
        interests: Set<InterestCategory> = emptySet(),
        allAvailablePlaces: List<PlaceDetail> = IndiaTravelCatalog.allPlaces,
        travelers: Int = 2
    ): NearbyDiscoverySummary {
        val (centerLat, centerLng) = resolveDestinationCoordinates(toCity, toStateCode, allAvailablePlaces)
        val radiusKm = recommendedRadiusKmForDays(days)

        val withDistances = allAvailablePlaces.map { place ->
            val dist = IndiaTravelCatalog.haversineKm(centerLat, centerLng, place.lat, place.lng)
            val roundTripKm = dist * 2
            val roundTripCab = estimateSideTripRoundTripInr(dist, travelers)
            val band = when {
                dist <= 15 -> "Core Spot (≤15 km)"
                dist <= 50 -> "Nearby (≤50 km)"
                dist <= 100 -> "Excursion (51–100 km)"
                else -> "Day Trip (101–200 km)"
            }
            NearbyDestinationStop(
                place = place,
                distanceKm = dist,
                roundTripKm = roundTripKm,
                estimatedRoundTripCabInr = roundTripCab,
                bandLabel = band
            )
        }.sortedWith(
            compareBy<NearbyDestinationStop> { it.distanceKm > 15 }
                .thenByDescending { if (it.place.category in interests) 1 else 0 }
                .thenBy { it.distanceKm }
        )

        val within50 = withDistances.filter { it.distanceKm <= 50 }
        val within100 = withDistances.filter { it.distanceKm <= 100 }
        val within200 = withDistances.filter { it.distanceKm <= 200 }
        val active = if (days <= 2) within50 else within100

        return NearbyDiscoverySummary(
            destinationLabel = toCity.ifBlank { toStateCode },
            destinationCenterLat = centerLat,
            destinationCenterLng = centerLng,
            recommendedRadiusKm = radiusKm,
            placesWithin50Km = within50,
            placesWithin100Km = within100,
            placesWithin200Km = within200,
            activeRadiusPlaces = active
        )
    }

    fun buildAllRouteOptions(input: TripDraftInput): Map<RouteComparisonMode, RouteBundle> {
        return RouteComparisonMode.entries.associateWith { mode ->
            buildRouteBundle(input, mode)
        }
    }

    private fun buildRouteBundle(input: TripDraftInput, mode: RouteComparisonMode): RouteBundle {
        val from = input.fromCity.trim().ifBlank { "Chennai" }
        val to = input.toCity.trim().ifBlank { "Madurai" }
        val toLower = to.lowercase()
        val fromLower = from.lowercase()
        val stateCode = input.toStateCode

        val isOoty = toLower.contains("ooty") || toLower.contains("udagamandalam") || toLower.contains("udhagamandalam")
        val isRameswaram = toLower.contains("rameswaram")
        val isMahabalipuram = toLower.contains("mahabalipuram") || toLower.contains("mamallapuram")
        val isKodai = toLower.contains("kodaikanal")
        val isMadurai = toLower.contains("madurai")
        val isKanyakumari = toLower.contains("kanyakumari") || toLower.contains("kanniyakumari")

        val stateBusPortal = when (stateCode) {
            "TN", "PY" -> "https://www.tnstc.in" to "Book on TNSTC"
            "KA" -> "https://ksrtc.in" to "Book on KSRTC"
            "AP" -> "https://www.apsrtconline.in" to "Book on APSRTC"
            "TG" -> "https://www.tgsrtcbus.in" to "Book on TGSRTC"
            "KL" -> "https://www.keralartc.com" to "Book on KSRTC Kerala"
            "MH" -> "https://msrtc.maharashtra.gov.in" to "Book on MSRTC"
            "RJ" -> "https://rsrtconline.rajasthan.gov.in" to "Book on RSRTC"
            "HP" -> "https://online.hrtchp.com" to "Book on HRTC"
            "UK" -> "https://utconline.uk.gov.in" to "Book on UTC"
            else -> "https://www.redbus.in" to "Check State RTC / Bus"
        }

        val scenicAdvisory = when {
            isOoty -> ScenicRoadAdvisory(
                routeName = "Mettupalayam – Coonoor – Ooty (NH181 & Kalhatti 36-Hairpin Ghat)",
                roadType = "Mountain Ghat & Heritage Toy Train",
                closureTimings = "Mudumalai / Bandipur forest highway closed 09:00 PM – 06:00 AM daily. Kalhatti steep ghat is uphill-only for select tourist vehicles during peak season.",
                permitOrEPass = "Nilgiris Seasonal e-Pass required for out-of-district private & tourist vehicles.",
                permitUrl = "https://epass.tnega.org",
                viewpoints = listOf("Kallar Fruit Farm", "Burliar Gorge", "Sim's Park Coonoor", "Doddabetta Ridge"),
                safetyNotes = "Use low gear while descending; heavy fog common after 4:30 PM."
            )
            isKodai -> ScenicRoadAdvisory(
                routeName = "Batlagundu – Silver Cascade – Kodaikanal Ghat Road",
                roadType = "Palani Hills Forest Ghat",
                closureTimings = "Night driving discouraged after 08:00 PM due to dense mist and wildlife movement.",
                permitOrEPass = "Dindigul / Kodaikanal Seasonal e-Pass required during summer & long weekends.",
                permitUrl = "https://epass.tnega.org",
                viewpoints = listOf("Dum Dum Rock", "Thalaiyar Falls View", "Silver Cascade"),
                safetyNotes = "Keep headlights on low beam in mist; watch for hairpin bends."
            )
            isMahabalipuram -> ScenicRoadAdvisory(
                routeName = "Chennai – Kovalam – Mahabalipuram East Coast Road (ECR)",
                roadType = "Coastal Highway",
                closureTimings = "Open 24 hours; heavy weekend leisure traffic 04:00 PM – 09:00 PM.",
                permitOrEPass = "No permit required (standard toll applicable on ECR).",
                permitUrl = "https://www.tn.gov.in",
                viewpoints = listOf("Muttukadu Backwaters", "Covelong Beach", "Tiger Cave"),
                safetyNotes = "Observe speed cameras along ECR two-lane stretches."
            )
            isRameswaram -> ScenicRoadAdvisory(
                routeName = "Pamban Island Rail/Road Bridge & Dhanushkodi Peninsula Road",
                roadType = "Ocean Causeway & Sandbar Coastal Road",
                closureTimings = "Dhanushkodi checkpost strictly closes 05:00 PM – 06:00 AM.",
                permitOrEPass = "No permit required; police checkpoint log at Mukuntharayar Chathiram.",
                permitUrl = "https://ramanathapuram.nic.in",
                viewpoints = listOf("Pamban Bridge View", "Kothandaramaswamy Temple", "Arichal Munai End Point"),
                safetyNotes = "High crosswinds on Pamban causeway; do not step into surf at Arichal Munai."
            )
            else -> ScenicRoadAdvisory(
                routeName = "$from – $to Regional Highway & Heritage Corridor",
                roadType = "Interstate Scenic Corridor",
                closureTimings = "Check forest reserve night curfews (typically 09:00 PM – 06:00 AM if crossing sanctuary zones).",
                permitOrEPass = if (stateCode in setOf("AR", "NL", "MZ", "MN", "SK", "LA", "LD"))
                    "Inner Line / Protected Area Permit required for non-residents."
                else "No special permit required for standard highways.",
                permitUrl = "https://indianrailways.gov.in",
                viewpoints = listOf("Regional En-route Heritage Stops", "Sunset Highway Rest Point"),
                safetyNotes = "Verify live highway status on Google Maps before departure."
            )
        }

        val scheduledTrains = buildScheduledTrains(from, fromLower, to, toLower, isMadurai, isRameswaram, isOoty, isKodai, isKanyakumari, stateCode)
        val scheduledBuses = buildScheduledBuses(from, to, stateCode, stateBusPortal, isOoty, isMahabalipuram)
        val primaryTrain = scheduledTrains.first()
        val primaryBus = scheduledBuses.first()

        val onwardLegs = when (mode) {
            RouteComparisonMode.FASTEST -> {
                if (input.travelMode == TravelMode.BUS) {
                    listOf(
                        TransportLeg(1, "Cab / Auto", "City Pickup", "Local", "Home ($from)", "$from Express Bus Stand", "05:45 AM", "06:20 AM", 35, "Daily", "AC Sedan / Auto", 250, "Indicative Local Estimate", IndiaTravelCatalog.REFERENCE_LAST_UPDATED, "https://maps.google.com/?q=$from+Bus+Stand", "Open Pickup Map"),
                        primaryBus.copy(stepOrder = 2),
                        TransportLeg(3, "Last-Mile Auto/Cab", "Bus Stand Transfer", "Local", "$to Bus Terminus", "$to Stay / Center", "Arrival +10m", "Arrival +35m", 25, "Daily", "Auto / Cab", 220, "Indicative Local Estimate", IndiaTravelCatalog.REFERENCE_LAST_UPDATED, "https://maps.google.com/?q=$to", "View Drop Map")
                    )
                } else if (input.travelMode == TravelMode.CAB || input.travelMode == TravelMode.OWN_VEHICLE) {
                    listOf(
                        TransportLeg(1, input.travelMode.label, "Direct Highway Drive", "NH-Corridor", "Home ($from)", "$to Center", "06:00 AM", "01:30 PM", 450, "Daily", "AC Sedan / SUV", 4200, "Indicative Fuel/Highway Estimate", IndiaTravelCatalog.REFERENCE_LAST_UPDATED, buildGoogleMapsDirectionsUrl(from, to, "driving"), "Open Route in Google Maps")
                    )
                } else {
                    listOf(
                        TransportLeg(1, "Cab / Auto", "City Pickup", "Local", "Home ($from)", "$from Junction / Airport", "05:30 AM", "06:15 AM", 45, "Daily", "AC Sedan / Auto", 350, "Indicative Local Estimate", IndiaTravelCatalog.REFERENCE_LAST_UPDATED, "https://maps.google.com/?q=$from+Junction", "Open Pickup Map"),
                        if (input.travelMode == TravelMode.FLIGHT && !isMahabalipuram) {
                            TransportLeg(2, "Flight / Vande Bharat", "Fastest Express Corridor (Ref)", "VB / Air-Ref", "$from Hub", "$to Hub", "07:00 AM", "10:15 AM", 195, "Daily (Verify Live)", "Economy / Executive Chair Car", 2950, "Reference Sample • Verify Live Carrier", IndiaTravelCatalog.REFERENCE_LAST_UPDATED, "https://www.irctc.co.in", "Verify on IRCTC / Airline")
                        } else {
                            primaryTrain.copy(stepOrder = 2)
                        },
                        TransportLeg(3, "Last-Mile Cab", "Station / Airport Transfer", "Local", "$to Arrival Hub", "$to Stay / Center", "Arrival +10m", "Arrival +40m", 30, "Daily", "Prepaid Cab", 300, "Indicative Local Estimate", IndiaTravelCatalog.REFERENCE_LAST_UPDATED, "https://maps.google.com/?q=$to", "View Drop Map")
                    )
                }
            }
            RouteComparisonMode.CHEAPEST -> listOf(
                TransportLeg(1, "City Bus / Metro", "Public Transit", "Metro/Town", "Home ($from)", "$from Junction / Bus Stand", "08:30 PM", "09:15 PM", 45, "Daily", "Non-AC Transit", 40, "Public Transit Reference", IndiaTravelCatalog.REFERENCE_LAST_UPDATED, "https://maps.google.com/?q=$from+Railway+Station", "View Transit"),
                if (input.travelMode == TravelMode.BUS) {
                    scheduledBuses.last().copy(stepOrder = 2)
                } else {
                    scheduledTrains.lastOrNull()?.copy(stepOrder = 2) ?: primaryTrain.copy(stepOrder = 2)
                },
                TransportLeg(3, "State Bus", "State RTC Local", "Local-RTC", "$to Terminus", "$to Stay Zone", "06:05 AM", "06:30 AM", 25, "Frequent", "Town Bus", 25, "State RTC Reference", IndiaTravelCatalog.REFERENCE_LAST_UPDATED, stateBusPortal.first, stateBusPortal.second)
            )
            RouteComparisonMode.MOST_SCENIC -> listOf(
                TransportLeg(1, "Cab", "Early Morning Pickup", "Local", "Home ($from)", "$from Central / Terminus", "05:45 AM", "06:25 AM", 40, "Daily", "Hatchback / Sedan", 300, "Indicative Local Estimate", IndiaTravelCatalog.REFERENCE_LAST_UPDATED, "https://maps.google.com/?q=$from", "Open Map"),
                if (isOoty) {
                    TransportLeg(2, "Overnight Rail + NMR Toy Train", "Nilgiri Exp + NMR 56136 (Ref)", "12671 / 56136", from, "Mettupalayam -> Coonoor -> Ooty", "09:05 PM", "12:00 PM (+1)", 540, "Daily (Verify NTES)", "3A + First/Second Class NMR", 850, "Reference Sample • Verify Live on IRCTC", IndiaTravelCatalog.REFERENCE_LAST_UPDATED, "https://www.irctc.co.in", "Check IRCTC / NTES")
                } else if (input.travelMode == TravelMode.BUS) {
                    scheduledBuses.first().copy(stepOrder = 2, modeLabel = "Daylight Scenic Coach")
                } else {
                    scheduledTrains.firstOrNull { it.departure.contains("AM") }?.copy(stepOrder = 2) ?: primaryTrain.copy(stepOrder = 2)
                },
                TransportLeg(3, "Scenic Local Cab", "Ghat / Coastal Transfer", "Scenic-Leg", "$to Station", "$to Hill/Heritage Stay", "Arrival +10m", "Arrival +45m", 35, "Daily", "Local Cab", 400, "Indicative Local Estimate", IndiaTravelCatalog.REFERENCE_LAST_UPDATED, "https://maps.google.com/?q=$to", "View Scenic Route")
            )
        }

        val returnLegs = listOf(
            TransportLeg(1, "Cab", "Checkout Transfer", "Local", "$to Stay", "$to Station / Bus Hub", "08:00 PM", "08:30 PM", 30, "Daily", "Local Cab", 300, "Indicative Local Estimate", IndiaTravelCatalog.REFERENCE_LAST_UPDATED, "https://maps.google.com/?q=$to", "Open Map"),
            TransportLeg(2, "Return Train / Bus", "Return Express ($to -> $from)", "${primaryTrain.codeOrNumber}-R", "$to Hub", "$from Hub", "09:15 PM", "05:30 AM", 495, "Daily (Verify Live)", "3A / AC Sleeper (Ref)", onwardLegs.getOrNull(1)?.indicativeFareInr ?: primaryTrain.indicativeFareInr, "Reference Sample • Verify Live Return", IndiaTravelCatalog.REFERENCE_LAST_UPDATED, "https://enquiry.indianrail.gov.in", "Check Return NTES"),
            TransportLeg(3, "Metro / Cab", "Home Drop", "Local", "$from Hub", "Home ($from)", "05:45 AM", "06:25 AM", 40, "Daily", "Auto / Cab", 280, "Indicative Local Estimate", IndiaTravelCatalog.REFERENCE_LAST_UPDATED, "https://maps.google.com/?q=$from", "Open Map")
        )

        val waypoints = buildRouteWaypoints(from, to, stateCode, scenicAdvisory)
        val travelModeMaps = when (input.travelMode) {
            TravelMode.TRAIN, TravelMode.BUS, TravelMode.MIXED -> "transit"
            else -> "driving"
        }
        val mapsDirectionsUrl = buildGoogleMapsDirectionsUrl(from, to, travelModeMaps)

        val totalDur = onwardLegs.sumOf { it.durationMins }
        val totalCost = onwardLegs.sumOf { it.indicativeFareInr }

        return RouteBundle(
            id = "route_${from.lowercase()}_${to.lowercase()}_${mode.name.lowercase()}",
            fromCity = from,
            toCity = to,
            toStateCode = stateCode,
            comparisonMode = mode,
            totalDurationMins = totalDur,
            estimatedCostPerPersonInr = totalCost,
            onwardLegs = onwardLegs,
            scheduledTrains = scheduledTrains,
            scheduledBuses = scheduledBuses,
            routeWaypoints = waypoints,
            googleMapsDirectionsUrl = mapsDirectionsUrl,
            returnSummary = "Overnight Return Express from $to Hub to $from (~8h 15m) + morning Metro/Cab drop",
            returnLegs = returnLegs,
            backupOptionTitle = "Backup: ${if (stateCode == "TN") "TNSTC / SETC" else "State RTC"} AC Sleeper Coach",
            backupOptionDetail = "If rail waitlist is high, board evening AC Sleeper bus from $from Central Terminus to $to (~₹650–₹1,350, 7–9 hrs). Verify live seats on official State RTC portal.",
            scenicAdvisory = scenicAdvisory,
            dataStatusNote = "Reference sample schedules & indicative fares shown. IRCTC has no public API — verify live train running status on NTES / IRCTC and live bus seats on State RTC.",
            lastUpdated = IndiaTravelCatalog.REFERENCE_LAST_UPDATED
        )
    }

    private fun buildScheduledTrains(
        from: String,
        fromLower: String,
        to: String,
        toLower: String,
        isMadurai: Boolean,
        isRameswaram: Boolean,
        isOoty: Boolean,
        isKodai: Boolean,
        isKanyakumari: Boolean,
        stateCode: String
    ): List<TransportLeg> {
        val ntesUrl = "https://enquiry.indianrail.gov.in"
        val irctcUrl = "https://www.irctc.co.in"
        return when {
            fromLower.contains("chennai") && isMadurai -> listOf(
                TransportLeg(1, "Train", "Vaigai Superfast Express", "12635", "Chennai Egmore (MS)", "Madurai Jn (MDU)", "01:50 PM", "09:15 PM", 445, "Daily", "2S ₹190 • CC ₹685 (Ref)", 685, "NTES / IRCTC Reference", IndiaTravelCatalog.REFERENCE_LAST_UPDATED, irctcUrl, "Book on IRCTC"),
                TransportLeg(2, "Train", "Madurai Vande Bharat Express", "20671", "Chennai Egmore (MS)", "Madurai Jn (MDU)", "06:10 AM", "12:15 PM", 365, "Except Tue", "CC ₹1,290 • EC ₹2,340 (Ref)", 1290, "NTES / IRCTC Reference", IndiaTravelCatalog.REFERENCE_LAST_UPDATED, irctcUrl, "Check IRCTC"),
                TransportLeg(3, "Train", "Pandian Superfast Express", "12637", "Chennai Egmore (MS)", "Madurai Jn (MDU)", "09:40 PM", "05:25 AM", 465, "Daily", "SL ₹325 • 3A ₹860 • 2A ₹1,210 (Ref)", 325, "NTES / IRCTC Reference", IndiaTravelCatalog.REFERENCE_LAST_UPDATED, ntesUrl, "Check Live NTES"),
                TransportLeg(4, "Train", "Tejas Express", "22671", "Chennai Egmore (MS)", "Madurai Jn (MDU)", "06:00 AM", "12:15 PM", 375, "Except Thu", "CC ₹1,320 • EC ₹2,410 (Ref)", 1320, "NTES / IRCTC Reference", IndiaTravelCatalog.REFERENCE_LAST_UPDATED, irctcUrl, "Book on IRCTC")
            )
            fromLower.contains("chennai") && isRameswaram -> listOf(
                TransportLeg(1, "Train", "Sethu Superfast Express", "22661", "Chennai Egmore (MS)", "Rameswaram (RMM)", "05:45 PM", "04:35 AM", 650, "Daily", "SL ₹360 • 3A ₹955 • 2A ₹1,360 (Ref)", 360, "NTES / IRCTC Reference", IndiaTravelCatalog.REFERENCE_LAST_UPDATED, irctcUrl, "Book on IRCTC"),
                TransportLeg(2, "Train", "Boat Mail / Rameswaram Express", "16751", "Chennai Egmore (MS)", "Rameswaram (RMM)", "07:15 PM", "07:55 AM", 760, "Daily", "SL ₹345 • 3A ₹920 • 1A ₹2,180 (Ref)", 345, "NTES / IRCTC Reference", IndiaTravelCatalog.REFERENCE_LAST_UPDATED, ntesUrl, "Check Live NTES")
            )
            isOoty -> listOf(
                TransportLeg(1, "Train", "Nilgiri (Blue Mountain) Express", "12671", "$from Central", "Mettupalayam (MTP)", "09:05 PM", "06:15 AM", 550, "Daily", "SL ₹330 • 3A ₹890 • 1A ₹2,040 (Ref)", 330, "NTES / IRCTC Reference", IndiaTravelCatalog.REFERENCE_LAST_UPDATED, irctcUrl, "Book on IRCTC"),
                TransportLeg(2, "Toy Train", "Nilgiri Mountain Railway (UNESCO)", "56136", "Mettupalayam (MTP)", "Udhagamandalam / Ooty (UAM)", "07:10 AM", "12:00 PM", 290, "Daily (Weather Permitting)", "2S ₹295 • FC ₹600 (Ref)", 295, "Southern Railway Heritage", IndiaTravelCatalog.REFERENCE_LAST_UPDATED, irctcUrl, "Book NMR on IRCTC"),
                TransportLeg(3, "Train", "Cheran / Kovai Express + Ghat Bus", "12673 / 12675", "$from Central", "Coimbatore Jn (CBE)", "06:15 AM", "01:40 PM", 445, "Daily", "2S ₹205 • CC ₹715 (Ref)", 715, "NTES / IRCTC Reference", IndiaTravelCatalog.REFERENCE_LAST_UPDATED, ntesUrl, "Check NTES")
            )
            isKodai -> listOf(
                TransportLeg(1, "Train", "Pandian / Nellai Express to KQN", "12637", "$from Hub", "Kodaikanal Road (KQN)", "09:40 PM", "04:40 AM", 420, "Daily", "SL ₹315 • 3A ₹840 (Ref)", 315, "NTES / IRCTC Reference", IndiaTravelCatalog.REFERENCE_LAST_UPDATED, irctcUrl, "Book on IRCTC"),
                TransportLeg(2, "Train", "Vaigai Day Express to KQN", "12635", "$from Hub", "Kodaikanal Road (KQN)", "01:50 PM", "08:25 PM", 395, "Daily", "2S ₹180 • CC ₹650 (Ref)", 650, "NTES / IRCTC Reference", IndiaTravelCatalog.REFERENCE_LAST_UPDATED, ntesUrl, "Check Live NTES")
            )
            isKanyakumari -> listOf(
                TransportLeg(1, "Train", "Kanyakumari Superfast Express", "12633", "$from Hub", "Kanniyakumari (CAPE)", "05:15 PM", "05:35 AM", 740, "Daily", "SL ₹390 • 3A ₹1,040 • 2A ₹1,490 (Ref)", 390, "NTES / IRCTC Reference", IndiaTravelCatalog.REFERENCE_LAST_UPDATED, irctcUrl, "Book on IRCTC"),
                TransportLeg(2, "Train", "Ananthapuri Express", "20635", "$from Hub", "Nagercoil / CAPE", "07:50 PM", "07:30 AM", 700, "Daily", "SL ₹375 • 3A ₹995 (Ref)", 375, "NTES / IRCTC Reference", IndiaTravelCatalog.REFERENCE_LAST_UPDATED, ntesUrl, "Check Live NTES")
            )
            stateCode == "KA" -> listOf(
                TransportLeg(1, "Train", "Shatabdi / Vande Bharat Express (Ref)", "12007 / 20607", "$from Junction", "$to / Nearest Rail Hub", "06:00 AM", "11:00 AM", 300, "Except Wed", "CC ₹950 • EC ₹1,850 (Ref)", 950, "NTES / IRCTC Reference", IndiaTravelCatalog.REFERENCE_LAST_UPDATED, irctcUrl, "Book on IRCTC"),
                TransportLeg(2, "Train", "Hampi / Golgumbaz Overnight Express (Ref)", "16592", "$from Junction", "$to / Hub Railhead", "09:50 PM", "06:30 AM", 520, "Daily", "SL ₹295 • 3A ₹790 (Ref)", 295, "NTES / IRCTC Reference", IndiaTravelCatalog.REFERENCE_LAST_UPDATED, ntesUrl, "Check Live NTES")
            )
            else -> listOf(
                TransportLeg(1, "Train", "Morning Intercity / Vande Bharat (Ref)", "VB-Ref", "$from Central", "$to / Nearest Junction", "06:20 AM", "12:45 PM", 385, "Daily (Verify NTES)", "2S ₹240 • CC ₹1,120 (Ref)", 850, "Reference Sample • Check Live on NTES", IndiaTravelCatalog.REFERENCE_LAST_UPDATED, irctcUrl, "Verify on IRCTC"),
                TransportLeg(2, "Train", "Overnight Superfast Mail (Ref)", "SF-Exp", "$from Terminus", "$to Railhead", "09:15 PM", "06:05 AM", 530, "Daily (Verify NTES)", "SL ₹340 • 3A ₹910 • 2A ₹1,320 (Ref)", 340, "Reference Sample • Check Live on NTES", IndiaTravelCatalog.REFERENCE_LAST_UPDATED, ntesUrl, "Check Live NTES"),
                TransportLeg(3, "Train", "Garib Rath / Jan Shatabdi (Ref)", "JS-Ref", "$from Junction", "$to Junction", "02:30 PM", "09:40 PM", 430, "Mon, Wed, Fri", "2S ₹220 • 3A ₹690 (Ref)", 490, "Reference Sample • Check Live on NTES", IndiaTravelCatalog.REFERENCE_LAST_UPDATED, irctcUrl, "Check IRCTC")
            )
        }
    }

    private fun buildScheduledBuses(
        from: String,
        to: String,
        stateCode: String,
        stateBusPortal: Pair<String, String>,
        isOoty: Boolean,
        isMahabalipuram: Boolean
    ): List<TransportLeg> {
        val rtcName = when (stateCode) {
            "TN", "PY" -> "TNSTC / SETC"
            "KA" -> "KSRTC Airavat / Rajahamsa"
            "AP" -> "APSRTC Garuda / Amaravati"
            "TG" -> "TGSRTC Rajadhani / Lahari"
            "KL" -> "Kerala RTC Swift / Minnal"
            "MH" -> "MSRTC Shivneri / Shivshahi"
            "RJ" -> "RSRTC Volvo / Express"
            "HP" -> "HRTC Himsuta"
            else -> "State RTC Intercity"
        }

        return if (isMahabalipuram) {
            listOf(
                TransportLeg(1, "Bus", "MTC 588 / 109 ECR Express", "MTC-588", "$from Adyar / Thiruvanmiyur", "Mahabalipuram Bus Stand", "Every 20 min (05:30 AM – 09:30 PM)", "~1h 40m after boarding", 100, "Daily", "Deluxe Non-AC", 65, "MTC / TNSTC Reference", IndiaTravelCatalog.REFERENCE_LAST_UPDATED, stateBusPortal.first, stateBusPortal.second),
                TransportLeg(2, "Bus", "TNSTC Villupuram ECR Coach", "ECR-Exp", "$from Koyambedu / Kilambakkam", "Mahabalipuram Bypass", "06:30 AM, 09:00 AM, 04:00 PM", "08:20 AM / 10:50 AM", 110, "Daily", "Express Pushback", 95, "TNSTC Reference", IndiaTravelCatalog.REFERENCE_LAST_UPDATED, stateBusPortal.first, stateBusPortal.second)
            )
        } else if (isOoty) {
            listOf(
                TransportLeg(1, "Bus", "$rtcName Night AC Sleeper", "SETC-AC", "$from Kilambakkam / Central", "Ooty Charing Cross Bus Stand", "08:30 PM", "06:30 AM", 600, "Daily", "AC Sleeper / Semi-Sleeper", 1150, "State RTC Reference", IndiaTravelCatalog.REFERENCE_LAST_UPDATED, stateBusPortal.first, stateBusPortal.second),
                TransportLeg(2, "Bus", "TNSTC Mettupalayam -> Ooty Ghat Bus", "MTP-OOTY", "Mettupalayam / Coimbatore", "Ooty Central Bus Stand", "Every 30 min (05:30 AM – 08:30 PM)", "~2h 15m ascent", 135, "Daily", "Hill Mountain Coach", 85, "TNSTC Nilgiris Division", IndiaTravelCatalog.REFERENCE_LAST_UPDATED, stateBusPortal.first, stateBusPortal.second),
                TransportLeg(3, "Bus", "Intercity Volvo Multi-Axle (Ref)", "VOL-02", "$from Bus Terminus", "Ooty Bus Terminus", "09:45 PM", "07:15 AM", 570, "Daily", "AC Multi-Axle Seater", 1450, "Reference Operator Schedule", IndiaTravelCatalog.REFERENCE_LAST_UPDATED, "https://www.redbus.in", "Compare Live Buses")
            )
        } else {
            listOf(
                TransportLeg(1, "Bus", "$rtcName Super Deluxe (Ref)", "RTC-DLX", "$from Central Bus Terminus", "$to Central Bus Stand", "09:00 PM", "05:45 AM", 525, "Daily", "Non-AC Pushback / Ultra Deluxe", 580, "State RTC Reference", IndiaTravelCatalog.REFERENCE_LAST_UPDATED, stateBusPortal.first, stateBusPortal.second),
                TransportLeg(2, "Bus", "$rtcName AC Sleeper (Ref)", "RTC-AC", "$from Bus Terminus", "$to Bypass / Main Stand", "10:15 PM", "06:30 AM", 495, "Daily", "AC Sleeper (2+1)", 1050, "State RTC Reference", IndiaTravelCatalog.REFERENCE_LAST_UPDATED, stateBusPortal.first, stateBusPortal.second),
                TransportLeg(3, "Bus", "Daytime Express Coach (Ref)", "RTC-DAY", "$from Bus Stand", "$to Main Bus Stand", "07:00 AM", "03:30 PM", 510, "Daily", "Express 2+2 Seater", 490, "Reference Operator Schedule", IndiaTravelCatalog.REFERENCE_LAST_UPDATED, "https://www.redbus.in", "Check Live Operators")
            )
        }
    }

    private fun buildRouteWaypoints(
        from: String,
        to: String,
        stateCode: String,
        scenicAdvisory: ScenicRoadAdvisory?
    ): List<RouteWaypoint> {
        val fromCoord = IndiaTravelCatalog.hubCoordinates(from)
        val toCoord = IndiaTravelCatalog.hubCoordinates(to)
        val midLat = (fromCoord.first + toCoord.first) / 2.0
        val midLng = (fromCoord.second + toCoord.second) / 2.0
        val midLabel = scenicAdvisory?.viewpoints?.firstOrNull() ?: "$stateCode Highway Junction"

        val nearPlace = IndiaTravelCatalog.allPlaces.firstOrNull {
            it.stateCode == stateCode && (it.city.contains(to, ignoreCase = true) || to.contains(it.city, ignoreCase = true))
        } ?: IndiaTravelCatalog.allPlaces.firstOrNull { it.stateCode == stateCode }

        val list = mutableListOf(
            RouteWaypoint("Start: $from", fromCoord.first, fromCoord.second),
            RouteWaypoint("En-route: $midLabel", midLat, midLng),
            RouteWaypoint("Hub: $to", toCoord.first, toCoord.second)
        )
        if (nearPlace != null) {
            list += RouteWaypoint("Spot: ${nearPlace.name.take(24)}", nearPlace.lat, nearPlace.lng)
        }
        return list
    }

    fun buildGoogleMapsDirectionsUrl(from: String, to: String, travelMode: String = "driving"): String {
        val o = URLEncoder.encode("$from, India", "UTF-8")
        val d = URLEncoder.encode("$to, India", "UTF-8")
        return "https://www.google.com/maps/dir/?api=1&origin=$o&destination=$d&travelmode=$travelMode"
    }

    fun createPlaceItineraryBlock(
        id: String,
        place: PlaceDetail,
        destinationCity: String,
        centerLat: Double,
        centerLng: Double,
        day: Int,
        orderInDay: Int,
        travelers: Int,
        isUserAdded: Boolean = false
    ): ItineraryBlock {
        val distKm = IndiaTravelCatalog.haversineKm(centerLat, centerLng, place.lat, place.lng)
        val roundTripKm = distKm * 2
        val sideTripCost = estimateSideTripRoundTripInr(distKm, travelers)
        val distNote = if (distKm <= 5) {
            "In $destinationCity"
        } else {
            "$distKm km from $destinationCity ($roundTripKm km round trip • Est. +₹$sideTripCost travel)"
        }
        return ItineraryBlock(
            id = id,
            day = day,
            orderInDay = orderInDay,
            durationMins = place.timeNeededMins.coerceIn(60, 180),
            title = place.name,
            openCloseHours = place.timings,
            bestTimeToVisit = place.bestTimeToVisit,
            howToVisit = "$distNote • ${place.howToReach}",
            subtitle = "${place.city} • ${place.category.label} • ${if (distKm <= 5) "In $destinationCity" else "$distKm km ($roundTripKm km RT)"}",
            blockType = "place",
            placeId = place.id,
            lat = place.lat,
            lng = place.lng,
            costInr = place.entryFeeInr * travelers.coerceAtLeast(1),
            oneWayDistanceKm = distKm,
            roundTripDistanceKm = roundTripKm,
            sideTripTransportInr = sideTripCost,
            isUserAddedNearby = isUserAdded
        )
    }

    fun generateItinerary(
        input: TripDraftInput,
        routeBundle: RouteBundle,
        allAvailablePlaces: List<PlaceDetail> = IndiaTravelCatalog.allPlaces,
        customAddedPlaceIds: Set<String> = emptySet()
    ): List<ItineraryBlock> {
        val nearby = findNearbyPlacesForTrip(
            toCity = input.toCity,
            toStateCode = input.toStateCode,
            days = input.days,
            interests = input.interests,
            allAvailablePlaces = allAvailablePlaces,
            travelers = input.totalTravelers
        )
        val stateFallback = allAvailablePlaces
            .filter { it.stateCode == input.toStateCode }
            .map {
                val dist = IndiaTravelCatalog.haversineKm(
                    nearby.destinationCenterLat,
                    nearby.destinationCenterLng,
                    it.lat,
                    it.lng
                )
                NearbyDestinationStop(
                    place = it,
                    distanceKm = dist,
                    roundTripKm = dist * 2,
                    estimatedRoundTripCabInr = estimateSideTripRoundTripInr(dist, input.totalTravelers),
                    bandLabel = if (dist <= 50) "Nearby (≤50 km)" else "Regional ($dist km)"
                )
            }

        val coreAnd50Km = nearby.placesWithin50Km
        val excursion51To100Km = nearby.placesWithin100Km.filter { it.distanceKm > 50 }
        val baseAutoStops = when {
            input.days <= 2 -> coreAnd50Km
            else -> (coreAnd50Km + excursion51To100Km).distinctBy { it.place.id }
        }

        val candidateStops = if (baseAutoStops.size >= 2) {
            baseAutoStops
        } else {
            (baseAutoStops + stateFallback).distinctBy { it.place.id }
        }.ifEmpty {
            allAvailablePlaces.take(8).map {
                NearbyDestinationStop(it, 0, 0, 0, "Regional Spot")
            }
        }

        val blocks = mutableListOf<ItineraryBlock>()
        var coreIdx = 0
        var farIdx = 0
        val usedIds = mutableSetOf<String>()
        val toCoords = nearby.destinationCenterLat to nearby.destinationCenterLng

        fun nextStop(preferExcursion: Boolean): NearbyDestinationStop {
            if (preferExcursion && excursion51To100Km.isNotEmpty()) {
                val unusedFar = excursion51To100Km.firstOrNull { it.place.id !in usedIds }
                if (unusedFar != null) {
                    usedIds += unusedFar.place.id
                    return unusedFar
                }
                val fallbackFar = excursion51To100Km[farIdx % excursion51To100Km.size]
                farIdx++
                return fallbackFar
            }
            val unused = candidateStops.firstOrNull { it.place.id !in usedIds }
            if (unused != null) {
                usedIds += unused.place.id
                return unused
            }
            val picked = candidateStops[coreIdx % candidateStops.size]
            coreIdx++
            return picked
        }

        val clampedDays = input.days.coerceIn(1, 15)
        for (day in 1..clampedDays) {
            if (day == 1) {
                blocks += ItineraryBlock(
                    id = "d${day}_arrive",
                    day = day,
                    orderInDay = 1,
                    durationMins = 60,
                    title = "Arrive at ${input.toCity} & Check-in",
                    openCloseHours = "Hotel check-in typically 12:00 PM (early bag drop available)",
                    bestTimeToVisit = "Arrive & settle in via ${routeBundle.onwardLegs.lastOrNull()?.modeLabel ?: "local cab/bus"}",
                    howToVisit = "From ${input.toCity} Railway Station / Bus Stand take a prepaid auto or local cab to your stay.",
                    subtitle = "Freshen up & luggage drop",
                    blockType = "transit",
                    lat = toCoords.first,
                    lng = toCoords.second,
                    costInr = 300
                )
            } else {
                blocks += ItineraryBlock(
                    id = "d${day}_localfood",
                    day = day,
                    orderInDay = 1,
                    durationMins = 45,
                    title = if (day >= 3 && excursion51To100Km.isNotEmpty()) {
                        "Breakfast & Day Excursion (50–100 km Belt)"
                    } else {
                        "Regional Breakfast & Local Trail"
                    },
                    openCloseHours = "06:30 AM – 10:30 AM (Local tiffin centres)",
                    bestTimeToVisit = "Early morning before temple, falls, or highway excursion traffic",
                    howToVisit = "Walk or short auto near town market / main transit junction.",
                    subtitle = if (day >= 3) "Surrounding spots up to 100 km from ${input.toCity}" else "Nearby places within 50 km",
                    blockType = "meal",
                    lat = toCoords.first,
                    lng = toCoords.second,
                    costInr = 250 * input.totalTravelers
                )
            }

            val stopsToday = if (candidateStops.size >= 3) 3 else candidateStops.size.coerceAtLeast(1)
            for (slot in 1..stopsToday) {
                val prefer100Km = input.days >= 3 && day >= 3 && slot <= 2
                val stopWrap = nextStop(preferExcursion = prefer100Km)
                blocks += createPlaceItineraryBlock(
                    id = "d${day}_p${slot}_${stopWrap.place.id}",
                    place = stopWrap.place,
                    destinationCity = input.toCity,
                    centerLat = toCoords.first,
                    centerLng = toCoords.second,
                    day = day,
                    orderInDay = slot + 1,
                    travelers = input.totalTravelers,
                    isUserAdded = stopWrap.place.id in customAddedPlaceIds
                )
            }

            if (day == clampedDays) {
                // Attach any user-added nearby spots (up to 200 km) that weren't already placed above
                val missingCustom = customAddedPlaceIds
                    .filter { cid -> blocks.none { it.placeId == cid } }
                    .mapNotNull { cid -> allAvailablePlaces.firstOrNull { it.id == cid } }
                missingCustom.forEachIndexed { idx, extraPlace ->
                    blocks += createPlaceItineraryBlock(
                        id = "custom_${extraPlace.id}_d$day",
                        place = extraPlace,
                        destinationCity = input.toCity,
                        centerLat = toCoords.first,
                        centerLng = toCoords.second,
                        day = clampedDays,
                        orderInDay = stopsToday + 2 + idx,
                        travelers = input.totalTravelers,
                        isUserAdded = true
                    )
                }

                blocks += ItineraryBlock(
                    id = "d${day}_return",
                    day = day,
                    orderInDay = stopsToday + 2 + missingCustom.size,
                    durationMins = 90,
                    title = "Dinner & Return Departure",
                    openCloseHours = "Evening trains/buses typically depart 07:30 PM – 10:30 PM",
                    bestTimeToVisit = "Reach station/bus hub 45 mins prior to departure",
                    howToVisit = routeBundle.returnSummary,
                    subtitle = "Head back to ${input.fromCity}",
                    blockType = "transit",
                    lat = toCoords.first,
                    lng = toCoords.second,
                    costInr = 400 * input.totalTravelers
                )
            }
        }
        return renumberDayOrder(blocks)
    }

    /**
     * Updates stop sequence numbers inside each day without imposing rigid user time-slots.
     */
    fun renumberDayOrder(blocks: List<ItineraryBlock>): List<ItineraryBlock> {
        val grouped = blocks.groupBy { it.day }.toSortedMap()
        val result = mutableListOf<ItineraryBlock>()
        for ((_, dayBlocks) in grouped) {
            dayBlocks.forEachIndexed { idx, block ->
                result += block.copy(orderInDay = idx + 1)
            }
        }
        return result
    }

    fun calculateBudget(
        input: TripDraftInput,
        routeBundle: RouteBundle,
        stays: List<StayOption>,
        blocks: List<ItineraryBlock>
    ): BudgetBreakdown {
        val travelMultiplier = input.adults + (input.kids * 0.5) + (input.seniors * 0.85)
        val roundTripPerHead = routeBundle.estimatedCostPerPersonInr * 2
        val travelTotal = (roundTripPerHead * travelMultiplier).roundToInt()

        val placeBlocks = blocks.filter { it.blockType == "place" }
        val sideTripBlocks = placeBlocks
            .filter { it.roundTripDistanceKm > 0 && it.oneWayDistanceKm > 5 }
            .distinctBy { it.placeId.ifBlank { it.id } }
        val sideTripTravelTotal = sideTripBlocks.sumOf {
            if (it.sideTripTransportInr > 0) it.sideTripTransportInr
            else estimateSideTripRoundTripInr(it.oneWayDistanceKm, input.totalTravelers)
        }
        val totalSideTripKm = sideTripBlocks.sumOf { it.roundTripDistanceKm }

        val avgNightlyStay = stays.firstOrNull()?.pricePerNightInr ?: 2400
        val roomsNeeded = ((input.totalTravelers + 1) / 2).coerceAtLeast(1)
        val nights = (input.days - 1).coerceAtLeast(1)
        val stayTotal = avgNightlyStay * roomsNeeded * nights

        val foodTotal = input.days * input.totalTravelers * 650
        val ticketsTotal = placeBlocks.sumOf { it.costInr }

        return BudgetBreakdown(
            travelInr = travelTotal,
            sideTripTravelInr = sideTripTravelTotal,
            totalSideTripKm = totalSideTripKm,
            stayInr = stayTotal,
            foodInr = foodTotal,
            ticketsInr = ticketsTotal
        )
    }
}
