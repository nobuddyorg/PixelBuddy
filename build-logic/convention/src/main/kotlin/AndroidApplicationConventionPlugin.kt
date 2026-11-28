import com.android.build.api.dsl.ApplicationExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

/** The app's flavor dimension: where the app is installed from. */
const val STORE_DIMENSION = "store"

/** GitHub Releases: no Google Play code; "Buy me a coffee" opens the browser (#77). The default. */
const val GITHUB_FLAVOR = "github"

/** Google Play (#75): the App Bundle, with Google Play Billing for the coffees (#77). */
const val PLAY_FLAVOR = "play"

class AndroidApplicationConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("com.android.application")

            extensions.configure<ApplicationExtension> {
                configureAndroidCommon(this, koverVariants = listOf("${GITHUB_FLAVOR}Debug", "${PLAY_FLAVOR}Debug"))
                // One lint run on :app covers all modules it depends on.
                lint.checkDependencies = true
                defaultConfig {
                    targetSdk {
                        version = release(libs.intVersion("sdk-target"))
                    }
                }
                flavorDimensions += STORE_DIMENSION
                productFlavors {
                    create(GITHUB_FLAVOR) {
                        dimension = STORE_DIMENSION
                        isDefault = true
                    }
                    create(PLAY_FLAVOR) {
                        dimension = STORE_DIMENSION
                    }
                }
            }
        }
    }
}
