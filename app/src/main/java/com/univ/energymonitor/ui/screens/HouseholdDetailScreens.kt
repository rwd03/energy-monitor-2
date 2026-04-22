package com.univ.energymonitor.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ElectricBolt
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.univ.energymonitor.domain.model.EnergyReport
import com.univ.energymonitor.domain.model.SurveyData
import com.univ.energymonitor.ui.theme.BackgroundGray
import com.univ.energymonitor.ui.theme.DarkGreen
import com.univ.energymonitor.ui.theme.GreenSurface
import com.univ.energymonitor.ui.theme.PrimaryGreen
import com.univ.energymonitor.ui.theme.TextGray
import java.util.Locale

data class HouseholdScreenUiState(
    val surveyId: Int,
    val householdId: Int,
    val houseName: String,
    val surveyData: SurveyData,
    val report: EnergyReport,
    val recommendationSummary: String,
    val recommendationDetails: String,
    val optimizationItems: List<OptimizationItemUiState>
)

data class OptimizationItemUiState(
    val title: String,
    val category: String,
    val explanation: String,
    val priority: String,
    val actionValue: String,
    val estimatedKwhReduction: String,
    val estimatedCo2Reduction: String,
    val savingsPotential: String
)

@Composable
fun HouseholdSurveyDetailsScreen(
    data: HouseholdScreenUiState,
    onBack: () -> Unit,
    onEditSurvey: (Int) -> Unit,
    onViewResults: (Int) -> Unit
) {
    HouseholdSectionScaffold(
        title = "Household Survey",
        houseName = data.houseName,
        icon = Icons.Default.Home,
        onBack = onBack
    ) {
        val houseInfo = data.surveyData.houseInfo
        val consumptionInfo = data.surveyData.consumptionInfo
        val reviewInfo = data.surveyData.reviewInfo

        SectionCard("Saved Household Details") {
            DetailRow("Household", houseInfo?.houseName.orEmpty())
            DetailRow("Location", houseInfo?.location.orEmpty())
            DetailRow("Type", houseInfo?.houseType.orEmpty())
            DetailRow("Area", houseInfo?.totalAreaM2?.takeIf { it.isNotBlank() }?.plus(" m2").orEmpty())
            DetailRow("Rooms", houseInfo?.numberOfRooms.orEmpty())
            DetailRow("Occupants", houseInfo?.numberOfOccupants.orEmpty())
            DetailRow("Wall material", houseInfo?.wallMaterial.orEmpty())
            DetailRow("Glass type", houseInfo?.glassType.orEmpty())
            DetailRow("Insulation", houseInfo?.insulationLevel.orEmpty())
        }

        SectionCard("Utility Inputs") {
            DetailRow("EDL hours/day", consumptionInfo?.edlHoursPerDay.orEmpty())
            DetailRow("Uses EDL", yesNo(consumptionInfo?.usesEdl))
            DetailRow("Uses generator", yesNo(consumptionInfo?.usesGenerator))
            DetailRow("Uses solar", yesNo(consumptionInfo?.usesSolar))
            DetailRow("Uses UPS", yesNo(consumptionInfo?.usesUps))
            DetailRow("Generator type", consumptionInfo?.generatorSubscriptionType.orEmpty())
            DetailRow("Solar capacity", consumptionInfo?.solarCapacity.orEmpty())
            DetailRow("Solar battery", consumptionInfo?.solarHasBattery.orEmpty())
        }

        SectionCard("Saved Notes") {
            DetailRow("Accuracy confirmed", yesNo(reviewInfo?.confirmAccuracy))
            Text(
                reviewInfo?.finalNotes?.ifBlank { "No notes saved." } ?: "No notes saved.",
                fontSize = 13.sp,
                color = TextGray
            )
        }

        ActionRow(
            primaryLabel = "EDIT SURVEY",
            primaryIcon = Icons.Default.Edit,
            onPrimaryClick = { onEditSurvey(data.householdId) },
            secondaryLabel = "VIEW RESULTS",
            onSecondaryClick = { onViewResults(data.householdId) }
        )
    }
}

