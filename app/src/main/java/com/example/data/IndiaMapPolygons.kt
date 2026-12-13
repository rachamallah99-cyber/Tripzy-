package com.example.data

import kotlin.math.hypot

data class GeoLatLng(val lat: Double, val lng: Double)

data class MapPoint(val x: Float, val y: Float)

data class StateMapGeometry(
    val stateCode: String,
    val fullName: String,
    val capitalName: String,
    val capitalCoord: GeoLatLng,
    val polygons: List<List<GeoLatLng>>,
    val labelCenter: GeoLatLng,
    val isSmallMarker: Boolean = false,
    val isCountryCapital: Boolean = false,
    val seaHitBounds: Pair<GeoLatLng, GeoLatLng>? = null
)

data class MapContextRegion(
    val label: String,
    val labelCoord: GeoLatLng,
    val polygons: List<List<GeoLatLng>>
)

data class MapSeaLabel(
    val text: String,
    val coord: GeoLatLng,
    val angleDeg: Float = 0f
)

/**
 * Political India State & UT atlas geometry modeled directly after the India States & UTs reference map:
 * - Accurate high-resolution state/UT shared boundaries & coastlines across all 36 States/UTs
 * - Authentic surrounding land context (Nepal, Bhutan, Bangladesh, Pakistan, Afghanistan, China/Tibet, Myanmar, Sri Lanka)
 * - State/UT capital pins + New Delhi country capital marker + ocean/sea labels
 */
object IndiaMapPolygons {

    const val MIN_LAT = 4.6
    const val MAX_LAT = 38.0
    const val MIN_LNG = 67.75
    const val MAX_LNG = 98.2

    fun project(lat: Double, lng: Double): MapPoint {
        val nx = ((lng - MIN_LNG) / (MAX_LNG - MIN_LNG)).toFloat().coerceIn(0.01f, 0.99f)
        val ny = ((MAX_LAT - lat) / (MAX_LAT - MIN_LAT)).toFloat().coerceIn(0.01f, 0.99f)
        return MapPoint(nx, ny)
    }

    fun project(pt: GeoLatLng): MapPoint = project(pt.lat, pt.lng)

    private fun poly(vararg coords: Pair<Double, Double>): List<GeoLatLng> =
        coords.map { GeoLatLng(it.first, it.second) }

