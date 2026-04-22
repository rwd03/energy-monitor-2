package com.univ.energymonitor.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        UserEntity::class,
        HomeEntity::class,
        SurveyEntity::class,
        OptimizationActionEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
    abstract fun homeDao(): HomeDao
    abstract fun surveyDao(): SurveyDao
    abstract fun optimizationActionDao(): OptimizationActionDao
}
