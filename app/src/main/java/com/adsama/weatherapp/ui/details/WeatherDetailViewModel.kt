package com.adsama.weatherapp.ui.details

import androidx.compose.runtime.Stable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.adsama.domain.DeleteLocationUseCase
import com.adsama.domain.FetchCurrentWeatherUseCase
import com.adsama.domain.FetchSaveLocationUseCase
import com.adsama.domain.SaveLocationUseCase
import com.adsama.domain.TimeProvider
import com.adsama.domain.model.Result
import com.adsama.domain.model.WeatherLocation
import com.adsama.domain.model.WeatherReport
import com.adsama.domain.model.isSamePlaceAs
import com.adsama.weatherapp.ui.mapper.toDetailUiModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
@Stable
class WeatherDetailViewModel @Inject constructor(
    private val fetchCurrentWeatherUseCase: FetchCurrentWeatherUseCase,
    private val getSavedLocationUseCase: FetchSaveLocationUseCase,
    private val saveLocationUseCase: SaveLocationUseCase,
    private val deleteLocationUseCase: DeleteLocationUseCase,
    private val timeProvider: TimeProvider,
) : ViewModel() {

    private val _uiState = MutableStateFlow(DetailUiState())
    val uiState: StateFlow<DetailUiState> = _uiState.asStateFlow()

    private var currentReport: WeatherReport? = null
    private var savedLocations: List<WeatherLocation> = emptyList()

    init {
        observeSavedLocations()
    }

    private fun observeSavedLocations() {
        getSavedLocationUseCase(Unit).onEach { result ->
            when (result) {
                is Result.Success -> {
                    savedLocations = result.data
                    checkIfLocationIsSaved()
                }

                else -> {}
            }
        }.launchIn(viewModelScope)
    }

    fun getForecastData(location: String) {
        fetchCurrentWeatherUseCase(
            FetchCurrentWeatherUseCase.Params(
                location,
                forceRefresh = false
            )
        ).onEach { result ->
            when (result) {
                is Result.Loading -> _uiState.update { it.copy(isLoading = true, error = null) }
                is Result.Success -> {
                    currentReport = result.data
                    _uiState.update {
                        it.copy(
                            weather = result.data.toDetailUiModel(
                                nowEpochSeconds = timeProvider.getCurrentTimeMillis() / 1000
                            ),
                            isLoading = false,
                            error = null
                        )
                    }
                    checkIfLocationIsSaved()
                }

                is Result.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            error = result.error
                        )
                    }
                }
            }
        }.launchIn(viewModelScope)
    }

    fun saveLocationData() {
        val report = currentReport ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            // Save with the conditions already on screen; otherwise the home list shows 0°C and
            // treats the place as stale (lastUpdatedEpoch = 0) until its first refresh.
            val locationToSave = report.location.copy(
                temperature = report.current.tempC,
                conditionText = report.current.conditionText,
                conditionIcon = report.current.conditionIcon,
                lastUpdatedEpoch = timeProvider.getCurrentTimeMillis(),
                report = report
            )
            saveLocationUseCase(locationToSave).onEach { result ->
                when (result) {
                    is Result.Success -> {
                        _uiState.update { it.copy(isLoading = false) }
                    }

                    is Result.Error -> {
                        _uiState.update { it.copy(isLoading = false, error = result.error) }
                    }

                    else -> {}
                }
            }.collect()
        }
    }

    /** Call once a transient error (e.g. a failed save) has been shown to the user. */
    fun onErrorShown() {
        _uiState.update { it.copy(error = null) }
    }

    private fun checkIfLocationIsSaved() {
        val location = currentReport?.location ?: return
        val isSaved = savedLocations.any { it.isSamePlaceAs(location) }
        _uiState.update { it.copy(isPersisted = isSaved) }
    }

    fun removeLocationFromSaved() {
        val location = currentReport?.location ?: return
        val locationToDelete = savedLocations.find { it.isSamePlaceAs(location) } ?: return

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            deleteLocationUseCase(locationToDelete.id).onEach { result ->
                when (result) {
                    is Result.Success -> {
                        _uiState.update { it.copy(isLoading = false, isPersisted = false) }
                    }

                    is Result.Error -> {
                        _uiState.update { it.copy(isLoading = false, error = result.error) }
                    }

                    else -> {}
                }
            }.collect()
        }
    }
}
