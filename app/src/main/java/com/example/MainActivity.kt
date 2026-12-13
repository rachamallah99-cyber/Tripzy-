package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.LocalizationStrings
import com.example.firebase.YatraRepository
import com.example.firebase.authStateFlow
import com.example.firebase.configureAppCheck
import com.example.firebase.signOut
import com.example.model.PlaceDetail
import com.example.model.ThemeMode
import com.example.model.UiState
import com.example.ui.components.AddOrEditPlaceDialog
import com.example.ui.components.PlaceDetailDialog
import com.example.ui.components.PlacePhotoVerificationDialog
import com.example.ui.components.ReportErrorDialog
import com.example.ui.screens.*
import com.example.ui.theme.YatraTheme
import com.example.viewmodel.YatraViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class YatraTab(
    val route: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("home", Icons.Filled.Home, Icons.Outlined.Home),
    PLAN("plan", Icons.Filled.Route, Icons.Outlined.Route),
    EXPLORE("explore", Icons.Filled.Explore, Icons.Outlined.Explore),
    TRIPS("trips", Icons.Filled.Luggage, Icons.Outlined.Luggage),
    PASSPORT("passport", Icons.Filled.Badge, Icons.Outlined.Badge)
}

private data class SpotEditorRequest(
    val editingPlaceId: String?,
    val prefillPlace: PlaceDetail?,
    val defaultStateCode: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            YatraAppRoot()
        }
    }
}

@Composable
fun YatraAppRoot(auth: FirebaseAuth = Firebase.auth) {
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        YatraTheme {
            AuthScreen(onAuthSuccess = { /* AuthStateListener updates state reactively */ })
        }
    } else {
        key(user.uid) {
            val viewModel: YatraViewModel = viewModel(
                key = user.uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(databaseId)
                        YatraViewModel(
                            repository = YatraRepository(db, auth),
                            currentUserId = user.uid,
                            currentUserName = user.displayName ?: user.email?.substringBefore("@") ?: "Traveler",
                            currentUserEmail = user.email ?: "",
                            appContext = app.applicationContext
                        )
                    }
                }
            )
            YatraMainScaffold(viewModel = viewModel)
        }
    }
}

