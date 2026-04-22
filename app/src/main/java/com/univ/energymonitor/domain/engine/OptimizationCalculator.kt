package com.univ.energymonitor.domain.engine

import com.univ.energymonitor.domain.model.ApplianceItem
import com.univ.energymonitor.domain.model.ConsumptionInfo
import com.univ.energymonitor.domain.model.EnergyReport
import com.univ.energymonitor.domain.model.HouseInfo
import com.univ.energymonitor.domain.model.LampInfo
import com.univ.energymonitor.domain.model.OptimizationActionResult
import com.univ.energymonitor.domain.model.SurveyData
import java.util.Locale

object OptimizationCalculator {

    fun calculate(
        survey: SurveyData,
        report: EnergyReport,
        recommendationSummary: String,
        recommendationDetails: String
    ): List<OptimizationActionResult> {
        val candidates = listOfNotNull(
            buildTopLoadAction(
                survey = survey,
                report = report,
                recommendationSummary = recommendationSummary,
                recommendationDetails = recommendationDetails
            ),
            buildBuildingAction(survey, report),
            buildElectricalAction(survey, report),
            buildBehaviorAction(survey, report)
        )

        return candidates
            .distinctBy { action -> action.title }
            .sortedWith(
                compareByDescending<OptimizationDraft> { action -> action.estimatedKwhReduction ?: 0.0 }
                    .thenBy { action -> priorityRank(action.priorityLevel) }
                    .thenBy { action -> action.title }
            )
            .take(4)
            .mapIndexed { index, action ->
                OptimizationActionResult(
                    displayOrder = index,
                    title = action.title,
                    category = action.category,
                    explanation = action.explanation,
                    priorityLevel = action.priorityLevel,
                    actionValue = action.actionValue,
                    estimatedKwhReduction = action.estimatedKwhReduction?.round2(),
                    estimatedCo2Reduction = action.estimatedCo2Reduction?.round2(),
                    savingsPotentialUsd = action.savingsPotentialUsd?.round2()
                )
            }
    }

    private fun buildTopLoadAction(
        survey: SurveyData,
        report: EnergyReport,
        recommendationSummary: String,
        recommendationDetails: String
    ): OptimizationDraft? {
        val topLoad = rankedLoads(report).firstOrNull() ?: return null
        val house = survey.houseInfo
        val hvac = survey.hvacInfo
        val consumption = survey.consumptionInfo
        val lighting = survey.lightingInfo
        val activeAppliances = survey.activeAppliances()

        val reductionFactor = when (topLoad.name) {
            "HVAC cooling" -> {
                val factor = 0.10 +
                    house.envelopePenalty() +
                    if (consumption?.usesGenerator == true) 0.03 else 0.0
                factor.coerceIn(0.10, 0.30)
            }

            "HVAC heating" -> {
                val factor = 0.12 + (house.envelopePenalty() * 0.8)
                factor.coerceIn(0.10, 0.28)
            }

            "Water heating" -> {
                val waterHeaterType = hvac?.waterHeaterType.orEmpty().lowercase(Locale.US)
                val dailyHours = hvac?.waterHeaterDailyHours.toSafeDouble()
                val factor = when {
                    waterHeaterType.contains("solar") -> 0.08
                    waterHeaterType.contains("electric") -> 0.18
                    waterHeaterType.contains("gas") -> 0.02
                    waterHeaterType.isBlank() -> 0.0
                    else -> 0.12
                } + if (dailyHours >= 2.5) 0.03 else 0.0
                factor.coerceIn(0.0, 0.22)
            }

            "Lighting" -> {
                val nonLedRatio = lighting.nonLedRatio()
                val factor = 0.08 +
                    (nonLedRatio * 0.45) +
                    if (lighting.hasLongOutdoorLightingRuntime()) 0.04 else 0.0
                factor.coerceIn(0.08, 0.30)
            }

            "Appliances" -> {
                val heavyApplianceShare = activeAppliances.topThreeApplianceYearlyKwh() /
                    topLoad.yearlyKwh.coerceAtLeast(1.0)
                val factor = 0.08 +
                    if (heavyApplianceShare >= 0.55) 0.06 else 0.02 +
                    if (activeAppliances.size >= 6) 0.03 else 0.0
                factor.coerceIn(0.08, 0.25)
            }

            else -> 0.10
        }

        val estimatedKwhReduction = topLoad.yearlyKwh * reductionFactor
        if (estimatedKwhReduction <= 0.0) return null

        val title = when (topLoad.name) {
            "HVAC cooling" -> "Reduce AC cooling demand first"
            "HVAC heating" -> "Tighten heating schedules and equipment use"
            "Water heating" -> "Cut water heating demand"
            "Lighting" -> "Upgrade lighting and runtime habits"
            "Appliances" -> "Target the biggest appliance loads"
            else -> "Focus on the largest saved energy load"
        }

        val explanation = buildString {
            append(recommendationSummary)
            if (recommendationDetails.isNotBlank()) {
                append(" ")
                append(recommendationDetails.replace('\n', ' '))
            }
            append(" This action is based on the saved ")
            append(topLoad.name.lowercase(Locale.US))
            append(" load of ")
            append(formatNumber(topLoad.yearlyKwh))
            append(" kWh/year")
            if (house != null && topLoad.category == "HVAC") {
                append(", ")
                append(house.insulationLevel.lowercase(Locale.US))
                append(" insulation")
            }
            append(".")
        }

        return OptimizationDraft(
            title = title,
            category = topLoad.category,
            explanation = explanation,
            priorityLevel = priorityFrom(topLoad.percent, estimatedKwhReduction),
            actionValue = "${formatNumber(topLoad.yearlyKwh)} kWh/year (${formatNumber(topLoad.percent)}%)",
            estimatedKwhReduction = estimatedKwhReduction,
            estimatedCo2Reduction = estimatedKwhReduction * LebanonDefaults.CO2_KG_PER_KWH,
            savingsPotentialUsd = estimatedKwhReduction * LebanonDefaults.EDL_PRICE_PER_KWH_USD
        )
    }