@Composable
fun ElectricalSystemsScreen(
    data: HouseholdScreenUiState,
    onBack: () -> Unit,
    onViewResults: (Int) -> Unit
) {
    val lighting = data.surveyData.lightingInfo
    val applianceInfo = data.surveyData.applianceInfo
    val activeAppliances = applianceInfo?.appliances?.filter { appliance -> appliance.exists }.orEmpty()

    HouseholdSectionScaffold(
        title = "Electrical Systems",
        houseName = data.houseName,
        icon = Icons.Default.ElectricBolt,
        onBack = onBack
    ) {
        SectionCard("Lighting Analysis") {
            MetricRow("Lighting yearly kWh", formatValue(data.report.lighting.yearlyKwh, "kWh"))
            MetricRow("Lighting yearly CO2", formatValue(data.report.lighting.yearlyCo2Kg, "kg"))
            MetricRow("Indoor lamps", lighting?.numberOfIndoorLamps.orEmpty())
            MetricRow("Outdoor lamps", lighting?.numberOfOutdoorLamps?.ifBlank { "0" } ?: "0")
        }

        SectionCard("Appliance Analysis") {
            MetricRow("Appliance yearly kWh", formatValue(data.report.appliances.yearlyKwh, "kWh"))
            MetricRow("Appliance yearly CO2", formatValue(data.report.appliances.yearlyCo2Kg, "kg"))
            MetricRow("Active appliances", activeAppliances.size.toString())
            activeAppliances.take(6).forEach { appliance ->
                DetailRow(
                    appliance.name,
                    "${appliance.powerWatts} W x ${appliance.dailyUsageHours} h/day"
                )
            }
        }

        SectionCard("Recommendation Focus") {
            Text(
                data.recommendationSummary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = PrimaryGreen
            )
            Spacer(Modifier.height(8.dp))
            Text(
                data.recommendationDetails,
                fontSize = 13.sp,
                color = TextGray,
                lineHeight = 18.sp
            )
        }

        ActionRow(
            primaryLabel = "VIEW RESULTS",
            primaryIcon = Icons.Default.BarChart,
            onPrimaryClick = { onViewResults(data.householdId) }
        )
    }
}

@Composable
fun HvacAnalysisScreen(
    data: HouseholdScreenUiState,
    onBack: () -> Unit,
    onViewResults: (Int) -> Unit
) {
    val hvacInfo = data.surveyData.hvacInfo

    HouseholdSectionScaffold(
        title = "HVAC Analysis",
        houseName = data.houseName,
        icon = Icons.Default.Thermostat,
        onBack = onBack
    ) {
        SectionCard("Cooling") {
            MetricRow("Cooling yearly kWh", formatValue(data.report.hvacCooling.yearlyKwh, "kWh"))
            MetricRow("Cooling share", formatValue(data.report.hvacCoolingPercent, "%"))
            MetricRow("AC units", hvacInfo?.numberOfAcUnits.orEmpty())
            hvacInfo?.acUnits?.take(4)?.forEachIndexed { index, unit ->
                DetailRow(
                    "AC ${index + 1}",
                    "${unit.capacityValue} ${unit.capacityUnit}, ${unit.dailyUsageHours} h/day"
                )
            }
        }

        SectionCard("Heating") {
            MetricRow("Heating yearly kWh", formatValue(data.report.hvacHeating.yearlyKwh, "kWh"))
            MetricRow("Heating share", formatValue(data.report.hvacHeatingPercent, "%"))
            MetricRow("Heating system", hvacInfo?.heatingSystemType.orEmpty())
            MetricRow("Heating units", hvacInfo?.numberOfHeatingUnits?.ifBlank { hvacInfo.numberOfHeatingAcUnits }.orEmpty())
        }

        SectionCard("Water Heating") {
            MetricRow("Water heating yearly kWh", formatValue(data.report.waterHeating.yearlyKwh, "kWh"))
            MetricRow("Water heating share", formatValue(data.report.waterHeatingPercent, "%"))
            MetricRow("Heater type", hvacInfo?.waterHeaterType.orEmpty())
            MetricRow("Power", hvacInfo?.waterHeaterPowerKw?.takeIf { it.isNotBlank() }?.plus(" kW").orEmpty())
            MetricRow("Daily hours", hvacInfo?.waterHeaterDailyHours?.takeIf { it.isNotBlank() }?.plus(" h").orEmpty())
        }

        ActionRow(
            primaryLabel = "VIEW RESULTS",
            primaryIcon = Icons.Default.BarChart,
            onPrimaryClick = { onViewResults(data.householdId) }
        )
    }
}

