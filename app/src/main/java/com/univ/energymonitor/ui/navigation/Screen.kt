package com.univ.energymonitor.ui.navigation

sealed interface Screen {
    object Login : Screen
    object CreateAccount : Screen
    object Dashboard : Screen
    object SurveyStep1 : Screen
    object SurveyStep2 : Screen
    object SurveyStep3 : Screen
    object SurveyStep4 : Screen
    object SurveyStep5 : Screen
    object SurveyStep6 : Screen
    data class Results(val householdId: Int) : Screen
    data class HouseholdSurvey(val householdId: Int) : Screen
    data class ElectricalSystems(val householdId: Int) : Screen
    data class HvacAnalysis(val householdId: Int) : Screen
    data class Co2KpiReports(val householdId: Int) : Screen
    data class Optimization(val householdId: Int) : Screen
}
