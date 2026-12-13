package com.example.data

import android.content.Context
import com.example.R
import com.example.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import kotlin.math.*

object IndiaTravelCatalog {

    const val REFERENCE_LAST_UPDATED = "2026-12-01 (Reference Sample)"

    val allRegions: List<IndianRegion> = listOf(
        // 28 States + 8 Union Territories (36 total)
        IndianRegion("TN", "Tamil Nadu", "Chennai", "State", "South", 0.44f, 0.84f, "Dravidian Temples, Dams, Waterfalls & Nilgiri Ghats", "Nov–Mar"),
        IndianRegion("KL", "Kerala", "Thiruvananthapuram", "State", "South", 0.34f, 0.85f, "Backwaters, Arch Dams, Falls & Munnar Mist", "Sep–Mar"),
        IndianRegion("KA", "Karnataka", "Bengaluru", "State", "South", 0.34f, 0.72f, "Hampi Ruins, Jog Falls & KRS Dam", "Oct–Mar"),
        IndianRegion("AP", "Andhra Pradesh", "Amaravati", "State", "South", 0.48f, 0.69f, "Tirumala Hills, Nagarjuna Sagar & Araku Caves", "Nov–Feb"),
        IndianRegion("TG", "Telangana", "Hyderabad", "State", "South", 0.44f, 0.61f, "Golconda Fort, Ramappa UNESCO & Kuntala Falls", "Oct–Feb"),
        IndianRegion("GA", "Goa", "Panaji", "State", "West", 0.25f, 0.66f, "Konkan Beaches, Dudhsagar Falls & Salaulim Dam", "Nov–Feb"),
        IndianRegion("MH", "Maharashtra", "Mumbai", "State", "West", 0.31f, 0.56f, "Ajanta–Ellora Caves, Koyna Dam & Sea Forts", "Oct–Feb"),
        IndianRegion("GJ", "Gujarat", "Gandhinagar", "State", "West", 0.19f, 0.46f, "Rann of Kutch, Sardar Sarovar Dam & Somnath", "Nov–Feb"),
        IndianRegion("RJ", "Rajasthan", "Jaipur", "State", "North", 0.25f, 0.34f, "Amber Forts, Lakes & Chambal Gorge Dam", "Oct–Mar"),
        IndianRegion("MP", "Madhya Pradesh", "Bhopal", "State", "Central", 0.43f, 0.45f, "Khajuraho, Dhuandhar Falls & Indira Sagar Dam", "Oct–Mar"),
        IndianRegion("CG", "Chhattisgarh", "Raipur", "State", "Central", 0.56f, 0.50f, "Chitrakote Falls, Gangrel Dam & Bastar", "Oct–Feb"),
        IndianRegion("OR", "Odisha", "Bhubaneswar", "State", "East", 0.64f, 0.54f, "Konark Sun Temple, Hirakud Dam & Chilika", "Nov–Feb"),
        IndianRegion("WB", "West Bengal", "Kolkata", "State", "East", 0.72f, 0.45f, "Darjeeling Toy Train, Beaches & Farakka", "Oct–Mar"),
        IndianRegion("JH", "Jharkhand", "Ranchi", "State", "East", 0.63f, 0.44f, "Hundru Falls, Maithon Dam & Deoghar", "Oct–Feb"),
        IndianRegion("BR", "Bihar", "Patna", "State", "East", 0.62f, 0.35f, "Bodh Gaya, Kakolat Falls & Indrapuri Barrage", "Oct–Mar"),
        IndianRegion("UP", "Uttar Pradesh", "Lucknow", "State", "North", 0.49f, 0.33f, "Varanasi Ghats, Taj Mahal & Rihand Dam", "Oct–Mar"),
        IndianRegion("UK", "Uttarakhand", "Dehradun", "State", "North", 0.44f, 0.21f, "Rishikesh, Tehri Dam & Kempty Falls", "Mar–Jun, Sep–Nov"),
        IndianRegion("HP", "Himachal Pradesh", "Shimla", "State", "North", 0.38f, 0.17f, "Spiti Valley, Bhakra Dam & Jogini Falls", "Mar–Jun, Oct"),
        IndianRegion("PB", "Punjab", "Chandigarh", "State", "North", 0.31f, 0.19f, "Golden Temple, Ranjit Sagar Dam & Attari", "Nov–Mar"),
        IndianRegion("HR", "Haryana", "Chandigarh", "State", "North", 0.34f, 0.24f, "Kurukshetra, Damdama Lake & Kaushalya Dam", "Nov–Feb"),
        IndianRegion("SK", "Sikkim", "Gangtok", "State", "Northeast", 0.72f, 0.29f, "Tsomgo Glacial Lake & Banjhakri Falls", "Mar–May, Oct–Dec"),
        IndianRegion("AS", "Assam", "Dispur", "State", "Northeast", 0.82f, 0.32f, "Kaziranga, Kamakhya & Kakochang Falls", "Nov–Apr"),
        IndianRegion("AR", "Arunachal Pradesh", "Itanagar", "State", "Northeast", 0.89f, 0.25f, "Tawang Monastery, Nuranang Falls & Ziro", "Mar–May, Oct–Nov"),
        IndianRegion("ML", "Meghalaya", "Shillong", "State", "Northeast", 0.80f, 0.36f, "Nohkalikai Falls, Umiam Dam & Dawki River", "Oct–May"),
        IndianRegion("NL", "Nagaland", "Kohima", "State", "Northeast", 0.90f, 0.35f, "Dzukou Valley & Triple Falls", "Nov–May"),
        IndianRegion("MN", "Manipur", "Imphal", "State", "Northeast", 0.89f, 0.39f, "Loktak Floating Islands & Sadu Chiru Falls", "Oct–Mar"),
        IndianRegion("MZ", "Mizoram", "Aizawl", "State", "Northeast", 0.86f, 0.43f, "Phawngpui & Vantawng Falls", "Nov–Mar"),
        IndianRegion("TR", "Tripura", "Agartala", "State", "Northeast", 0.81f, 0.42f, "Unakoti Sculptures & Neermahal Lake", "Oct–Mar"),
        // 8 Union Territories
        IndianRegion("DL", "Delhi (NCT)", "New Delhi", "Union Territory", "North", 0.37f, 0.26f, "Qutub Minar, Red Fort & Akshardham", "Oct–Mar"),
        IndianRegion("JK", "Jammu & Kashmir", "Srinagar", "Union Territory", "North", 0.30f, 0.10f, "Dal Lake, Salal Dam & Gulmarg", "Apr–Oct"),
        IndianRegion("LA", "Ladakh", "Leh", "Union Territory", "North", 0.39f, 0.08f, "Pangong Tso & Indus-Zanskar Sangam", "May–Sep"),
        IndianRegion("CH", "Chandigarh", "Chandigarh", "Union Territory", "North", 0.35f, 0.19f, "Rock Garden, Sukhna Lake & Capitol UNESCO", "Oct–Mar"),
        IndianRegion("PY", "Puducherry", "Puducherry", "Union Territory", "South", 0.47f, 0.81f, "White Town, Rock Beach & Paradise Backwaters", "Oct–Mar"),
        IndianRegion("AN", "Andaman & Nicobar", "Sri Vijaya Puram", "Union Territory", "Islands", 0.86f, 0.82f, "Radhanagar Beach, Ross Island & Cellular Jail", "Nov–Apr"),
        IndianRegion("LD", "Lakshadweep", "Kavaratti", "Union Territory", "Islands", 0.22f, 0.88f, "Agatti Lagoons & Minicoy Lighthouse", "Oct–May"),
        IndianRegion("DN", "Dadra & Nagar Haveli and Daman & Diu", "Daman", "Union Territory", "West", 0.23f, 0.52f, "Diu Fort, Naida Caves & Madhuban Dam", "Nov–Feb")
    )

