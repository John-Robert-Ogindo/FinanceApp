// Top-level build file where you can add configuration options common to all sub-projects/modules.
/*plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
}*/

// top-level / build.gradle.kts (Kotlin DSL) - adapt if using Groovy

plugins {
    // Keep your AGP version
    id("com.android.application") version "8.7.2" apply false // 8.13.1
    id("com.android.library") version "8.7.2" apply false
    // Kotlin should be consistent
    id("org.jetbrains.kotlin.android") version "2.1.0" apply false
    // The Compose Plugin version MUST match the Kotlin version
    id("org.jetbrains.kotlin.plugin.compose") version "2.1.0" apply false
    id("org.jetbrains.kotlin.plugin.serialization") version "2.1.0" apply false
    // Hilt MUST be 2.51+ to work with Kotlin 2.1+ and API 35
    id("com.google.dagger.hilt.android") version "2.52" apply false
    id("com.google.gms.google-services") version "4.4.2" apply false
    id("com.google.devtools.ksp") version "2.1.0-1.0.29" apply false
}

