package com.adsama.weatherapp

import android.app.Application
import android.util.Log
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.adsama.domain.SyncManager
import com.adsama.domain.WeatherDataSource
import com.adsama.domain.WidgetUpdater
import com.adsama.domain.model.Result
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.onEach
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration.Companion.milliseconds

@HiltAndroidApp
class WeatherApplication : Application(), Configuration.Provider {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    @Inject
    lateinit var syncManager: SyncManager

    @Inject
    lateinit var weatherDataSource: WeatherDataSource

    @Inject
    lateinit var widgetUpdater: WidgetUpdater

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()
        syncManager.schedulePeriodicSync()
        keepWidgetInSyncWithSavedLocations()
    }

    /**
     * Saving, deleting or refreshing a location in the app writes to the database; push those
     * changes to the widget. Debounced so a refresh of N locations causes one widget update:
     * background sync refreshes locations one by one, ~1-1.5s apart, so the window must be
     * longer than that gap.
     */
    @OptIn(FlowPreview::class)
    private fun keepWidgetInSyncWithSavedLocations() {
        weatherDataSource.getAllSavedLocations()
            .mapNotNull { (it as? Result.Success)?.data }
            .distinctUntilChanged()
            .debounce(WIDGET_UPDATE_DEBOUNCE_MS.milliseconds)
            .onEach {
                // Best effort: a widget that fails to redraw must not crash the app.
                @Suppress("TooGenericExceptionCaught")
                try {
                    widgetUpdater.updateWidgets()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to update widgets", e)
                }
            }
            .launchIn(applicationScope)
    }

    private companion object {
        const val TAG = "WeatherApplication"
        const val WIDGET_UPDATE_DEBOUNCE_MS = 3_000L
    }
}
