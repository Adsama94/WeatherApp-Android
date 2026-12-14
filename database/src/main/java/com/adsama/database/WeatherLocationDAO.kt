package com.adsama.database

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface WeatherLocationDAO {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLocationInfo(persistedWeatherModel: PersistedWeatherModel)

    /** Observes saved locations without decoding their forecast JSON; see [SavedLocationSummary]. */
    @Query(
        "SELECT locationId, latitude, longitude, name, region, country, temperature, text_desc, " +
            "icon_weather, date, last_updated_epoch FROM `PersistedWeatherModel` ORDER BY locationId"
    )
    fun observeSavedLocationSummaries(): Flow<List<SavedLocationSummary>>

    @Query("SELECT * FROM `PersistedWeatherModel`")
    suspend fun getAllSavedLocationsOnce(): List<PersistedWeatherModel>

    @Delete
    suspend fun deleteLocationInfo(persistedWeatherModel: PersistedWeatherModel)

    @Query("DELETE FROM `PersistedWeatherModel` WHERE locationId = :locationId")
    suspend fun deleteLocationById(locationId: Long)

}