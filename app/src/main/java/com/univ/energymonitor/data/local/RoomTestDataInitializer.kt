package com.univ.energymonitor.data.local

import android.content.Context
import android.util.Log
import androidx.room.withTransaction
import com.univ.energymonitor.domain.engine.EnergyCalculator
import com.univ.energymonitor.domain.engine.OptimizationCalculator
import com.univ.energymonitor.domain.model.AcUnitInfo
import com.univ.energymonitor.domain.model.ApplianceInfo
import com.univ.energymonitor.domain.model.ApplianceItem
import com.univ.energymonitor.domain.model.ConsumptionInfo
import com.univ.energymonitor.domain.model.HouseInfo
import com.univ.energymonitor.domain.model.HvacInfo
import com.univ.energymonitor.domain.model.LampInfo
import com.univ.energymonitor.domain.model.LightingInfo
import com.univ.energymonitor.domain.model.ReviewInfo
import com.univ.energymonitor.domain.model.SurveyData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object RoomTestDataInitializer {
    const val LOG_TAG = "ROOM_TEST"

    suspend fun seedAndLog(context: Context) = withContext(Dispatchers.IO) {
        val database = DatabaseProvider.getDatabase(context)
        val userDao = database.userDao()
        val homeDao = database.homeDao()
        val surveyDao = database.surveyDao()
        val optimizationActionDao = database.optimizationActionDao()

        if (userDao.getAllUsers().isNotEmpty()) {
            Log.d(LOG_TAG, "Skipping test seed because database already contains user data")
            logCurrentDatabaseState(database)
            return@withContext
        }

        val insertedUserIds = mutableListOf<Int>()
        val insertedHomeIds = mutableListOf<Int>()
        val insertedSurveyIds = mutableListOf<Int>()
        val insertedActionSummaries = mutableListOf<String>()
        val timestampBase = System.currentTimeMillis()

        database.withTransaction {
            val userOneId = userDao.insertUser(
                UserEntity(
                    fullName = "User One",
                    email = "user1@test.com",
                    username = "userone",
                    password = "userone123"
                )
            ).toInt()
            insertedUserIds += userOneId

            val userTwoId = userDao.insertUser(
                UserEntity(
                    fullName = "User Two",
                    email = "user2@test.com",
                    username = "usertwo",
                    password = "usertwo123"
                )
            ).toInt()
            insertedUserIds += userTwoId

            Log.d(LOG_TAG, "Inserted user IDs: $insertedUserIds")
            Log.d(LOG_TAG, "Temporary login users: userone / userone123, usertwo / usertwo123")

            val homesToInsert = listOf(
                HomeEntity(userOwnerId = userOneId, homeName = "Home A", address = "Achrafieh"),
                HomeEntity(userOwnerId = userOneId, homeName = "Home B", address = "Hamra"),
                HomeEntity(userOwnerId = userTwoId, homeName = "Home C", address = "Jounieh"),
                HomeEntity(userOwnerId = userTwoId, homeName = "Home D", address = "Saida")
            )

            homesToInsert.forEach { home ->
                insertedHomeIds += homeDao.insertHome(home).toInt()
            }
            Log.d(LOG_TAG, "Inserted home IDs: $insertedHomeIds")

            insertedHomeIds.forEachIndexed { index, homeId ->
                val home = homeDao.getHomeById(homeId) ?: return@forEachIndexed
                val surveyData = sampleSurveyData(home.homeName, home.address.orEmpty(), index)
                val report = EnergyCalculator.calculate(surveyData)
                val recommendationSummary = SurveyPersistenceCodec.buildRecommendationSummary(report)
                val recommendationDetails = SurveyPersistenceCodec.buildRecommendationDetails(report)
                val surveyId = surveyDao.insertSurvey(
                    SurveyEntity(
                        homeId = home.homeId,
                        createdAt = timestampBase + index,
                        updatedAt = timestampBase + index,
                        avgMonthlyKwh = report.avgMonthlyKwh,
                        totalYearlyCo2Kg = report.totalYearlyCo2Kg,
                        recommendationSummary = recommendationSummary,
                        recommendationDetails = recommendationDetails,
                        surveyPayload = SurveyPersistenceCodec.encodeSurveyData(surveyData),
                        reportPayload = SurveyPersistenceCodec.encodeEnergyReport(report),
                        notes = surveyData.reviewInfo?.finalNotes
                    )
                ).toInt()
                insertedSurveyIds += surveyId
                val optimizationActions = OptimizationCalculator.calculate(
                    survey = surveyData,
                    report = report,
                    recommendationSummary = recommendationSummary,
                    recommendationDetails = recommendationDetails
                ).map { action ->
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
                optimizationActionDao.insertActions(optimizationActions)
                insertedActionSummaries += "surveyId=$surveyId,count=${optimizationActions.size}"
            }

            Log.d(LOG_TAG, "Inserted survey IDs: $insertedSurveyIds")
            Log.d(LOG_TAG, "Inserted optimization action summaries: $insertedActionSummaries")
        }

        logCurrentDatabaseState(database)
    }

    private fun logCurrentDatabaseState(database: AppDatabase) {
        val userDao = database.userDao()
        val homeDao = database.homeDao()
        val surveyDao = database.surveyDao()
        val optimizationActionDao = database.optimizationActionDao()
        val users = userDao.getAllUsers()

        Log.d(LOG_TAG, "All users (${users.size}): $users")

        var totalHomes = 0
        var totalSurveys = 0

        users.forEach { user ->
            val homes = homeDao.getHomesForUser(user.userId)
            totalHomes += homes.size
            Log.d(LOG_TAG, "Homes for userId=${user.userId} (${homes.size}): $homes")
            Log.d(LOG_TAG, "UserWithHomes for userId=${user.userId}: ${homeDao.getUserWithHomes(user.userId)}")

            homes.forEach { home ->
                val survey = surveyDao.getSurveyForHome(home.homeId)
                totalSurveys += if (survey == null) 0 else 1
                Log.d(LOG_TAG, "Survey for homeId=${home.homeId}: $survey")
                if (survey != null) {
                    Log.d(
                        LOG_TAG,
                        "Optimization actions for surveyId=${survey.surveyId}: ${optimizationActionDao.getActionsForSurvey(survey.surveyId)}"
                    )
                }
                Log.d(
                    LOG_TAG,
                    "HomeWithSurvey for homeId=${home.homeId}: ${surveyDao.getHomeWithSurvey(home.homeId)}"
                )
            }
        }

        Log.d(LOG_TAG, "Summary: users=${users.size}, homes=$totalHomes, surveys=$totalSurveys")
    }

    private fun sampleSurveyData(
        homeName: String,
        address: String,
        index: Int
    ): SurveyData {
        val area = 140 + (index * 10)
        val indoorLampHours = 4 + index
        val acHours = 5 + index
        return SurveyData(
            houseInfo = HouseInfo(
                houseName = homeName,
                location = address,
                houseType = "Apartment",
                floorNumber = "${index + 1}",
                totalAreaM2 = area.toString(),
                numberOfRooms = "5",
                numberOfOccupants = "4",
                wallMaterial = "Concrete",
                wallThickness = "25",
                glassType = "Double glazing",
                roofExposure = "Medium",
                insulationLevel = "Average"
            ),
            hvacInfo = HvacInfo(
                numberOfAcUnits = "1",
                acUnits = listOf(
                    AcUnitInfo(
                        roomName = "Living Room",
                        roomSizeM2 = "25",
                        knowsCop = true,
                        cop = "3.2",
                        capacityValue = "2.5",
                        capacityUnit = "kW",
                        dailyUsageHours = acHours.toString(),
                        daysPerYear = "150"
                    )
                ),
                heatingSystemType = "Electric heater",
                numberOfHeatingUnits = "1",
                heatingDailyUsageHours = "3",
                waterHeaterType = "Electric",
                waterHeaterPowerKw = "2",
                waterHeaterDailyHours = "2",
                waterTankSizeLiters = "120"
            ),
            lightingInfo = LightingInfo(
                numberOfIndoorLamps = "4",
                indoorLamps = listOf(
                    LampInfo("Living Room", "LED", "12", indoorLampHours.toString(), false),
                    LampInfo("Kitchen", "LED", "10", "3", false),
                    LampInfo("Bedroom 1", "LED", "9", "4", false),
                    LampInfo("Bedroom 2", "LED", "9", "3", false)
                ),
                hasOutdoorLighting = true,
                numberOfOutdoorLamps = "1",
                outdoorLamps = listOf(
                    LampInfo("Outdoor", "LED", "15", "6", false)
                )
            ),
            applianceInfo = ApplianceInfo(
                appliances = listOf(
                    ApplianceItem("Fridge", exists = true, powerWatts = "180", dailyUsageHours = "24"),
                    ApplianceItem("Television", exists = true, powerWatts = "120", dailyUsageHours = "5"),
                    ApplianceItem("Router / Wifi", exists = true, powerWatts = "15", dailyUsageHours = "24"),
                    ApplianceItem("Washing Machine", exists = true, powerWatts = "500", dailyUsageHours = "1")
                ),
                customAppliances = listOf(
                    ApplianceItem("Water Filter", exists = true, powerWatts = "60", dailyUsageHours = "4")
                )
            ),
            consumptionInfo = ConsumptionInfo(
                edlHoursPerDay = "12",
                usesEdl = true,
                usesGenerator = true,
                usesSolar = index % 2 == 0,
                usesUps = false,
                usesNone = false,
                generatorSubscriptionType = "Metered",
                solarCapacity = if (index % 2 == 0) "5" else "",
                solarHasBattery = if (index % 2 == 0) "Yes" else ""
            ),
            reviewInfo = ReviewInfo(
                confirmAccuracy = true,
                finalNotes = "Initial seeded survey for $homeName"
            )
        )
    }
}
