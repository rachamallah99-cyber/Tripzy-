package com.example

import com.example.data.IndiaMapPolygons
import com.example.data.IndiaTravelCatalog
import com.example.data.LocalizationStrings
import com.example.data.RoutePlannerEngine
import com.example.model.AppLanguage
import com.example.model.InterestCategory
import com.example.model.ItineraryBlock
import com.example.model.PassportEntry
import com.example.model.RouteComparisonMode
import com.example.model.TripDraftInput
import com.example.ui.components.PassportBookPaginator
import com.google.firebase.Timestamp
import org.junit.Assert.*
import org.junit.Test

class RoutePlannerEngineTest {

    @Test
    fun buildAllRouteOptions_includesScheduledTrainsBusesWaypointsAndGoogleMaps() {
        val input = TripDraftInput(fromCity = "Chennai", toCity = "Ooty", toStateCode = "TN", days = 3)
        val routes = RoutePlannerEngine.buildAllRouteOptions(input)
        assertEquals(3, routes.size)
        assertTrue(routes.containsKey(RouteComparisonMode.FASTEST))
        assertTrue(routes.containsKey(RouteComparisonMode.CHEAPEST))
        assertTrue(routes.containsKey(RouteComparisonMode.MOST_SCENIC))

        val scenic = routes.getValue(RouteComparisonMode.MOST_SCENIC)
        assertTrue(scenic.onwardLegs.size >= 3)
        assertTrue(scenic.returnLegs.size >= 3)
        assertTrue(scenic.scheduledTrains.isNotEmpty())
        assertTrue(scenic.scheduledBuses.isNotEmpty())
        assertTrue(scenic.routeWaypoints.size >= 3)
        assertTrue(scenic.googleMapsDirectionsUrl.contains("google.com/maps/dir"))
        assertTrue(scenic.backupOptionDetail.isNotBlank())
        assertNotNull(scenic.scenicAdvisory)
        assertTrue(scenic.scenicAdvisory!!.permitOrEPass.contains("e-Pass"))
    }

    @Test
    fun generateItinerary_providesOpenCloseHoursBestTimeAndHowToVisit() {
        val input = TripDraftInput(fromCity = "Chennai", toCity = "Madurai", toStateCode = "TN", days = 2)
        val route = RoutePlannerEngine.buildAllRouteOptions(input).getValue(RouteComparisonMode.FASTEST)
        val blocks = RoutePlannerEngine.generateItinerary(input, route)
        assertTrue(blocks.isNotEmpty())
        val placeBlocks = blocks.filter { it.blockType == "place" }
        assertTrue(placeBlocks.isNotEmpty())
        placeBlocks.forEach { block ->
            assertTrue(block.openCloseHours.isNotBlank())
            assertTrue(block.bestTimeToVisit.isNotBlank())
            assertTrue(block.howToVisit.isNotBlank())
        }
    }

    @Test
    fun renumberDayOrder_updatesStopSequenceAfterReorder() {
        val blocks = listOf(
            ItineraryBlock(
                id = "a", day = 1, orderInDay = 1, durationMins = 60,
                title = "Stop A", openCloseHours = "06:00 AM - 06:00 PM",
                bestTimeToVisit = "Morning", howToVisit = "By local cab",
                subtitle = "", blockType = "place"
            ),
            ItineraryBlock(
                id = "b", day = 1, orderInDay = 2, durationMins = 90,
                title = "Stop B", openCloseHours = "07:00 AM - 08:00 PM",
                bestTimeToVisit = "Evening", howToVisit = "By bus",
                subtitle = "", blockType = "place"
            )
        )
        val reordered = RoutePlannerEngine.renumberDayOrder(listOf(blocks[1], blocks[0]))
        assertEquals("b", reordered[0].id)
        assertEquals(1, reordered[0].orderInDay)
        assertEquals(2, reordered[1].orderInDay)
    }

