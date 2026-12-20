@file:Suppress("UnstableApiUsage")

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)

    repositories {
        maven("https://maven-central.storage-download.googleapis.com/maven2")
        google()
        exclusiveContent {
            forRepository { google() }
            filter {
                includeModule("androidx.compose.animation", "animation-graphics")
                includeModule("androidx.compose.animation", "animation-graphics-android")
            }
        }
        mavenCentral()
        maven { setUrl("https://jitpack.io") }
    }
}

pluginManagement {
    resolutionStrategy.eachPlugin {
        when (requested.id.id) {
            "org.jetbrains.kotlin.plugin.serialization" -> useModule("org.jetbrains.kotlin:kotlin-serialization:${requested.version}")
            "com.google.dagger.hilt.android" -> useModule("com.google.dagger:hilt-android-gradle-plugin:${requested.version}")
            "com.google.devtools.ksp" -> useModule("com.google.devtools.ksp:symbol-processing-gradle-plugin:${requested.version}")
            "org.jetbrains.kotlin.plugin.compose" -> useModule("org.jetbrains.kotlin:compose-compiler-gradle-plugin:${requested.version}")
            "com.google.protobuf" -> useModule("com.google.protobuf:protobuf-gradle-plugin:${requested.version}")
        }
    }
    repositories {
        maven("https://maven-central.storage-download.googleapis.com/maven2")
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

rootProject.name = "Lunera"
include(":app")
include(":canvas")
include(":innertube")
include(":lyrics")
include(":integrations")
include(":artwork")
include(":spine")
include(":hig")
include(":core:playback")
include(":feature:library")
include(":feature:updates")