@Composable
fun Co2KpiReportsScreen(
    data: HouseholdScreenUiState,
    onBack: () -> Unit,
    onViewResults: (Int) -> Unit
) {
    HouseholdSectionScaffold(
        title = "CO2 & KPI Reports",
        houseName = data.houseName,
        icon = Icons.Default.BarChart,
        onBack = onBack
    ) {
        SectionCard("Core KPIs") {
            MetricRow("Avg monthly kWh", formatValue(data.report.avgMonthlyKwh, "kWh"))
            MetricRow("Avg monthly CO2", formatValue(data.report.avgMonthlyCo2Kg, "kg"))
            MetricRow("Yearly kWh", formatValue(data.report.totalYearlyKwh, "kWh"))
            MetricRow("Yearly CO2", formatValue(data.report.totalYearlyCo2Kg, "kg"))
            MetricRow("Yearly cost", "$${formatNumber(data.report.totalYearlyCostUsd)}")
        }

        SectionCard("Category KPI Shares") {
            MetricRow("Cooling", formatValue(data.report.hvacCoolingPercent, "%"))
            MetricRow("Heating", formatValue(data.report.hvacHeatingPercent, "%"))
            MetricRow("Water heating", formatValue(data.report.waterHeatingPercent, "%"))
            MetricRow("Lighting", formatValue(data.report.lightingPercent, "%"))
            MetricRow("Appliances", formatValue(data.report.appliancesPercent, "%"))
        }

        SectionCard("Recommendation Snapshot") {
            Text(
                data.recommendationSummary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = PrimaryGreen
            )
            Spacer(Modifier.height(8.dp))
            Text(
                data.recommendationDetails,
                fontSize = 13.sp,
                color = TextGray,
                lineHeight = 18.sp
            )
        }

        ActionRow(
            primaryLabel = "VIEW FULL RESULTS",
            primaryIcon = Icons.Default.BarChart,
            onPrimaryClick = { onViewResults(data.householdId) }
        )
    }
}

