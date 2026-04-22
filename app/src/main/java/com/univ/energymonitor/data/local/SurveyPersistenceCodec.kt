package com.univ.energymonitor.data.local

import com.univ.energymonitor.domain.model.AcUnitInfo
import com.univ.energymonitor.domain.model.ApplianceInfo
import com.univ.energymonitor.domain.model.ApplianceItem
import com.univ.energymonitor.domain.model.CategoryResult
import com.univ.energymonitor.domain.model.ConsumptionInfo
import com.univ.energymonitor.domain.model.EnergyReport
import com.univ.energymonitor.domain.model.HouseInfo
import com.univ.energymonitor.domain.model.HvacInfo
import com.univ.energymonitor.domain.model.LampInfo
import com.univ.energymonitor.domain.model.LightingInfo
import com.univ.energymonitor.domain.model.ReviewInfo
import com.univ.energymonitor.domain.model.SurveyData
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

object SurveyPersistenceCodec {

    fun encodeSurveyData(surveyData: SurveyData): String {
        return JSONObject().apply {
            put("houseInfo", surveyData.houseInfo?.toJson())
            put("hvacInfo", surveyData.hvacInfo?.toJson())
            put("lightingInfo", surveyData.lightingInfo?.toJson())
            put("applianceInfo", surveyData.applianceInfo?.toJson())
            put("consumptionInfo", surveyData.consumptionInfo?.toJson())
            put("reviewInfo", surveyData.reviewInfo?.toJson())
        }.toString()
    }

    fun decodeSurveyData(payload: String): SurveyData {
        val root = JSONObject(payload)
        return SurveyData(
            houseInfo = root.optJSONObject("houseInfo")?.toHouseInfo(),
            hvacInfo = root.optJSONObject("hvacInfo")?.toHvacInfo(),
            lightingInfo = root.optJSONObject("lightingInfo")?.toLightingInfo(),
            applianceInfo = root.optJSONObject("applianceInfo")?.toApplianceInfo(),
            consumptionInfo = root.optJSONObject("consumptionInfo")?.toConsumptionInfo(),
            reviewInfo = root.optJSONObject("reviewInfo")?.toReviewInfo()
        )
    }

    fun encodeEnergyReport(report: EnergyReport): String {
        return JSONObject().apply {
            put("hvacCooling", report.hvacCooling.toJson())
            put("hvacHeating", report.hvacHeating.toJson())
            put("waterHeating", report.waterHeating.toJson())
            put("lighting", report.lighting.toJson())
            put("appliances", report.appliances.toJson())
            put("totalDailyKwh", report.totalDailyKwh)
            put("totalYearlyKwh", report.totalYearlyKwh)
            put("totalYearlyCostUsd", report.totalYearlyCostUsd)
            put("totalYearlyCo2Kg", report.totalYearlyCo2Kg)
            put("avgMonthlyKwh", report.avgMonthlyKwh)
            put("avgMonthlyCostUsd", report.avgMonthlyCostUsd)
            put("avgMonthlyCo2Kg", report.avgMonthlyCo2Kg)
            put("hvacCoolingPercent", report.hvacCoolingPercent)
            put("hvacHeatingPercent", report.hvacHeatingPercent)
            put("waterHeatingPercent", report.waterHeatingPercent)
            put("lightingPercent", report.lightingPercent)
            put("appliancesPercent", report.appliancesPercent)
        }.toString()
    }

    fun decodeEnergyReport(payload: String): EnergyReport {
        val root = JSONObject(payload)
        return EnergyReport(
            hvacCooling = root.getJSONObject("hvacCooling").toCategoryResult(),
            hvacHeating = root.getJSONObject("hvacHeating").toCategoryResult(),
            waterHeating = root.getJSONObject("waterHeating").toCategoryResult(),
            lighting = root.getJSONObject("lighting").toCategoryResult(),
            appliances = root.getJSONObject("appliances").toCategoryResult(),
            totalDailyKwh = root.optDouble("totalDailyKwh"),
            totalYearlyKwh = root.optDouble("totalYearlyKwh"),
            totalYearlyCostUsd = root.optDouble("totalYearlyCostUsd"),
            totalYearlyCo2Kg = root.optDouble("totalYearlyCo2Kg"),
            avgMonthlyKwh = root.optDouble("avgMonthlyKwh"),
            avgMonthlyCostUsd = root.optDouble("avgMonthlyCostUsd"),
            avgMonthlyCo2Kg = root.optDouble("avgMonthlyCo2Kg"),
            hvacCoolingPercent = root.optDouble("hvacCoolingPercent"),
            hvacHeatingPercent = root.optDouble("hvacHeatingPercent"),
            waterHeatingPercent = root.optDouble("waterHeatingPercent"),
            lightingPercent = root.optDouble("lightingPercent"),
            appliancesPercent = root.optDouble("appliancesPercent")
        )
    }

