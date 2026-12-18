plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.dagger.hilt)
}

android {
    namespace = "com.adsama.location"
}

dependencies {
    implementation(project(":domain"))
    implementation(libs.playservices.location)
}