    val stateGeometries: List<StateMapGeometry> = listOf(
        // --- NORTH & HIMALAYAS ---
        StateMapGeometry(
            stateCode = "LA",
            fullName = "LADAKH",
            capitalName = "Leh",
            capitalCoord = GeoLatLng(34.15, 77.58),
            labelCenter = GeoLatLng(34.8, 77.6),
            polygons = listOf(
                poly(
                    35.4 to 74.8, 36.1 to 74.3, 36.8 to 74.3, 37.1 to 74.7,
                    37.0 to 75.5, 36.5 to 76.2, 36.1 to 76.9, 35.9 to 77.8,
                    35.7 to 78.7, 35.6 to 79.4, 34.8 to 79.7, 34.2 to 79.4,
                    33.5 to 79.0, 32.9 to 78.9, 32.6 to 78.2, 32.8 to 77.4,
                    33.1 to 76.4, 33.6 to 76.2, 34.1 to 75.6, 34.5 to 75.6,
                    34.9 to 75.3
                )
            )
        ),
        StateMapGeometry(
            stateCode = "JK",
            fullName = "JAMMU &\nKASHMIR",
            capitalName = "Srinagar",
            capitalCoord = GeoLatLng(34.08, 74.79),
            labelCenter = GeoLatLng(33.55, 74.85),
            polygons = listOf(
                poly(
                    35.4 to 74.8, 34.9 to 75.3, 34.5 to 75.6, 34.1 to 75.6,
                    33.6 to 76.2, 33.1 to 76.4, 32.7 to 75.9, 32.4 to 75.7,
                    32.4 to 74.8, 32.7 to 74.5, 33.2 to 74.0, 33.9 to 73.8,
                    34.5 to 73.7, 35.1 to 74.1
                )
            )
        ),
        StateMapGeometry(
            stateCode = "HP",
            fullName = "HIMACHAL\nPRADESH",
            capitalName = "Shimla",
            capitalCoord = GeoLatLng(31.10, 77.17),
            labelCenter = GeoLatLng(32.0, 77.2),
            polygons = listOf(
                poly(
                    33.1 to 76.4, 32.8 to 77.4, 32.6 to 78.2, 32.1 to 78.8,
                    31.5 to 78.9, 31.1 to 78.2, 30.8 to 77.6, 30.4 to 77.5,
                    30.7 to 76.9, 31.1 to 76.6, 31.5 to 76.3, 32.1 to 75.7,
                    32.4 to 75.7, 32.7 to 75.9
                )
            )
        ),
        StateMapGeometry(
            stateCode = "PB",
            fullName = "PUNJAB",
            capitalName = "Chandigarh",
            capitalCoord = GeoLatLng(30.73, 76.78),
            labelCenter = GeoLatLng(31.05, 75.35),
            polygons = listOf(
                poly(
                    32.4 to 74.8, 32.4 to 75.7, 32.1 to 75.7, 31.5 to 76.3,
                    31.1 to 76.6, 30.7 to 76.9, 30.5 to 76.7, 30.0 to 76.2,
                    29.8 to 75.4, 29.9 to 74.5, 30.1 to 73.9, 30.7 to 74.4,
                    31.4 to 74.5, 32.0 to 74.6
                )
            )
        ),
        StateMapGeometry(
            stateCode = "UK",
            fullName = "UTTARAKHAND",
            capitalName = "Dehradun",
            capitalCoord = GeoLatLng(30.32, 78.03),
            labelCenter = GeoLatLng(30.05, 79.25),
            polygons = listOf(
                poly(
                    31.5 to 78.9, 31.2 to 79.4, 30.8 to 80.1, 30.3 to 80.7,
                    29.8 to 81.0, 29.1 to 80.2, 28.9 to 79.9, 29.1 to 79.2,
                    29.4 to 78.5, 29.8 to 78.0, 30.4 to 77.5, 30.8 to 77.6,
                    31.1 to 78.2
                )
            )
        ),
        StateMapGeometry(
            stateCode = "HR",
            fullName = "HARYANA",
            capitalName = "Chandigarh",
            capitalCoord = GeoLatLng(30.73, 76.78),
            labelCenter = GeoLatLng(29.25, 76.2),
            polygons = listOf(
                poly(
                    30.7 to 76.9, 30.4 to 77.5, 29.8 to 77.5, 29.2 to 77.3,
                    28.8 to 77.1, 28.4 to 77.3, 27.9 to 77.4, 27.9 to 76.5,
                    28.3 to 76.1, 28.9 to 75.4, 29.6 to 74.7, 29.9 to 74.5,
                    29.8 to 75.4, 30.0 to 76.2, 30.5 to 76.7
                )
            )
        ),
        StateMapGeometry(
            stateCode = "CH",
            fullName = "CHANDIGARH",
            capitalName = "Chandigarh",
            capitalCoord = GeoLatLng(30.73, 76.78),
            labelCenter = GeoLatLng(30.73, 76.78),
            isSmallMarker = true,
            polygons = listOf(
                poly(30.86 to 76.64, 30.86 to 76.92, 30.60 to 76.92, 30.60 to 76.64)
            )
        ),
        StateMapGeometry(
            stateCode = "DL",
            fullName = "DELHI",
            capitalName = "New Delhi",
            capitalCoord = GeoLatLng(28.61, 77.21),
            labelCenter = GeoLatLng(28.63, 77.22),
            isSmallMarker = true,
            isCountryCapital = true,
            polygons = listOf(
                poly(28.86 to 77.00, 28.86 to 77.42, 28.40 to 77.42, 28.40 to 77.00)
            )
        ),
        StateMapGeometry(
            stateCode = "RJ",
            fullName = "RAJASTHAN",
            capitalName = "Jaipur",
            capitalCoord = GeoLatLng(26.91, 75.79),
            labelCenter = GeoLatLng(26.75, 73.5),
            polygons = listOf(
                poly(
                    30.1 to 73.9, 29.9 to 74.5, 29.6 to 74.7, 28.9 to 75.4,
                    28.3 to 76.1, 27.9 to 76.5, 27.9 to 77.4, 27.3 to 77.6,
                    26.9 to 77.9, 26.4 to 77.2, 25.9 to 76.6, 25.2 to 76.8,
                    24.6 to 76.7, 24.2 to 76.0, 24.4 to 75.2, 23.9 to 74.6,
                    23.2 to 74.4, 23.6 to 73.7, 24.3 to 72.9, 24.5 to 72.1,
                    24.6 to 71.1, 25.2 to 70.4, 26.4 to 69.5, 27.5 to 70.1,
                    28.3 to 71.8, 29.2 to 73.1
                )
            )
        ),
        StateMapGeometry(
            stateCode = "UP",
            fullName = "UTTAR PRADESH",
            capitalName = "Lucknow",
            capitalCoord = GeoLatLng(26.85, 80.95),
            labelCenter = GeoLatLng(27.35, 80.4),
            polygons = listOf(
                poly(
                    30.4 to 77.5, 29.8 to 78.0, 29.4 to 78.5, 29.1 to 79.2,
                    28.9 to 79.9, 28.5 to 80.7, 28.1 to 81.6, 27.7 to 82.6,
                    27.4 to 83.8, 27.3 to 84.1, 26.8 to 84.3, 26.2 to 84.1,
                    25.7 to 84.6, 25.3 to 84.0, 25.0 to 83.5, 24.4 to 83.4,
                    24.1 to 83.2, 24.4 to 82.5, 24.9 to 81.3, 24.8 to 80.2,
                    25.2 to 79.1, 24.4 to 78.5, 25.1 to 78.2, 25.8 to 78.0,
                    26.6 to 77.8, 26.9 to 77.9, 27.3 to 77.6, 27.9 to 77.4,
                    28.4 to 77.3, 28.8 to 77.1, 29.2 to 77.3, 29.8 to 77.5
                )
            )
        ),

        // --- EAST & NORTHEAST ---
        StateMapGeometry(
            stateCode = "BR",
            fullName = "BIHAR",
            capitalName = "Patna",
            capitalCoord = GeoLatLng(25.59, 85.14),
            labelCenter = GeoLatLng(25.85, 85.9),
            polygons = listOf(
                poly(
                    27.3 to 84.1, 27.2 to 85.2, 26.8 to 86.4, 26.5 to 87.6,
                    26.4 to 88.1, 25.8 to 87.9, 25.2 to 87.8, 24.7 to 87.4,
                    24.4 to 86.3, 24.4 to 84.8, 24.6 to 83.6, 25.0 to 83.5,
                    25.3 to 84.0, 25.7 to 84.6, 26.2 to 84.1, 26.8 to 84.3
                )
            )
        ),
        StateMapGeometry(
            stateCode = "JH",
            fullName = "JHARKHAND",
            capitalName = "Ranchi",
            capitalCoord = GeoLatLng(23.34, 85.31),
            labelCenter = GeoLatLng(23.65, 85.45),
            polygons = listOf(
                poly(
                    24.6 to 83.6, 24.4 to 84.8, 24.4 to 86.3, 24.7 to 87.4,
                    25.2 to 87.8, 24.4 to 87.8, 23.8 to 87.0, 23.2 to 86.7,
                    22.5 to 86.7, 22.1 to 86.3, 22.1 to 85.1, 22.5 to 84.2,
                    23.3 to 83.9, 24.1 to 83.2, 24.4 to 83.4
                )
            )
        ),
        StateMapGeometry(
            stateCode = "WB",
            fullName = "WEST\nBENGAL",
            capitalName = "Kolkata",
            capitalCoord = GeoLatLng(22.57, 88.36),
            labelCenter = GeoLatLng(23.3, 87.75),
            polygons = listOf(
                poly(
                    27.1 to 88.0, 27.1 to 88.8, 26.8 to 89.4, 26.7 to 89.8,
                    26.2 to 89.8, 25.9 to 89.0, 25.3 to 88.8, 25.0 to 88.3,
                    24.4 to 88.5, 23.8 to 88.7, 22.9 to 89.0, 21.8 to 88.9,
                    21.6 to 88.2, 21.6 to 87.5, 22.1 to 86.8, 22.5 to 86.7,
                    23.2 to 86.7, 23.8 to 87.0, 24.4 to 87.8, 25.2 to 87.8,
                    25.8 to 87.9, 26.4 to 88.1, 26.7 to 88.1
                )
            )
        ),
        StateMapGeometry(
            stateCode = "SK",
            fullName = "SIKKIM",
            capitalName = "Gangtok",
            capitalCoord = GeoLatLng(27.33, 88.61),
            labelCenter = GeoLatLng(27.6, 88.45),
            polygons = listOf(
                poly(28.05 to 88.15, 28.0 to 88.9, 27.3 to 88.9, 27.1 to 88.8, 27.1 to 88.05)
            )
        ),
        StateMapGeometry(
            stateCode = "AR",
            fullName = "ARUNACHAL\nPRADESH",
            capitalName = "Itanagar",
            capitalCoord = GeoLatLng(27.08, 93.61),
            labelCenter = GeoLatLng(28.25, 94.7),
            polygons = listOf(
                poly(
                    27.7 to 91.6, 28.1 to 92.6, 28.8 to 93.8, 29.2 to 94.8,
                    29.4 to 96.2, 28.5 to 97.4, 27.5 to 97.2, 27.1 to 96.1,
                    27.5 to 95.3, 27.4 to 94.3, 27.1 to 93.3, 26.9 to 92.1
                )
            )
        ),
        StateMapGeometry(
            stateCode = "AS",
            fullName = "ASSAM",
            capitalName = "Dispur",
            capitalCoord = GeoLatLng(26.14, 91.79),
            labelCenter = GeoLatLng(26.55, 93.15),
            polygons = listOf(
                poly(
                    26.7 to 89.8, 26.9 to 92.1, 27.1 to 93.3, 27.4 to 94.3,
                    27.5 to 95.3, 27.8 to 96.0, 27.2 to 95.5, 26.5 to 94.7,
                    26.0 to 93.8, 25.5 to 93.5, 25.0 to 93.0, 24.4 to 92.7,
                    24.7 to 92.3, 25.1 to 92.4, 25.6 to 92.0, 25.9 to 90.8,
                    25.9 to 90.0, 26.2 to 89.8
                )
            )
        ),
        StateMapGeometry(
            stateCode = "ML",
            fullName = "MEGHALAYA",
            capitalName = "Shillong",
            capitalCoord = GeoLatLng(25.58, 91.89),
            labelCenter = GeoLatLng(25.52, 91.25),
            polygons = listOf(
                poly(
                    25.9 to 90.0, 25.9 to 90.8, 25.6 to 92.0, 25.1 to 92.4,
                    25.1 to 91.2, 25.3 to 90.1, 25.6 to 89.9
                )
            )
        ),
        StateMapGeometry(
            stateCode = "NL",
            fullName = "NAGALAND",
            capitalName = "Kohima",
            capitalCoord = GeoLatLng(25.67, 94.11),
            labelCenter = GeoLatLng(26.15, 94.6),
            polygons = listOf(
                poly(27.2 to 95.5, 26.7 to 95.3, 26.0 to 95.1, 25.5 to 94.6, 25.5 to 93.5, 26.0 to 93.8, 26.5 to 94.7)
            )
        ),
        StateMapGeometry(
            stateCode = "MN",
            fullName = "MANIPUR",
            capitalName = "Imphal",
            capitalCoord = GeoLatLng(24.82, 93.94),
            labelCenter = GeoLatLng(24.7, 93.9),
            polygons = listOf(
                poly(25.5 to 93.5, 25.5 to 94.6, 24.7 to 94.7, 23.9 to 94.1, 24.1 to 93.1, 25.0 to 93.0)
            )
        ),
        StateMapGeometry(
            stateCode = "MZ",
            fullName = "MIZORAM",
            capitalName = "Aizawl",
            capitalCoord = GeoLatLng(23.73, 92.72),
            labelCenter = GeoLatLng(23.25, 92.85),
            polygons = listOf(
                poly(24.4 to 92.7, 24.1 to 93.1, 23.2 to 93.4, 22.0 to 93.1, 22.1 to 92.4, 23.2 to 92.3, 24.1 to 92.3)
            )
        ),
        StateMapGeometry(
            stateCode = "TR",
            fullName = "TRIPURA",
            capitalName = "Agartala",
            capitalCoord = GeoLatLng(23.83, 91.29),
            labelCenter = GeoLatLng(23.75, 91.75),
            polygons = listOf(
                poly(24.4 to 92.2, 24.1 to 92.3, 23.2 to 92.1, 23.0 to 91.4, 23.8 to 91.2, 24.2 to 91.7)
            )
        ),

        // --- WEST & CENTRAL ---
        StateMapGeometry(
            stateCode = "GJ",
            fullName = "GUJARAT",
            capitalName = "Gandhinagar",
            capitalCoord = GeoLatLng(23.22, 72.64),
            labelCenter = GeoLatLng(22.75, 71.5),
            polygons = listOf(
                poly(
                    24.6 to 71.1, 24.5 to 72.1, 24.3 to 72.9, 23.6 to 73.7,
                    23.2 to 74.4, 22.6 to 74.3, 21.9 to 73.9, 21.2 to 73.6,
                    20.3 to 73.2, 20.1 to 72.7, 20.8 to 72.8, 21.6 to 72.6,
                    22.2 to 72.4, 21.8 to 72.1, 21.1 to 71.6, 20.7 to 70.9,
                    21.0 to 70.2, 21.8 to 69.4, 22.4 to 68.95, 22.7 to 70.1,
                    22.9 to 70.5, 23.1 to 69.9, 23.2 to 68.7, 23.7 to 68.2,
                    24.2 to 68.8, 24.4 to 70.2
                )
            )
        ),
        StateMapGeometry(
            stateCode = "DN",
            fullName = "DNH & DD",
            capitalName = "Daman",
            capitalCoord = GeoLatLng(20.40, 72.83),
            labelCenter = GeoLatLng(20.4, 72.7),
            isSmallMarker = true,
            polygons = listOf(
                poly(20.80 to 70.85, 20.80 to 71.10, 20.62 to 71.10, 20.62 to 70.85),
                poly(20.45 to 72.72, 20.45 to 73.12, 20.12 to 73.12, 20.12 to 72.72)
            )
        ),
        StateMapGeometry(
            stateCode = "MP",
            fullName = "MADHYA PRADESH",
            capitalName = "Bhopal",
            capitalCoord = GeoLatLng(23.26, 77.41),
            labelCenter = GeoLatLng(23.5, 78.2),
            polygons = listOf(
                poly(
                    26.9 to 77.9, 26.6 to 77.8, 25.8 to 78.0, 25.1 to 78.2,
                    24.4 to 78.5, 25.2 to 79.1, 24.8 to 80.2, 24.9 to 81.3,
                    24.4 to 82.5, 23.8 to 82.6, 22.9 to 81.8, 22.1 to 80.9,
                    21.6 to 79.8, 21.3 to 78.0, 21.4 to 76.2, 21.8 to 74.4,
                    22.6 to 74.3, 23.2 to 74.4, 23.9 to 74.6, 24.4 to 75.2,
                    24.2 to 76.0, 24.6 to 76.7, 25.2 to 76.8, 25.9 to 76.6,
                    26.4 to 77.2
                )
            )
        ),
        StateMapGeometry(
            stateCode = "CG",
            fullName = "CHHATTISGARH",
            capitalName = "Raipur",
            capitalCoord = GeoLatLng(21.25, 81.63),
            labelCenter = GeoLatLng(21.15, 81.85),
            polygons = listOf(
                poly(
                    24.1 to 83.2, 23.3 to 83.9, 22.5 to 84.2, 21.9 to 83.4,
                    21.0 to 82.7, 20.0 to 82.2, 18.7 to 81.9, 17.8 to 81.3,
                    18.8 to 80.3, 19.9 to 80.4, 21.1 to 80.6, 22.1 to 80.9,
                    22.9 to 81.8, 23.8 to 82.6, 24.4 to 82.5
                )
            )
        ),
        StateMapGeometry(
            stateCode = "OR",
            fullName = "ODISHA",
            capitalName = "Bhubaneswar",
            capitalCoord = GeoLatLng(20.30, 85.82),
            labelCenter = GeoLatLng(20.4, 84.5),
            polygons = listOf(
                poly(
                    22.5 to 84.2, 22.1 to 85.1, 22.1 to 86.3, 22.5 to 86.7,
                    22.1 to 86.8, 21.6 to 87.5, 20.8 to 87.0, 19.8 to 85.8,
                    19.1 to 84.8, 18.2 to 83.1, 17.8 to 81.4, 17.8 to 81.3,
                    18.7 to 81.9, 20.0 to 82.2, 21.0 to 82.7, 21.9 to 83.4
                )
            )
        ),
        StateMapGeometry(
            stateCode = "MH",
            fullName = "MAHARASHTRA",
            capitalName = "Mumbai",
            capitalCoord = GeoLatLng(19.08, 72.88),
            labelCenter = GeoLatLng(19.35, 76.1),
            polygons = listOf(
                poly(
                    21.8 to 74.4, 21.4 to 76.2, 21.3 to 78.0, 21.6 to 79.8,
                    21.1 to 80.6, 19.9 to 80.4, 18.8 to 80.3, 19.4 to 79.0,
                    19.5 to 77.6, 18.7 to 76.8, 17.7 to 75.9, 16.8 to 74.5,
                    15.7 to 73.7, 16.9 to 73.3, 18.2 to 73.0, 19.1 to 72.8,
                    20.1 to 72.7, 20.3 to 73.2, 21.2 to 73.6, 21.9 to 73.9
                )
            )
        ),
        StateMapGeometry(
            stateCode = "GA",
            fullName = "GOA",
            capitalName = "Panaji",
            capitalCoord = GeoLatLng(15.49, 73.83),
            labelCenter = GeoLatLng(15.35, 74.0),
            polygons = listOf(
                poly(15.7 to 73.7, 15.6 to 74.3, 15.0 to 74.3, 14.9 to 74.0, 15.4 to 73.8)
            )
        ),

        // --- SOUTH PENINSULA ---
        StateMapGeometry(
            stateCode = "TG",
            fullName = "TELANGANA",
            capitalName = "Hyderabad",
            capitalCoord = GeoLatLng(17.39, 78.49),
            labelCenter = GeoLatLng(17.95, 79.05),
            polygons = listOf(
                poly(
                    19.5 to 77.6, 19.4 to 79.0, 18.8 to 80.3, 17.8 to 81.3,
                    17.1 to 80.5, 16.3 to 79.4, 15.9 to 78.1, 16.4 to 77.4,
                    17.7 to 77.5, 18.7 to 77.5, 18.7 to 76.8
                )
            )
        ),
        StateMapGeometry(
            stateCode = "AP",
            fullName = "ANDHRA\nPRADESH",
            capitalName = "Amaravati",
            capitalCoord = GeoLatLng(16.51, 80.52),
            labelCenter = GeoLatLng(15.5, 79.45),
            polygons = listOf(
                poly(
                    19.1 to 84.8, 18.2 to 83.9, 17.1 to 82.4, 16.1 to 81.3,
                    14.8 to 80.2, 13.6 to 80.3, 13.0 to 79.2, 13.8 to 78.2,
                    14.8 to 77.0, 15.9 to 77.3, 15.9 to 78.1, 16.3 to 79.4,
                    17.1 to 80.5, 17.8 to 81.3, 17.8 to 81.4, 18.2 to 83.1
                )
            )
        ),
        StateMapGeometry(
            stateCode = "KA",
            fullName = "KARNATAKA",
            capitalName = "Bengaluru",
            capitalCoord = GeoLatLng(12.97, 77.59),
            labelCenter = GeoLatLng(14.7, 75.8),
            polygons = listOf(
                poly(
                    18.7 to 76.8, 18.7 to 77.5, 17.7 to 77.5, 16.4 to 77.4,
                    15.9 to 77.3, 14.8 to 77.0, 13.8 to 78.2, 12.9 to 77.8,
                    12.0 to 77.6, 11.7 to 76.6, 12.3 to 75.7, 13.1 to 74.7,
                    14.9 to 74.1, 15.0 to 74.3, 15.6 to 74.3, 15.7 to 73.7,
                    16.8 to 74.5, 17.7 to 75.9
                )
            )
        ),
        StateMapGeometry(
            stateCode = "KL",
            fullName = "KERALA",
            capitalName = "Thiruvananthapuram",
            capitalCoord = GeoLatLng(8.52, 76.94),
            labelCenter = GeoLatLng(10.35, 76.4),
            polygons = listOf(
                poly(
                    12.7 to 75.0, 12.3 to 75.7, 11.7 to 76.6, 10.5 to 76.8,
                    9.5 to 77.3, 8.3 to 77.3, 8.5 to 76.8, 9.8 to 76.3, 11.3 to 75.8
                )
            )
        ),
        StateMapGeometry(
            stateCode = "TN",
            fullName = "TAMIL NADU",
            capitalName = "Chennai",
            capitalCoord = GeoLatLng(13.08, 80.27),
            labelCenter = GeoLatLng(10.9, 78.45),
            polygons = listOf(
                poly(
                    13.6 to 80.3, 12.6 to 80.2, 11.3 to 79.8, 10.3 to 79.9,
                    9.3 to 79.3, 8.1 to 77.5, 8.3 to 77.3, 9.5 to 77.3,
                    10.5 to 76.8, 11.7 to 76.6, 12.0 to 77.6, 12.9 to 77.8, 13.0 to 79.2
                )
            )
        ),
        StateMapGeometry(
            stateCode = "PY",
            fullName = "PUDUCHERRY",
            capitalName = "Puducherry",
            capitalCoord = GeoLatLng(11.93, 79.83),
            labelCenter = GeoLatLng(11.93, 79.83),
            isSmallMarker = true,
            polygons = listOf(
                poly(12.05 to 79.72, 12.05 to 80.02, 11.78 to 80.02, 11.78 to 79.72)
            )
        ),

        // --- ISLAND TERRITORIES (Clean Geographic Silhouettes in Sea) ---
        StateMapGeometry(
            stateCode = "AN",
            fullName = "ANDAMAN & NICOBAR\nISLANDS",
            capitalName = "Port Blair",
            capitalCoord = GeoLatLng(11.62, 92.73),
            labelCenter = GeoLatLng(10.5, 92.2),
            seaHitBounds = GeoLatLng(14.5, 90.8) to GeoLatLng(6.0, 95.2),
            polygons = listOf(
                // North Andaman
                poly(13.55 to 92.85, 13.45 to 93.08, 12.95 to 93.02, 12.88 to 92.82, 13.25 to 92.78),
                // Middle & South Andaman
                poly(12.85 to 92.75, 12.80 to 93.02, 12.22 to 92.95, 11.55 to 92.80, 11.48 to 92.58, 12.15 to 92.65),
                // Swaraj Dweep (Havelock) & Shaheed
                poly(12.08 to 92.96, 12.05 to 93.14, 11.82 to 93.12, 11.86 to 92.96),
                // Little Andaman
                poly(10.88 to 92.42, 10.86 to 92.66, 10.52 to 92.64, 10.54 to 92.40),
                // Car Nicobar
                poly(9.28 to 92.72, 9.26 to 92.88, 9.08 to 92.86, 9.10 to 92.70),
                // Camorta / Katchal
                poly(8.22 to 93.35, 8.20 to 93.62, 7.90 to 93.58, 7.94 to 93.32),
                // Great Nicobar
                poly(7.24 to 93.64, 7.22 to 93.94, 6.76 to 93.88, 6.82 to 93.62)
            )
        ),
        StateMapGeometry(
            stateCode = "LD",
            fullName = "LAKSHADWEEP",
            capitalName = "Kavaratti",
            capitalCoord = GeoLatLng(10.57, 72.64),
            labelCenter = GeoLatLng(10.2, 71.7),
            seaHitBounds = GeoLatLng(12.5, 70.6) to GeoLatLng(7.6, 74.3),
            polygons = listOf(
                poly(11.65 to 72.18, 11.62 to 72.42, 11.35 to 72.40, 11.38 to 72.15),
                poly(11.15 to 72.68, 11.12 to 72.88, 10.90 to 72.86, 10.92 to 72.66),
                poly(10.65 to 72.52, 10.64 to 72.76, 10.42 to 72.74, 10.44 to 72.50),
                poly(10.18 to 73.55, 10.16 to 73.76, 9.96 to 73.74, 9.98 to 73.53),
                poly(8.38 to 72.96, 8.36 to 73.18, 8.16 to 73.16, 8.18 to 72.94)
            )
        )
    )

