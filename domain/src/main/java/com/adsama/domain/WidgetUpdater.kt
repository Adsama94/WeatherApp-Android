package com.adsama.domain

/** Asks any home-screen widgets to re-render from the latest cached data. */
interface WidgetUpdater {
    suspend fun updateWidgets()
}
