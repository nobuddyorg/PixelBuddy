plugins {
    alias(libs.plugins.pixelbuddy.android.library)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "io.github.nobuddyorg.pixelbuddy.core.data"
}

dependencies {
    api(projects.core.pixelEngine)
    implementation(projects.core.search)
    implementation(libs.androidx.core.ktx)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.datastore.core)
    implementation(libs.kotlinx.serialization.json)

    // The shared fakes and launcherApp() (#252). :core:testing depends on this module's main code only, so its tests
    // can use it without a cycle.
    testImplementation(projects.core.testing)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.turbine)
    testImplementation(libs.androidx.test.junit)
    testImplementation(libs.robolectric)
}