    fun buildRecommendationSummary(report: EnergyReport): String {
        val topCategory = report.categories().maxByOrNull { it.yearlyKwh }
            ?: return "Survey saved. Add more household data to generate targeted recommendations."
        return "${topCategory.name} is the main energy priority at ${formatNumber(topCategory.yearlyKwh)} kWh/year."
    }

    fun buildRecommendationDetails(report: EnergyReport): String {
        val sortedCategories = report.categories().sortedByDescending { it.yearlyKwh }
        val topCategory = sortedCategories.firstOrNull()
        val secondCategory = sortedCategories.drop(1).firstOrNull()
        val action = when (topCategory?.name) {
            "HVAC cooling" -> "Reduce AC runtime, improve setpoints, and prioritize efficient AC units."
            "HVAC heating" -> "Focus on heating schedules, equipment efficiency, and insulation improvements."
            "Water heating" -> "Reduce water heater runtime and check whether solar or insulation upgrades are possible."
            "Lighting" -> "Target lamp wattage, hours of use, and LED replacements first."
            "Appliances" -> "Prioritize high-wattage appliances and reduce unnecessary daily operating hours."
            else -> "Review the highest-usage end use first and then optimize the second-largest load."
        }
        return buildString {
            append("Largest load: ")
            append(topCategory?.name ?: "N/A")
            append(" at ")
            append(formatNumber(topCategory?.yearlyKwh ?: 0.0))
            append(" kWh/year.\n")
            append("Next priority: ")
            append(secondCategory?.name ?: "N/A")
            append(" at ")
            append(formatNumber(secondCategory?.yearlyKwh ?: 0.0))
            append(" kWh/year.\n")
            append("Household average: ")
            append(formatNumber(report.avgMonthlyKwh))
            append(" kWh/month and ")
            append(formatNumber(report.totalYearlyCo2Kg))
            append(" kg CO2/year.\n")
            append(action)
        }
    }

    private fun EnergyReport.categories(): List<CategoryResult> = listOf(
        hvacCooling,
        hvacHeating,
        waterHeating,
        lighting,
        appliances
    )

    private fun CategoryResult.toJson(): JSONObject {
        return JSONObject().apply {
            put("name", name)
            put("dailyKwh", dailyKwh)
            put("yearlyKwh", yearlyKwh)
            put("yearlyCostUsd", yearlyCostUsd)
            put("yearlyCo2Kg", yearlyCo2Kg)
        }
    }

    private fun JSONObject.toCategoryResult(): CategoryResult {
        return CategoryResult(
            name = optString("name"),
            dailyKwh = optDouble("dailyKwh"),
            yearlyKwh = optDouble("yearlyKwh"),
            yearlyCostUsd = optDouble("yearlyCostUsd"),
            yearlyCo2Kg = optDouble("yearlyCo2Kg")
        )
    }

    private fun HouseInfo.toJson(): JSONObject {
        return JSONObject().apply {
            put("houseName", houseName)
            put("location", location)
            put("houseType", houseType)
            put("floorNumber", floorNumber)
            put("totalAreaM2", totalAreaM2)
            put("numberOfRooms", numberOfRooms)
            put("numberOfOccupants", numberOfOccupants)
            put("wallMaterial", wallMaterial)
            put("wallThickness", wallThickness)
            put("glassType", glassType)
            put("roofExposure", roofExposure)
            put("insulationLevel", insulationLevel)
        }
    }

