package com.adsama.weatherapp.ui.home

import androidx.compose.runtime.Stable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.adsama.domain.DeleteLocationUseCase
import com.adsama.domain.FetchCurrentLocationUseCase
import com.adsama.domain.FetchCurrentWeatherUseCase
import com.adsama.domain.FetchSaveLocationUseCase
import com.adsama.domain.SearchLocationUseCase
import com.adsama.domain.TimeProvider
import com.adsama.domain.WeatherConstants
import com.adsama.domain.model.Result
import com.adsama.domain.model.WeatherLocation
import com.adsama.domain.model.coordinatesQuery
import com.adsama.weatherapp.ui.mapper.toUiModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
@HiltViewModel
@Stable
class WeatherHomeViewModel @Inject constructor(
    private val searchLocationUseCase: SearchLocationUseCase,
    private val getSavedLocationUseCase: FetchSaveLocationUseCase,
    private val deleteLocationUseCase: DeleteLocationUseCase,
    private val fetchCurrentWeatherUseCase: FetchCurrentWeatherUseCase,
    private val fetchCurrentLocationUseCase: FetchCurrentLocationUseCase,
    private val timeProvider: TimeProvider
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private val _locationEvent = MutableSharedFlow<String>()
    val locationEvent: SharedFlow<String> = _locationEvent.asSharedFlow()

    private val searchQuery = MutableStateFlow("")

    /** When each location was last auto-refreshed in this session, by location id. */
    private val lastAutoRefreshAttempt = mutableMapOf<Long, Long>()
    private var lastSavedLocations: List<WeatherLocation> = emptyList()

    init {
        observeSavedLocations()
        observeSearchQuery()
    }

    private fun observeSavedLocations() {
        getSavedLocationUseCase(Unit)
            .onEach { result ->
                when (result) {
                    is Result.Loading -> _uiState.update { it.copy(isLocalDataLoading = true) }
                    is Result.Success -> {
                        lastSavedLocations = result.data
                        _uiState.update { state ->
                            state.copy(
                                isLocalDataLoading = false,
                                savedLocations = result.data.map { it.toUiModel() }
                            )
                        }
                        autoRefreshStaleLocations(result.data)
                    }

                    is Result.Error -> {
                        _uiState.update {
                            it.copy(
                                isLocalDataLoading = false,
                                error = result.error
                            )
                        }
                    }
                }
            }.launchIn(viewModelScope)
    }

    /**
     * Refreshes locations whose data is older than the threshold. Fresh data (e.g. from a recent
     * background sync) is left alone, so a cold start does no network or database work for it.
     * Each location is attempted at most once per threshold window: a refresh that fails leaves
     * the row stale, and without this guard every other location's save would retry it.
     */
    private fun autoRefreshStaleLocations(locations: List<WeatherLocation>) {
        val now = timeProvider.getCurrentTimeMillis()
        val threshold = WeatherConstants.REFRESH_THRESHOLD_MS
        locations.forEach { location ->
            val isStale = now - location.lastUpdatedEpoch > threshold
            val attemptedRecently =
                lastAutoRefreshAttempt[location.id]?.let { now - it <= threshold } ?: false
            if (isStale && !attemptedRecently) {
                lastAutoRefreshAttempt[location.id] = now
                refreshWeatherForLocation(location)
            }
        }
    }

    fun refreshAllLocations(force: Boolean = false) {
        if (lastSavedLocations.isEmpty()) return

        viewModelScope.launch {
            val currentTime = timeProvider.getCurrentTimeMillis()
            lastSavedLocations.forEach { location ->
                val shouldRefresh =
                    force || (currentTime - location.lastUpdatedEpoch > WeatherConstants.REFRESH_THRESHOLD_MS)
                if (shouldRefresh) {
                    refreshWeatherForLocation(location)
                }
            }
        }
    }

    fun searchLocation(location: String) {
        _uiState.update { it.copy(searchQuery = location) }
        searchQuery.value = location
    }

    /**
     * One request per pause in typing; flatMapLatest cancels the request for an older query, so
     * a slow response can no longer overwrite the suggestions for what the user typed since.
     */
    private fun observeSearchQuery() {
        searchQuery
            .debounce { query -> if (query.isBlank()) 0L else SEARCH_DEBOUNCE_MS }
            .distinctUntilChanged()
            .flatMapLatest { query ->
                if (query.isBlank()) {
                    flowOf(Result.Success(emptyList()))
                } else {
                    searchLocationUseCase(query)
                }
            }
            .onEach { result ->
                when (result) {
                    is Result.Loading -> _uiState.update { it.copy(isSearchLoading = true) }
                    is Result.Success -> {
                        _uiState.update {
                            it.copy(
                                isSearchLoading = false,
                                searchSuggestions = result.data.map { it.toUiModel() }
                            )
                        }
                    }

                    is Result.Error -> {
                        _uiState.update { it.copy(isSearchLoading = false, error = result.error) }
                    }
                }
            }
            .launchIn(viewModelScope)
    }

    fun removeLocationFromSaved(locationId: Long) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLocalDataLoading = true) }

            deleteLocationUseCase(locationId).onEach { result ->
                when (result) {
                    is Result.Success -> {
                        lastAutoRefreshAttempt.remove(locationId)
                        _uiState.update { it.copy(isLocalDataLoading = false) }
                    }

                    is Result.Error -> {
                        _uiState.update {
                            it.copy(
                                isLocalDataLoading = false,
                                error = result.error
                            )
                        }
                    }

                    else -> {}
                }
            }.collect()
        }
    }

    /** Call once the current error has been shown, so it isn't shown again (e.g. on rotation). */
    fun onErrorShown() {
        _uiState.update { it.copy(error = null) }
    }

    fun updateSearchActive(isActive: Boolean) {
        _uiState.update { it.copy(isSearchActive = isActive) }
    }

    fun fetchLocation() {
        viewModelScope.launch {
            _uiState.update { it.copy(isSearchLoading = true) }
            when (val result = fetchCurrentLocationUseCase()) {
                is Result.Success -> {
                    _uiState.update { it.copy(isSearchLoading = false) }
                    val location = result.data
                    _locationEvent.emit("${location.latitude},${location.longitude}")
                }

                is Result.Error -> {
                    _uiState.update { it.copy(isSearchLoading = false, error = result.error) }
                }

                is Result.Loading -> {
                    _uiState.update { it.copy(isSearchLoading = true) }
                }
            }
        }
    }

    fun refreshWeatherForLocation(location: WeatherLocation) {
        _uiState.update { it.copy(refreshingLocationIds = it.refreshingLocationIds + location.id) }

        fetchCurrentWeatherUseCase(
            FetchCurrentWeatherUseCase.Params(
                location.coordinatesQuery,
                forceRefresh = true
            )
        ).onEach { result ->
            when (result) {
                is Result.Loading -> {}
                is Result.Success -> {
                    _uiState.update { it.copy(refreshingLocationIds = it.refreshingLocationIds - location.id) }
                }

                is Result.Error -> {
                    _uiState.update {
                        it.copy(
                            refreshingLocationIds = it.refreshingLocationIds - location.id,
                            error = result.error
                        )
                    }
                }
            }
        }.launchIn(viewModelScope)
    }

    private companion object {
        const val SEARCH_DEBOUNCE_MS = 300L
    }
}