    @Test
    fun allIndiaCatalog_coversAll36StatesAndMultipleCategoriesPerState() {
        assertEquals(36, IndiaTravelCatalog.allRegions.size)
        IndiaTravelCatalog.allRegions.forEach { region ->
            val count = IndiaTravelCatalog.allPlaces.count { it.stateCode == region.code }
            assertTrue("Expected >= 3 places in ${region.name}, found $count", count >= 3)
        }
        assertTrue(IndiaTravelCatalog.allPlaces.any { it.category == InterestCategory.DAMS })
        assertTrue(IndiaTravelCatalog.allPlaces.any { it.category == InterestCategory.WATERFALLS })
        assertTrue(IndiaTravelCatalog.allPlaces.any { it.category == InterestCategory.BEACHES })
        assertTrue(IndiaTravelCatalog.allPlaces.any { it.category == InterestCategory.LAKES_SEA })
        val dist = IndiaTravelCatalog.haversineKm(13.0827, 80.2707, 12.6165, 80.1993)
        assertTrue(dist in 45..60)
    }

    @Test
    fun expanded1000PlacesAsset_hasAtLeast1000PlacesIncludingAndamanAndLakshadweep() {
        val candidates = listOf(
            java.io.File("src/main/assets/india_places_1000.json"),
            java.io.File("app/src/main/assets/india_places_1000.json")
        )
        val assetFile = candidates.firstOrNull { it.exists() }
        assertNotNull("Expected india_places_1000.json in assets", assetFile)

        val rawJson = assetFile!!.readText()
        val idMatches = Regex("\"id\":\"([^\"]+)\"").findAll(rawJson).map { it.groupValues[1] }.toList()
        val scMatches = Regex("\"sc\":\"([^\"]+)\"").findAll(rawJson).map { it.groupValues[1] }.toList()
        val catMatches = Regex("\"cat\":\"([^\"]+)\"").findAll(rawJson).map { it.groupValues[1] }.toList()
        val latMatches = Regex("\"lat\":([0-9.]+)").findAll(rawJson).map { it.groupValues[1].toDouble() }.toList()
        val lngMatches = Regex("\"lng\":([0-9.]+)").findAll(rawJson).map { it.groupValues[1].toDouble() }.toList()

        assertEquals(idMatches.size, scMatches.size)
        assertEquals(idMatches.size, catMatches.size)
        assertEquals(idMatches.size, latMatches.size)
        assertEquals(idMatches.size, lngMatches.size)

        val jsonIds = mutableSetOf<String>()
        val scCounts = mutableMapOf<String, Int>()
        IndiaTravelCatalog.allPlaces.forEach { place ->
            scCounts[place.stateCode] = (scCounts[place.stateCode] ?: 0) + 1
        }
        val kotlinIds = IndiaTravelCatalog.allPlaces.map { it.id }.toSet()

        for (i in idMatches.indices) {
            val id = idMatches[i]
            val sc = scMatches[i]
            val cat = catMatches[i]
            val lat = latMatches[i]
            val lng = lngMatches[i]

            assertFalse("Duplicate ID with Kotlin catalog: $id", id in kotlinIds)
            assertTrue("Duplicate ID inside JSON: $id", jsonIds.add(id))
            assertTrue("Invalid category: $cat", InterestCategory.entries.any { it.name == cat })
            assertTrue("Invalid latitude $lat for $id", lat in 6.0..38.0)
            assertTrue("Invalid longitude $lng for $id", lng in 68.0..98.0)
            scCounts[sc] = (scCounts[sc] ?: 0) + 1
        }

        val totalUnique = kotlinIds.size + jsonIds.size
        assertTrue("Expected >= 1000 unique India places, found $totalUnique", totalUnique >= 1000)
        assertTrue("Expected >= 25 Andaman & Nicobar places, found ${scCounts["AN"]}", (scCounts["AN"] ?: 0) >= 25)
        assertTrue("Expected >= 15 Lakshadweep places, found ${scCounts["LD"]}", (scCounts["LD"] ?: 0) >= 15)
        IndiaTravelCatalog.allRegions.forEach { region ->
            val count = scCounts[region.code] ?: 0
            assertTrue("Expected >= 10 places in ${region.name}, found $count", count >= 10)
        }
        assertTrue("Expected >= 37 Andaman & Nicobar places, found ${scCounts["AN"]}", (scCounts["AN"] ?: 0) >= 37)
    }

