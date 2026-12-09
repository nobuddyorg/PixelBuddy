plugins {
    alias(libs.plugins.pixelbuddy.android.library)
    alias(libs.plugins.pixelbuddy.android.compose)
}

// Test code the modules share (#252), consumed with testImplementation(projects.core.testing). It is left out of the
// kover(...) list in the root build file: helpers and fakes aren't code under test.
android {
    namespace = "io.github.nobuddyorg.pixelbuddy.core.testing"
    // All of this module is test code, so the test-only APIs it calls (LifecycleRegistry.createUnsafe) are fine here.
    lint {
        disable += "VisibleForTests"
    }
}

dependencies {
    api(projects.core.data)
    api(libs.compose.ui.test.junit4)
    api(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.kotlin.test)
}