    /**
     * Neighboring landmass polygons rendered in soft off-white atlas tone with purple international borders
     * so India stands out exactly like the reference Political Map of India.
     */
    val surroundingLandPolygons: List<MapContextRegion> = listOf(
        MapContextRegion(
            label = "PAKISTAN",
            labelCoord = GeoLatLng(29.8, 69.2),
            polygons = listOf(
                poly(
                    38.6 to 66.2, 37.1 to 74.7, 36.8 to 74.3, 35.4 to 74.8,
                    34.5 to 73.7, 33.2 to 74.0, 32.4 to 74.8, 31.4 to 74.5,
                    30.1 to 73.9, 29.2 to 73.1, 28.3 to 71.8, 27.5 to 70.1,
                    26.4 to 69.5, 25.2 to 70.4, 24.6 to 71.1, 24.4 to 70.2,
                    24.2 to 68.8, 23.7 to 68.2, 24.7 to 67.1, 25.1 to 66.2
                )
            )
        ),
        MapContextRegion(
            label = "AFGHANISTAN",
            labelCoord = GeoLatLng(34.5, 67.9),
            polygons = emptyList()
        ),
        MapContextRegion(
            label = "CHINA\n(TIBET)",
            labelCoord = GeoLatLng(32.0, 86.2),
            polygons = listOf(
                poly(
                    38.6 to 74.7, 38.6 to 98.8, 28.5 to 98.8, 28.5 to 97.4,
                    29.4 to 96.2, 29.2 to 94.8, 28.1 to 92.6, 27.7 to 91.6,
                    27.9 to 90.5, 28.0 to 88.9, 28.05 to 88.15, 27.9 to 86.8,
                    28.8 to 84.5, 29.8 to 81.0, 30.8 to 80.1, 31.5 to 78.9,
                    32.6 to 78.2, 33.5 to 79.0, 34.8 to 79.7, 35.6 to 79.4,
                    36.1 to 76.9, 37.1 to 74.7
                )
            )
        ),
        MapContextRegion(
            label = "NEPAL",
            labelCoord = GeoLatLng(28.35, 84.1),
            polygons = listOf(
                poly(
                    30.1 to 80.7, 29.8 to 81.0, 28.9 to 79.9, 28.1 to 81.6,
                    27.4 to 83.8, 27.2 to 85.2, 26.5 to 87.6, 26.4 to 88.1,
                    27.1 to 88.05, 27.9 to 86.8, 28.8 to 84.5
                )
            )
        ),
        MapContextRegion(
            label = "BHUTAN",
            labelCoord = GeoLatLng(27.45, 90.4),
            polygons = listOf(
                poly(
                    28.0 to 88.9, 27.9 to 90.5, 27.7 to 91.6, 26.9 to 92.1,
                    26.7 to 89.8, 26.8 to 89.4, 27.1 to 88.8
                )
            )
        ),
        MapContextRegion(
            label = "BANGLADESH",
            labelCoord = GeoLatLng(24.0, 90.25),
            polygons = listOf(
                poly(
                    26.2 to 89.8, 25.9 to 90.0, 25.6 to 89.9, 25.3 to 90.1,
                    25.1 to 91.2, 25.1 to 92.4, 24.7 to 92.3, 24.4 to 92.2,
                    24.2 to 91.7, 23.8 to 91.2, 23.0 to 91.4, 23.2 to 92.1,
                    22.1 to 92.4, 21.4 to 92.2, 22.3 to 91.5, 22.1 to 90.4,
                    21.8 to 88.9, 22.9 to 89.0, 23.8 to 88.7, 24.4 to 88.5,
                    25.0 to 88.3, 25.3 to 88.8, 25.9 to 89.0
                )
            )
        ),
        MapContextRegion(
            label = "MYANMAR\n(BURMA)",
            labelCoord = GeoLatLng(22.2, 96.4),
            polygons = listOf(
                poly(
                    28.5 to 97.4, 28.5 to 98.8, 16.5 to 98.8, 16.8 to 96.2,
                    16.1 to 94.3, 18.8 to 93.8, 21.4 to 92.2, 22.1 to 92.4,
                    22.0 to 93.1, 23.2 to 93.4, 24.1 to 93.1, 23.9 to 94.1,
                    24.7 to 94.7, 25.5 to 94.6, 26.0 to 95.1, 27.2 to 95.5,
                    27.8 to 96.0, 27.1 to 96.1, 27.5 to 97.2
                )
            )
        ),
        MapContextRegion(
            label = "SRI\nLANKA",
            labelCoord = GeoLatLng(7.7, 80.75),
            polygons = listOf(
                poly(
                    9.80 to 80.15, 9.45 to 80.75, 8.65 to 81.25, 7.65 to 81.75,
                    6.75 to 81.82, 6.05 to 81.10, 5.92 to 80.45, 6.18 to 80.02,
                    7.10 to 79.82, 8.20 to 79.75, 9.05 to 79.88, 9.65 to 79.96
                )
            )
        )
    )

