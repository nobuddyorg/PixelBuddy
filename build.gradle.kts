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
    alias(libs.plugins.dependency.analysis)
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
    kover(projects.core.rail)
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

// Libraries nothing uses fail the build: ./gradlew buildHealth. Its other advice, such as declaring what comes along
// with a library, is left out: the modules declare the libraries they mean, not each of their parts.
subprojects {
    // Not the folders that only group modules (:core, :feature).
    if (buildFile.exists()) apply(plugin = "com.autonomousapps.dependency-analysis")
}

dependencyAnalysis {
    structure {
        // A "-ktx" library counts as used with the one it extends. core-ktx has to stay: its code moved into core, and
        // without it another library brings an older one that has the same classes again.
        ignoreKtx(true)
    }
    issues {
        all {
            // One by one: ignoring "any" would ignore the unused ones, too.
            onUsedTransitiveDependencies { severity("ignore") }
            onIncorrectConfiguration { severity("ignore") }
            onCompileOnly { severity("ignore") }
            onRuntimeOnly { severity("ignore") }
            onUnusedDependencies {
                severity("fail")
                // The API that tests use and the engine that runs them, in one library.
                exclude("org.junit.jupiter:junit-jupiter")
            }
        }
        // All of it is test code, but it has no tests of its own for the libraries every module gets for them.
        project(":core:testing") {
            onUnusedDependencies { exclude("junit:junit", "org.jetbrains.kotlin:kotlin-test") }
        }
    }
}

// Everything CI and the release check with Gradle, in one place (#171):
//   ./gradlew ciCheck -Proborazzi.test.verify=true
// The format (spotlessCheck) and the Python checks, unused code among them, run as steps of their own.
tasks.register("ciCheck") {
    group = "verification"
    description = "Build, lint (both flavours), tests, coverage, unused libraries and the Play bundle, as in CI."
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
        ":buildHealth",
        ":koverVerify",
        ":koverVerifyUnit",
        ":core:pixel-engine:koverVerify",
        ":core:search:koverVerify",
    )
}
