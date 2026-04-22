package com.univ.energymonitor

import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.lifecycleScope
import androidx.room.withTransaction
import com.univ.energymonitor.data.local.AppDatabase
import com.univ.energymonitor.data.local.DatabaseProvider
import com.univ.energymonitor.data.local.HomeEntity
import com.univ.energymonitor.data.local.OptimizationActionEntity
import com.univ.energymonitor.data.local.RoomTestDataInitializer
import com.univ.energymonitor.data.local.SurveyEntity
import com.univ.energymonitor.data.local.SurveyPersistenceCodec
import com.univ.energymonitor.data.local.UserEntity
import com.univ.energymonitor.domain.engine.EnergyCalculator
import com.univ.energymonitor.domain.engine.OptimizationCalculator
import com.univ.energymonitor.domain.model.AuthenticatedUser
import com.univ.energymonitor.domain.model.ConsumptionInfo
import com.univ.energymonitor.domain.model.EnergyReport
import com.univ.energymonitor.domain.model.HouseInfo
import com.univ.energymonitor.domain.model.ReviewInfo
import com.univ.energymonitor.domain.model.SurveyData
import com.univ.energymonitor.ui.navigation.Screen
import com.univ.energymonitor.ui.screens.ApplianceSurveyScreen
import com.univ.energymonitor.ui.screens.Co2KpiReportsScreen
import com.univ.energymonitor.ui.screens.ConsumptionSurveyScreen
import com.univ.energymonitor.ui.screens.CreateAccountScreen
import com.univ.energymonitor.ui.screens.DashboardHouseholdUiState
import com.univ.energymonitor.ui.screens.DashboardOverviewUiState
import com.univ.energymonitor.ui.screens.DashboardScreen
import com.univ.energymonitor.ui.screens.ElectricalSystemsScreen
import com.univ.energymonitor.ui.screens.HouseSurveyScreen
import com.univ.energymonitor.ui.screens.HouseholdScreenUiState
import com.univ.energymonitor.ui.screens.HouseholdSurveyDetailsScreen
import com.univ.energymonitor.ui.screens.HvacAnalysisScreen
import com.univ.energymonitor.ui.screens.HvacSurveyScreen
import com.univ.energymonitor.ui.screens.LightingSurveyScreen
import com.univ.energymonitor.ui.screens.LoginScreen
import com.univ.energymonitor.ui.screens.OptimizationItemUiState
import com.univ.energymonitor.ui.screens.OptimizationScreen
import com.univ.energymonitor.ui.screens.ResultsScreen
import com.univ.energymonitor.ui.screens.ReviewSurveyScreen
import com.univ.energymonitor.ui.state.ApplianceSurveyUiState
import com.univ.energymonitor.ui.state.ConsumptionSurveyUiState
import com.univ.energymonitor.ui.state.HouseSurveyUiState
import com.univ.energymonitor.ui.state.HvacSurveyUiState
import com.univ.energymonitor.ui.state.LightingSurveyUiState
import com.univ.energymonitor.ui.state.ReviewSurveyUiState
import com.univ.energymonitor.ui.state.defaultAppliances
import com.univ.energymonitor.ui.theme.EnergyMonitorTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date
import java.util.Locale

private const val OVERVIEW_DEBUG_TAG = "OVERVIEW_DEBUG"
private const val NAV_DEBUG_TAG = "NAV_DEBUG"
private const val OPTIMIZATION_DEBUG_TAG = "OPTIMIZATION_DEBUG"

private data class DashboardData(
    val overview: DashboardOverviewUiState = DashboardOverviewUiState(),
    val households: List<DashboardHouseholdUiState> = emptyList()
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            lifecycleScope.launch {
                runCatching {
                    RoomTestDataInitializer.seedAndLog(applicationContext)
                }.onFailure { throwable ->
                    Log.e(RoomTestDataInitializer.LOG_TAG, "Test data initialization failed", throwable)
                }
            }
        }
        enableEdgeToEdge()
        setContent {
            EnergyMonitorTheme {
                AppRoot()
            }
        }
    }
}

