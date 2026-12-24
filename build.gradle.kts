plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.android.test) apply false
    alias(libs.plugins.androidx.baselineprofile) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.compose.compiler) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.roborazzi) apply false
    alias(libs.plugins.pitest) apply false
    alias(libs.plugins.kover)
    alias(libs.plugins.spotless)
}

val ktlintVersion: String = libs.versions.ktlint.get()

spotless {
    kotlin {
        target("**/*.kt")
        targetExclude("**/build/**")
        ktlint(ktlintVersion)
    }
    kotlinGradle {
        target("**/*.gradle.kts")
        targetExclude("**/build/**")
        ktlint(ktlintVersion)
    }
    format("misc") {
        target("**/*.md", "**/*.xml", "**/*.toml", "**/*.yml", ".gitignore", ".editorconfig")
        targetExclude("**/build/**", ".gradle/**", ".kotlin/**", "gradle/verification-metadata.xml")
        trimTrailingWhitespace()
        endWithNewline()
    }
}

// Merged unit-test coverage of all modules: ./gradlew :koverXmlReportUnit :koverVerifyUnit
dependencies {
    kover(projects.app)
    kover(projects.feature.home)
    kover(projects.feature.settings)
    kover(projects.core.data)
    kover(projects.core.weather)
    kover(projects.core.designSystem)
    kover(projects.core.pixelEngine)
    kover(projects.core.search)
}

kover {
    currentProject {
        // The root project has no code of its own; it only merges the modules' "unit" variants.
        createVariant("unit") {}
    }
    reports {
        filters {
            excludes {
                classes("*.BuildConfig", "*.R", "*.R$*", "*.ComposableSingletons*")
            }
        }
        variant("unit") {
            verify {
                rule("Line coverage of all modules") {
                    minBound(80)
                }
            }
        }
    }
}

// Everything CI and the release check with Gradle, in one place (#171):
//   ./gradlew ciCheck -Proborazzi.test.verify=true
// The format (spotlessCheck) and the Python checks run as steps of their own.
tasks.register("ciCheck") {
    group = "verification"
    description = "Build, lint (both flavours), unit and screenshot tests, coverage and the Play bundle, as in CI."
    // Every module's build, as `./gradlew build` runs it: a plain "build" here would be the root project's alone, which
    // leaves out the modules' assemble (the release APK the size check measures) and their lint. The folders that only
    // group modules (:core, :feature) have no build task.
    // Not :app's: it also builds the baseline profile plugin's benchmarkRelease and nonMinifiedRelease apps of both
    // flavours, two R8 runs and four APKs that nothing here reads. CI's startup job builds the ones it measures, so a
    // break in packaging them shows there.
    dependsOn(subprojects.filter { it.path != ":app" }.map { module -> module.tasks.matching { it.name == "build" } })
    dependsOn(
        ":app:check",
        ":app:assembleDebug",
        ":app:assembleGithubRelease",
        ":app:lintPlayDebug",
        ":app:bundlePlayRelease",
        ":koverVerify",
        ":koverVerifyUnit",
        ":core:pixel-engine:koverVerify",
        ":core:search:koverVerify",
    )
}
