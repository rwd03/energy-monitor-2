package com.univ.energymonitor.domain.model

data class OptimizationActionResult(
    val displayOrder: Int,
    val title: String,
    val category: String,
    val explanation: String,
    val priorityLevel: String,
    val actionValue: String,
    val estimatedKwhReduction: Double?,
    val estimatedCo2Reduction: Double?,
    val savingsPotentialUsd: Double?
)
