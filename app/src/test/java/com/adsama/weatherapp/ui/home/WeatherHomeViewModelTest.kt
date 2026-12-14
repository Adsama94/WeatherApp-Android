package com.adsama.weatherapp.ui.home

import app.cash.turbine.test
import com.adsama.domain.DeleteLocationUseCase
import com.adsama.domain.FetchCurrentLocationUseCase
import com.adsama.domain.FetchCurrentWeatherUseCase
import com.adsama.domain.FetchSaveLocationUseCase
import com.adsama.domain.SearchLocationUseCase
import com.adsama.domain.TimeProvider
import com.adsama.domain.model.DomainError
import com.adsama.domain.model.Result
import com.adsama.domain.model.WeatherLocation
import io.mockk.coEvery
import io.mockk.every
import io.mockk.verify
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalCoroutinesApi::class)
class WeatherHomeViewModelTest {

    private val searchLocationUseCase = mockk<SearchLocationUseCase>(relaxed = true)
    private val getSavedLocationUseCase = mockk<FetchSaveLocationUseCase>(relaxed = true)
    private val deleteLocationUseCase = mockk<DeleteLocationUseCase>(relaxed = true)
    private val fetchCurrentWeatherUseCase = mockk<FetchCurrentWeatherUseCase>(relaxed = true)
    private val fetchCurrentLocationUseCase = mockk<FetchCurrentLocationUseCase>(relaxed = true)
    private val timeProvider = object : TimeProvider {
        override fun getCurrentTimeMillis(): Long = 1_700_000_000_000L
    }

    private lateinit var viewModel: WeatherHomeViewModel
    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        every { getSavedLocationUseCase(Unit) } returns flowOf(Result.Success(emptyList()))

