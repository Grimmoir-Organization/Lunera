plugins { id("kotlin") }

kotlin { jvmToolchain(21) }

dependencies {
    testImplementation(libs.junit)
    testImplementation(project(":core:playback"))
}