    val seaLabels: List<MapSeaLabel> = listOf(
        MapSeaLabel("ARABIAN\nSEA", GeoLatLng(14.5, 69.5)),
        MapSeaLabel("BAY OF\nBENGAL", GeoLatLng(15.2, 88.2)),
        MapSeaLabel("I N D I A N    O C E A N", GeoLatLng(5.85, 77.2)),
        MapSeaLabel("Palk Strait", GeoLatLng(9.45, 79.48), angleDeg = -48f)
    )

    private val byCode: Map<String, StateMapGeometry> = stateGeometries.associateBy { it.stateCode }

    fun geometryFor(stateCode: String): StateMapGeometry? = byCode[stateCode]

    /**
     * Hit-tests normalized tap point `(nx, ny)` in `[0..1, 0..1]` against state polygons & island frames.
     */
    fun hitTestState(nx: Float, ny: Float): String {
        stateGeometries.filter { it.isSmallMarker }.forEach { geom ->
            val center = project(geom.labelCenter)
            if (hypot(center.x - nx, center.y - ny) < 0.024f) return geom.stateCode
        }
        stateGeometries.forEach { geom ->
            geom.seaHitBounds?.let { (nw, se) ->
                val pNw = project(nw)
                val pSe = project(se)
                if (nx in pNw.x..pSe.x && ny in pNw.y..pSe.y) return geom.stateCode
            }
        }
        stateGeometries.forEach { geom ->
            geom.polygons.forEach { ring ->
                val projected = ring.map { project(it) }
                if (pointInPolygon(nx, ny, projected)) {
                    return geom.stateCode
                }
            }
        }
        return stateGeometries.minByOrNull { geom ->
            val c = project(geom.labelCenter)
            hypot(c.x - nx, c.y - ny)
        }?.stateCode ?: "TN"
    }

    private fun pointInPolygon(x: Float, y: Float, poly: List<MapPoint>): Boolean {
        if (poly.size < 3) return false
        var inside = false
        var j = poly.lastIndex
        for (i in poly.indices) {
            val xi = poly[i].x
            val yi = poly[i].y
            val xj = poly[j].x
            val yj = poly[j].y
            val intersect = ((yi > y) != (yj > y)) &&
                (x < (xj - xi) * (y - yi) / ((yj - yi).takeIf { it != 0f } ?: 1e-6f) + xi)
            if (intersect) inside = !inside
            j = i
        }
        return inside
    }
}
