package com.adsama.database

import androidx.room.ColumnInfo

/**
 * A saved location without its forecast. The `weather_report` column holds the full forecast as
 * JSON (~15KB per row); lists that only need name and current conditions must not decode it.
 */
data class SavedLocationSummary(
    @ColumnInfo(name = "locationId") val locationId: Long,
    @ColumnInfo(name = "latitude") val lat: Double,
    @ColumnInfo(name = "longitude") val lon: Double,
    @ColumnInfo(name = "name") val name: String,
    @ColumnInfo(name = "region") val region: String,
    @ColumnInfo(name = "country") val country: String,
    @ColumnInfo(name = "temperature") val tempC: Double,
    @ColumnInfo(name = "text_desc") val text: String,
    @ColumnInfo(name = "icon_weather") val icon: String,
    @ColumnInfo(name = "date") val date: String,
    @ColumnInfo(name = "last_updated_epoch") val lastUpdatedEpoch: Long
)
