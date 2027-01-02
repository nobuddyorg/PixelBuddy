plugins {
    alias(libs.plugins.pixelbuddy.android.library)
    alias(libs.plugins.pixelbuddy.android.compose)
}

// The alphabet beside home's lists and the settings' (#385). A module of its own: it needs the settings' types, which
// :core:design-system does without.
android {
    namespace = "io.github.nobuddyorg.pixelbuddy.core.rail"
}

dependencies {
    testImplementation(projects.core.testing)
    implementation(projects.core.designSystem)
    implementation(projects.core.data)
}
