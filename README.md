# WeatherApp-Android

[![CI](https://github.com/Adsama94/WeatherApp-Android/actions/workflows/ci.yml/badge.svg)](https://github.com/Adsama94/WeatherApp-Android/actions/workflows/ci.yml)

A modern, clean, and feature-rich Android Weather application built with Kotlin and Jetpack Compose.
This project follows **Clean Architecture** principles and is structured into multiple modules to
ensure scalability, high testability, and long-term maintainability.

## 🚀 Features

- **Real-time Weather**: Get current weather, hourly forecast, and 5-day daily forecast for any
  location.
- **Smart Search**: Autocomplete search suggestions to quickly find cities across the globe.
- **Current Location**: Automatic weather detection based on your device's GPS coordinates.
- **Persistent Favorites**: Save your favorite locations for quick access, with offline caching
  support.
- **Smart Refresh**: Optimized "Smart Pull-to-Refresh" that respects a 5-minute threshold to reduce
  unnecessary API calls while keeping data fresh.
- **Home Screen Widget**: A Glance widget showing a saved location's weather, refreshed in the
  background every 6 hours by WorkManager or on demand with its refresh button.
- **Modern UI**: Fully built with Jetpack Compose and Material 3, supporting both Dark and Light
  themes.
- **Deterministic Architecture**: Injected Dispatcher and Time providers so time- and
  thread-dependent code can be tested without real delays.

## 🏆 Quality & Testing

Every change must pass `./gradlew check`, which runs unit tests, static analysis, Android lint and a
minimum-coverage rule. Merged line coverage across all modules is about 48%; the build fails below 45%.
Compose and Glance UI is exercised by instrumented tests, which this number doesn't include.

- **Unit Tests**: ViewModels, UseCases, Mappers, Repositories and the sync worker, using **MockK**.
- **Flow Testing**: Complex asynchronous streams verified using **Turbine**.
- **Integration Tests**: Network layer verified against a local **MockWebServer**.
- **UI Tests**: Instrumented tests for Compose screens and components on real devices/emulators.
- **Database Tests**: Instrumented Room DAO tests using in-memory databases.

## 🏗️ Architecture

The project is designed using **Clean Architecture** and **MVVM** patterns, separated into clear
layers through a multi-module setup:

- **`:app`**: The UI layer containing Jetpack Compose screens, ViewModels, and Dependency Injection setup.
- **`:domain`**: The core business logic containing UseCases, Domain Models, and Repository interfaces. Includes `DispatcherProvider` and `TimeProvider` abstractions for deterministic execution.
- **`:data`**: The orchestration layer that implements repositories and coordinates between local and remote data sources.
- **`:network`**: Remote data source implementation using Retrofit, featuring custom call adapters for robust error handling.
- **`:database`**: Local persistence layer using Room Database and TypeConverters.
- **`:location`**: Device-specific location services using FusedLocationProvider.
- **`:model`**: Shared data transfer objects (DTOs) used for API communication.
- **`:sync`**: Periodic background refresh of saved locations with WorkManager.
- **`:widget`**: The Glance home screen widget.
- **`:baselineprofile`**: Generates the baseline and startup profiles that speed up app launch.

## 🛠️ Tech Stack

- **Language**: [Kotlin](https://kotlinlang.org/)
- **UI Framework**: [Jetpack Compose](https://developer.android.com/jetpack/compose) with Material 3
- **Dependency Injection**: [Hilt](https://dagger.dev/hilt/)
- **Networking**: [Retrofit](https://square.github.io/retrofit/) & [OkHttp](https://square.github.io/okhttp/)
- **Images**: [Coil](https://coil-kt.github.io/coil/)
- **Background Work**: [WorkManager](https://developer.android.com/topic/libraries/architecture/workmanager)
- **Widget**: [Jetpack Glance](https://developer.android.com/develop/ui/compose/glance)
- **Testing**: [MockK](https://mockk.io/), [Turbine](https://github.com/cashapp/turbine), [MockWebServer](https://github.com/square/okhttp/tree/master/mockwebserver)
- **Coverage**: [Kotlin Kover](https://github.com/Kotlin/kotlinx-kover)
- **Static Analysis**: [detekt](https://detekt.dev/) with ktlint rules, and Android lint
- **Local Database**: [Room](https://developer.android.com/training/data-storage/room)
- **Serialization**: [Kotlinx Serialization](https://github.com/Kotlin/kotlinx.serialization)
- **Async & Flow**: [Coroutines](https://kotlinlang.org/docs/coroutines-overview.html) & [Flow](https://kotlinlang.org/docs/flow.html)

## 🚦 Getting Started

### Setup

1. Clone the repository.
2. Obtain an API key from [WeatherAPI](https://www.weatherapi.com).
3. Add your API key to `local.properties`:
   ```properties
   API_KEY=your_api_key_here
   ```
   The build also accepts a Gradle property (`-PAPI_KEY=...` or `~/.gradle/gradle.properties`)
   or an `API_KEY` environment variable, which is handy for CI.

### Quality checks

CI runs this on every pull request and every push to `main`. Run it locally before pushing:
```bash
./gradlew check
```
This runs:
- **Unit tests** in every module.
- **detekt** with ktlint formatting rules (`config/detekt/detekt.yml`, `.editorconfig`). Fix formatting
  automatically with `./gradlew detekt -PdetektAutoCorrect`. Existing findings that still need refactoring
  are listed in each module's `detekt-baseline.xml`.
- **Android lint** in every module, with warnings treated as errors.
- **Kover**: merged line coverage of the debug unit tests must stay at or above 45%. For a report, run
  `./gradlew koverHtmlReportCoverage` and open `build/reports/kover/htmlCoverage/index.html`.

To run instrumented UI and Database tests (requires a connected device/emulator):
```bash
./gradlew connectedDebugAndroidTest -Pandroid.injected.androidTest.leaveApksInstalledAfterRun=true
```
Without that property, Gradle uninstalls the app when the run ends, which deletes its saved locations.

To regenerate the baseline and startup profiles (requires a connected device on API 33+, or a rooted one on API 28+):
```bash
./gradlew :app:generateBaselineProfile -Pandroid.injected.androidTest.leaveApksInstalledAfterRun=true
```

---
*Developed as a showcase for professional Android engineering standards.*
