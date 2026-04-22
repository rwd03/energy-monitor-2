package com.univ.energymonitor.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "users",
    indices = [Index(value = ["username"], unique = true)]
)
data class UserEntity(
    @PrimaryKey(autoGenerate = true)
    val userId: Int = 0,
    val fullName: String,
    val email: String? = null,
    val phoneNumber: String? = null,
    val username: String,
    val password: String
)

@Entity(
    tableName = "homes",
    foreignKeys = [
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["userId"],
            childColumns = ["userOwnerId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["userOwnerId"])]
)
data class HomeEntity(
    @PrimaryKey(autoGenerate = true)
    val homeId: Int = 0,
    val userOwnerId: Int,
    val homeName: String,
    val address: String? = null
)

@Entity(
    tableName = "surveys",
    foreignKeys = [
        ForeignKey(
            entity = HomeEntity::class,
            parentColumns = ["homeId"],
            childColumns = ["homeId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["homeId"], unique = true)]
)
data class SurveyEntity(
    @PrimaryKey(autoGenerate = true)
    val surveyId: Int = 0,
    val homeId: Int,
    val createdAt: Long,
    val updatedAt: Long,
    val avgMonthlyKwh: Double,
    val totalYearlyCo2Kg: Double,
    val recommendationSummary: String,
    val recommendationDetails: String,
    val surveyPayload: String,
    val reportPayload: String,
    val notes: String? = null
)

@Entity(
    tableName = "optimization_actions",
    foreignKeys = [
        ForeignKey(
            entity = SurveyEntity::class,
            parentColumns = ["surveyId"],
            childColumns = ["surveyOwnerId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["surveyOwnerId"])]
)
data class OptimizationActionEntity(
    @PrimaryKey(autoGenerate = true)
    val actionId: Int = 0,
    val surveyOwnerId: Int,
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