    private fun buildBuildingAction(
        survey: SurveyData,
        report: EnergyReport
    ): OptimizationDraft? {
        val house = survey.houseInfo ?: return null
        val hvacLoad = report.hvacCooling.yearlyKwh + report.hvacHeating.yearlyKwh
        val envelopePenalty = house.envelopePenalty()
        if (hvacLoad <= 0.0 || envelopePenalty <= 0.0) return null

        val estimatedKwhReduction = hvacLoad * envelopePenalty.coerceIn(0.05, 0.25)
        return OptimizationDraft(
            title = "Improve the building envelope",
            category = "Building",
            explanation = buildString {
                append("Saved household inputs show ")
                append(house.insulationLevel.lowercase(Locale.US))
                append(" insulation, ")
                append(house.glassType.lowercase(Locale.US))
                append(", and roof exposure marked as ")
                append(house.roofExposure.lowercase(Locale.US))
                append(". Improving the envelope should directly lower the saved HVAC demand of ")
                append(formatNumber(hvacLoad))
                append(" kWh/year.")
            },
            priorityLevel = priorityFrom(report.hvacCoolingPercent + report.hvacHeatingPercent, estimatedKwhReduction),
            actionValue = "${house.insulationLevel} / ${house.glassType} / ${house.roofExposure}",
            estimatedKwhReduction = estimatedKwhReduction,
            estimatedCo2Reduction = estimatedKwhReduction * LebanonDefaults.CO2_KG_PER_KWH,
            savingsPotentialUsd = estimatedKwhReduction * LebanonDefaults.EDL_PRICE_PER_KWH_USD
        )
    }

    private fun buildElectricalAction(
        survey: SurveyData,
        report: EnergyReport
    ): OptimizationDraft? {
        val lighting = survey.lightingInfo
        val activeAppliances = survey.activeAppliances()
        if (lighting == null && activeAppliances.isEmpty()) return null

        val nonLedYearlyKwh = lighting.nonLedYearlyKwh()
        val heavyApplianceYearlyKwh = activeAppliances.topThreeApplianceYearlyKwh()
        val combinedLoad = report.lighting.yearlyKwh + report.appliances.yearlyKwh
        if (combinedLoad <= 0.0) return null

        val estimatedKwhReduction = (
            (nonLedYearlyKwh * 0.65) +
                (heavyApplianceYearlyKwh * 0.12)
            ).coerceAtMost(combinedLoad * 0.28)

        if (estimatedKwhReduction <= 0.0) return null

        val nonLedCount = lighting?.allLamps()?.count { lamp ->
            !lamp.bulbType.contains("led", ignoreCase = true)
        } ?: 0

        return OptimizationDraft(
            title = "Tighten electrical end-use efficiency",
            category = "Electrical",
            explanation = buildString {
                append("The saved survey includes ")
                append(activeAppliances.size)
                append(" active appliances")
                if (lighting != null) {
                    append(" and ")
                    append(lighting.allLamps().size)
                    append(" lighting points")
                }
                if (nonLedCount > 0) {
                    append(", including ")
                    append(nonLedCount)
                    append(" non-LED lamps")
                }
                append(". This action targets the saved lighting and appliance load of ")
                append(formatNumber(combinedLoad))
                append(" kWh/year.")
            },
            priorityLevel = priorityFrom(report.appliancesPercent + report.lightingPercent, estimatedKwhReduction),
            actionValue = "${formatNumber(combinedLoad)} kWh/year combined load",
            estimatedKwhReduction = estimatedKwhReduction,
            estimatedCo2Reduction = estimatedKwhReduction * LebanonDefaults.CO2_KG_PER_KWH,
            savingsPotentialUsd = estimatedKwhReduction * LebanonDefaults.EDL_PRICE_PER_KWH_USD
        )
    }

