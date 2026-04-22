package com.univ.energymonitor.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update

@Dao
interface UserDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    fun insertUser(user: UserEntity): Long

    @Query("SELECT * FROM users ORDER BY userId")
    fun getAllUsers(): List<UserEntity>

    @Query("SELECT * FROM users WHERE userId = :userId")
    fun getUserById(userId: Int): UserEntity?

    @Query("SELECT * FROM users WHERE lower(username) = lower(:username) LIMIT 1")
    fun getUserByUsername(username: String): UserEntity?

    @Query(
        "SELECT * FROM users " +
            "WHERE lower(username) = lower(:identifier) " +
            "OR lower(fullName) = lower(:identifier) " +
            "OR lower(COALESCE(email, '')) = lower(:identifier) " +
            "LIMIT 1"
    )
    fun getUserForLogin(identifier: String): UserEntity?

    @Delete
    fun deleteUser(user: UserEntity)
}

@Dao
interface HomeDao {
    @Insert
    fun insertHome(home: HomeEntity): Long

    @Update
    fun updateHome(home: HomeEntity)

    @Query("SELECT * FROM homes WHERE userOwnerId = :userId ORDER BY homeId")
    fun getHomesForUser(userId: Int): List<HomeEntity>

    @Transaction
    @Query("SELECT * FROM homes WHERE userOwnerId = :userId ORDER BY homeId")
    fun getHomesWithSurveyForUser(userId: Int): List<HomeWithSurvey>

    @Query(
        "SELECT * FROM homes " +
            "WHERE userOwnerId = :userId AND lower(homeName) = lower(:homeName) " +
            "LIMIT 1"
    )
    fun getHomeForUserAndName(userId: Int, homeName: String): HomeEntity?

    @Query("SELECT * FROM homes WHERE homeId = :homeId")
    fun getHomeById(homeId: Int): HomeEntity?

    @Delete
    fun deleteHome(home: HomeEntity)

    @Transaction
    @Query("SELECT * FROM users WHERE userId = :userId")
    fun getUserWithHomes(userId: Int): UserWithHomes?
}

@Dao
interface SurveyDao {
    @Insert
    fun insertSurvey(survey: SurveyEntity): Long

    @Update
    fun updateSurvey(survey: SurveyEntity)

    @Query("SELECT * FROM surveys WHERE homeId = :homeId ORDER BY createdAt DESC, surveyId DESC")
    fun getSurveysForHome(homeId: Int): List<SurveyEntity>

    @Query("SELECT * FROM surveys WHERE homeId = :homeId LIMIT 1")
    fun getSurveyForHome(homeId: Int): SurveyEntity?

    @Query(
        "SELECT surveys.* FROM surveys " +
            "INNER JOIN homes ON homes.homeId = surveys.homeId " +
            "WHERE homes.userOwnerId = :userId " +
            "ORDER BY homes.homeId"
    )
    fun getSurveysForUser(userId: Int): List<SurveyEntity>

    @Delete
    fun deleteSurvey(survey: SurveyEntity)

    @Transaction
    @Query("SELECT * FROM homes WHERE homeId = :homeId")
    fun getHomeWithSurvey(homeId: Int): HomeWithSurvey?
}

@Dao
interface OptimizationActionDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertActions(actions: List<OptimizationActionEntity>)

    @Query("DELETE FROM optimization_actions WHERE surveyOwnerId = :surveyId")
    fun deleteActionsForSurvey(surveyId: Int)

    @Query(
        "SELECT * FROM optimization_actions " +
            "WHERE surveyOwnerId = :surveyId " +
            "ORDER BY displayOrder ASC, actionId ASC"
    )
    fun getActionsForSurvey(surveyId: Int): List<OptimizationActionEntity>
}