    @Test
    fun indiaMapPolygons_coversAll36StatesAndResolvesHitTests() {
        assertEquals(36, IndiaMapPolygons.stateGeometries.size)
        assertTrue(IndiaMapPolygons.surroundingLandPolygons.isNotEmpty())
        assertTrue(IndiaMapPolygons.seaLabels.isNotEmpty())
        IndiaTravelCatalog.allRegions.forEach { region ->
            val geom = IndiaMapPolygons.geometryFor(region.code)
            assertNotNull("Missing polygon geometry for ${region.code}", geom)
            assertTrue("Empty polygons for ${region.code}", geom!!.polygons.isNotEmpty())
            assertTrue("Missing capital name for ${region.code}", geom.capitalName.isNotBlank())
            val centerProj = IndiaMapPolygons.project(geom.labelCenter)
            assertEquals("Hit test failed for ${region.code}", region.code, IndiaMapPolygons.hitTestState(centerProj.x, centerProj.y))
        }

        val tnPt = IndiaMapPolygons.project(10.8, 78.4)
        assertEquals("TN", IndiaMapPolygons.hitTestState(tnPt.x, tnPt.y))

        val anPt = IndiaMapPolygons.project(11.6, 92.7)
        assertEquals("AN", IndiaMapPolygons.hitTestState(anPt.x, anPt.y))

        val ldPt = IndiaMapPolygons.project(10.5, 72.6)
        assertEquals("LD", IndiaMapPolygons.hitTestState(ldPt.x, ldPt.y))

        val rjPt = IndiaMapPolygons.project(26.9, 73.7)
        assertEquals("RJ", IndiaMapPolygons.hitTestState(rjPt.x, rjPt.y))
    }

    @Test
    fun passportBookPaginator_dividesEachPaperIntoFourCompartmentsChronologically() {
        val emptyPages = PassportBookPaginator.paginateEntries(emptyList())
        assertEquals(1, emptyPages.size)
        assertEquals(4, emptyPages[0].size)
        assertTrue(emptyPages[0].all { it == null })

        val sample4 = (1..4).map { idx ->
            PassportEntry(
                id = "e$idx",
                placeId = "p$idx",
                placeName = "Spot $idx",
                stateCode = "AN",
                visitDate = "2026-12-0$idx",
                createdAt = Timestamp((5 - idx).toLong() * 1000L, 0) // Reverse timestamps to verify chronological sort
            )
        }
        val fourPages = PassportBookPaginator.paginateEntries(sample4)
        assertEquals(2, fourPages.size) // Paper 1 full (4/4) + Paper 2 ready (0/4)
        assertEquals(4, fourPages[0].size)
        assertEquals(4, fourPages[1].size)
        assertEquals("Spot 4", fourPages[0][0]?.placeName) // Earliest timestamp sits on Paper 1 Compartment 1
        assertEquals("Spot 1", fourPages[0][3]?.placeName)
        assertTrue(fourPages[1].all { it == null })

        val sample5 = sample4 + PassportEntry(
            id = "e5",
            placeId = "p5",
            placeName = "Spot 5",
            stateCode = "TN",
            visitDate = "2026-12-12",
            createdAt = Timestamp(99999L, 0)
        )
        val fivePages = PassportBookPaginator.paginateEntries(sample5)
        assertEquals(2, fivePages.size)
        assertEquals("Spot 5", fivePages[1][0]?.placeName)
        assertNull(fivePages[1][1])

        val tenEmptyPages = PassportBookPaginator.paginateEntries(emptyList(), minPages = 10)
        assertEquals(10, tenEmptyPages.size)
        assertTrue(tenEmptyPages.all { it.size == 4 })

        val sample45 = (1..45).map { idx ->
            PassportEntry(
                id = "u$idx",
                placeId = "up$idx",
                placeName = "Place $idx",
                stateCode = "TN",
                visitDate = "2026-12-12",
                createdAt = Timestamp(idx.toLong() * 100L, 0)
            )
        }
        val manyPages = PassportBookPaginator.paginateEntries(sample45, minPages = 5)
        assertEquals(12, manyPages.size)
        assertEquals("Place 45", manyPages[11][0]?.placeName)
    }

