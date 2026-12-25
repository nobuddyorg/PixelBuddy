plugins {
    alias(libs.plugins.pixelbuddy.android.application)
    alias(libs.plugins.pixelbuddy.android.compose)
    // Ships the baseline profile from :baseline-profile in release APKs and bundles (#15, #167).
    alias(libs.plugins.androidx.baselineprofile)
}

/**
 * Release version: `-Ppixelbuddy.versionName=X.Y.Z` (set by the release workflow from the tag `vX.Y.Z`).
 * versionCode = X·1,000,000 + Y·1,000 + Z, so every release updates over the previous one.
 * Release APKs are built unsigned and signed afterwards with apksigner, so Gradle never sees the keystore
 * (see docs/RELEASING.md).
 */
val releaseVersion: String = providers.gradleProperty("pixelbuddy.versionName").getOrElse("0.0.1")

fun versionCodeOf(version: String): Int {
    val match =
        Regex("""(\d{1,4})\.(\d{1,3})\.(\d{1,3})""").matchEntire(version)
            ?: error("pixelbuddy.versionName must look like X.Y.Z, was '$version'")
    val (major, minor, patch) = match.destructured.toList().map(String::toInt)
    require(major <= 2099) { "major version too large for a versionCode: $major" }
    return major * 1_000_000 + minor * 1_000 + patch
}

android {
    namespace = "io.github.nobuddyorg.pixelbuddy"

    defaultConfig {
        applicationId = "io.github.nobuddyorg.pixelbuddy"
        versionCode = versionCodeOf(releaseVersion)
        versionName = releaseVersion
    }

    androidResources {
        // Per-app language support: generates locales_config.xml from the values-* folders (#19).
        generateLocaleConfig = true
        // PixelBuddy speaks English and German only, so the libraries' strings in about 85 other languages would
        // never show next to ours. Dropping them keeps them out of the APK.
        localeFilters += setOf("en", "de")
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    // The settings files exported from released versions (#249), for the flows across screens (#295), as in
    // feature/home: read where :core:data's format tests keep them, so there is one copy.
    sourceSets.getByName("test").resources.directories.add(
        rootProject.file("core/data/src/test/resources/settings/released").path,
    )
}

// The baseline profile (#15) is generated on a device into src/main/generated/baselineProfiles and committed there
// (#167), so both flavours ship it, also when built without a device (the release workflow); see docs/RELEASING.md.
baselineProfile {
    mergeIntoMain = true
    saveInSrc = true
}

// R8 reads whether classes.dex holds only the startup classes from a system property (gradle.properties), which Gradle
// doesn't know of: as an input of its tasks, an output cached with the other layout isn't reused.
tasks.matching { it.name.startsWith("minify") && it.name.endsWith("WithR8") }.configureEach {
    inputs
        .property(
            "r8MinimalStartupDex",
            providers.systemProperty("com.android.tools.r8.startup.minimalstartupdex").orElse("true"),
        )
}

androidComponents {
    // The benchmark build's app with 300 synthetic apps (#261). The baseline profile plugin adds the build type late,
    // after AGP looked for its source set's manifest, so it is named here; its Kotlin sources are found by themselves.
    onVariants(selector().withBuildType("benchmarkRelease")) { variant ->
        variant.sources.manifests.addStaticManifestFile("src/benchmarkRelease/AndroidManifest.xml")
    }
    onVariants(selector().withBuildType("release")) { variant ->
        // Only kotlin-reflect reads Kotlin's builtins metadata, and only a coroutines debugger reads the debug probes;
        // PixelBuddy uses neither, so release APKs leave them out (about 14 KB). Debug and test builds keep them.
        variant.packaging.resources.excludes
            .addAll("kotlin/**.kotlin_builtins", "DebugProbesKt.bin")
        // Four AndroidX libraries each bring the same Apache 2.0 licence text; one copy (annotation's) is enough, the
        // other three left out save about 11 KB of the APK size budget.
        variant.packaging.resources.excludes
            .addAll(
                "META-INF/androidx/collection/collection/LICENSE.txt",
                "META-INF/androidx/collection/collection-ktx/LICENSE.txt",
                "META-INF/androidx/lifecycle/lifecycle-common/LICENSE.txt",
            )
        // No 32-bit x86 phone runs Android 10, PixelBuddy's minimum (sdk-min 29); x86 phones and Chromebooks on
        // Android 10 and newer are 64-bit. So release APKs leave out the libraries' 32-bit x86 copies: about 33 KB,
        // as native libraries lie uncompressed and page-aligned in the APK. Debug builds keep them for old emulator
        // images.
        variant.packaging.jniLibs.excludes
            .add("lib/x86/**")
        // DataStore's native library backs only its shared counter, which only MultiProcessDataStoreFactory uses.
        // PixelBuddy's stores are single-process (DataStoreFactory with FileStorage), so R8 drops the counter's classes
        // and nothing ever loads the library: leaving out its three copies saves about 24 KB.
        variant.packaging.jniLibs.excludes
            .add("**/libdatastore_shared_counter.so")
        // graphics-path's native library reads a path's segments before Android 14. Nothing in PixelBuddy asks for them:
        // R8 drops PathIterator, and the library's own keep rule leaves only the bare native methods, which nothing
        // calls. Without its three copies no native code is left, so Google Play asks for no debug symbols, which the
        // library doesn't come with. scripts/check-native-code.sh fails once something uses it after all.
        variant.packaging.jniLibs.excludes
            .add("**/libandroidx.graphics.path.so")
        // Each AndroidX library brings a META-INF/*.version file with its version number. Only the tools that connect
        // to a debuggable app read them, such as Android Studio's Layout Inspector, and no code in the APK does;
        // release APKs leave out the 51 files (about 10 KB). Debug builds keep them for the tools.
        variant.packaging.resources.excludes
            .add("META-INF/*.version")
    }
}

dependencies {
    implementation(projects.feature.home)
    implementation(projects.feature.settings)
    implementation(projects.core.data)
    implementation(projects.core.weather)
    implementation(projects.core.designSystem)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.kotlinx.coroutines.android)
    // Installs the baseline profile on phones without the Play Store doing it.
    implementation(libs.androidx.profileinstaller)
    baselineProfile(projects.baselineProfile)
    // Coffees through Google Play (#77); the GitHub build has no Google Play code.
    "playImplementation"(libs.billing.ktx) {
        // The library asks for Google's location library, and that one for its places library, but calls neither.
        exclude(group = "com.google.android.gms", module = "play-services-location")
    }

    testImplementation(projects.core.testing)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.turbine)
    testImplementation(libs.kotlinx.coroutines.test)

    // Memory leaks (#56): reported in debug builds, and the emulator tests fail on one. Never in release builds.
    debugImplementation(libs.leakcanary.android)
    androidTestImplementation(libs.leakcanary.android.instrumentation)

    // Emulator smoke tests (#15): ./gradlew :app:connectedDebugAndroidTest
    androidTestImplementation(libs.kotlin.test)
    androidTestImplementation(libs.androidx.test.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.uiautomator)
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test.junit4)
    androidTestImplementation(libs.compose.ui.test.junit4.accessibility)
}
