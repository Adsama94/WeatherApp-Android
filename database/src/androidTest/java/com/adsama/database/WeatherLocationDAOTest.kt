package com.adsama.database

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.cash.turbine.test
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.Assert.assertNull
import kotlinx.coroutines.flow.first
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WeatherLocationDAOTest {

    private lateinit var database: WeatherDatabase
    private lateinit var dao: WeatherLocationDAO

    @Before
    fun createDb() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, WeatherDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = database.weatherLocationDAO()
    }

    @After
    fun closeDb() {
        database.close()
    }

    private val mockEntity = PersistedWeatherModel(
        locationId = 1,
        lat = 51.5,
        lon = -0.12,
        name = "London",
        region = "City of London",
        country = "UK",
        temp_c = 15.0,
        text = "Cloudy",
        icon = "icon_url",
        date = "2023-10-27",
        lastUpdatedEpoch = 123456789L,
        report = null
    )

    @Test
    fun insertAndGetLocation() = runTest {
        dao.insertLocationInfo(mockEntity)
        assertEquals(mockEntity, dao.findByName("London"))
    }

    @Test
    fun deleteLocation() = runTest {
        dao.insertLocationInfo(mockEntity)
        dao.deleteLocationInfo(mockEntity)
        assertNull(dao.findByName("London"))
    }

    @Test
    fun replaceOnConflict() = runTest {
        dao.insertLocationInfo(mockEntity)
        val updatedEntity = mockEntity.copy(temp_c = 20.0)
        dao.insertLocationInfo(updatedEntity)

        val allLocations = dao.observeSavedLocationSummaries().first()
        assertEquals(1, allLocations.size)
        assertEquals(20.0, allLocations[0].tempC, 0.0)
    }

    @Test
    fun observeLocationsWithFlow() = runTest {
        dao.observeSavedLocationSummaries().test {
            assertTrue(awaitItem().isEmpty())

            dao.insertLocationInfo(mockEntity)
            val listWithOne = awaitItem()
            assertEquals(1, listWithOne.size)
            assertEquals("London", listWithOne[0].name)

            dao.deleteLocationInfo(mockEntity)
            assertTrue(awaitItem().isEmpty())
        }
    }

    @Test
    fun findByNameMatchesNameOrFullLabelIgnoringCase() = runTest {
        dao.insertLocationInfo(mockEntity)

        assertEquals(1L, dao.findByName("london")?.locationId)
        assertEquals(1L, dao.findByName("London, City of London, UK")?.locationId)
        assertEquals(1L, dao.findByName("LONDON, city of london, uk")?.locationId)
        assertNull(dao.findByName("Lond"))
        assertNull(dao.findByName("London, Ontario, Canada"))
    }

    @Test
    fun findByCoordinatesUsesTolerance() = runTest {
        dao.insertLocationInfo(mockEntity) // 51.5, -0.12
        dao.insertLocationInfo(
            mockEntity.copy(locationId = 2, name = "London", region = "Ontario", country = "Canada", lat = 42.98, lon = -81.25)
        )

        assertEquals(1L, dao.findByCoordinates(51.5004, -0.1196, 0.001)?.locationId)
        assertEquals(2L, dao.findByCoordinates(42.98, -81.25, 0.001)?.locationId)
        assertNull(dao.findByCoordinates(51.51, -0.12, 0.001))
    }

    @Test
    fun summariesReflectSavedRows() = runTest {
        dao.insertLocationInfo(mockEntity)

        val summary = dao.observeSavedLocationSummaries().first().single()

        assertEquals(mockEntity.name, summary.name)
        assertEquals(mockEntity.lastUpdatedEpoch, summary.lastUpdatedEpoch)
    }
}
