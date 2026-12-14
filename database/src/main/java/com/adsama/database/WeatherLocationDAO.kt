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

    /**
     * First saved location whose name, or "name, region, country", equals [query] ignoring case
     * (ASCII only, per SQLite NOCASE). Loads one row instead of decoding every forecast.
     */
    @Query(
        "SELECT * FROM `PersistedWeatherModel` WHERE name = :query COLLATE NOCASE " +
            "OR (name || ', ' || region || ', ' || country) = :query COLLATE NOCASE " +
            "ORDER BY locationId LIMIT 1"
    )
    suspend fun findByName(query: String): PersistedWeatherModel?

    /** First saved location within [epsilon] degrees of the given coordinates. */
    @Query(
        "SELECT * FROM `PersistedWeatherModel` WHERE ABS(latitude - :lat) < :epsilon " +
            "AND ABS(longitude - :lon) < :epsilon ORDER BY locationId LIMIT 1"
    )
    suspend fun findByCoordinates(lat: Double, lon: Double, epsilon: Double): PersistedWeatherModel?

    @Delete
    suspend fun deleteLocationInfo(persistedWeatherModel: PersistedWeatherModel)

    @Query("DELETE FROM `PersistedWeatherModel` WHERE locationId = :locationId")
    suspend fun deleteLocationById(locationId: Long)

}