package com.univ.energymonitor.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.ChevronRight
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.univ.energymonitor.ui.theme.BackgroundGray
import com.univ.energymonitor.ui.theme.DarkGreen
import com.univ.energymonitor.ui.theme.GreenSurface
import com.univ.energymonitor.ui.theme.HintGray
import com.univ.energymonitor.ui.theme.LightGreen
import com.univ.energymonitor.ui.theme.PrimaryGreen
import com.univ.energymonitor.ui.theme.TextGray

data class DashboardOverviewUiState(
    val surveysSubmitted: String = "0",
    val avgMonthlyKwh: String = "--",
    val co2Saved: String = "--"
)

data class DashboardHouseholdUiState(
    val homeId: Int,
    val homeName: String,
    val address: String?,
    val hasSurvey: Boolean,
    val updatedAtLabel: String?,
    val avgMonthlyKwhLabel: String,
    val co2Label: String,
    val recommendationSummary: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    username: String,
    overview: DashboardOverviewUiState,
    households: List<DashboardHouseholdUiState>,
    selectedHouseholdId: Int?,
    onSelectHousehold: (Int) -> Unit,
    onAddHousehold: () -> Unit,
    onStartSurvey: (Int?) -> Unit,
    onEditSurvey: (Int) -> Unit,
    onViewResults: (Int) -> Unit,
    onOpenHouseholdSurvey: (Int) -> Unit,
    onOpenElectricalSystems: (Int) -> Unit,
    onOpenHvacAnalysis: (Int) -> Unit,
    onOpenCo2KpiReports: (Int) -> Unit,
    onOpenOptimization: (Int) -> Unit,
    onLogout: () -> Unit
) {
    val selectedHousehold = households.firstOrNull { it.homeId == selectedHouseholdId }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .background(PrimaryGreen, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("LE", fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "Lebanon Energy Monitor",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = DarkGreen
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onLogout) {
                        Icon(
                            Icons.AutoMirrored.Filled.Logout,
                            contentDescription = "Logout",
                            tint = PrimaryGreen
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
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = PrimaryGreen),
                elevation = CardDefaults.cardElevation(6.dp)
            ) {
                Row(
                    modifier = Modifier.padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Welcome back,",
                            color = LightGreen,
                            fontSize = 13.sp
                        )
                        Text(
                            username.replaceFirstChar { it.uppercase() },
                            color = Color.White,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Manage households and reopen saved survey results.",
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 13.sp
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(60.dp)
                            .background(Color.White.copy(alpha = 0.15f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Home,
                            contentDescription = null,
                            tint = Color.White
                        )
                    }
                }
            }

            Text(
                "Overview",
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                color = DarkGreen
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                KpiCard(
                    modifier = Modifier.weight(1f),
                    icon = "S",
                    label = "Surveys",
                    value = overview.surveysSubmitted,
                    sub = "submitted"
                )
                KpiCard(
                    modifier = Modifier.weight(1f),
                    icon = "kWh",
                    label = "Avg kWh",
                    value = overview.avgMonthlyKwh,
                    sub = "per month"
                )
                KpiCard(
                    modifier = Modifier.weight(1f),
                    icon = "CO2",
                    label = "CO2",
                    value = overview.co2Saved,
                    sub = "kg/year"
                )
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(8.dp)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        "Household Survey",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = DarkGreen
                    )
                    Text(
                        selectedHousehold?.homeName ?: "Add a household to start a survey.",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = PrimaryGreen
                    )
                    Text(
                        when {
                            selectedHousehold == null ->
                                "Each household owns a single editable survey. Add one to begin."
                            selectedHousehold.hasSurvey ->
                                "Survey saved. Update this household survey or reopen the saved recommendations."
                            else ->
                                "This household has no survey yet. Start it when ready."
                        },
                        fontSize = 13.sp,
                        color = TextGray,
                        lineHeight = 19.sp
                    )
                    selectedHousehold?.address?.takeIf { it.isNotBlank() }?.let { address ->
                        Text(
                            address,
                            fontSize = 12.sp,
                            color = TextGray
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Button(
                            onClick = {
                                when {
                                    selectedHousehold == null -> onAddHousehold()
                                    selectedHousehold.hasSurvey -> onEditSurvey(selectedHousehold.homeId)
                                    else -> onStartSurvey(selectedHousehold.homeId)
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen)
                        ) {
                            Icon(
                                imageVector = if (selectedHousehold == null) Icons.Default.Add else Icons.Default.Home,
                                contentDescription = null,
                                tint = Color.White
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                when {
                                    selectedHousehold == null -> "ADD HOUSEHOLD"
                                    selectedHousehold.hasSurvey -> "EDIT SURVEY"
                                    else -> "START SURVEY"
                                },
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (selectedHousehold?.hasSurvey == true) {
                            OutlinedButton(
                                onClick = { onViewResults(selectedHousehold.homeId) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = PrimaryGreen)
                            ) {
                                Text(
                                    "VIEW RESULTS",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            Text(
                "Households",
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                color = DarkGreen
            )

            Button(
                onClick = onAddHousehold,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen)
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("ADD NEW HOUSEHOLD", fontWeight = FontWeight.Bold)
            }

            if (households.isEmpty()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White)
                ) {
                    Text(
                        "No households saved yet. Add one, then complete or edit its single survey.",
                        modifier = Modifier.padding(16.dp),
                        color = TextGray,
                        fontSize = 13.sp
                    )
                }
            } else {
                households.forEach { household ->
                    HouseholdRow(
                        household = household,
                        selected = household.homeId == selectedHouseholdId,
                        onSelect = { onSelectHousehold(household.homeId) },
                        onStartSurvey = { onStartSurvey(household.homeId) },
                        onEditSurvey = { onEditSurvey(household.homeId) },
                        onViewResults = { onViewResults(household.homeId) }
                    )
                }
            }

            Text(
                "Project Info",
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                color = DarkGreen
            )

            InfoRow(
                icon = Icons.Default.Home,
                title = "Household Survey",
                subtitle = selectedHousehold?.let {
                    if (it.hasSurvey) {
                        "Open the saved survey data for ${it.homeName}"
                    } else {
                        "Select a household with a saved survey first"
                    }
                } ?: "Select a household to open saved survey data",
                enabled = selectedHousehold?.hasSurvey == true,
                onClick = { selectedHousehold?.let { onOpenHouseholdSurvey(it.homeId) } }
            )
            InfoRow(
                icon = Icons.Default.ElectricBolt,
                title = "Electrical Systems",
                subtitle = selectedHousehold?.let {
                    if (it.hasSurvey) {
                        "Open electrical usage data for ${it.homeName}"
                    } else {
                        "Select a household with a saved survey first"
                    }
                } ?: "Select a household to open electrical data",
                enabled = selectedHousehold?.hasSurvey == true,
                onClick = { selectedHousehold?.let { onOpenElectricalSystems(it.homeId) } }
            )
            InfoRow(
                icon = Icons.Default.Thermostat,
                title = "HVAC Analysis",
                subtitle = selectedHousehold?.let {
                    if (it.hasSurvey) {
                        "Open HVAC analysis for ${it.homeName}"
                    } else {
                        "Select a household with a saved survey first"
                    }
                } ?: "Select a household to open HVAC data",
                enabled = selectedHousehold?.hasSurvey == true,
                onClick = { selectedHousehold?.let { onOpenHvacAnalysis(it.homeId) } }
            )
            InfoRow(
                icon = Icons.Default.BarChart,
                title = "CO2 & KPI Reports",
                subtitle = selectedHousehold?.let {
                    if (it.hasSurvey) {
                        "Open saved CO2 and KPI results for ${it.homeName}"
                    } else {
                        "Select a household with a saved survey first"
                    }
                } ?: "Select a household to open saved CO2 and KPI data",
                enabled = selectedHousehold?.hasSurvey == true,
                onClick = { selectedHousehold?.let { onOpenCo2KpiReports(it.homeId) } }
            )
            InfoRow(
                icon = Icons.Default.Build,
                title = "Optimization",
                subtitle = selectedHousehold?.let {
                    if (it.hasSurvey) {
                        "Open prioritized improvement actions for ${it.homeName}"
                    } else {
                        "Select a household with a saved survey first"
                    }
                } ?: "Select a household to open optimization actions",
                enabled = selectedHousehold?.hasSurvey == true,
                onClick = { selectedHousehold?.let { onOpenOptimization(it.homeId) } }
            )
        }
    }
}

@Composable
private fun HouseholdRow(
    household: DashboardHouseholdUiState,
    selected: Boolean,
    onSelect: () -> Unit,
    onStartSurvey: () -> Unit,
    onEditSurvey: () -> Unit,
    onViewResults: () -> Unit
) {
    val containerColor = if (selected) GreenSurface else Color.White
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        elevation = CardDefaults.cardElevation(4.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        household.homeName,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = DarkGreen
                    )
                    Text(
                        household.address?.takeIf { it.isNotBlank() } ?: "No address saved",
                        fontSize = 12.sp,
                        color = TextGray
                    )
                }
                Text(
                    if (household.hasSurvey) "Survey saved" else "No survey",
                    fontSize = 11.sp,
                    color = if (household.hasSurvey) PrimaryGreen else HintGray,
                    fontWeight = FontWeight.Bold
                )
            }
            if (household.hasSurvey) {
                Text(
                    household.updatedAtLabel ?: "",
                    fontSize = 11.sp,
                    color = TextGray
                )
                Text(
                    household.recommendationSummary,
                    fontSize = 12.sp,
                    color = TextGray,
                    lineHeight = 17.sp
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MiniMetric(
                        modifier = Modifier.weight(1f),
                        label = "Avg kWh",
                        value = household.avgMonthlyKwhLabel
                    )
                    MiniMetric(
                        modifier = Modifier.weight(1f),
                        label = "CO2",
                        value = household.co2Label
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (household.hasSurvey) {
                    Button(
                        onClick = onEditSurvey,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen)
                    ) {
                        Text("EDIT SURVEY", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onViewResults,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = PrimaryGreen)
                    ) {
                        Text("VIEW RESULTS", fontWeight = FontWeight.Bold)
                    }
                } else {
                    Button(
                        onClick = onStartSurvey,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen)
                    ) {
                        Text("START SURVEY", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniMetric(
    modifier: Modifier = Modifier,
    label: String,
    value: String
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                value,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = PrimaryGreen
            )
            Text(
                label,
                fontSize = 11.sp,
                color = TextGray
            )
        }
    }
}

@Composable
private fun KpiCard(
    modifier: Modifier = Modifier,
    icon: String,
    label: String,
    value: String,
    sub: String
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(4.dp)
    ) {
        Column(
            modifier = Modifier
                .padding(12.dp)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(icon, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(
                value,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = PrimaryGreen
            )
            Text(
                label,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = DarkGreen
            )
            Text(sub, fontSize = 10.sp, color = TextGray, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun InfoRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(2.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(GreenSurface),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = PrimaryGreen,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = DarkGreen
                )
                Text(subtitle, fontSize = 12.sp, color = TextGray)
            }
            Icon(
                Icons.Default.ChevronRight,
                contentDescription = null,
                tint = if (enabled) PrimaryGreen else HintGray
            )
        }
    }
}