    val tamilNaduPlaces: List<PlaceDetail> = listOf(
        PlaceDetail(
            id = "tn_meenakshi",
            name = "Meenakshi Amman Temple",
            city = "Madurai",
            stateCode = "TN",
            stateName = "Tamil Nadu",
            category = InterestCategory.TEMPLES,
            lat = 9.9195,
            lng = 78.1193,
            photoRes = R.drawable.img_hero_yatra,
            photoCredit = "Tripzy Editorial Artwork (Replace with ASI / Wikimedia CC photo in production)",
            sourceLabel = "HR&CE Tamil Nadu & Madurai Tourism Reference",
            lastUpdated = REFERENCE_LAST_UPDATED,
            historySummary = "Expanded largely under the 16th–17th century Nayak rulers (notably Thirumalai Nayak), this 14-acre Dravidian complex features 14 towering gopurams and the Hall of a Thousand Pillars carved from granite.",
            legendNote = "Mythological Legend: Puranic tradition recounts Goddess Meenakshi marrying Lord Sundareswarar (Shiva) here, celebrated in the Chithirai festival.",
            timings = "05:00 AM – 12:30 PM, 04:00 PM – 10:00 PM",
            bestTimeToVisit = "Early morning 05:30 AM – 08:00 AM or evening 06:30 PM – 08:30 PM for peaceful darshan & lit gopurams",
            entryFeeInr = 0,
            entryFeeNote = "Free general entry • Special darshan ₹50–₹100 • Museum ₹50",
            bestSeason = "October to March",
            timeNeededMins = 150,
            distanceFromHubKm = 2,
            howToReach = "1.5 km from Madurai Junction Railway Station (MDU); 12 km from Madurai Airport (IXM) via Periyar Bus Stand.",
            safetyTips = "Phones and cameras are restricted inside inner sanctums; deposit footwear and electronics at official cloakrooms."
        ),
        PlaceDetail(
            id = "tn_shore_temple",
            name = "Shore Temple & Pancha Rathas",
            city = "Mahabalipuram",
            stateCode = "TN",
            stateName = "Tamil Nadu",
            category = InterestCategory.HERITAGE,
            lat = 12.6165,
            lng = 80.1993,
            photoRes = R.drawable.img_coastal_heritage,
            photoCredit = "Tripzy Editorial Artwork (ASI Monument Reference)",
            sourceLabel = "Archaeological Survey of India (asi.nic.in)",
            lastUpdated = REFERENCE_LAST_UPDATED,
            historySummary = "Built around 700–728 CE by Pallava King Narasimhavarman II (Rajasimha), this UNESCO World Heritage granite temple overlooks the Bay of Bengal.",
            legendNote = "Folklore / Legend: Sailors historically called Mahabalipuram the 'Seven Pagodas', believing six other coastal temples stood beside it.",
            timings = "06:00 AM – 06:00 PM (Daily)",
            bestTimeToVisit = "Sunrise 06:00 AM – 08:00 AM for golden sea light & cool granite stones",
            entryFeeInr = 40,
            entryFeeNote = "₹40 Indian citizens • ₹600 Foreign visitors (ASI composite ticket)",
            bestSeason = "November to February",
            timeNeededMins = 120,
            distanceFromHubKm = 56,
            howToReach = "56 km south of Chennai via East Coast Road (ECR) by TNSTC/MTC Bus 588/109 or cab (~1h 40m).",
            safetyTips = "Avoid climbing protected rock reliefs; bring sun protection after 9 AM."
        ),
        PlaceDetail(
            id = "tn_marina",
            name = "Marina Beach & Santhome Basilica Coast",
            city = "Chennai",
            stateCode = "TN",
            stateName = "Tamil Nadu",
            category = InterestCategory.BEACHES,
            lat = 13.0500,
            lng = 80.2824,
            photoRes = R.drawable.img_coastal_heritage,
            photoCredit = "Tripzy Editorial Artwork (Bay of Bengal Coast)",
            sourceLabel = "Greater Chennai Corp & TN Tourism",
            lastUpdated = REFERENCE_LAST_UPDATED,
            historySummary = "One of the longest urban beaches in the world (13 km) stretching from Fort St. George to Besant Nagar along the Bay of Bengal.",
            legendNote = null,
            timings = "Open 24 hours • Lighthouse 10:00 AM – 01:00 PM, 03:00 PM – 05:30 PM (Closed Mon)",
            bestTimeToVisit = "Sunrise 05:45 AM – 07:30 AM or Evening 05:00 PM – 08:00 PM for sea breeze",
            entryFeeInr = 0,
            entryFeeNote = "Beach free • Lighthouse ₹20",
            bestSeason = "November to February",
            timeNeededMins = 120,
            distanceFromHubKm = 4,
            howToReach = "Chennai Suburban MRTS Light House / Chepauk station or MTC bus along Kamarajar Salai.",
            safetyTips = "Strong Bay of Bengal surf & undertow — wading/swimming deep is strictly discouraged."
        ),
        PlaceDetail(
            id = "tn_nilgiri_rail",
            name = "Nilgiri Mountain Railway & Ooty Botanical Garden",
            city = "Ooty (Udhagamandalam)",
            stateCode = "TN",
            stateName = "Tamil Nadu",
            category = InterestCategory.HILL_STATIONS,
            lat = 11.4102,
            lng = 76.6950,
            photoRes = R.drawable.img_scenic_ghats,
            photoCredit = "Tripzy Editorial Artwork (UNESCO Mountain Railways Reference)",
            sourceLabel = "Southern Railway & Nilgiris District Portal",
            lastUpdated = REFERENCE_LAST_UPDATED,
            historySummary = "Completed in 1908, the meter-gauge Nilgiri Mountain Railway uses an Abt rack-and-pinion system to climb 2,200 m through 16 tunnels; paired with the 1848 Botanical Garden.",
            legendNote = null,
            timings = "Toy Train ex-MTP 07:10 AM • Gardens 07:00 AM – 06:30 PM",
            bestTimeToVisit = "Morning 07:10 AM Toy Train & 09:00 AM – 12:00 PM garden walk before mist",
            entryFeeInr = 50,
            entryFeeNote = "Garden ₹50 adult • Heritage Toy Train ₹295–₹600 (verify IRCTC)",
            bestSeason = "March to June, October to December",
            timeNeededMins = 240,
            distanceFromHubKm = 86,
            howToReach = "Reach Coimbatore (CBE) or Mettupalayam (MTP) by rail; board NMR Train 56136 or TNSTC ghat bus.",
            safetyTips = "Seasonal Nilgiris e-Pass mandatory for out-of-district private/tourist vehicles."
        ),
        PlaceDetail(
            id = "tn_mettur_dam",
            name = "Mettur Dam (Stanley Reservoir) & Ellis Park",
            city = "Salem (Mettur)",
            stateCode = "TN",
            stateName = "Tamil Nadu",
            category = InterestCategory.DAMS,
            lat = 11.7863,
            lng = 77.8008,
            photoRes = R.drawable.img_scenic_ghats,
            photoCredit = "Tripzy Editorial Artwork (Kaveri Reservoir Reference)",
            sourceLabel = "TN PWD & Salem District Portal",
            lastUpdated = REFERENCE_LAST_UPDATED,
            historySummary = "Constructed across the Kaveri river gorge in 1934 (1,700 m long), Stanley Reservoir supports Tamil Nadu's delta irrigation and borders leafy Ellis Park.",
            legendNote = null,
            timings = "Park & Viewpoint: 09:00 AM – 06:00 PM",
            bestTimeToVisit = "Late afternoon 04:00 PM – 06:00 PM when reservoir sluices or sunset breeze peak",
            entryFeeInr = 15,
            entryFeeNote = "Park ₹15",
            bestSeason = "July to January",
            timeNeededMins = 90,
            distanceFromHubKm = 52,
            howToReach = "52 km northwest of Salem Junction (SA) via Omalur – Mecheri TNSTC buses.",
            safetyTips = "Remain inside fenced park area; dam crest is security-restricted."
        ),
        PlaceDetail(
            id = "tn_vaigai_dam",
            name = "Vaigai Dam & Garden",
            city = "Theni (Andipatti)",
            stateCode = "TN",
            stateName = "Tamil Nadu",
            category = InterestCategory.DAMS,
            lat = 10.0566,
            lng = 77.5891,
            photoRes = R.drawable.img_scenic_ghats,
            photoCredit = "Tripzy Editorial Artwork (Vaigai Reservoir Reference)",
            sourceLabel = "Theni District Administration",
            lastUpdated = REFERENCE_LAST_UPDATED,
            historySummary = "1959 earthen-masonry dam spanning the Vaigai River between Madurai and Theni with landscaped gardens on both banks.",
            legendNote = null,
            timings = "06:00 AM – 06:00 PM (Garden lighting weekends till 07:30 PM)",
            bestTimeToVisit = "04:30 PM – 06:30 PM for cool reservoir breeze & garden lights",
            entryFeeInr = 10,
            entryFeeNote = "₹10 entry",
            bestSeason = "August to February",
            timeNeededMins = 90,
            distanceFromHubKm = 70,
            howToReach = "70 km west of Madurai along NH85 toward Theni; 7 km from Andipatti.",
            safetyTips = "Do not climb onto spillway gates."
        ),
        PlaceDetail(
            id = "tn_bhavanisagar",
            name = "Bhavanisagar Dam & Kodiveri Falls",
            city = "Erode",
            stateCode = "TN",
            stateName = "Tamil Nadu",
            category = InterestCategory.DAMS,
            lat = 11.4697,
            lng = 77.1189,
            photoRes = R.drawable.img_scenic_ghats,
            photoCredit = "Tripzy Editorial Artwork (Bhavani Reservoir)",
            sourceLabel = "Erode District Tourism",
            lastUpdated = REFERENCE_LAST_UPDATED,
            historySummary = "One of the world's largest earthen dams (8 km long) across the Bhavani River near the gentle cascade of Kodiveri Anicut.",
            legendNote = null,
            timings = "Park 08:30 AM – 05:30 PM • Kodiveri Falls 08:00 AM – 05:00 PM",
            bestTimeToVisit = "Morning 09:00 AM – 11:30 AM or 03:30 PM – 05:00 PM",
            entryFeeInr = 20,
            entryFeeNote = "₹20 nominal park fee",
            bestSeason = "August to February",
            timeNeededMins = 120,
            distanceFromHubKm = 65,
            howToReach = "65 km from Coimbatore or 45 km from Erode via Gobichettipalayam.",
            safetyTips = "Verify water release alerts before wading at Kodiveri."
        ),
        PlaceDetail(
            id = "tn_courtallam",
            name = "Courtallam Main Falls & Five Falls",
            city = "Tenkasi",
            stateCode = "TN",
            stateName = "Tamil Nadu",
            category = InterestCategory.WATERFALLS,
            lat = 8.9327,
            lng = 77.2747,
            photoRes = R.drawable.img_scenic_ghats,
            photoCredit = "Tripzy Editorial Artwork (Podhigai Hills Cascade)",
            sourceLabel = "Tenkasi District & TN Tourism",
            lastUpdated = REFERENCE_LAST_UPDATED,
            historySummary = "Herbal-rich Western Ghats cascades on the Chittar River descending through tropical medicinal forests.",
            legendNote = "Mythological Legend: Associated with Sage Agastya's Tamil Sangam hills.",
            timings = "06:00 AM – 06:00 PM (Police pause bathing during flash floods)",
            bestTimeToVisit = "Early morning 06:30 AM – 09:30 AM for clean flow & smaller crowds",
            entryFeeInr = 0,
            entryFeeNote = "Free bathing access • Parking nominal",
            bestSeason = "June to January",
            timeNeededMins = 150,
            distanceFromHubKm = 6,
            howToReach = "6 km from Tenkasi Junction (TSI); direct trains/buses from Madurai and Chennai.",
            safetyTips = "Follow police flood sirens immediately if mountain rain begins."
        ),
        PlaceDetail(
            id = "tn_hogenakkal",
            name = "Hogenakkal Falls & Coracle Gorge",
            city = "Dharmapuri",
            stateCode = "TN",
            stateName = "Tamil Nadu",
            category = InterestCategory.WATERFALLS,
            lat = 12.1182,
            lng = 77.7759,
            photoRes = R.drawable.img_scenic_ghats,
            photoCredit = "Tripzy Editorial Artwork (Kaveri Gorge Reference)",
            sourceLabel = "Dharmapuri District Administration",
            lastUpdated = REFERENCE_LAST_UPDATED,
            historySummary = "Kaveri river cutting through ancient carbonatite rocks into thunderous gorges along the TN–Karnataka border.",
            legendNote = null,
            timings = "07:00 AM – 05:30 PM (Coracles paused during flood)",
            bestTimeToVisit = "Morning 07:30 AM – 11:00 AM for calm coracle rides",
            entryFeeInr = 30,
            entryFeeNote = "Entry nominal • Coracle tariff ₹750–₹1,500/boat",
            bestSeason = "August to February",
            timeNeededMins = 180,
            distanceFromHubKm = 46,
            howToReach = "46 km from Dharmapuri; 125 km from Bengaluru via Rayakottai.",
            safetyTips = "Wear life jacket on coracles; confirm official tariff board."
        ),
        PlaceDetail(
            id = "tn_brihadeeswarar",
            name = "Brihadeeswarar Temple (Peruvudaiyar Kovil)",
            city = "Thanjavur",
            stateCode = "TN",
            stateName = "Tamil Nadu",
            category = InterestCategory.HISTORY,
            lat = 10.7828,
            lng = 79.1318,
            photoRes = R.drawable.img_hero_yatra,
            photoCredit = "Tripzy Editorial Artwork (UNESCO Great Living Chola Temples)",
            sourceLabel = "ASI & Tamil Nadu Tourism",
            lastUpdated = REFERENCE_LAST_UPDATED,
            historySummary = "Consecrated in 1010 CE by Chola Emperor Rajaraja I, featuring a 66-meter granite vimana, Chola frescoes, and Tamil inscriptions.",
            legendNote = "Popular Belief: Local stories claim the 80-ton capstone casts no shadow at noon; architecturally its broad stepped base casts the shadow.",
            timings = "06:00 AM – 12:30 PM, 04:00 PM – 08:30 PM",
            bestTimeToVisit = "06:30 AM – 09:00 AM or 04:30 PM – 06:30 PM golden granite glow",
            entryFeeInr = 0,
            entryFeeNote = "Free entry",
            bestSeason = "October to March",
            timeNeededMins = 120,
            distanceFromHubKm = 3,
            howToReach = "2 km from Thanjavur Junction (TJ); direct buses from Trichy (58 km).",
            safetyTips = "Granite courtyard gets hot midday — carry thick socks."
        ),
        PlaceDetail(
            id = "tn_rameswaram",
            name = "Ramanathaswamy Temple & Dhanushkodi Sea Point",
            city = "Rameswaram",
            stateCode = "TN",
            stateName = "Tamil Nadu",
            category = InterestCategory.MYTHOLOGICAL,
            lat = 9.2881,
            lng = 79.3174,
            photoRes = R.drawable.img_coastal_heritage,
            photoCredit = "Tripzy Editorial Artwork (Pamban Island Reference)",
            sourceLabel = "Tamil Nadu Tourism",
            lastUpdated = REFERENCE_LAST_UPDATED,
            historySummary = "Longest pillared temple corridor (1,212 pillars) paired with Dhanushkodi peninsula where the Bay of Bengal meets the Indian Ocean.",
            legendNote = "Mythological Legend: Ramayana tradition links Rama Setu from Dhanushkodi toward Lanka and Rama's worship of Shiva here.",
            timings = "Temple 04:30 AM – 01:00 PM, 03:00 PM – 08:30 PM • Dhanushkodi Gate 06:00 AM – 05:00 PM",
            bestTimeToVisit = "05:30 AM temple darshan, then 03:00 PM – 04:45 PM at Dhanushkodi Arichal Munai",
            entryFeeInr = 0,
            entryFeeNote = "Temple free (Theertham ₹25) • Dhanushkodi free",
            bestSeason = "October to April",
            timeNeededMins = 210,
            distanceFromHubKm = 18,
            howToReach = "Rail/SETC across Pamban Bridge to Rameswaram (RMM); local bus/auto to Arichal Munai.",
            safetyTips = "Dhanushkodi road closes at 5 PM; do not swim at sea confluence."
        ),
        PlaceDetail(
            id = "tn_kodaikanal",
            name = "Kodaikanal Pillar Rocks, Pine Forest & Coaker's Walk",
            city = "Kodaikanal",
            stateCode = "TN",
            stateName = "Tamil Nadu",
            category = InterestCategory.FORESTS,
            lat = 10.2156,
            lng = 77.4701,
            photoRes = R.drawable.img_scenic_ghats,
            photoCredit = "Tripzy Editorial Artwork (Palani Hills Reference)",
            sourceLabel = "Dindigul District & TN Forest Dept",
            lastUpdated = REFERENCE_LAST_UPDATED,
            historySummary = "1845 Palani Hills retreat at 2,133 m preserving shola-grasslands, 1906 pine groves, and Coaker's Walk ridge.",
            legendNote = null,
            timings = "07:00 AM – 07:00 PM (Forest spots close 05:30 PM)",
            bestTimeToVisit = "07:30 AM – 10:30 AM clear valley views before afternoon mist",
            entryFeeInr = 20,
            entryFeeNote = "₹20–₹30 nominal fees",
            bestSeason = "March to June, September to November",
            timeNeededMins = 180,
            distanceFromHubKm = 80,
            howToReach = "80 km uphill from Kodai Road station (KQN) via ghat buses/cabs.",
            safetyTips = "Seasonal e-Pass required in summer; watch cliff railings in fog."
        ),
        PlaceDetail(
            id = "tn_vellore_fort",
            name = "Vellore Fort & Jalakandeswarar Temple",
            city = "Vellore",
            stateCode = "TN",
            stateName = "Tamil Nadu",
            category = InterestCategory.FORTS,
            lat = 12.9202,
            lng = 79.1297,
            photoRes = R.drawable.img_hero_yatra,
            photoCredit = "Tripzy Editorial Artwork (Vijayanagara Granite Fort)",
            sourceLabel = "ASI Vellore",
            lastUpdated = REFERENCE_LAST_UPDATED,
            historySummary = "16th-century Vijayanagara granite fort surrounded by a stone moat, site of the 1806 Vellore Mutiny.",
            legendNote = null,
            timings = "08:00 AM – 06:00 PM (Museum closed Fri)",
            bestTimeToVisit = "08:00 AM – 10:30 AM or 04:00 PM – 05:45 PM",
            entryFeeInr = 15,
            entryFeeNote = "Fort free • Museum ₹15",
            bestSeason = "November to February",
            timeNeededMins = 120,
            distanceFromHubKm = 6,
            howToReach = "6 km from Katpadi Junction (KPD).",
            safetyTips = "Watch low parapet sections near moat."
        ),
        PlaceDetail(
            id = "tn_kanyakumari",
            name = "Vivekananda Rock Memorial & Triveni Sangam",
            city = "Kanyakumari",
            stateCode = "TN",
            stateName = "Tamil Nadu",
            category = InterestCategory.LAKES_SEA,
            lat = 8.0780,
            lng = 77.5554,
            photoRes = R.drawable.img_coastal_heritage,
            photoCredit = "Tripzy Editorial Artwork (Southern Tip Confluence)",
            sourceLabel = "Kanyakumari Tourism & Poompuhar Shipping",
            lastUpdated = REFERENCE_LAST_UPDATED,
            historySummary = "1970 memorial on an offshore granite islet where Swami Vivekananda meditated in 1892 overlooking three seas.",
            legendNote = "Mythological Legend: Goddess Devi Kanyakumari performed penance on this rock.",
            timings = "Ferry: 08:00 AM – 04:00 PM",
            bestTimeToVisit = "Sunrise 06:00 AM on shore, then 08:00 AM first ferry to avoid queues",
            entryFeeInr = 75,
            entryFeeNote = "Ferry ₹75 + Memorial ₹30",
            bestSeason = "October to March",
            timeNeededMins = 180,
            distanceFromHubKm = 2,
            howToReach = "1.5 km from Kanyakumari Station (CAPE).",
            safetyTips = "Join ferry line before 2:30 PM."
        ),
        PlaceDetail(
            id = "tn_sittanavasal",
            name = "Sittanavasal Jain Rock-Cut Caves",
            city = "Pudukkottai",
            stateCode = "TN",
            stateName = "Tamil Nadu",
            category = InterestCategory.CAVES,
            lat = 10.4547,
            lng = 78.7244,
            photoRes = R.drawable.img_coastal_heritage,
            photoCredit = "Tripzy Editorial Artwork (Pandya Rock-Cut Frescoes)",
            sourceLabel = "ASI Monument Guide",
            lastUpdated = REFERENCE_LAST_UPDATED,
            historySummary = "2nd-century BCE Jain monastery and 7th–9th century Pandya mineral-pigment frescoes.",
            legendNote = null,
            timings = "09:00 AM – 05:00 PM (Closed Fri)",
            bestTimeToVisit = "09:00 AM – 11:30 AM soft sunlight",
            entryFeeInr = 25,
            entryFeeNote = "₹25 Indian",
            bestSeason = "November to February",
            timeNeededMins = 90,
            distanceFromHubKm = 16,
            howToReach = "16 km from Pudukkottai; 58 km from Trichy.",
            safetyTips = "No flash photography."
        ),
        PlaceDetail(
            id = "tn_kolli_adventure",
            name = "Kolli Hills 70-Hairpin Ghat & Agaya Gangai Falls",
            city = "Namakkal",
            stateCode = "TN",
            stateName = "Tamil Nadu",
            category = InterestCategory.ADVENTURE,
            lat = 11.2485,
            lng = 78.3387,
            photoRes = R.drawable.img_scenic_ghats,
            photoCredit = "Tripzy Editorial Artwork (Eastern Ghats Hairpin Trail)",
            sourceLabel = "Namakkal District Tourism",
            lastUpdated = REFERENCE_LAST_UPDATED,
            historySummary = "70 hairpin bends ascending Eastern Ghats plus 1,000-step descent to 300-ft Agaya Gangai cascade.",
            legendNote = "Folklore / Legend: Linked to Sangam King Valvil Ori.",
            timings = "08:00 AM – 04:00 PM",
            bestTimeToVisit = "08:30 AM – 12:30 PM so you climb back before late afternoon mist",
            entryFeeInr = 20,
            entryFeeNote = "₹20 entry",
            bestSeason = "August to January",
            timeNeededMins = 210,
            distanceFromHubKm = 55,
            howToReach = "55 km from Namakkal via Karavalli.",
            safetyTips = "Begin return climb before 3:30 PM."
        ),
        PlaceDetail(
            id = "tn_madurai_food",
            name = "Madurai Heritage Food Trail (Jigarthanda & Kari Dosa)",
            city = "Madurai",
            stateCode = "TN",
            stateName = "Tamil Nadu",
            category = InterestCategory.FOOD,
            lat = 9.9177,
            lng = 78.1249,
            photoRes = R.drawable.img_hero_yatra,
            photoCredit = "Tripzy Editorial Artwork (Madurai Culinary Quarter)",
            sourceLabel = "Local Culinary Heritage Guide",
            lastUpdated = REFERENCE_LAST_UPDATED,
            historySummary = "East Masi & Vilakkuthoon heritage eateries serving almond-gum Jigarthanda, bun parotta, and millet tiffins.",
            legendNote = null,
            timings = "07:00 AM – 11:00 PM",
            bestTimeToVisit = "Evening 06:30 PM – 09:30 PM when street kitchens are freshest",
            entryFeeInr = 0,
            entryFeeNote = "Pay per dish (₹60–₹250)",
            bestSeason = "Year-round",
            timeNeededMins = 90,
            distanceFromHubKm = 2,
            howToReach = "600 m walk east of Meenakshi East Gopuram.",
            safetyTips = "Stick to bottled water and popular legacy stalls."
        )
    )

