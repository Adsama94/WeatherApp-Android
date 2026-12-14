plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.parcelize)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.adsama.model"
}

dependencies {
    implementation(libs.kotlinx.serialization.json)
}