    private fun buildBehaviorAction(
        survey: SurveyData,
        report: EnergyReport
    ): OptimizationDraft? {
        val consumption = survey.consumptionInfo ?: return null
        val edlHours = consumption.edlHoursPerDay.toSafeDouble()
        val reductionFactor = (
            when {
                edlHours >= 12.0 -> 0.06
                edlHours >= 8.0 -> 0.04
                edlHours > 0.0 -> 0.02
                else -> 0.0
            } +
                if (consumption.usesGenerator) 0.04 else 0.0 +
                if (!consumption.usesSolar) 0.03 else 0.0 +
                if (consumption.usesUps) 0.02 else 0.0
            ).coerceIn(0.0, 0.18)

        val estimatedKwhReduction = report.totalYearlyKwh * reductionFactor
        if (estimatedKwhReduction <= 0.0) return null

        return OptimizationDraft(
            title = "Review household operating behavior",
            category = "Behavior",
            explanation = buildString {
                append("Saved utility inputs show ")
                append(consumption.edlHoursPerDay.ifBlank { "0" })
                append(" EDL hours/day")
                if (consumption.usesGenerator) {
                    append(", generator support")
                }
                if (consumption.usesSolar) {
                    append(", and solar support")
                }
                append(". Adjusting runtime and shifting discretionary loads can reduce the saved total household use of ")
                append(formatNumber(report.totalYearlyKwh))
                append(" kWh/year.")
            },
            priorityLevel = when {
                consumption.usesGenerator || edlHours >= 12.0 -> "High"
                edlHours >= 8.0 || !consumption.usesSolar -> "Medium"
                else -> "Low"
            },
            actionValue = buildString {
                append(consumption.edlHoursPerDay.ifBlank { "0" })
                append(" EDL h/day")
                if (consumption.usesGenerator) {
                    append(" + generator")
                }
                if (consumption.usesSolar) {
                    append(" + solar")
                }
                if (consumption.usesUps) {
                    append(" + UPS")
                }
            },
            estimatedKwhReduction = estimatedKwhReduction,
            estimatedCo2Reduction = estimatedKwhReduction * LebanonDefaults.CO2_KG_PER_KWH,
            savingsPotentialUsd = estimatedKwhReduction * LebanonDefaults.EDL_PRICE_PER_KWH_USD
        )
    }

    private fun rankedLoads(report: EnergyReport): List<RankedLoad> {
        return listOf(
            RankedLoad(
                name = report.hvacCooling.name,
                category = "HVAC",
                yearlyKwh = report.hvacCooling.yearlyKwh,
                percent = report.hvacCoolingPercent
            ),
            RankedLoad(
                name = report.hvacHeating.name,
                category = "HVAC",
                yearlyKwh = report.hvacHeating.yearlyKwh,
                percent = report.hvacHeatingPercent
            ),
            RankedLoad(
                name = report.waterHeating.name,
                category = "HVAC",
                yearlyKwh = report.waterHeating.yearlyKwh,
                percent = report.waterHeatingPercent
            ),
            RankedLoad(
                name = report.lighting.name,
                category = "Electrical",
                yearlyKwh = report.lighting.yearlyKwh,
                percent = report.lightingPercent
            ),
            RankedLoad(
                name = report.appliances.name,
                category = "Electrical",
                yearlyKwh = report.appliances.yearlyKwh,
                percent = report.appliancesPercent
            )
        ).filter { load -> load.yearlyKwh > 0.0 }
            .sortedByDescending { load -> load.yearlyKwh }
    }

