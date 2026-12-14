package com.adsama.widget

import android.content.Context
import androidx.glance.appwidget.updateAll
import com.adsama.domain.WidgetUpdater
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

class GlanceWidgetUpdater @Inject constructor(
    @ApplicationContext private val context: Context
) : WidgetUpdater {
    override suspend fun updateWidgets() {
        WeatherWidget().updateAll(context)
    }
}
