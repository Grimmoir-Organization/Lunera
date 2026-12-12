plugins {
    id("com.android.application")
    alias(libs.plugins.compose.compiler)
}
android {
    namespace = "org.grimmoir.lunera"
    compileSdk = 37
    buildToolsVersion = "37.0.0"
    defaultConfig {
        applicationId = "org.grimmoir.lunera"
        minSdk = 26
        targetSdk = 36
        versionCode = 20000
        versionName = "2.0.0"
    }
    buildFeatures { compose = true; buildConfig = true }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
dependencies {
    implementation(libs.activity)
    implementation(libs.compose.foundation)
    implementation(libs.compose.animation)
    implementation(libs.material3)
    implementation(libs.androidx.material.icons.extended.v178)
    implementation(libs.media3)
    implementation(libs.media3.session)
    implementation(libs.guava)
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-core-jvm:1.10.0")
    implementation("org.jetbrains.kotlin:kotlin-stdlib:2.4.20")
    implementation("androidx.compose.ui:ui:1.12.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.10.0")
    implementation("androidx.savedstate:savedstate-ktx:1.4.0")
    implementation("androidx.exifinterface:exifinterface:1.4.1")
    testImplementation(libs.junit)
}