    val allPlaces: List<PlaceDetail> = tamilNaduPlaces + PanIndiaPlacesCatalog.places

    @Volatile
    private var cachedAssetPlaces: List<PlaceDetail>? = null

    private fun defaultSafetyTipForCategory(cat: InterestCategory): String = when (cat) {
        InterestCategory.BEACHES -> "Observe lifeguard warning flags and avoid deep swimming during strong surf."
        InterestCategory.LAKES_SEA -> "Wear life jackets on ferries/boats and check last return boat timings."
        InterestCategory.WATERFALLS -> "Stay on designated viewpoints and avoid slippery rocks during heavy monsoon flow."
        InterestCategory.DAMS -> "Stay behind security barriers; photography on active spillways may be restricted."
        InterestCategory.TEMPLES -> "Follow local dress code and cloakroom rules for footwear and electronics."
        InterestCategory.CAVES -> "Wear grip-sole shoes on damp stone steps and follow ASI flash rules."
        InterestCategory.FORESTS -> "Carry valid park/safari permits and stay inside vehicle/guide routes."
        InterestCategory.HILL_STATIONS, InterestCategory.ADVENTURE -> "Check seasonal road/e-Pass alerts, weather forecasts, and acclimatize carefully."
        InterestCategory.FORTS, InterestCategory.HERITAGE, InterestCategory.HISTORY -> "Carry sun protection and drinking water when walking stone ramparts."
        InterestCategory.MYTHOLOGICAL -> "Respect local temple customs and check peak festival crowd schedules."
        InterestCategory.FOOD -> "Choose busy legacy eateries and carry bottled drinking water."
    }