    private fun JSONObject.toHouseInfo(): HouseInfo {
        return HouseInfo(
            houseName = optString("houseName"),
            location = optString("location"),
            houseType = optString("houseType"),
            floorNumber = optString("floorNumber"),
            totalAreaM2 = optString("totalAreaM2"),
            numberOfRooms = optString("numberOfRooms"),
            numberOfOccupants = optString("numberOfOccupants"),
            wallMaterial = optString("wallMaterial"),
            wallThickness = optString("wallThickness"),
            glassType = optString("glassType"),
            roofExposure = optString("roofExposure"),
            insulationLevel = optString("insulationLevel")
        )
    }

    private fun HvacInfo.toJson(): JSONObject {
        return JSONObject().apply {
            put("numberOfAcUnits", numberOfAcUnits)
            put("acUnits", JSONArray().apply { acUnits.forEach { put(it.toJson()) } })
            put("heatingSystemType", heatingSystemType)
            put("numberOfHeatingUnits", numberOfHeatingUnits)
            put("heatingDailyUsageHours", heatingDailyUsageHours)
            put("numberOfHeatingAcUnits", numberOfHeatingAcUnits)
            put("heatingAcUnits", JSONArray().apply { heatingAcUnits.forEach { put(it.toJson()) } })
            put("waterHeaterType", waterHeaterType)
            put("waterHeaterPowerKw", waterHeaterPowerKw)
            put("waterHeaterDailyHours", waterHeaterDailyHours)
            put("waterTankSizeLiters", waterTankSizeLiters)
        }
    }

    private fun JSONObject.toHvacInfo(): HvacInfo {
        return HvacInfo(
            numberOfAcUnits = optString("numberOfAcUnits"),
            acUnits = optJSONArray("acUnits").toAcUnitList(),
            heatingSystemType = optString("heatingSystemType"),
            numberOfHeatingUnits = optString("numberOfHeatingUnits"),
            heatingDailyUsageHours = optString("heatingDailyUsageHours"),
            numberOfHeatingAcUnits = optString("numberOfHeatingAcUnits"),
            heatingAcUnits = optJSONArray("heatingAcUnits").toAcUnitList(),
            waterHeaterType = optString("waterHeaterType"),
            waterHeaterPowerKw = optString("waterHeaterPowerKw"),
            waterHeaterDailyHours = optString("waterHeaterDailyHours"),
            waterTankSizeLiters = optString("waterTankSizeLiters")
        )
    }

    private fun AcUnitInfo.toJson(): JSONObject {
        return JSONObject().apply {
            put("roomName", roomName)
            put("roomSizeM2", roomSizeM2)
            put("knowsCop", knowsCop)
            put("cop", cop)
            put("acYear", acYear)
            put("capacityValue", capacityValue)
            put("capacityUnit", capacityUnit)
            put("dailyUsageHours", dailyUsageHours)
            put("daysPerYear", daysPerYear)
        }
    }

    private fun JSONArray?.toAcUnitList(): List<AcUnitInfo> {
        if (this == null) return emptyList()
        return List(length()) { index ->
            getJSONObject(index).run {
                AcUnitInfo(
                    roomName = optString("roomName"),
                    roomSizeM2 = optString("roomSizeM2"),
                    knowsCop = optBoolean("knowsCop"),
                    cop = optString("cop"),
                    acYear = optString("acYear"),
                    capacityValue = optString("capacityValue"),
                    capacityUnit = optString("capacityUnit", "kW"),
                    dailyUsageHours = optString("dailyUsageHours"),
                    daysPerYear = optString("daysPerYear")
                )
            }
        }
    }

    private fun LightingInfo.toJson(): JSONObject {
        return JSONObject().apply {
            put("numberOfIndoorLamps", numberOfIndoorLamps)
            put("indoorLamps", JSONArray().apply { indoorLamps.forEach { put(it.toJson()) } })
            put("hasOutdoorLighting", hasOutdoorLighting)
            put("numberOfOutdoorLamps", numberOfOutdoorLamps)
            put("outdoorLamps", JSONArray().apply { outdoorLamps.forEach { put(it.toJson()) } })
        }
    }

