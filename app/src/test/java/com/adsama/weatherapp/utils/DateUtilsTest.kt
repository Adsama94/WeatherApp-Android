package com.adsama.weatherapp.utils

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.text.DateFormatSymbols
import java.util.Calendar
import java.util.Locale

class DateUtilsTest {

    private lateinit var originalLocale: Locale
    private val thai = Locale.forLanguageTag("th-TH")

    @Before
    fun saveLocale() {
        originalLocale = Locale.getDefault()
    }

    @After
    fun restoreLocale() {
        Locale.setDefault(originalLocale)
    }

    @Test
    fun `formats an API date`() {
        Locale.setDefault(Locale.US)
        assertEquals("27/10/2023", setFormattedDate("2023-10-27"))
        assertEquals("Friday", setDayFromDate("2023-10-27"))
    }

    @Test
    fun `weekday is correct in a locale with a non-Gregorian calendar`() {
        // th_TH defaults to the Buddhist calendar; parsing with it shifted the year by 543.
        Locale.setDefault(thai)
        val thaiFriday = DateFormatSymbols(thai).weekdays[Calendar.FRIDAY]

        assertEquals(thaiFriday, setDayFromDate("2023-10-27"))
        assertEquals("27/10/2023", setFormattedDate("2023-10-27"))
    }

    @Test
    fun `unparseable input falls back instead of returning error text`() {
        assertEquals("not-a-date", setFormattedDate("not-a-date"))
        assertEquals("", setDayFromDate("not-a-date"))
    }
}