    @Test
    fun findNearbyPlacesForTrip_scalesRadius50KmForTwoDaysAnd100KmForThreePlusDays() {
        assertEquals(50, RoutePlannerEngine.recommendedRadiusKmForDays(1))
        assertEquals(50, RoutePlannerEngine.recommendedRadiusKmForDays(2))
        assertEquals(100, RoutePlannerEngine.recommendedRadiusKmForDays(3))
        assertEquals(100, RoutePlannerEngine.recommendedRadiusKmForDays(5))

        // Base coordinate: Madurai (~9.9195, 78.1193)
        fun stubPlace(id: String, name: String, lat: Double, lng: Double) = com.example.model.PlaceDetail(
            id = id,
            name = name,
            city = name,
            stateCode = "TN",
            stateName = "Tamil Nadu",
            category = InterestCategory.WATERFALLS,
            lat = lat,
            lng = lng,
            photoRes = 0,
            photoCredit = "Wiki",
            sourceLabel = "Test",
            lastUpdated = "2026-12",
            historySummary = "Test",
            legendNote = null,
            timings = "06:00 AM - 06:00 PM",
            bestTimeToVisit = "Morning",
            entryFeeInr = 0,
            entryFeeNote = "Free",
            bestSeason = "All",
            timeNeededMins = 90,
            distanceFromHubKm = 0,
            howToReach = "Cab",
            safetyTips = "Safe"
        )

        val core10Km = stubPlace("p10", "Core Spot 10km", 9.99, 78.12)       // ~8 km
        val near40Km = stubPlace("p40", "Nearby Falls 40km", 10.26, 78.12)  // ~38 km
        val far85Km = stubPlace("p85", "Excursion Dam 85km", 10.68, 78.12)  // ~85 km
        val out180Km = stubPlace("p180", "Far Peak 180km", 11.55, 78.12)    // ~181 km
        val wayOut260Km = stubPlace("p260", "Outside 260km", 12.26, 78.12) // ~260 km
        val pool = listOf(core10Km, near40Km, far85Km, out180Km, wayOut260Km)

        val twoDaySummary = RoutePlannerEngine.findNearbyPlacesForTrip(
            toCity = "Madurai",
            toStateCode = "TN",
            days = 2,
            allAvailablePlaces = pool
        )
        assertEquals(50, twoDaySummary.recommendedRadiusKm)
        assertEquals(listOf("p10", "p40"), twoDaySummary.activeRadiusPlaces.map { it.place.id })
        assertFalse("p85" in twoDaySummary.activeRadiusPlaces.map { it.place.id })
        assertFalse("p180" in twoDaySummary.placesWithin100Km.map { it.place.id })
        assertTrue("Expected 180km place in 200km discovery", "p180" in twoDaySummary.placesWithin200Km.map { it.place.id })
        assertFalse("p260" in twoDaySummary.placesWithin200Km.map { it.place.id })

        val p180Stop = twoDaySummary.placesWithin200Km.first { it.place.id == "p180" }
        assertEquals(p180Stop.distanceKm * 2, p180Stop.roundTripKm)
        assertTrue(p180Stop.estimatedRoundTripCabInr > 0)

        val threeDaySummary = RoutePlannerEngine.findNearbyPlacesForTrip(
            toCity = "Madurai",
            toStateCode = "TN",
            days = 3,
            allAvailablePlaces = pool
        )
        assertEquals(100, threeDaySummary.recommendedRadiusKm)
        assertEquals(setOf("p10", "p40", "p85"), threeDaySummary.activeRadiusPlaces.map { it.place.id }.toSet())
        assertTrue("p180" in threeDaySummary.placesWithin200Km.map { it.place.id })

        val threeDayInput = TripDraftInput(fromCity = "Chennai", toCity = "Madurai", toStateCode = "TN", days = 3)
        val route = RoutePlannerEngine.buildAllRouteOptions(threeDayInput).getValue(RouteComparisonMode.MOST_SCENIC)
        val baseItinerary = RoutePlannerEngine.generateItinerary(threeDayInput, route, pool)
        val day3PlaceIds = baseItinerary.filter { it.day == 3 && it.blockType == "place" }.map { it.placeId }
        assertTrue("Expected 85km excursion stop on Day 3 of 3-day itinerary", "p85" in day3PlaceIds)
        val excursionSubtitle = baseItinerary.first { it.placeId == "p85" }.subtitle
        assertTrue("Expected round-trip km in subtitle, got $excursionSubtitle", excursionSubtitle.contains("km RT"))

        val baseBudget = RoutePlannerEngine.calculateBudget(threeDayInput, route, emptyList(), baseItinerary)
        val with200KmAddedItinerary = RoutePlannerEngine.generateItinerary(
            input = threeDayInput,
            routeBundle = route,
            allAvailablePlaces = pool,
            customAddedPlaceIds = setOf("p180")
        )
        assertTrue("Expected custom added 180km place in itinerary", with200KmAddedItinerary.any { it.placeId == "p180" && it.isUserAddedNearby })
        val addedBudget = RoutePlannerEngine.calculateBudget(threeDayInput, route, emptyList(), with200KmAddedItinerary)
        assertTrue(
            "Expected sideTripTravelInr (${addedBudget.sideTripTravelInr}) > base (${baseBudget.sideTripTravelInr})",
            addedBudget.sideTripTravelInr > baseBudget.sideTripTravelInr
        )
        assertTrue(
            "Expected totalSideTripKm (${addedBudget.totalSideTripKm}) > base (${baseBudget.totalSideTripKm})",
            addedBudget.totalSideTripKm > baseBudget.totalSideTripKm
        )
        assertTrue(addedBudget.totalInr > baseBudget.totalInr)
    }

    @Test
    fun allIndianLanguages_excludesTopThreeAndProvidesLocalizedStringsForAll() {
        val quick = AppLanguage.quickBarLanguages
        val others = AppLanguage.otherIndianLanguages

        assertEquals(listOf(AppLanguage.EN, AppLanguage.HI, AppLanguage.TE), quick)
        assertEquals(20, others.size)
        assertEquals(23, AppLanguage.entries.size)
        assertFalse(AppLanguage.EN in others)
        assertFalse(AppLanguage.HI in others)
        assertFalse(AppLanguage.TE in others)

        val enStrings = LocalizationStrings.get(AppLanguage.EN)
        others.forEach { lang ->
            val loc = LocalizationStrings.get(lang)
            assertTrue("Missing tagline for ${lang.code}", loc.tagline.isNotBlank())
            assertTrue("Missing navHome for ${lang.code}", loc.navHome.isNotBlank())
            assertTrue("Missing quickPlanCta for ${lang.code}", loc.quickPlanCta.isNotBlank())
            assertNotEquals(
                "Expected localized strings (not raw English fallback) for ${lang.code}",
                enStrings.navHome,
                loc.navHome
            )
        }
    }
}
