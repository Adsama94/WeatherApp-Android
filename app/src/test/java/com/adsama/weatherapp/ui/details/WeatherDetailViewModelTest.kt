package com.adsama.weatherapp.ui.details

import com.adsama.domain.DeleteLocationUseCase
import com.adsama.domain.DispatcherProvider
import com.adsama.domain.FetchCurrentWeatherUseCase
import com.adsama.domain.FetchSaveLocationUseCase
import com.adsama.domain.SaveLocationUseCase
import com.adsama.domain.TimeProvider
import com.adsama.domain.model.CurrentWeather
import com.adsama.domain.model.DomainError
import com.adsama.domain.model.Result
import com.adsama.domain.model.WeatherLocation
import com.adsama.domain.model.WeatherReport
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class WeatherDetailViewModelTest {

    private val fetchCurrentWeatherUseCase = mockk<FetchCurrentWeatherUseCase>(relaxed = true)
    private val getSavedLocationUseCase = mockk<FetchSaveLocationUseCase>(relaxed = true)
    private val saveLocationUseCase = mockk<SaveLocationUseCase>(relaxed = true)
    private val deleteLocationUseCase = mockk<DeleteLocationUseCase>(relaxed = true)
    private val timeProvider = object : TimeProvider {
        override fun getCurrentTimeMillis(): Long = NOW_MILLIS
    }

    private lateinit var viewModel: WeatherDetailViewModel
    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        every { getSavedLocationUseCase(Unit) } returns flowOf(Result.Success(emptyList()))

        viewModel = WeatherDetailViewModel(
            fetchCurrentWeatherUseCase,
            getSavedLocationUseCase,
            saveLocationUseCase,
            deleteLocationUseCase,
            timeProvider
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `getForecastData should update uiState with weather data on success`() = runTest {
        val locationName = "London"
        val mockLocation = WeatherLocation(
            name = "London",
            region = "",
            country = "",
            latitude = 0.0,
            longitude = 0.0
        )
        val mockReport = WeatherReport(
            location = mockLocation,
            current = CurrentWeather(20.0, 19.0, "Sunny", "", 10.0, "N", 0.0, 5.0),
            forecast = emptyList(),
            alerts = emptyList()
        )
        every { fetchCurrentWeatherUseCase(any()) } returns flowOf(
            Result.Loading(),
            Result.Success(mockReport)
        )

        viewModel.getForecastData(locationName)
        runCurrent()

        val state = viewModel.uiState.value
        assertEquals("London", state.weather?.locationName)
        assertEquals("20°", state.weather?.currentTemp)
        assertTrue(!state.isLoading)
    }

    @Test
    fun `getForecastData should update uiState with error on failure`() = runTest {
        val locationName = "Invalid"
        val error = DomainError.ApiError(404, "Not Found")
        every { fetchCurrentWeatherUseCase(any()) } returns flowOf(
            Result.Loading(),
            Result.Error(error)
        )

        viewModel.getForecastData(locationName)
        runCurrent()

        val state = viewModel.uiState.value
        assertEquals(error, state.error)
        assertTrue(!state.isLoading)
    }

    @Test
    fun `a successful reload clears a previous error`() = runTest {
        val mockReport = WeatherReport(
            location = WeatherLocation(name = "London", region = "", country = "", latitude = 0.0, longitude = 0.0),
            current = CurrentWeather(20.0, 19.0, "Sunny", "", 10.0, "N", 0.0, 5.0),
            forecast = emptyList(),
            alerts = emptyList()
        )
        every { fetchCurrentWeatherUseCase(any()) } returnsMany listOf(
            flowOf(Result.Loading(), Result.Error(DomainError.NetworkError("offline"))),
            flowOf(Result.Loading(), Result.Success(mockReport))
        )

        viewModel.getForecastData("London")
        runCurrent()
        viewModel.getForecastData("London")
        runCurrent()

        val state = viewModel.uiState.value
        assertEquals(null, state.error)
        assertEquals("London", state.weather?.locationName)
    }

    @Test
    fun `onErrorShown clears the error`() = runTest {
        every { fetchCurrentWeatherUseCase(any()) } returns flowOf(
            Result.Error(DomainError.ApiError(404, "Not Found"))
        )
        viewModel.getForecastData("Invalid")
        runCurrent()

        viewModel.onErrorShown()

        assertEquals(null, viewModel.uiState.value.error)
    }

    @Test
    fun `saveLocationData should transition through loading and success`() = runTest {
        val mockLocation = WeatherLocation(
            name = "London",
            region = "",
            country = "",
            latitude = 0.0,
            longitude = 0.0
        )
        val mockReport = WeatherReport(
            location = mockLocation,
            current = CurrentWeather(20.0, 19.0, "Sunny", "", 10.0, "N", 0.0, 5.0),
            forecast = emptyList(),
            alerts = emptyList()
        )
        every { fetchCurrentWeatherUseCase(any()) } returns flowOf(Result.Success(mockReport))
        coEvery { saveLocationUseCase(any()) } returns flowOf(
            Result.Loading(),
            Result.Success(Unit)
        )

        viewModel.getForecastData("London")
        runCurrent()

        viewModel.saveLocationData()
        runCurrent()

        val state = viewModel.uiState.value
        assertTrue(!state.isLoading)
    }

    @Test
    fun `saveLocationData saves the current conditions and timestamp`() = runTest {
        val mockReport = WeatherReport(
            location = WeatherLocation(name = "London", region = "", country = "", latitude = 51.5, longitude = -0.1),
            current = CurrentWeather(20.0, 19.0, "Sunny", "//icon.png", 10.0, "N", 0.0, 5.0),
            forecast = emptyList(),
            alerts = emptyList()
        )
        every { fetchCurrentWeatherUseCase(any()) } returns flowOf(Result.Success(mockReport))
        val saved = slot<WeatherLocation>()
        every { saveLocationUseCase(capture(saved)) } returns flowOf(Result.Success(Unit))

        viewModel.getForecastData("London")
        runCurrent()
        viewModel.saveLocationData()
        runCurrent()

        assertEquals(20.0, saved.captured.temperature)
        assertEquals("Sunny", saved.captured.conditionText)
        assertEquals("//icon.png", saved.captured.conditionIcon)
        assertEquals(NOW_MILLIS, saved.captured.lastUpdatedEpoch)
        assertEquals(mockReport, saved.captured.report)
    }

    @Test
    fun `checkIfLocationIsSaved should update isPersisted correctly`() = runTest {
        val locationName = "London"
        val mockLocation = WeatherLocation(
            name = "London",
            region = "",
            country = "",
            latitude = 0.0,
            longitude = 0.0
        )
        val mockReport = WeatherReport(
            location = mockLocation,
            current = CurrentWeather(20.0, 19.0, "Sunny", "", 10.0, "N", 0.0, 5.0),
            forecast = emptyList(),
            alerts = emptyList()
        )

        every { getSavedLocationUseCase(Unit) } returns flowOf(Result.Success(listOf(mockLocation)))

        viewModel = WeatherDetailViewModel(
            fetchCurrentWeatherUseCase,
            getSavedLocationUseCase,
            saveLocationUseCase,
            deleteLocationUseCase,
            timeProvider
        )

        every { fetchCurrentWeatherUseCase(any()) } returns flowOf(Result.Success(mockReport))

        viewModel.getForecastData(locationName)
        runCurrent()
        testDispatcher.scheduler.advanceUntilIdle()

        assertTrue(viewModel.uiState.value.isPersisted)
    }

    private companion object {
        const val NOW_MILLIS = 1_700_000_000_000L
    }
}
