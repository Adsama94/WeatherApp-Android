import com.android.build.api.dsl.ApplicationExtension
import com.android.build.api.dsl.CommonExtension
import com.android.build.api.dsl.LibraryExtension
import com.android.build.api.dsl.TestExtension

// Top-level build file. Configuration shared by every module lives here, applied according to
// the plugins each module uses, so module build files only declare what is specific to them.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.android.test) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.ksp) apply false
    alias(libs.plugins.dagger.hilt) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.parcelize) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.baselineprofile) apply false
    alias(libs.plugins.kotlin.kover)
}

dependencies {
    kover(project(":app"))
    kover(project(":domain"))
    kover(project(":data"))
    kover(project(":network"))
    kover(project(":database"))
    kover(project(":location"))
    kover(project(":model"))
}

val javaVersion: JavaVersion = JavaVersion.toVersion(libs.versions.javaVersion.get())
val compileSdkVersion = libs.versions.compileSdk.get().toInt()
val minSdkVersion = libs.versions.minSdk.get().toInt()
val targetSdkVersion = libs.versions.targetSdk.get().toInt()

subprojects {
    apply(plugin = "org.jetbrains.kotlinx.kover")

    // Every Android module: application, library and test.
    listOf("com.android.application", "com.android.library", "com.android.test").forEach { id ->
        plugins.withId(id) {
            extensions.configure<CommonExtension>("android") {
                compileSdk = compileSdkVersion
                defaultConfig.minSdk = minSdkVersion
                defaultConfig.testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
                compileOptions.sourceCompatibility = javaVersion
                compileOptions.targetCompatibility = javaVersion
                packaging.resources.excludes += "/META-INF/{AL2.0,LGPL2.1,LICENSE.md,LICENSE-notice.md}"
            }
            addUnitTestDependencies()
        }
    }
    plugins.withId("com.android.application") {
        extensions.configure<ApplicationExtension>("android") {
            defaultConfig.targetSdk = targetSdkVersion
        }
    }
    plugins.withId("com.android.test") {
        extensions.configure<TestExtension>("android") {
            defaultConfig.targetSdk = targetSdkVersion
        }
    }
    plugins.withId("com.android.library") {
        extensions.configure<LibraryExtension>("android") {
            defaultConfig.consumerProguardFiles("consumer-rules.pro")
        }
    }

    // Pure Kotlin/JVM modules (:domain, :data).
    plugins.withId("org.jetbrains.kotlin.jvm") {
        extensions.configure<JavaPluginExtension> {
            sourceCompatibility = javaVersion
            targetCompatibility = javaVersion
        }
        addUnitTestDependencies()
    }

    // Applying the Compose compiler plugin to an Android module turns on Compose.
    plugins.withId("org.jetbrains.kotlin.plugin.compose") {
        extensions.configure<CommonExtension>("android") {
            buildFeatures.compose = true
        }
    }

    // Hilt always runs through KSP with the same runtime and compiler, so a module only applies
    // the Hilt plugin.
    plugins.withId("com.google.dagger.hilt.android") {
        apply(plugin = "com.google.devtools.ksp")
        dependencies {
            "implementation"(libs.dagger.hilt.android)
            "ksp"(libs.dagger.hilt.android.compiler)
        }
    }
}

/** The unit test stack every module with unit tests uses; module-specific test libraries stay in the module. */
fun Project.addUnitTestDependencies() {
    if (!file("src/test").isDirectory) return
    dependencies {
        "testImplementation"(libs.junit)
        "testImplementation"(libs.mockk)
        "testImplementation"(libs.kotlinx.coroutines.test)
    }
}
