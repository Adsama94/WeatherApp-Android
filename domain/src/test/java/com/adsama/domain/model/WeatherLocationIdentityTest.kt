package com.adsama.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherLocationIdentityTest {

    private val londonUk = WeatherLocation(
        name = "London",
        region = "City of London",
        country = "UK",
        latitude = 51.52,
        longitude = -0.11
    )
    private val londonOntario = WeatherLocation(
        name = "London",
        region = "Ontario",
        country = "Canada",
        latitude = 42.98,
        longitude = -81.25
    )

    @Test
    fun `coordinatesQuery is lat comma lon`() {
        assertEquals("51.52,-0.11", londonUk.coordinatesQuery)
    }

    @Test
    fun `places with the same name but different coordinates are different`() {
        assertFalse(londonUk.isSamePlaceAs(londonOntario))
    }

    @Test
    fun `same coordinates within epsilon are the same place regardless of name`() {
        val nearlySame = londonUk.copy(name = "Renamed", latitude = 51.5205, longitude = -0.1104)
        assertTrue(londonUk.isSamePlaceAs(nearlySame))
    }
}