@Composable
fun OptimizationScreen(
    data: HouseholdScreenUiState,
    onBack: () -> Unit,
    onViewResults: (Int) -> Unit
) {
    val items = data.optimizationItems
    HouseholdSectionScaffold(
        title = "Optimization",
        houseName = data.houseName,
        icon = Icons.Default.Build,
        onBack = onBack
    ) {
        SectionCard("Top Opportunity") {
            Text(
                data.recommendationSummary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = PrimaryGreen
            )
            Spacer(Modifier.height(8.dp))
            Text(
                data.recommendationDetails,
                fontSize = 13.sp,
                color = TextGray,
                lineHeight = 18.sp
            )
        }

        if (items.isEmpty()) {
            SectionCard("Optimization Actions") {
                Text(
                    "No optimization actions could be ranked from the saved survey yet. Review the saved result details first.",
                    fontSize = 13.sp,
                    color = TextGray,
                    lineHeight = 18.sp
                )
            }
        } else {
            items.forEachIndexed { index, item ->
                SectionCard("Action ${index + 1}") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                item.title,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = DarkGreen
                            )
                            Text(
                                item.category,
                                fontSize = 12.sp,
                                color = TextGray
                            )
                        }
                        PriorityBadge(priority = item.priority)
                    }
                    Text(
                        item.explanation,
                        fontSize = 13.sp,
                        color = TextGray,
                        lineHeight = 18.sp
                    )
                    MetricRow("Action value", item.actionValue)
                    MetricRow("Estimated kWh reduction", item.estimatedKwhReduction)
                    MetricRow("Estimated CO2 reduction", item.estimatedCo2Reduction)
                    MetricRow("Savings potential", item.savingsPotential)
                }
            }
        }

        ActionRow(
            primaryLabel = "VIEW RESULTS",
            primaryIcon = Icons.Default.BarChart,
            onPrimaryClick = { onViewResults(data.householdId) }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HouseholdSectionScaffold(
    title: String,
    houseName: String,
    icon: ImageVector,
    onBack: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            title,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = DarkGreen
                        )
                        Text(
                            houseName,
                            fontSize = 12.sp,
                            color = TextGray
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White)
            )
        },
        containerColor = BackgroundGray
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = PrimaryGreen),
                elevation = CardDefaults.cardElevation(4.dp)
            ) {
                Row(
                    modifier = Modifier.padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .background(Color.White.copy(alpha = 0.15f), RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(icon, contentDescription = null, tint = Color.White)
                    }
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(
                            title,
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Saved household data for the selected survey.",
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 12.sp
                        )
                    }
                }
            }

            content()
        }
    }
}

@Composable
private fun SectionCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(3.dp)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                title,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = DarkGreen
            )
            content()
        }
    }
}

@Composable
private fun DetailRow(
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            fontSize = 13.sp,
            color = DarkGreen,
            fontWeight = FontWeight.Medium
        )
        Text(
            text = value.ifBlank { "--" },
            modifier = Modifier.weight(1f),
            fontSize = 13.sp,
            color = TextGray
        )
    }
}

@Composable
private fun MetricRow(
    label: String,
    value: String
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = GreenSurface)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                label,
                fontSize = 13.sp,
                color = DarkGreen,
                fontWeight = FontWeight.Medium
            )
            Text(
                value,
                fontSize = 13.sp,
                color = PrimaryGreen,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun ActionRow(
    primaryLabel: String,
    primaryIcon: ImageVector,
    onPrimaryClick: () -> Unit,
    secondaryLabel: String? = null,
    onSecondaryClick: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Button(
            onClick = onPrimaryClick,
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen)
        ) {
            Icon(primaryIcon, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(primaryLabel, fontWeight = FontWeight.Bold)
        }
        if (secondaryLabel != null && onSecondaryClick != null) {
            OutlinedButton(
                onClick = onSecondaryClick,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = PrimaryGreen)
            ) {
                Text(secondaryLabel, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun PriorityBadge(priority: String) {
    val badgeColor = when (priority) {
        "High" -> Color(0xFFD64545)
        "Medium" -> Color(0xFFE29A2D)
        else -> PrimaryGreen
    }
    Box(
        modifier = Modifier
            .background(badgeColor.copy(alpha = 0.12f), RoundedCornerShape(999.dp))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            priority,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = badgeColor
        )
    }
}

private fun formatValue(value: Double, unit: String): String {
    return "${formatNumber(value)} $unit".trim()
}

private fun formatNumber(value: Double): String {
    return when {
        value >= 1000.0 -> String.format(Locale.US, "%,.0f", value)
        value >= 100.0 -> String.format(Locale.US, "%.0f", value)
        value >= 10.0 -> String.format(Locale.US, "%.1f", value)
        else -> String.format(Locale.US, "%.2f", value)
    }
}

private fun yesNo(value: Boolean?): String {
    return when (value) {
        true -> "Yes"
        false -> "No"
        null -> "--"
    }
}
