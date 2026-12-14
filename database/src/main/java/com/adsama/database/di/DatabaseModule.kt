package com.adsama.database.di

import android.app.Application
import androidx.room.Room
import com.adsama.database.WeatherDatabase
import com.adsama.database.WeatherLocationDAO
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideWeatherLocationDao(weatherDatabase: WeatherDatabase): WeatherLocationDAO {
        return weatherDatabase.weatherLocationDAO()
    }

    @Provides
    @Singleton
    fun provideWeatherDatabase(
        application: Application
    ): WeatherDatabase {
        return Room
            .databaseBuilder(application, WeatherDatabase::class.java, "weather_db")
            // Versions 1-4 predate schema export, so there is nothing to migrate from: reset them.
            // Any later version bump must ship a Migration (or AutoMigration) so users keep their
            // saved locations; Room will fail fast in testing if one is missing.
            .fallbackToDestructiveMigrationFrom(dropAllTables = true, 1, 2, 3, 4)
            .fallbackToDestructiveMigrationOnDowngrade(dropAllTables = true)
            .build()
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class DataSourceModule {
    @dagger.Binds
    @Singleton
    abstract fun bindLocalWeatherDataSource(localWeatherDataSourceImpl: com.adsama.database.LocalWeatherDataSourceImpl): com.adsama.domain.LocalWeatherDataSource
}