@Composable
fun AppRoot() {
    val context = LocalContext.current
    val database = remember(context.applicationContext) {
        DatabaseProvider.getDatabase(context.applicationContext)
    }
    val userDao = remember(database) { database.userDao() }
    val appScope = rememberCoroutineScope()

    var screen by remember { mutableStateOf<Screen>(Screen.Login) }
    var currentUserId by rememberSaveable { mutableStateOf<Int?>(null) }
    var loggedUserName by rememberSaveable { mutableStateOf("") }
    var activeHomeId by rememberSaveable { mutableStateOf<Int?>(null) }
    var selectedHomeId by rememberSaveable { mutableStateOf<Int?>(null) }
    var surveyData by remember { mutableStateOf(SurveyData()) }
    var householdScreenData by remember { mutableStateOf<HouseholdScreenUiState?>(null) }
    var existingUsernames by remember { mutableStateOf(emptySet<String>()) }
    var dashboardOverview by remember { mutableStateOf(DashboardOverviewUiState()) }
    var dashboardHouseholds by remember { mutableStateOf(emptyList<DashboardHouseholdUiState>()) }
    var dashboardRefreshToken by remember { mutableStateOf(0) }

    var step1State by remember { mutableStateOf(HouseSurveyUiState()) }
    var step2State by remember { mutableStateOf(HvacSurveyUiState()) }
    var step3State by remember { mutableStateOf(LightingSurveyUiState()) }
    var step4State by remember { mutableStateOf(ApplianceSurveyUiState()) }
    var step5State by remember { mutableStateOf(ConsumptionSurveyUiState()) }
    var step6State by remember { mutableStateOf(ReviewSurveyUiState()) }

    var editingFromReview by remember { mutableStateOf(false) }

    LaunchedEffect(screen) {
        existingUsernames = withContext(Dispatchers.IO) {
            userDao.getAllUsers().map { user -> user.username.lowercase(Locale.US) }.toSet()
        }
    }

    LaunchedEffect(currentUserId, dashboardRefreshToken) {
        if (currentUserId == null) {
            dashboardOverview = DashboardOverviewUiState()
            dashboardHouseholds = emptyList()
            selectedHomeId = null
        } else {
            val dashboardData = withContext(Dispatchers.IO) {
                loadDashboardData(
                    currentUserId = currentUserId!!,
                    database = database
                )
            }
            dashboardOverview = dashboardData.overview
            dashboardHouseholds = dashboardData.households
            if (dashboardHouseholds.none { household -> household.homeId == selectedHomeId }) {
                selectedHomeId = dashboardHouseholds.firstOrNull()?.homeId
            }
        }
    }

    fun navigateAfterSave(nextStep: Screen) {
        screen = if (editingFromReview) {
            editingFromReview = false
            Screen.SurveyStep6
        } else {
            nextStep
        }
    }

    fun resetSurvey(clearActiveHome: Boolean = true) {
        surveyData = SurveyData()
        step1State = HouseSurveyUiState()
        step2State = HvacSurveyUiState()
        step3State = LightingSurveyUiState()
        step4State = ApplianceSurveyUiState()
        step5State = ConsumptionSurveyUiState()
        step6State = ReviewSurveyUiState()
        editingFromReview = false
        if (clearActiveHome) {
            activeHomeId = null
        }
    }

    fun loadSurveyIntoSteps(loadedSurveyData: SurveyData) {
        surveyData = loadedSurveyData
        step1State = loadedSurveyData.toHouseSurveyUiState()
        step2State = loadedSurveyData.toHvacSurveyUiState()
        step3State = loadedSurveyData.toLightingSurveyUiState()
        step4State = loadedSurveyData.toApplianceSurveyUiState()
        step5State = loadedSurveyData.toConsumptionSurveyUiState()
        step6State = loadedSurveyData.toReviewSurveyUiState()
    }

    fun openHouseholdDestination(
        buttonName: String,
        householdId: Int,
        targetScreen: Screen
    ) {
        Log.d(
            NAV_DEBUG_TAG,
            "button clicked=$buttonName, householdId passed=$householdId"
        )
        appScope.launch {
            val loadedScreenData = withContext(Dispatchers.IO) {
                loadHouseholdScreenData(database, householdId)
            }
            if (loadedScreenData != null) {
                selectedHomeId = householdId
                householdScreenData = loadedScreenData
                Log.d(
                    NAV_DEBUG_TAG,
                    "route opened=${targetScreen.route()}, householdId passed=$householdId"
                )
                screen = targetScreen
            } else {
                if (targetScreen is Screen.Optimization) {
                    Log.d(
                        OPTIMIZATION_DEBUG_TAG,
                        "householdId selected=$householdId, survey found=false"
                    )
                }
                Toast.makeText(
                    context,
                    "No saved survey data was found for that household.",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    when (screen) {
        Screen.Login -> LoginScreen(
            onLoginAttempt = { identifier, password ->
                withContext(Dispatchers.IO) {
                    userDao.getUserForLogin(identifier)?.takeIf { user ->
                        user.password == password
                    }?.let { user ->
                        AuthenticatedUser(
                            userId = user.userId,
                            fullName = user.fullName
                        )
                    }
                }
            },
            onLoginSuccess = { authenticatedUser ->
                currentUserId = authenticatedUser.userId
                loggedUserName = authenticatedUser.fullName
                dashboardRefreshToken += 1
                screen = Screen.Dashboard
            },
            onCreateAccount = {
                screen = Screen.CreateAccount
            }
        )

        Screen.CreateAccount -> CreateAccountScreen(
            existingUsernames = existingUsernames,
            onAccountCreated = { newUser ->
                appScope.launch {
                    val insertedUserId = withContext(Dispatchers.IO) {
                        userDao.insertUser(
                            UserEntity(
                                fullName = newUser.fullName,
                                email = newUser.email,
                                username = newUser.username,
                                password = newUser.password
                            )
                        )
                    }

                    if (insertedUserId > 0) {
                        existingUsernames = existingUsernames + newUser.username
                        Toast.makeText(
                            context,
                            "Account created! You can now sign in.",
                            Toast.LENGTH_SHORT
                        ).show()
                        screen = Screen.Login
                    } else {
                        Toast.makeText(
                            context,
                            "Username already exists in the database.",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            },
            onBackToLogin = {
                screen = Screen.Login
            }
        )

        Screen.Dashboard -> DashboardScreen(
            username = loggedUserName,
            overview = dashboardOverview,
            households = dashboardHouseholds,
            selectedHouseholdId = selectedHomeId,
            onSelectHousehold = { homeId ->
                selectedHomeId = homeId
            },
            onAddHousehold = {
                resetSurvey()
                screen = Screen.SurveyStep1
            },
            onStartSurvey = { homeId ->
                if (homeId == null) {
                    resetSurvey()
                    screen = Screen.SurveyStep1
                } else {
                    appScope.launch {
                        val existingHome = withContext(Dispatchers.IO) {
                            database.homeDao().getHomeById(homeId)
                        }
                        if (existingHome != null) {
                            resetSurvey(clearActiveHome = false)
                            activeHomeId = homeId
                            selectedHomeId = homeId
                            step1State = existingHome.toHouseSurveyUiState()
                            screen = Screen.SurveyStep1
                        }
                    }
                }
            },
            onEditSurvey = { homeId ->
                appScope.launch {
                    val savedSurveyData = withContext(Dispatchers.IO) {
                        loadSavedSurveyData(database, homeId)
                    }
                    if (savedSurveyData != null) {
                        resetSurvey(clearActiveHome = false)
                        activeHomeId = homeId
                        selectedHomeId = homeId
                        loadSurveyIntoSteps(savedSurveyData)
                        screen = Screen.SurveyStep1
                    } else {
                        Toast.makeText(
                            context,
                            "No saved survey was found for that household.",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            },
            onViewResults = { homeId ->
                openHouseholdDestination(
                    buttonName = "View Results",
                    householdId = homeId,
                    targetScreen = Screen.Results(homeId)
                )
            },
            onOpenHouseholdSurvey = { homeId ->
                openHouseholdDestination(
                    buttonName = "Household Survey",
                    householdId = homeId,
                    targetScreen = Screen.HouseholdSurvey(homeId)
                )
            },
            onOpenElectricalSystems = { homeId ->
                openHouseholdDestination(
                    buttonName = "Electrical Systems",
                    householdId = homeId,
                    targetScreen = Screen.ElectricalSystems(homeId)
                )
            },
            onOpenHvacAnalysis = { homeId ->
                openHouseholdDestination(
                    buttonName = "HVAC Analysis",
                    householdId = homeId,
                    targetScreen = Screen.HvacAnalysis(homeId)
                )
            },
            onOpenCo2KpiReports = { homeId ->
                openHouseholdDestination(
                    buttonName = "CO2 & KPI Reports",
                    householdId = homeId,
                    targetScreen = Screen.Co2KpiReports(homeId)
                )
            },
            onOpenOptimization = { homeId ->
                openHouseholdDestination(
                    buttonName = "Optimization",
                    householdId = homeId,
                    targetScreen = Screen.Optimization(homeId)
                )
            },
            onLogout = {
                currentUserId = null
                loggedUserName = ""
                selectedHomeId = null
                householdScreenData = null
                dashboardOverview = DashboardOverviewUiState()
                dashboardHouseholds = emptyList()
                resetSurvey()
                screen = Screen.Login
            }
        )

        Screen.SurveyStep1 -> HouseSurveyScreen(
            initialState = step1State,
            onBackClick = { screen = Screen.Dashboard },
            onNextClick = { state ->
                step1State = state
                surveyData = surveyData.copy(
                    houseInfo = HouseInfo(
                        houseName = state.houseName,
                        location = state.location,
                        houseType = state.houseType,
                        floorNumber = state.floorNumber,
                        totalAreaM2 = state.totalAreaM2,
                        numberOfRooms = state.numberOfRooms,
                        numberOfOccupants = state.numberOfOccupants,
                        wallMaterial = state.wallMaterial,
                        wallThickness = state.wallThickness,
                        glassType = state.glassType,
                        roofExposure = state.roofExposure,
                        insulationLevel = state.insulationLevel
                    )
                )
                navigateAfterSave(Screen.SurveyStep2)
            },
            onSaveDraft = { state ->
                step1State = state
                appScope.launch {
                    val savedHomeId = currentUserId?.let { userId ->
                        withContext(Dispatchers.IO) {
                            saveDraftHome(
                                database = database,
                                currentUserId = userId,
                                existingHomeId = activeHomeId,
                                state = state
                            )
                        }
                    }
                    if (savedHomeId != null) {
                        activeHomeId = savedHomeId
                        selectedHomeId = savedHomeId
                        dashboardRefreshToken += 1
                    }
                    screen = Screen.Dashboard
                }
            }
        )

        Screen.SurveyStep2 -> HvacSurveyScreen(
            initialState = step2State,
            onBackClick = { screen = Screen.SurveyStep1 },
            onNextClick = { state ->
                step2State = state
                surveyData = surveyData.copy(
                    hvacInfo = com.univ.energymonitor.domain.model.HvacInfo(
                        numberOfAcUnits = state.numberOfAcUnits,
                        acUnits = state.acUnits,
                        heatingSystemType = state.heatingSystemType,
                        numberOfHeatingUnits = state.numberOfHeatingUnits,
                        heatingDailyUsageHours = state.heatingDailyUsageHours,
                        numberOfHeatingAcUnits = state.numberOfHeatingAcUnits,
                        heatingAcUnits = state.heatingAcUnits,
                        waterHeaterType = state.waterHeaterType,
                        waterHeaterPowerKw = state.waterHeaterPowerKw,
                        waterHeaterDailyHours = state.waterHeaterDailyHours,
                        waterTankSizeLiters = state.waterTankSizeLiters
                    )
                )
                navigateAfterSave(Screen.SurveyStep3)
            },
            onSaveDraft = { state ->
                step2State = state
                screen = Screen.Dashboard
            }
        )

        Screen.SurveyStep3 -> LightingSurveyScreen(
            initialState = step3State,
            onBackClick = { screen = Screen.SurveyStep2 },
            onNextClick = { state ->
                step3State = state
                surveyData = surveyData.copy(
                    lightingInfo = com.univ.energymonitor.domain.model.LightingInfo(
                        numberOfIndoorLamps = state.numberOfIndoorLamps,
                        indoorLamps = state.indoorLamps,
                        hasOutdoorLighting = state.hasOutdoorLighting,
                        numberOfOutdoorLamps = state.numberOfOutdoorLamps,
                        outdoorLamps = state.outdoorLamps
                    )
                )
                navigateAfterSave(Screen.SurveyStep4)
            },
            onSaveDraft = { state ->
                step3State = state
                screen = Screen.Dashboard
            }
        )

        Screen.SurveyStep4 -> ApplianceSurveyScreen(
            initialState = step4State,
            onBackClick = { screen = Screen.SurveyStep3 },
            onNextClick = { state ->
                step4State = state
                surveyData = surveyData.copy(
                    applianceInfo = com.univ.energymonitor.domain.model.ApplianceInfo(
                        appliances = state.appliances,
                        customAppliances = state.customAppliances
                    )
                )
                navigateAfterSave(Screen.SurveyStep5)
            },
            onSaveDraft = { state ->
                step4State = state
                screen = Screen.Dashboard
            }
        )

        Screen.SurveyStep5 -> ConsumptionSurveyScreen(
            initialState = step5State,
            onBackClick = { screen = Screen.SurveyStep4 },
            onNextClick = { state ->
                step5State = state
                surveyData = surveyData.copy(
                    consumptionInfo = ConsumptionInfo(
                        edlHoursPerDay = state.edlHoursPerDay,
                        usesEdl = state.usesEdl,
                        usesGenerator = state.usesGenerator,
                        usesSolar = state.usesSolar,
                        usesUps = state.usesUps,
                        usesNone = state.usesNone,
                        generatorSubscriptionType = state.generatorSubscriptionType,
                        solarCapacity = state.solarCapacity,
                        solarHasBattery = state.solarHasBattery
                    )
                )
                navigateAfterSave(Screen.SurveyStep6)
            },
            onSaveDraft = { state ->
                step5State = state
                screen = Screen.Dashboard
            }
        )

        Screen.SurveyStep6 -> ReviewSurveyScreen(
            surveyData = surveyData,
            initialState = step6State,
            onBackClick = { screen = Screen.SurveyStep5 },
            onEditStep = { stepNumber ->
                editingFromReview = true
                screen = when (stepNumber) {
                    1 -> Screen.SurveyStep1
                    2 -> Screen.SurveyStep2
                    3 -> Screen.SurveyStep3
                    4 -> Screen.SurveyStep4
                    5 -> Screen.SurveyStep5
                    else -> Screen.SurveyStep6
                }
            },
            onSubmit = { state ->
                step6State = state
                val updatedSurveyData = surveyData.copy(
                    reviewInfo = ReviewInfo(
                        confirmAccuracy = state.confirmAccuracy,
                        finalNotes = state.finalNotes
                    )
                )
                surveyData = updatedSurveyData

                appScope.launch {
                    val savedHomeId = currentUserId?.let { userId ->
                        withContext(Dispatchers.IO) {
                            saveHouseholdSurvey(
                                database = database,
                                currentUserId = userId,
                                existingHomeId = activeHomeId,
                                surveyData = updatedSurveyData
                            )
                        }
                    }

                    if (savedHomeId != null) {
                        activeHomeId = savedHomeId
                        selectedHomeId = savedHomeId
                        dashboardRefreshToken += 1
                        householdScreenData = withContext(Dispatchers.IO) {
                            loadHouseholdScreenData(database, savedHomeId)
                        }
                        Toast.makeText(
                            context,
                            "Survey saved for this household.",
                            Toast.LENGTH_SHORT
                        ).show()
                        screen = if (householdScreenData != null) {
                            Log.d(
                                NAV_DEBUG_TAG,
                                "route opened=${Screen.Results(savedHomeId).route()}, householdId passed=$savedHomeId"
                            )
                            Screen.Results(savedHomeId)
                        } else {
                            Screen.Dashboard
                        }
                    } else {
                        Toast.makeText(
                            context,
                            "Survey could not be saved.",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            },
            onSaveDraft = { state ->
                step6State = state
                screen = Screen.Dashboard
            }
        )

        is Screen.Results -> {
            val currentScreen = screen as Screen.Results
            val savedResults = householdScreenData
            if (savedResults?.householdId == currentScreen.householdId) {
                NavigationDebugEffect(
                    route = currentScreen.route(),
                    composableName = "ResultsScreen",
                    householdId = currentScreen.householdId
                )
                ResultsScreen(
                    report = savedResults.report,
                    houseName = savedResults.houseName,
                    recommendationSummary = savedResults.recommendationSummary,
                    recommendationDetails = savedResults.recommendationDetails,
                    onBackToDashboard = {
                        screen = Screen.Dashboard
                    }
                )
            } else {
                LaunchedEffect(Unit) {
                    screen = Screen.Dashboard
                }
            }
        }

        is Screen.HouseholdSurvey -> {
            val currentScreen = screen as Screen.HouseholdSurvey
            val data = householdScreenData
            if (data?.householdId == currentScreen.householdId) {
                NavigationDebugEffect(
                    route = currentScreen.route(),
                    composableName = "HouseholdSurveyDetailsScreen",
                    householdId = currentScreen.householdId
                )
                HouseholdSurveyDetailsScreen(
                    data = data,
                    onBack = { screen = Screen.Dashboard },
                    onEditSurvey = { homeId ->
                        appScope.launch {
                            val savedSurveyData = withContext(Dispatchers.IO) {
                                loadSavedSurveyData(database, homeId)
                            }
                            if (savedSurveyData != null) {
                                resetSurvey(clearActiveHome = false)
                                activeHomeId = homeId
                                selectedHomeId = homeId
                                loadSurveyIntoSteps(savedSurveyData)
                                screen = Screen.SurveyStep1
                            }
                        }
                    },
                    onViewResults = { homeId ->
                        openHouseholdDestination(
                            buttonName = "View Results",
                            householdId = homeId,
                            targetScreen = Screen.Results(homeId)
                        )
                    }
                )
            } else {
                LaunchedEffect(Unit) {
                    screen = Screen.Dashboard
                }
            }
        }

        is Screen.ElectricalSystems -> {
            val currentScreen = screen as Screen.ElectricalSystems
            val data = householdScreenData
            if (data?.householdId == currentScreen.householdId) {
                NavigationDebugEffect(
                    route = currentScreen.route(),
                    composableName = "ElectricalSystemsScreen",
                    householdId = currentScreen.householdId
                )
                ElectricalSystemsScreen(
                    data = data,
                    onBack = { screen = Screen.Dashboard },
                    onViewResults = { homeId ->
                        openHouseholdDestination(
                            buttonName = "View Results",
                            householdId = homeId,
                            targetScreen = Screen.Results(homeId)
                        )
                    }
                )
            } else {
                LaunchedEffect(Unit) {
                    screen = Screen.Dashboard
                }
            }
        }

        is Screen.HvacAnalysis -> {
            val currentScreen = screen as Screen.HvacAnalysis
            val data = householdScreenData
            if (data?.householdId == currentScreen.householdId) {
                NavigationDebugEffect(
                    route = currentScreen.route(),
                    composableName = "HvacAnalysisScreen",
                    householdId = currentScreen.householdId
                )
                HvacAnalysisScreen(
                    data = data,
                    onBack = { screen = Screen.Dashboard },
                    onViewResults = { homeId ->
                        openHouseholdDestination(
                            buttonName = "View Results",
                            householdId = homeId,
                            targetScreen = Screen.Results(homeId)
                        )
                    }
                )
            } else {
                LaunchedEffect(Unit) {
                    screen = Screen.Dashboard
                }
            }
        }

        is Screen.Co2KpiReports -> {
            val currentScreen = screen as Screen.Co2KpiReports
            val data = householdScreenData
            if (data?.householdId == currentScreen.householdId) {
                NavigationDebugEffect(
                    route = currentScreen.route(),
                    composableName = "Co2KpiReportsScreen",
                    householdId = currentScreen.householdId
                )
                Co2KpiReportsScreen(
                    data = data,
                    onBack = { screen = Screen.Dashboard },
                    onViewResults = { homeId ->
                        openHouseholdDestination(
                            buttonName = "View Results",
                            householdId = homeId,
                            targetScreen = Screen.Results(homeId)
                        )
                    }
                )
            } else {
                LaunchedEffect(Unit) {
                    screen = Screen.Dashboard
                }
            }
        }

        is Screen.Optimization -> {
            val currentScreen = screen as Screen.Optimization
            val data = householdScreenData
            if (data?.householdId == currentScreen.householdId) {
                Log.d(OPTIMIZATION_DEBUG_TAG, "householdId selected=${currentScreen.householdId}, survey found=true")
                Log.d(
                    OPTIMIZATION_DEBUG_TAG,
                    "recommendations loaded=summary=${data.recommendationSummary.isNotBlank()}, details=${data.recommendationDetails.isNotBlank()}"
                )
                Log.d(
                    OPTIMIZATION_DEBUG_TAG,
                    "optimization items displayed=${data.optimizationItems.map { item -> "${item.title}: ${item.actionValue}" }}"
                )
                NavigationDebugEffect(
                    route = currentScreen.route(),
                    composableName = "OptimizationScreen",
                    householdId = currentScreen.householdId
                )
                OptimizationScreen(
                    data = data,
                    onBack = { screen = Screen.Dashboard },
                    onViewResults = { homeId ->
                        openHouseholdDestination(
                            buttonName = "View Results",
                            householdId = homeId,
                            targetScreen = Screen.Results(homeId)
                        )
                    }
                )
            } else {
                Log.d(
                    OPTIMIZATION_DEBUG_TAG,
                    "householdId selected=${currentScreen.householdId}, survey found=false"
                )
                LaunchedEffect(Unit) {
                    screen = Screen.Dashboard
                }
            }
        }
    }
}

private fun loadDashboardData(
    currentUserId: Int,
    database: AppDatabase
): DashboardData {
    val homesWithSurvey = database.homeDao().getHomesWithSurveyForUser(currentUserId)
    val surveys = homesWithSurvey.mapNotNull { relation -> relation.survey }

    val overview = DashboardOverviewUiState(
        surveysSubmitted = surveys.size.toString(),
        avgMonthlyKwh = surveys.takeIf { it.isNotEmpty() }
            ?.map { survey -> survey.avgMonthlyKwh }
            ?.average()
            ?.let(::formatOverviewNumber)
            ?: "--",
        co2Saved = surveys.takeIf { it.isNotEmpty() }
            ?.sumOf { survey -> survey.totalYearlyCo2Kg }
            ?.let(::formatOverviewNumber)
            ?: "--"
    )

    Log.d(OVERVIEW_DEBUG_TAG, "current userId=$currentUserId")
    Log.d(
        OVERVIEW_DEBUG_TAG,
        "homes found for current user=${homesWithSurvey.map { relation -> "homeId=${relation.home.homeId}, homeName=${relation.home.homeName}" }}"
    )
    Log.d(
        OVERVIEW_DEBUG_TAG,
        "surveys found for current user=${surveys.map { survey -> "surveyId=${survey.surveyId}, homeId=${survey.homeId}" }}"
    )
    Log.d(OVERVIEW_DEBUG_TAG, "survey count shown=${overview.surveysSubmitted}")
    Log.d(OVERVIEW_DEBUG_TAG, "avg kWh value shown=${overview.avgMonthlyKwh}")
    Log.d(OVERVIEW_DEBUG_TAG, "CO2 value shown=${overview.co2Saved}")

    return DashboardData(
        overview = overview,
        households = homesWithSurvey.map { relation ->
            val survey = relation.survey
            DashboardHouseholdUiState(
                homeId = relation.home.homeId,
                homeName = relation.home.homeName,
                address = relation.home.address,
                hasSurvey = survey != null,
                updatedAtLabel = survey?.updatedAt?.let { updatedAt ->
                    "Updated ${formatTimestamp(updatedAt)}"
                },
                avgMonthlyKwhLabel = survey?.avgMonthlyKwh?.let(::formatOverviewNumber) ?: "--",
                co2Label = survey?.totalYearlyCo2Kg?.let(::formatOverviewNumber) ?: "--",
                recommendationSummary = survey?.recommendationSummary
                    ?: "No saved survey yet. Start the household survey when ready."
            )
        }
    )
}

private fun loadSavedSurveyData(
    database: AppDatabase,
    homeId: Int
): SurveyData? {
    val survey = database.surveyDao().getSurveyForHome(homeId) ?: return null
    return runCatching {
        SurveyPersistenceCodec.decodeSurveyData(survey.surveyPayload)
    }.getOrNull()
}

private fun loadHouseholdScreenData(
    database: AppDatabase,
    homeId: Int
): HouseholdScreenUiState? {
    val home = database.homeDao().getHomeById(homeId) ?: return null
    val survey = database.surveyDao().getSurveyForHome(homeId) ?: return null
    val optimizationItems = database.optimizationActionDao()
        .getActionsForSurvey(survey.surveyId)
        .map { action -> action.toOptimizationItemUiState() }
    val savedSurveyData = runCatching {
        SurveyPersistenceCodec.decodeSurveyData(survey.surveyPayload)
    }.getOrNull() ?: return null

    val report = runCatching {
        SurveyPersistenceCodec.decodeEnergyReport(survey.reportPayload)
    }.getOrElse {
        EnergyCalculator.calculate(savedSurveyData)
    }

    return HouseholdScreenUiState(
        surveyId = survey.surveyId,
        householdId = home.homeId,
        houseName = home.homeName,
        surveyData = savedSurveyData,
        report = report,
        recommendationSummary = survey.recommendationSummary,
        recommendationDetails = survey.recommendationDetails,
        optimizationItems = optimizationItems
    )
}

private fun OptimizationActionEntity.toOptimizationItemUiState(): OptimizationItemUiState {
    return OptimizationItemUiState(
        title = title,
        category = category,
        explanation = explanation,
        priority = priorityLevel,
        actionValue = actionValue,
        estimatedKwhReduction = estimatedKwhReduction?.let { value ->
            "${formatOverviewNumber(value)} kWh"
        } ?: "--",
        estimatedCo2Reduction = estimatedCo2Reduction?.let { value ->
            "${formatOverviewNumber(value)} kg"
        } ?: "--",
        savingsPotential = savingsPotentialUsd?.let { value ->
            "$${formatOverviewNumber(value)}"
        } ?: "--"
    )
}

private suspend fun saveDraftHome(
    database: AppDatabase,
    currentUserId: Int,
    existingHomeId: Int?,
    state: HouseSurveyUiState
): Int? = withContext(Dispatchers.IO) {
    val homeName = state.houseName.trim()
    if (homeName.isBlank()) return@withContext null

    val address = state.location.trim().ifBlank { null }
    val homeDao = database.homeDao()

    database.withTransaction {
        val existingHome = existingHomeId?.let { homeId ->
            homeDao.getHomeById(homeId)
        } ?: homeDao.getHomeForUserAndName(currentUserId, homeName)

        if (existingHome != null) {
            val updatedHome = existingHome.copy(
                homeName = homeName,
                address = address
            )
            homeDao.updateHome(updatedHome)
            updatedHome.homeId
        } else {
            homeDao.insertHome(
                HomeEntity(
                    userOwnerId = currentUserId,
                    homeName = homeName,
                    address = address
                )
            ).toInt()
        }
    }
}

private suspend fun saveHouseholdSurvey(
    database: AppDatabase,
    currentUserId: Int,
    existingHomeId: Int?,
    surveyData: SurveyData
): Int? = withContext(Dispatchers.IO) {
    val houseInfo = surveyData.houseInfo ?: return@withContext null
    val homeName = houseInfo.houseName.trim()
    if (homeName.isBlank()) return@withContext null

    val homeDao = database.homeDao()
    val surveyDao = database.surveyDao()
    val optimizationActionDao = database.optimizationActionDao()
    val now = System.currentTimeMillis()
    val report = EnergyCalculator.calculate(surveyData)
    val recommendationSummary = SurveyPersistenceCodec.buildRecommendationSummary(report)
    val recommendationDetails = SurveyPersistenceCodec.buildRecommendationDetails(report)
    val optimizationActions = OptimizationCalculator.calculate(
        survey = surveyData,
        report = report,
        recommendationSummary = recommendationSummary,
        recommendationDetails = recommendationDetails
    )
    val surveyPayload = SurveyPersistenceCodec.encodeSurveyData(surveyData)
    val reportPayload = SurveyPersistenceCodec.encodeEnergyReport(report)
    val notes = surveyData.reviewInfo?.finalNotes?.trim()?.ifBlank { null }
    val address = houseInfo.location.trim().ifBlank { null }

    database.withTransaction {
        val resolvedHome = existingHomeId?.let { homeId ->
            homeDao.getHomeById(homeId)
        } ?: homeDao.getHomeForUserAndName(currentUserId, homeName)

        val home = if (resolvedHome != null) {
            val updatedHome = resolvedHome.copy(
                homeName = homeName,
                address = address
            )
            homeDao.updateHome(updatedHome)
            updatedHome
        } else {
            val newHomeId = homeDao.insertHome(
                HomeEntity(
                    userOwnerId = currentUserId,
                    homeName = homeName,
                    address = address
                )
            ).toInt()
            HomeEntity(
                homeId = newHomeId,
                userOwnerId = currentUserId,
                homeName = homeName,
                address = address
            )
        }

        val existingSurvey = surveyDao.getSurveyForHome(home.homeId)
        val surveyId = if (existingSurvey == null) {
            surveyDao.insertSurvey(
                SurveyEntity(
                    homeId = home.homeId,
                    createdAt = now,
                    updatedAt = now,
                    avgMonthlyKwh = report.avgMonthlyKwh,
                    totalYearlyCo2Kg = report.totalYearlyCo2Kg,
                    recommendationSummary = recommendationSummary,
                    recommendationDetails = recommendationDetails,
                    surveyPayload = surveyPayload,
                    reportPayload = reportPayload,
                    notes = notes
                )
            ).toInt()
        } else {
            surveyDao.updateSurvey(
                existingSurvey.copy(
                    updatedAt = now,
                    avgMonthlyKwh = report.avgMonthlyKwh,
                    totalYearlyCo2Kg = report.totalYearlyCo2Kg,
                    recommendationSummary = recommendationSummary,
                    recommendationDetails = recommendationDetails,
                    surveyPayload = surveyPayload,
                    reportPayload = reportPayload,
                    notes = notes
                )
            )
            existingSurvey.surveyId
        }

        optimizationActionDao.deleteActionsForSurvey(surveyId)
        optimizationActionDao.insertActions(
            optimizationActions.map { action ->
                OptimizationActionEntity(
                    surveyOwnerId = surveyId,
                    displayOrder = action.displayOrder,
                    title = action.title,
                    category = action.category,
                    explanation = action.explanation,
                    priorityLevel = action.priorityLevel,
                    actionValue = action.actionValue,
                    estimatedKwhReduction = action.estimatedKwhReduction,
                    estimatedCo2Reduction = action.estimatedCo2Reduction,
                    savingsPotentialUsd = action.savingsPotentialUsd
                )
            }
        )
        home.homeId
    }
}

private fun HomeEntity.toHouseSurveyUiState(): HouseSurveyUiState {
    return HouseSurveyUiState(
        houseName = homeName,
        location = address.orEmpty()
    )
}

private fun SurveyData.toHouseSurveyUiState(): HouseSurveyUiState {
    val house = houseInfo
    return if (house == null) {
        HouseSurveyUiState()
    } else {
        HouseSurveyUiState(
            houseName = house.houseName,
            location = house.location,
            houseType = house.houseType,
            floorNumber = house.floorNumber,
            totalAreaM2 = house.totalAreaM2,
            numberOfRooms = house.numberOfRooms,
            numberOfOccupants = house.numberOfOccupants,
            wallMaterial = house.wallMaterial,
            wallThickness = house.wallThickness,
            glassType = house.glassType,
            roofExposure = house.roofExposure,
            insulationLevel = house.insulationLevel
        )
    }
}

private fun SurveyData.toHvacSurveyUiState(): HvacSurveyUiState {
    val hvac = hvacInfo
    return if (hvac == null) {
        HvacSurveyUiState()
    } else {
        HvacSurveyUiState(
            numberOfAcUnits = hvac.numberOfAcUnits,
            acUnits = hvac.acUnits,
            heatingSystemType = hvac.heatingSystemType,
            numberOfHeatingUnits = hvac.numberOfHeatingUnits,
            heatingDailyUsageHours = hvac.heatingDailyUsageHours,
            numberOfHeatingAcUnits = hvac.numberOfHeatingAcUnits,
            heatingAcUnits = hvac.heatingAcUnits,
            waterHeaterType = hvac.waterHeaterType,
            waterHeaterPowerKw = hvac.waterHeaterPowerKw,
            waterHeaterDailyHours = hvac.waterHeaterDailyHours,
            waterTankSizeLiters = hvac.waterTankSizeLiters
        )
    }
}

private fun SurveyData.toLightingSurveyUiState(): LightingSurveyUiState {
    val lighting = lightingInfo
    return if (lighting == null) {
        LightingSurveyUiState()
    } else {
        LightingSurveyUiState(
            numberOfIndoorLamps = lighting.numberOfIndoorLamps,
            indoorLamps = lighting.indoorLamps,
            hasOutdoorLighting = lighting.hasOutdoorLighting,
            numberOfOutdoorLamps = lighting.numberOfOutdoorLamps,
            outdoorLamps = lighting.outdoorLamps
        )
    }
}

private fun SurveyData.toApplianceSurveyUiState(): ApplianceSurveyUiState {
    val savedApplianceInfo = applianceInfo ?: return ApplianceSurveyUiState()
    val savedApplianceMap = savedApplianceInfo.appliances.associateBy { appliance ->
        appliance.name
    }
    val mergedDefaultAppliances = defaultAppliances().map { appliance ->
        savedApplianceMap[appliance.name] ?: appliance
    }
    val customAppliances = savedApplianceInfo.customAppliances.filter { appliance ->
        mergedDefaultAppliances.none { defaultAppliance -> defaultAppliance.name == appliance.name }
    }
    return ApplianceSurveyUiState(
        appliances = mergedDefaultAppliances,
        customAppliances = customAppliances
    )
}

private fun SurveyData.toConsumptionSurveyUiState(): ConsumptionSurveyUiState {
    val consumption = consumptionInfo
    return if (consumption == null) {
        ConsumptionSurveyUiState()
    } else {
        ConsumptionSurveyUiState(
            edlHoursPerDay = consumption.edlHoursPerDay,
            usesEdl = consumption.usesEdl,
            usesGenerator = consumption.usesGenerator,
            usesSolar = consumption.usesSolar,
            usesUps = consumption.usesUps,
            usesNone = consumption.usesNone,
            generatorSubscriptionType = consumption.generatorSubscriptionType,
            solarCapacity = consumption.solarCapacity,
            solarHasBattery = consumption.solarHasBattery
        )
    }
}

private fun SurveyData.toReviewSurveyUiState(): ReviewSurveyUiState {
    val review = reviewInfo
    return if (review == null) {
        ReviewSurveyUiState()
    } else {
        ReviewSurveyUiState(
            confirmAccuracy = review.confirmAccuracy,
            finalNotes = review.finalNotes
        )
    }
}

private fun formatOverviewNumber(value: Double): String {
    return when {
        value >= 1000.0 -> String.format(Locale.US, "%,.0f", value)
        value >= 100.0 -> String.format(Locale.US, "%.0f", value)
        value >= 10.0 -> String.format(Locale.US, "%.1f", value)
        else -> String.format(Locale.US, "%.2f", value)
    }
}

private fun formatTimestamp(timestamp: Long): String {
    return DateFormat.getDateTimeInstance(
        DateFormat.MEDIUM,
        DateFormat.SHORT
    ).format(Date(timestamp))
}

@Composable
private fun NavigationDebugEffect(
    route: String,
    composableName: String,
    householdId: Int
) {
    LaunchedEffect(route, householdId, composableName) {
        Log.d(
            NAV_DEBUG_TAG,
            "destination screen/composable loaded=$composableName, householdId passed=$householdId, route opened=$route"
        )
    }
}

private fun Screen.route(): String {
    return when (this) {
        Screen.Login -> "login"
        Screen.CreateAccount -> "create-account"
        Screen.Dashboard -> "dashboard"
        Screen.SurveyStep1 -> "survey/step1"
        Screen.SurveyStep2 -> "survey/step2"
        Screen.SurveyStep3 -> "survey/step3"
        Screen.SurveyStep4 -> "survey/step4"
        Screen.SurveyStep5 -> "survey/step5"
        Screen.SurveyStep6 -> "survey/step6"
        is Screen.Results -> "results/${householdId}"
        is Screen.HouseholdSurvey -> "household-survey/${householdId}"
        is Screen.ElectricalSystems -> "electrical-systems/${householdId}"
        is Screen.HvacAnalysis -> "hvac-analysis/${householdId}"
        is Screen.Co2KpiReports -> "co2-kpi-reports/${householdId}"
        is Screen.Optimization -> "optimization/${householdId}"
    }
}
