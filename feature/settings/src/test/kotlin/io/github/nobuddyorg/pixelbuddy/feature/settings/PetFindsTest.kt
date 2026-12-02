package io.github.nobuddyorg.pixelbuddy.feature.settings

import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.nobuddyorg.pixelbuddy.core.data.crash.CrashReportStore
import io.github.nobuddyorg.pixelbuddy.core.data.settings.PetSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.WorldSettings
import io.github.nobuddyorg.pixelbuddy.core.data.usage.AppUsage
import io.github.nobuddyorg.pixelbuddy.core.data.usage.PhoneUse
import io.github.nobuddyorg.pixelbuddy.core.data.world.FindKind
import io.github.nobuddyorg.pixelbuddy.core.data.world.PetFinds
import io.github.nobuddyorg.pixelbuddy.core.designsystem.FindLook
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The pet's small finds (#200) in its settings: off until chosen, then its shelf, kept on the phone only. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-420dpi")
class PetFindsTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val folder = TemporaryFolder()

    private val storeJob = Job()

    @After
    fun closeStore() = storeJob.cancel()

    private val settings =
        MutableStateFlow(Settings(world = WorldSettings(habits = true), pet = PetSettings(enabled = true)))
    private val pet get() = settings.value.pet

    /** A shelf with [found] on it, by name. */
    private fun finds(vararg found: String): PetFinds {
        File(folder.root, PetFinds.FILE_NAME).writeText(
            """{"found":[${found.joinToString(",") { "\"$it\"" }}]}""",
        )
        return PetFinds.create(File(folder.root, PetFinds.FILE_NAME), Dispatchers.IO + storeJob)
    }

    /** The usage access as Android has it: allowed. */
    private object Usage : AppUsage {
        override fun hasAccess() = true

        override suspend fun usageToday(
            packages: Set<String>,
            now: Instant,
            zone: ZoneId,
        ): Map<String, Duration> = emptyMap()

        override suspend fun phoneUse(
            from: Instant,
            now: Instant,
        ): PhoneUse? = null

        override fun settingsIntent() = Intent()
    }

    private fun showRoute(
        petFinds: PetFinds,
        usage: AppUsage? = Usage,
    ) = compose.setContent {
        PixelBuddyTheme {
            SettingsRoute(
                store = CrashReportStore(folder.newFolder()),
                appVersion = "1.2.3",
                settings = settings,
                onUpdate = { change -> settings.value = change(settings.value) },
                ioDispatcher = Dispatchers.Unconfined,
                startPage = SettingsPage.World,
                appUsage = usage,
                petFinds = petFinds,
            )
        }
    }

    /** The shelf as TalkBack reads it. */
    private fun shelf(names: String) = compose.onNode(spoken(names))

    private fun spoken(names: String) =
        SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf(names))

    @Test
    fun `every find has its picture and a name`() {
        assertEquals(FindKind.entries.map { it.name }, FindLook.entries.map { it.name })
    }

    @Test
    fun `small finds are off until chosen, then show the shelf, and turned off they only hide`() {
        showRoute(finds("Leaf", "Shell"))
        val toggle = compose.onNodeWithText("Small finds")
        toggle.performScrollTo().assertIsDisplayed()
        assertFalse(pet.finds)
        compose.onNodeWithText("The pet's shelf").assertDoesNotExist()

        toggle.performClick()

        assertTrue(pet.finds)
        // Read from its own file once it shows.
        compose.waitUntil { compose.onAllNodes(spoken("Leaf, Shell")).fetchSemanticsNodes().isNotEmpty() }
        shelf("Leaf, Shell").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Kept on this phone only", substring = true).assertExists()
        compose.onNodeWithText("Small finds need the sky", substring = true).assertDoesNotExist()

        toggle.performScrollTo().performClick()
        assertFalse(pet.finds)
        shelf("Leaf, Shell").assertDoesNotExist()
    }

    @Test
    fun `an empty shelf says so, and without the sky reacting it says what finds need`() {
        settings.value =
            Settings(world = WorldSettings(habits = false), pet = PetSettings(enabled = true, finds = true))
        showRoute(finds())

        compose.onNodeWithText("Small finds need the sky", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Nothing yet", substring = true).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `not offered without the usage stats, which tell a calm night`() {
        showRoute(finds("Leaf"), usage = null)

        compose.onNodeWithText("Angry when shaken").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Small finds").assertDoesNotExist()
    }

    @Test
    fun `screenshot the pet's shelf`() {
        settings.value = Settings(world = WorldSettings(habits = true), pet = PetSettings(enabled = true, finds = true))
        showRoute(finds(*FindKind.entries.map { it.name }.toTypedArray()))

        val kept = hasText("Kept on this phone only", substring = true)
        compose.waitUntil { compose.onAllNodes(kept).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(kept).performScrollTo()
        compose.onRoot().captureRoboImage("SettingsScreen_pet_finds.png")
    }

    @Test
    @Config(qualifiers = "+de")
    fun `screenshot the pet's shelf in German`() {
        settings.value = Settings(world = WorldSettings(habits = true), pet = PetSettings(enabled = true, finds = true))
        showRoute(finds("Shell", "Leaf", "StarPiece", "MoonStone"))

        val kept = hasText("Bleibt nur auf diesem Telefon", substring = true)
        compose.waitUntil { compose.onAllNodes(kept).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(kept).performScrollTo()
        compose.onRoot().captureRoboImage("Settings_de_pet_finds.png")
    }
}