        viewModel = WeatherHomeViewModel(
            searchLocationUseCase,
            getSavedLocationUseCase,
            deleteLocationUseCase,
            fetchCurrentWeatherUseCase,
            fetchCurrentLocationUseCase,
            timeProvider
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `init should observe saved locations`() = runTest {
        val locations = listOf(
            WeatherLocation(1, "London", "", "", 0.0, 0.0, lastUpdatedEpoch = 0L)
        )
        every { getSavedLocationUseCase(Unit) } returns flowOf(Result.Success(locations))

        viewModel = WeatherHomeViewModel(
            searchLocationUseCase,
            getSavedLocationUseCase,
            deleteLocationUseCase,
            fetchCurrentWeatherUseCase,
            fetchCurrentLocationUseCase,
            timeProvider
        )

        advanceTimeBy(300.milliseconds)
        runCurrent()

        val state = viewModel.uiState.value
        assertEquals(1, state.savedLocations.size)
        assertEquals("London", state.savedLocations[0].name)
    }

    private fun createViewModel() = WeatherHomeViewModel(
        searchLocationUseCase,
        getSavedLocationUseCase,
        deleteLocationUseCase,
        fetchCurrentWeatherUseCase,
        fetchCurrentLocationUseCase,
        timeProvider
    )

    @Test
    fun `startup does not refresh locations that are still fresh`() = runTest {
        val freshEpoch = timeProvider.getCurrentTimeMillis() - 60_000 // synced a minute ago
        val fresh = WeatherLocation(1, "London", "", "", 51.5, -0.1, lastUpdatedEpoch = freshEpoch)
        every { getSavedLocationUseCase(Unit) } returns flowOf(Result.Success(listOf(fresh)))

        createViewModel()
        advanceUntilIdle()

        verify(exactly = 0) { fetchCurrentWeatherUseCase(any()) }
    }

    @Test
    fun `startup refreshes stale locations by coordinates`() = runTest {
        val stale = WeatherLocation(1, "London", "", "", 51.5, -0.1, lastUpdatedEpoch = 0L)
        every { getSavedLocationUseCase(Unit) } returns flowOf(Result.Success(listOf(stale)))

        createViewModel()
        advanceUntilIdle()

        verify(exactly = 1) {
            fetchCurrentWeatherUseCase(FetchCurrentWeatherUseCase.Params("51.5,-0.1", forceRefresh = true))
        }
    }

    @Test
    fun `a failed refresh is not retried by every later list emission`() = runTest {
        val stale = WeatherLocation(1, "London", "", "", 51.5, -0.1, lastUpdatedEpoch = 0L)
        val other = WeatherLocation(2, "Paris", "", "", 48.9, 2.4, lastUpdatedEpoch = 0L)
        // Each save of another location re-emits the list while London is still stale.
        every { getSavedLocationUseCase(Unit) } returns flowOf(
            Result.Success(listOf(stale, other)),
            Result.Success(listOf(stale, other.copy(lastUpdatedEpoch = timeProvider.getCurrentTimeMillis()))),
            Result.Success(listOf(stale, other.copy(lastUpdatedEpoch = timeProvider.getCurrentTimeMillis())))
        )
        every { fetchCurrentWeatherUseCase(any()) } returns
            flowOf(Result.Error(DomainError.NetworkError("offline")))

        createViewModel()
        advanceUntilIdle()

        verify(exactly = 1) {
            fetchCurrentWeatherUseCase(FetchCurrentWeatherUseCase.Params("51.5,-0.1", forceRefresh = true))
        }
    }

    @Test
    fun `searchLocation should update suggestions when successful`() = runTest {
        val query = "New York"
        val suggestions = listOf(
            WeatherLocation(2, "New York", "NY", "USA", 40.7, -74.0)
        )
        every { searchLocationUseCase(query) } returns flowOf(Result.Success(suggestions))

        viewModel.searchLocation(query)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(1, state.searchSuggestions.size)
        assertEquals("New York", state.searchSuggestions[0].name)
    }

    @Test
    fun `searchLocation should update error when it fails`() = runTest {
        val query = "Unknown"
        val error = DomainError.NetworkError("No connection")
        every { searchLocationUseCase(query) } returns flowOf(Result.Error(error))

        viewModel.searchLocation(query)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(error, state.error)
    }

    @Test
    fun `searchLocation should debounce fast typing into one request`() = runTest {
        every { searchLocationUseCase(any()) } returns flowOf(Result.Success(emptyList()))

        viewModel.searchLocation("L")
        advanceTimeBy(100.milliseconds)
        viewModel.searchLocation("Lo")
        advanceTimeBy(100.milliseconds)
        viewModel.searchLocation("Lon")
        advanceUntilIdle()

        verify(exactly = 0) { searchLocationUseCase("L") }
        verify(exactly = 0) { searchLocationUseCase("Lo") }
        verify(exactly = 1) { searchLocationUseCase("Lon") }
    }

    @Test
    fun `searchLocation should drop a stale response for an older query`() = runTest {
        val stale = listOf(WeatherLocation(1, "Long Beach", "CA", "USA", 33.7, -118.1))
        val fresh = listOf(WeatherLocation(2, "London", "City of London", "UK", 51.5, -0.1))
        every { searchLocationUseCase("Lon") } returns flow {
            delay(5_000) // slow network
            emit(Result.Success(stale))
        }
        every { searchLocationUseCase("London") } returns flowOf(Result.Success(fresh))

        viewModel.searchLocation("Lon")
        advanceTimeBy(400.milliseconds) // past the debounce: the slow request is in flight
        viewModel.searchLocation("London")
        advanceUntilIdle()

        assertEquals(listOf("London"), viewModel.uiState.value.searchSuggestions.map { it.name })
    }

    @Test
    fun `clearing the query clears suggestions without a request`() = runTest {
        val suggestions = listOf(WeatherLocation(2, "New York", "NY", "USA", 40.7, -74.0))
        every { searchLocationUseCase("New York") } returns flowOf(Result.Success(suggestions))
        viewModel.searchLocation("New York")
        advanceUntilIdle()

        viewModel.searchLocation("  ")
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.searchSuggestions.isEmpty())
        verify(exactly = 0) { searchLocationUseCase("  ") }
    }

    @Test
    fun `onErrorShown clears the error so it is not shown again`() = runTest {
        every { searchLocationUseCase("Unknown") } returns
            flowOf(Result.Error(DomainError.NetworkError("No connection")))
        viewModel.searchLocation("Unknown")
        advanceUntilIdle()

        viewModel.onErrorShown()

        assertEquals(null, viewModel.uiState.value.error)
    }

    @Test
    fun `fetchLocation should emit location event on success`() = runTest {
        val mockLocation = WeatherLocation(3, "Current", "", "", 51.5, -0.12)
        coEvery { fetchCurrentLocationUseCase() } returns Result.Success(mockLocation)

        viewModel.locationEvent.test {
            viewModel.fetchLocation()
            runCurrent()
            assertEquals("51.5,-0.12", awaitItem())
        }
    }

    @Test
    fun `updateSearchActive should update uiState`() = runTest {
        viewModel.updateSearchActive(true)
        runCurrent()
        assertTrue(viewModel.uiState.value.isSearchActive)

        viewModel.updateSearchActive(false)
        runCurrent()
        assertTrue(!viewModel.uiState.value.isSearchActive)
    }
}