    private fun JSONObject.toLightingInfo(): LightingInfo {
        return LightingInfo(
            numberOfIndoorLamps = optString("numberOfIndoorLamps"),
            indoorLamps = optJSONArray("indoorLamps").toLampList(),
            hasOutdoorLighting = optBoolean("hasOutdoorLighting"),
            numberOfOutdoorLamps = optString("numberOfOutdoorLamps"),
            outdoorLamps = optJSONArray("outdoorLamps").toLampList()
        )
    }

    private fun LampInfo.toJson(): JSONObject {
        return JSONObject().apply {
            put("roomName", roomName)
            put("bulbType", bulbType)
            put("powerWatts", powerWatts)
            put("dailyUsageHours", dailyUsageHours)
            put("isDimmable", isDimmable)
        }
    }

    private fun JSONArray?.toLampList(): List<LampInfo> {
        if (this == null) return emptyList()
        return List(length()) { index ->
            getJSONObject(index).run {
                LampInfo(
                    roomName = optString("roomName"),
                    bulbType = optString("bulbType"),
                    powerWatts = optString("powerWatts"),
                    dailyUsageHours = optString("dailyUsageHours"),
                    isDimmable = optBoolean("isDimmable")
                )
            }
        }
    }

    private fun ApplianceInfo.toJson(): JSONObject {
        return JSONObject().apply {
            put("appliances", JSONArray().apply { appliances.forEach { put(it.toJson()) } })
            put("customAppliances", JSONArray().apply { customAppliances.forEach { put(it.toJson()) } })
        }
    }

    private fun JSONObject.toApplianceInfo(): ApplianceInfo {
        return ApplianceInfo(
            appliances = optJSONArray("appliances").toApplianceList(),
            customAppliances = optJSONArray("customAppliances").toApplianceList()
        )
    }

    private fun ApplianceItem.toJson(): JSONObject {
        return JSONObject().apply {
            put("name", name)
            put("exists", exists)
            put("powerWatts", powerWatts)
            put("dailyUsageHours", dailyUsageHours)
        }
    }

    private fun JSONArray?.toApplianceList(): List<ApplianceItem> {
        if (this == null) return emptyList()
        return List(length()) { index ->
            getJSONObject(index).run {
                ApplianceItem(
                    name = optString("name"),
                    exists = optBoolean("exists"),
                    powerWatts = optString("powerWatts"),
                    dailyUsageHours = optString("dailyUsageHours")
                )
            }
        }
    }

    private fun ConsumptionInfo.toJson(): JSONObject {
        return JSONObject().apply {
            put("edlHoursPerDay", edlHoursPerDay)
            put("usesEdl", usesEdl)
            put("usesGenerator", usesGenerator)
            put("usesSolar", usesSolar)
            put("usesUps", usesUps)
            put("usesNone", usesNone)
            put("generatorSubscriptionType", generatorSubscriptionType)
            put("solarCapacity", solarCapacity)
            put("solarHasBattery", solarHasBattery)
        }
    }

    private fun JSONObject.toConsumptionInfo(): ConsumptionInfo {
        return ConsumptionInfo(
            edlHoursPerDay = optString("edlHoursPerDay"),
            usesEdl = optBoolean("usesEdl"),
            usesGenerator = optBoolean("usesGenerator"),
            usesSolar = optBoolean("usesSolar"),
            usesUps = optBoolean("usesUps"),
            usesNone = optBoolean("usesNone"),
            generatorSubscriptionType = optString("generatorSubscriptionType"),
            solarCapacity = optString("solarCapacity"),
            solarHasBattery = optString("solarHasBattery")
        )
    }

    private fun ReviewInfo.toJson(): JSONObject {
        return JSONObject().apply {
            put("confirmAccuracy", confirmAccuracy)
            put("finalNotes", finalNotes)
        }
    }

    private fun JSONObject.toReviewInfo(): ReviewInfo {
        return ReviewInfo(
            confirmAccuracy = optBoolean("confirmAccuracy"),
            finalNotes = optString("finalNotes")
        )
    }

    private fun formatNumber(value: Double): String {
        return when {
            value >= 1000.0 -> String.format(Locale.US, "%,.0f", value)
            value >= 100.0 -> String.format(Locale.US, "%.0f", value)
            value >= 10.0 -> String.format(Locale.US, "%.1f", value)
            else -> String.format(Locale.US, "%.2f", value)
        }
    }
}
