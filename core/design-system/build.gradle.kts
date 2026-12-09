plugins {
    alias(libs.plugins.pixelbuddy.android.library)
    alias(libs.plugins.pixelbuddy.android.compose)
}

android {
    namespace = "io.github.nobuddyorg.pixelbuddy.core.designsystem"
}

dependencies {
    testImplementation(projects.core.testing)
    implementation(libs.androidx.core.ktx)
    // One launchFirst for Settings, the setup and home (#242).
    implementation(libs.androidx.activity.compose)
    // The moving sky (#81) moves only while the screen is resumed.
    implementation(libs.androidx.lifecycle.runtime.compose)
}
