package com.univ.energymonitor.data.local

import androidx.room.Embedded
import androidx.room.Relation

data class UserWithHomes(
    @Embedded
    val user: UserEntity,
    @Relation(
        parentColumn = "userId",
        entityColumn = "userOwnerId"
    )
    val homes: List<HomeEntity>
)

data class HomeWithSurvey(
    @Embedded
    val home: HomeEntity,
    @Relation(
        parentColumn = "homeId",
        entityColumn = "homeId"
    )
    val survey: SurveyEntity?
)

data class SurveyWithOptimizationActions(
    @Embedded
    val survey: SurveyEntity,
    @Relation(
        parentColumn = "surveyId",
        entityColumn = "surveyOwnerId"
    )
    val optimizationActions: List<OptimizationActionEntity>
)
