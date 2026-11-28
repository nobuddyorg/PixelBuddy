import com.android.build.api.dsl.CommonExtension
import org.gradle.api.Project
import org.gradle.kotlin.dsl.dependencies

/**
 * Configuration shared by the application and all Android library modules. [koverVariants] are the variants whose
 * unit tests count for coverage.
 */
internal fun Project.configureAndroidCommon(
    extension: CommonExtension,
    koverVariants: List<String> = listOf("debug"),
) {
    extension.apply {
        compileSdk {
            version =
                release(libs.intVersion("sdk-compile")) {
                    minorApiLevel = libs.intVersion("sdk-compile-minor")
                }
        }
        defaultConfig.apply {
            minSdk {
                version = release(libs.intVersion("sdk-min"))
            }
            testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        }
        compileOptions.apply {
            sourceCompatibility = javaTarget
            targetCompatibility = javaTarget
        }
        testOptions.apply {
            unitTests.isIncludeAndroidResources = true
        }
        lint.configureStrictLint(rootProject.file("lint.xml"))
    }
    configureKotlinCompilation()
    configureKover(koverVariants)

    dependencies {
        add("testImplementation", libs.findLibrary("junit4").get())
        add("testImplementation", libs.findLibrary("kotlin-test").get())
    }
}
