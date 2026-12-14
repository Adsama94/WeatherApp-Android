import java.util.Properties

plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.dagger.hilt)
    alias(libs.plugins.kotlin.serialization)
}

// WeatherAPI key, looked up in order: local.properties, Gradle property (e.g. ~/.gradle/gradle.properties
// or -PAPI_KEY=...), then the API_KEY environment variable (for CI).
val weatherApiKey: String = run {
    val localProperties = Properties()
    val localPropertiesFile = rootProject.file("local.properties")
    if (localPropertiesFile.exists()) {
        localPropertiesFile.inputStream().use { localProperties.load(it) }
    }
    localProperties.getProperty("API_KEY")
        ?: providers.gradleProperty("API_KEY").orNull
        ?: providers.environmentVariable("API_KEY").orNull
        ?: "".also {
            logger.warn("API_KEY not set: add API_KEY=<key> to local.properties. API calls will fail.")
        }
}

android {
    namespace = "com.adsama.network"

    defaultConfig {
        buildConfigField("String", "BASE_URL", "\"https://api.weatherapi.com/v1/\"")
        buildConfigField("String", "API_KEY", "\"$weatherApiKey\"")
    }

    buildFeatures {
        buildConfig = true
    }
}

dependencies {
    implementation(project(":domain"))
    implementation(project(":model"))
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.kotlinx.serialization)
    implementation(libs.okhttp.logging.interceptor)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.okhttp.mockwebserver)
}