@Composable
private fun YatraMainScaffold(viewModel: YatraViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val language by viewModel.language.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val profileState by viewModel.userProfileState.collectAsStateWithLifecycle()
    val allPlaces by viewModel.allPlaces.collectAsStateWithLifecycle()

    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val strings = remember(language) { LocalizationStrings.get(language) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    var currentTab by remember { mutableStateOf(YatraTab.HOME) }
    var exploreInitialState by remember { mutableStateOf<String?>(null) }
    var activePlaceDetail by remember { mutableStateOf<PlaceDetail?>(null) }
    var verifyStampPlace by remember { mutableStateOf<PlaceDetail?>(null) }
    var reportTarget by remember { mutableStateOf<Triple<String, String, String>?>(null) }
    var spotEditorRequest by remember { mutableStateOf<SpotEditorRequest?>(null) }
    val photoVerificationState by viewModel.photoVerificationState.collectAsStateWithLifecycle()

    if (currentTab != YatraTab.HOME && activePlaceDetail == null && verifyStampPlace == null && reportTarget == null && spotEditorRequest == null) {
        BackHandler { currentTab = YatraTab.HOME }
    }

    val userProfile = (profileState as? UiState.Success)?.data
    val visitedStates = userProfile?.visitedStates ?: emptyList()
    val wishlistPlaceIds = userProfile?.wishlistPlaceIds ?: emptyList()

    YatraTheme(darkTheme = isDark) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                NavigationBar {
                    YatraTab.entries.forEach { tab ->
                        val label = when (tab) {
                            YatraTab.HOME -> strings.navHome
                            YatraTab.PLAN -> strings.navPlan
                            YatraTab.EXPLORE -> strings.navExplore
                            YatraTab.TRIPS -> strings.navTrips
                            YatraTab.PASSPORT -> strings.navPassport
                        }
                        val selected = currentTab == tab
                        NavigationBarItem(
                            selected = selected,
                            onClick = { currentTab = tab },
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = label
                                )
                            },
                            label = { Text(label, maxLines = 1) },
                            modifier = Modifier.testTag("nav_tab_${tab.route}")
                        )
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                when (currentTab) {
                    YatraTab.HOME -> HomeScreen(
                        strings = strings,
                        userName = viewModel.currentUserName,
                        language = language,
                        themeMode = themeMode,
                        visitedStates = visitedStates,
                        allPlaces = allPlaces,
                        onLanguageChange = { viewModel.setLanguage(it) },
                        onThemeModeChange = { viewModel.setThemeMode(it) },
                        onQuickPlanCircuit = { city, stateCode ->
                            viewModel.prefillDestination(city, stateCode)
                            currentTab = YatraTab.PLAN
                        },
                        onNavigateToPlan = { currentTab = YatraTab.PLAN },
                        onNavigateToExploreState = { code ->
                            exploreInitialState = code
                            currentTab = YatraTab.EXPLORE
                        },
                        onOpenPlaceDetail = { activePlaceDetail = it },
                        onSignOutClick = { signOut(credentialManager, scope) }
                    )
                    YatraTab.PLAN -> PlanScreen(
                        strings = strings,
                        viewModel = viewModel,
                        onOpenPlaceById = { placeId ->
                            activePlaceDetail = allPlaces.firstOrNull { it.id == placeId }
                        },
                        onReportRouteError = { routeName ->
                            reportTarget = Triple("route", "route_plan", routeName)
                        }
                    )
                    YatraTab.EXPLORE -> ExploreScreen(
                        strings = strings,
                        allPlaces = allPlaces,
                        initialStateFilter = exploreInitialState,
                        onClearInitialStateFilter = { exploreInitialState = null },
                        onOpenPlaceDetail = { activePlaceDetail = it },
                        onAddCommunitySpot = { defaultCode ->
                            spotEditorRequest = SpotEditorRequest(
                                editingPlaceId = null,
                                prefillPlace = null,
                                defaultStateCode = defaultCode
                            )
                        }
                    )
                    YatraTab.TRIPS -> TripsScreen(
                        strings = strings,
                        viewModel = viewModel,
                        onOpenReportDialog = {
                            reportTarget = Triple("other", "catalog_general", "Tripzy Catalog Entry")
                        }
                    )
                    YatraTab.PASSPORT -> PassportScreen(
                        strings = strings,
                        viewModel = viewModel,
                        onExploreState = { code ->
                            exploreInitialState = code
                            currentTab = YatraTab.EXPLORE
                        },
                        onOpenPlaceDetail = { activePlaceDetail = it }
                    )
                }
            }
        }

        activePlaceDetail?.let { place ->
            PlaceDetailDialog(
                place = place,
                currentUserId = viewModel.currentUserId,
                isWishlisted = place.id in wishlistPlaceIds,
                onDismiss = { activePlaceDetail = null },
                onToggleWishlist = { viewModel.toggleWishlistPlace(place.id) },
                onAddToPlan = {
                    viewModel.addPlaceToDraftPlan(place)
                    activePlaceDetail = null
                    currentTab = YatraTab.PLAN
                },
                onStampPassport = {
                    viewModel.resetPhotoVerification()
                    verifyStampPlace = place
                    activePlaceDetail = null
                },
                onEditSpot = { targetPlace ->
                    activePlaceDetail = null
                    val editId = if (targetPlace.communityContributed && targetPlace.authorUid == viewModel.currentUserId) {
                        targetPlace.id
                    } else {
                        null
                    }
                    spotEditorRequest = SpotEditorRequest(
                        editingPlaceId = editId,
                        prefillPlace = targetPlace,
                        defaultStateCode = targetPlace.stateCode
                    )
                },
                onReportError = {
                    activePlaceDetail = null
                    reportTarget = Triple("place", place.id, place.name)
                }
            )
        }

        verifyStampPlace?.let { place ->
            PlacePhotoVerificationDialog(
                title = "Verify Photo to Stamp Visit",
                subtitle = "Upload a photo of ${place.name}. Once verified, Tripzy will mark it visited and paste the stamp into your Passport Book.",
                initialPlace = place,
                selectablePlaces = listOf(place),
                verificationState = photoVerificationState,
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
                    verifyStampPlace = null
                },
                onConfirmVerified = { selectedSpot, visitDate, note, verifiedPhotoLabel ->
                    viewModel.markPlaceVisitedVerified(selectedSpot, visitDate, note, verifiedPhotoLabel)
                    viewModel.resetPhotoVerification()
                    verifyStampPlace = null
                }
            )
        }

        spotEditorRequest?.let { req ->
            AddOrEditPlaceDialog(
                editingPlaceId = req.editingPlaceId,
                prefillPlace = req.prefillPlace,
                defaultStateCode = req.defaultStateCode,
                onDismiss = { spotEditorRequest = null },
                onSave = { editId, name, city, stateCode, category, timings, bestTime, howToReach, history, feeInr, safety, lat, lng ->
                    viewModel.saveCommunityPlace(
                        editingPlaceId = editId,
                        name = name,
                        city = city,
                        stateCode = stateCode,
                        category = category,
                        timings = timings,
                        bestTimeToVisit = bestTime,
                        howToReach = howToReach,
                        historySummary = history,
                        entryFeeInr = feeInr,
                        safetyTips = safety,
                        lat = lat,
                        lng = lng
                    )
                    spotEditorRequest = null
                }
            )
        }

        reportTarget?.let { (type, id, name) ->
            ReportErrorDialog(
                targetType = type,
                targetId = id,
                targetName = name,
                onDismiss = { reportTarget = null },
                onSubmit = { issueType, details ->
                    viewModel.submitDataErrorReport(type, id, name, issueType, details)
                    reportTarget = null
                }
            )
        }
    }
}
