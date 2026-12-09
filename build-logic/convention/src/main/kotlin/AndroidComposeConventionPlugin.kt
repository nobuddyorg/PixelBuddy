import com.android.build.api.dsl.CommonExtension
import io.github.takahirom.roborazzi.RoborazziExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.getByType

/**
 * Enables Jetpack Compose with Compose UI tests and Roborazzi screenshot tests (Robolectric).
 * Apply after the application or library convention plugin.
 *
 * Reference screenshots live in `src/test/screenshots`; `recordRoborazziDebug` records them and
 * `verifyRoborazziDebug` (or `-Proborazzi.test.verify=true`) compares against them and fails at the first difference.
 * CI uses `-Proborazzi.test.compare=true` instead, which writes a `_compare.png` for every difference without failing,
 * and then `scripts/check-screenshots.sh`, which fails on any (#247).
 */
class AndroidComposeConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("org.jetbrains.kotlin.plugin.compose")
            pluginManager.apply("io.github.takahirom.roborazzi")

            extensions.getByType<CommonExtension>().apply {
                buildFeatures.compose = true
                // Robolectric's native graphics now and then draw a screenshot all white once one test process has run
                // several screenshot test classes, at a different test each run. Each test class in a fresh process
                // keeps every screenshot drawn.
                testOptions.unitTests.all { it.forkEvery = 1 }
            }

            extensions.configure<RoborazziExtension> {
                outputDir.set(file("src/test/screenshots"))
            }

            dependencies {
                val bom = platform(libs.findLibrary("compose-bom").get())
                add("implementation", bom)
                add("testImplementation", bom)
                add("implementation", libs.findLibrary("compose-ui").get())
                add("implementation", libs.findLibrary("compose-foundation").get())
                add("implementation", libs.findLibrary("compose-ui-tooling-preview").get())
                add("debugImplementation", libs.findLibrary("compose-ui-tooling").get())
                add("debugImplementation", libs.findLibrary("compose-ui-test-manifest").get())
                add("lintChecks", libs.findLibrary("compose-lint-checks").get())

                add("testImplementation", libs.findLibrary("androidx-test-junit").get())
                add("testImplementation", libs.findLibrary("robolectric").get())
                add("testImplementation", libs.findLibrary("compose-ui-test-junit4").get())
                add("testImplementation", libs.findLibrary("roborazzi").get())
                add("testImplementation", libs.findLibrary("roborazzi-compose").get())
                add("testImplementation", libs.findLibrary("roborazzi-junit-rule").get())
            }
        }
    }
}
