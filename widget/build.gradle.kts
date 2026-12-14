plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.dagger.hilt)
}

android {
    namespace = "com.adsama.widget"
}

dependencies {
    implementation(project(":domain"))
    implementation(libs.androidx.glance.appwidget)
}