    private fun SurveyData.activeAppliances(): List<ApplianceItem> {
        val applianceInfo = applianceInfo ?: return emptyList()
        return applianceInfo.appliances.filter { appliance -> appliance.exists } +
            applianceInfo.customAppliances.filter { appliance -> appliance.exists }
    }

    private fun List<ApplianceItem>.topThreeApplianceYearlyKwh(): Double {
        return map { appliance ->
            (appliance.powerWatts.toSafeDouble() * appliance.dailyUsageHours.toSafeDouble() / 1000.0) *
                LebanonDefaults.DAYS_PER_YEAR
        }.sortedDescending()
            .take(3)
            .sum()
    }

    private fun HouseInfo?.envelopePenalty(): Double {
        if (this == null) return 0.0
        val insulationPenalty = when {
            insulationLevel.contains("low", ignoreCase = true) -> 0.10
            insulationLevel.contains("poor", ignoreCase = true) -> 0.10
            insulationLevel.contains("average", ignoreCase = true) -> 0.06
            else -> 0.0
        }
        val glazingPenalty = if (glassType.contains("double", ignoreCase = true)) 0.0 else 0.07
        val roofPenalty = when {
            roofExposure.contains("high", ignoreCase = true) -> 0.06
            roofExposure.contains("medium", ignoreCase = true) -> 0.03
            else -> 0.0
        }
        return insulationPenalty + glazingPenalty + roofPenalty
    }

    private fun com.univ.energymonitor.domain.model.LightingInfo?.allLamps(): List<LampInfo> {
        if (this == null) return emptyList()
        return indoorLamps + outdoorLamps
    }

    private fun com.univ.energymonitor.domain.model.LightingInfo?.nonLedRatio(): Double {
        val lamps = allLamps()
        if (lamps.isEmpty()) return 0.0
        val nonLedCount = lamps.count { lamp ->
            !lamp.bulbType.contains("led", ignoreCase = true)
        }
        return nonLedCount.toDouble() / lamps.size.toDouble()
    }

    private fun com.univ.energymonitor.domain.model.LightingInfo?.nonLedYearlyKwh(): Double {
        return allLamps().filter { lamp ->
            !lamp.bulbType.contains("led", ignoreCase = true)
        }.sumOf { lamp ->
            (lamp.powerWatts.toSafeDouble() * lamp.dailyUsageHours.toSafeDouble() / 1000.0) *
                LebanonDefaults.DAYS_PER_YEAR
        }
    }

    private fun com.univ.energymonitor.domain.model.LightingInfo?.hasLongOutdoorLightingRuntime(): Boolean {
        return allLamps().any { lamp ->
            lamp.roomName.contains("outdoor", ignoreCase = true) &&
                lamp.dailyUsageHours.toSafeDouble() >= 5.0
        }
    }

    private fun priorityFrom(percent: Double, estimatedKwhReduction: Double): String {
        return when {
            percent >= 30.0 || estimatedKwhReduction >= 500.0 -> "High"
            percent >= 15.0 || estimatedKwhReduction >= 150.0 -> "Medium"
            else -> "Low"
        }
    }

    private fun priorityRank(priority: String): Int {
        return when (priority) {
            "High" -> 0
            "Medium" -> 1
            else -> 2
        }
    }

    private fun String?.toSafeDouble(): Double {
        return this?.trim()?.toDoubleOrNull() ?: 0.0
    }

    private fun formatNumber(value: Double): String {
        return when {
            value >= 1000.0 -> String.format(Locale.US, "%,.0f", value)
            value >= 100.0 -> String.format(Locale.US, "%.0f", value)
            value >= 10.0 -> String.format(Locale.US, "%.1f", value)
            else -> String.format(Locale.US, "%.2f", value)
        }
    }

    private fun Double.round2(): Double {
        return kotlin.math.round(this * 100.0) / 100.0
    }

    private data class RankedLoad(
        val name: String,
        val category: String,
        val yearlyKwh: Double,
        val percent: Double
    )

    private data class OptimizationDraft(
        val title: String,
        val category: String,
        val explanation: String,
        val priorityLevel: String,
        val actionValue: String,
        val estimatedKwhReduction: Double?,
        val estimatedCo2Reduction: Double?,
        val savingsPotentialUsd: Double?
    )
}
