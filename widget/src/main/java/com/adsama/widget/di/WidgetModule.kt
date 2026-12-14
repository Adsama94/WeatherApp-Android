package com.adsama.widget.di

import com.adsama.domain.WidgetUpdater
import com.adsama.widget.GlanceWidgetUpdater
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class WidgetModule {
    @Binds
    @Singleton
    abstract fun bindWidgetUpdater(glanceWidgetUpdater: GlanceWidgetUpdater): WidgetUpdater
}