    suspend fun loadAssetPlaces(context: Context): List<PlaceDetail> = withContext(Dispatchers.IO) {
        cachedAssetPlaces?.let { return@withContext it }
        val regionsByCode = allRegions.associateBy { it.code }
        val loaded = runCatching {
            context.assets.open("india_places_1000.json").bufferedReader().use { reader ->
                val array = JSONArray(reader.readText())
                val out = ArrayList<PlaceDetail>(array.length())
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val sc = obj.optString("sc", "TN")
                    val catName = obj.optString("cat", "HERITAGE")
                    val cat = InterestCategory.entries.firstOrNull { it.name == catName } ?: InterestCategory.HERITAGE
                    val fallbackRes = when (cat) {
                        InterestCategory.BEACHES, InterestCategory.LAKES_SEA -> R.drawable.img_coastal_heritage
                        InterestCategory.WATERFALLS, InterestCategory.DAMS, InterestCategory.HILL_STATIONS, InterestCategory.FORESTS -> R.drawable.img_scenic_ghats
                        else -> R.drawable.img_hero_yatra
                    }
                    val fee = obj.optInt("fee", 0)
                    out += PlaceDetail(
                        id = obj.getString("id"),
                        name = obj.getString("name"),
                        city = obj.getString("city"),
                        stateCode = sc,
                        stateName = regionsByCode[sc]?.name ?: sc,
                        category = cat,
                        lat = obj.getDouble("lat"),
                        lng = obj.getDouble("lng"),
                        photoRes = fallbackRes,
                        photoCredit = "Wikipedia Commons / State Tourism Reference",
                        sourceLabel = "Tripzy All-India Directory (${regionsByCode[sc]?.name ?: sc})",
                        lastUpdated = REFERENCE_LAST_UPDATED,
                        historySummary = obj.optString("hist", ""),
                        legendNote = null,
                        timings = obj.optString("hrs", "06:00 AM – 06:00 PM"),
                        bestTimeToVisit = obj.optString("best", "Morning hours"),
                        entryFeeInr = fee,
                        entryFeeNote = if (fee == 0) "Free entry" else "₹$fee approx entry / permit",
                        bestSeason = obj.optString("ssn", "Oct–Mar"),
                        timeNeededMins = obj.optInt("min", 120),
                        distanceFromHubKm = obj.optInt("dist", 10),
                        howToReach = obj.optString("reach", "Check local transit hub"),
                        safetyTips = defaultSafetyTipForCategory(cat)
                    )
                }
                out
            }
        }.getOrElse { emptyList() }
        val merged = (allPlaces + loaded).distinctBy { it.id }
        cachedAssetPlaces = merged
        merged
    }

    val stayCatalog: List<StayOption> = listOf(
        StayOption("st_mdu_1", "Heritage Madurai Eco Courtyard", "Madurai", "TN", "Heritage Hotel", 4200, 4.5, "4.5 km from Meenakshi Temple", "https://www.ttdconline.com", "Check TTDC / Official", "Reference Sample", REFERENCE_LAST_UPDATED),
        StayOption("st_mdu_2", "Hotel TamilNadu (TTDC) Madurai", "Madurai", "TN", "State Tourism Lodge", 2100, 4.1, "Alagar Kovil Road • Family friendly", "https://www.ttdconline.com", "Book on TTDC", "TTDC Official Tariff Band", REFERENCE_LAST_UPDATED),
        StayOption("st_ooty_1", "Nilgiri Mist Homestay", "Ooty (Udhagamandalam)", "TN", "Homestay", 2800, 4.6, "Near Botanical Garden & Tea Ridge", "https://www.ttdconline.com", "Check Stays", "Reference Sample", REFERENCE_LAST_UPDATED),
        StayOption("st_ooty_2", "Hotel TamilNadu (TTDC) Ooty", "Ooty (Udhagamandalam)", "TN", "State Tourism Lodge", 2400, 4.0, "Charing Cross • Central hub", "https://www.ttdconline.com", "Book on TTDC", "TTDC Official Tariff Band", REFERENCE_LAST_UPDATED),
        StayOption("st_mahab_1", "Shoreline Stone Homestay", "Mahabalipuram", "TN", "Homestay", 2600, 4.4, "800 m from Shore Temple", "https://www.ttdconline.com", "Check Stays", "Reference Sample", REFERENCE_LAST_UPDATED),
        StayOption("st_ram_1", "Hotel TamilNadu (TTDC) Rameswaram", "Rameswaram", "TN", "State Tourism Lodge", 2200, 4.1, "Sea-facing near Agni Theertham", "https://www.ttdconline.com", "Book on TTDC", "TTDC Official Tariff Band", REFERENCE_LAST_UPDATED),
        StayOption("st_ind_1", "IRCTC Retiring / State Yatri Niwas", "Pan-India", "IN", "Rail & Tourism Stay", 1800, 4.0, "Near Major Railway Junctions", "https://www.rr.irctc.co.in", "Check IRCTC Retiring", "IRCTC Official Portal", REFERENCE_LAST_UPDATED)
    )

    val emergencyContacts: List<EmergencyContact> = listOf(
        EmergencyContact("National Emergency", "112", "Police, Fire & Medical (All India)"),
        EmergencyContact("Railway Helpline / Rail Madad", "139", "Live train help, safety & medical"),
        EmergencyContact("Ambulance", "108", "24x7 Emergency Medical Response"),
        EmergencyContact("National Tourist Helpline", "1800-11-1363", "Ministry of Tourism (24x7 Multilingual)"),
        EmergencyContact("Women Helpline", "1091", "Safety & Distress Assistance")
    )

    val dataSourcesCatalog: List<DataSourceInfo> = listOf(
        DataSourceInfo("Maps, Nearby Places & Road Routing", "Google Maps Platform (Places + Routes API)", "External SDK / Server Proxy Recommended", "~$17/1K Places details, $5/1K Routes (Free $200/mo credit)", "Keep API keys on backend proxy; cache place metadata for 30 days."),
        DataSourceInfo("Indian Railways Timetables & PNR", "IRCTC (No Public API) / Licensed Rail Aggregators (RailYatri / ConfirmTkt / IndianAPI)", "Sample Reference + Official Redirect", "₹0 (Direct link to irctc.co.in / enquiry.indianrail.gov.in); ₹1,500–₹8,000/mo for licensed B2B feeds", "Never scrape IRCTC; always show 'Last Updated' and link out."),
        DataSourceInfo("State & Intercity Buses", "TNSTC, KSRTC, APSRTC, TGSRTC Official Portals / RedBus Affiliate", "Sample Reference + Official Portal Links", "₹0 for official RTC links; Revenue-share or B2B contract for live seats", "Link directly to tnstc.in, ksrtc.in, apsrtconline.in."),
        DataSourceInfo("Monuments & Heritage Metadata", "Archaeological Survey of India (ASI) & State Tourism Boards", "Curated Reference (Static + Firestore)", "Free / Open public records", "Separate verified historical facts from mythological legends."),
        DataSourceInfo("Weather Forecast", "Open-Meteo / IMD Mausam", "Advisory Reference", "Free (Open-Meteo non-commercial / IMD public alerts)", "Display seasonal advisory; verify live cyclones via IMD.")
    )

    val popularHubs: List<String> = listOf(
        "Chennai", "Madurai", "Coimbatore", "Bengaluru", "Hyderabad", "Kochi",
        "Mumbai", "New Delhi", "Jaipur", "Kolkata", "Pune", "Visakhapatnam", "Tirupati"
    )

    fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Int {
        val r = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return (r * c).roundToInt()
    }

    fun hubCoordinates(hubName: String): Pair<Double, Double> = when (hubName.lowercase()) {
        "chennai" -> 13.0827 to 80.2707
        "madurai" -> 9.9252 to 78.1198
        "coimbatore" -> 11.0168 to 76.9558
        "ooty", "udagamandalam" -> 11.4102 to 76.6950
        "rameswaram" -> 9.2881 to 79.3174
        "mahabalipuram" -> 12.6165 to 80.1993
        "kodaikanal" -> 10.2381 to 77.4892
        "bengaluru" -> 12.9716 to 77.5946
        "hyderabad" -> 17.3850 to 78.4867
        "kochi" -> 9.9312 to 76.2673
        "munnar" -> 10.0889 to 77.0595
        "hampi" -> 15.3350 to 76.4600
        "mumbai" -> 19.0760 to 72.8777
        "new delhi", "delhi" -> 28.6139 to 77.2090
        "jaipur" -> 26.9124 to 75.7873
        "varanasi" -> 25.3176 to 82.9739
        "leh" -> 34.1526 to 77.5771
        "kolkata" -> 22.5726 to 88.3639
        "tirupati" -> 13.6288 to 79.4192
        else -> {
            val pool = cachedAssetPlaces ?: allPlaces
            val matchedPlace = pool.firstOrNull {
                it.city.contains(hubName, ignoreCase = true) || it.stateName.contains(hubName, ignoreCase = true)
            }
            if (matchedPlace != null) matchedPlace.lat to matchedPlace.lng else 13.0827 to 80.2707
        }
    }
}
