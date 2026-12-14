package com.adsama.widget

import com.adsama.domain.model.WeatherLocation
import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.Locale

data class ForecastDayState(
    val day: String,
    val temp: String
)

data class WeatherWidgetState(
    val locationName: String = "",
    val currentTemp: String = "--",
    val condition: String = "--",
    val forecast: List<ForecastDayState> = emptyList(),
    val isError: Boolean = false
)

object WidgetStateMapper {
    fun map(location: WeatherLocation?): WeatherWidgetState {
        if (location == null || location.report == null) return WeatherWidgetState(isError = true)

        val report = location.report!!
        val forecastDays = report.forecast.take(3).map { day ->
            // java.time needs API 26 (or desugaring); minSdk is 25, so use java.text instead.
            // SimpleDateFormat isn't thread-safe, so create per call rather than sharing one.
            val dayName = try {
                val date = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(day.date)
                SimpleDateFormat("EEE", Locale.US).format(date!!).uppercase(Locale.US) // MON, TUE
            } catch (e: ParseException) {
                day.date.takeLast(5)
            }

            ForecastDayState(
                day = dayName,
                temp = "${day.maxTempC.toInt()}°"
            )
        }

        return WeatherWidgetState(
            locationName = location.name,
            currentTemp = "${location.temperature?.toInt() ?: "--"}°C",
            condition = location.conditionText ?: "--",
            forecast = forecastDays
        )
    }
}
