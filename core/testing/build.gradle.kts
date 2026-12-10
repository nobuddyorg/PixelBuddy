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
    // Gives the Compose test libraries their versions also in modules without Compose (core:data's tests).
    api(platform(libs.compose.bom))
    api(libs.compose.ui.test.junit4)
    api(libs.androidx.lifecycle.runtime.compose)
    // The fakes' flows (MutableStateFlow, MutableSharedFlow) are part of what they offer.
    api(libs.kotlinx.coroutines.android)
    implementation(libs.kotlin.test)
}
