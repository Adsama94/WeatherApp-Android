package com.adsama.weatherapp.utils

import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val API_DATE_PATTERN = "yyyy-MM-dd"

/**
 * The API sends ISO dates, so parse them with a fixed Gregorian locale. Parsing with the device
 * locale breaks in locales with other calendars (e.g. th_TH reads 2023 as a Buddhist-era year).
 */
private fun parseApiDate(inputDate: String): Date? = try {
    SimpleDateFormat(API_DATE_PATTERN, Locale.US).apply { isLenient = false }.parse(inputDate)
} catch (e: ParseException) {
    null
}

/** "2023-10-27" -> "27/10/2023"; returns the input unchanged if it can't be parsed. */
fun setFormattedDate(inputDate: String): String {
    val date = parseApiDate(inputDate) ?: return inputDate
    return SimpleDateFormat("dd/MM/yyyy", Locale.US).format(date)
}

/** "2023-10-27" -> "Friday", in the user's language; empty if the input can't be parsed. */
fun setDayFromDate(inputDate: String, locale: Locale = Locale.getDefault()): String {
    val date = parseApiDate(inputDate) ?: return ""
    return SimpleDateFormat("EEEE", locale).format(date)
}
