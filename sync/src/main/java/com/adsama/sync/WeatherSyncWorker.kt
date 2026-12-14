package com.adsama.sync

import android.content.Context
import android.util.Log
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.adsama.domain.DispatcherProvider
import com.adsama.domain.WeatherDataSource
import com.adsama.domain.WidgetUpdater
import com.adsama.domain.model.coordinatesQuery
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException
import com.adsama.domain.model.Result as DomainResult

@HiltWorker
class WeatherSyncWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val weatherDataSource: WeatherDataSource,
    private val dispatcherProvider: DispatcherProvider,
    private val widgetUpdater: WidgetUpdater
) : CoroutineWorker(appContext, workerParams) {

    // `Result` below is ListenableWorker.Result; the domain type is aliased to DomainResult.
    override suspend fun doWork(): Result = withContext(dispatcherProvider.io) {
        // Any unexpected failure is logged and reported to WorkManager instead of crashing the worker.
        @Suppress("TooGenericExceptionCaught")
        try {
            val savedLocations = weatherDataSource.getAllSavedLocations()
                .first { it !is DomainResult.Loading }

            if (savedLocations !is DomainResult.Success) {
                // Couldn't read the local DB; try again later.
                return@withContext Result.retry()
            }

            // getForecast also updates the cached copy of each saved location.
            val refreshResults = savedLocations.data.map { location ->
                weatherDataSource.getForecast(location.coordinatesQuery)
            }

            // The widget has no periodic update of its own; refresh it with whatever changed.
            widgetUpdater.updateWidgets()

            val allFailed = refreshResults.isNotEmpty() &&
                refreshResults.all { it is DomainResult.Error }
            // Partial success is still success: the next periodic run retries the rest.
            if (allFailed) Result.retry() else Result.success()
        } catch (e: CancellationException) {
            throw e // let WorkManager see the cancellation instead of reporting failure
        } catch (e: Exception) {
            Log.e(TAG, "Weather sync failed", e)
            Result.failure()
        }
    }

    private companion object {
        const val TAG = "WeatherSyncWorker"
    }
}
