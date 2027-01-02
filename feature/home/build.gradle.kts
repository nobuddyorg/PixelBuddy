plugins {
    alias(libs.plugins.pixelbuddy.android.library)
    alias(libs.plugins.pixelbuddy.android.compose)
}

android {
    namespace = "io.github.nobuddyorg.pixelbuddy.feature.home"
    // The settings files exported from released versions (#249), for HomeFlowsTest's profiles. Read where :core:data's
    // format tests keep them, so there is one copy, and as test resources, so Gradle reruns the tests when one changes.
    sourceSets.getByName("test").resources.directories.add(
        rootProject.file("core/data/src/test/resources/settings/released").path,
    )
}

dependencies {
    testImplementation(projects.core.testing)
    implementation(projects.core.designSystem)
    implementation(projects.core.rail)
    implementation(projects.core.data)
    implementation(projects.core.search)
    implementation(projects.core.weather)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
}
