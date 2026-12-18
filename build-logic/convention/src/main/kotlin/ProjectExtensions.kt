import org.gradle.api.JavaVersion
import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalog
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.dsl.ReturnValueCheckerMode
import org.jetbrains.kotlin.gradle.tasks.BaseKotlinCompile
import org.jetbrains.kotlin.gradle.tasks.KotlinCompilationTask

internal val Project.libs: VersionCatalog
    get() = extensions.getByType<VersionCatalogsExtension>().named("libs")

internal fun VersionCatalog.intVersion(alias: String): Int = findVersion(alias).get().requiredVersion.toInt()

internal val Project.javaTarget: JavaVersion
    get() = JavaVersion.toVersion(libs.intVersion("jvm-target"))

/**
 * Kotlin settings shared by every module: warnings fail the build. Kotlin 2.5 warns about ignored results; tests ignore
 * them on purpose all the time (a semantics action's Boolean, `zipWithNext` with an assert), so only app code is checked.
 */
internal fun Project.configureKotlinCompilation() {
    tasks.withType<KotlinCompilationTask<*>>().configureEach {
        compilerOptions {
            allWarningsAsErrors.set(true)
        }
    }
    // By task, not by the extension's returnValueCheckerModeForTests: that misses Android's unit and device tests.
    tasks.withType<BaseKotlinCompile>().configureEach {
        if (name.contains("Test")) returnValueCheckerMode.set(ReturnValueCheckerMode.Disabled)
    }
}
