package io.github.nobuddyorg.pixelbuddy.feature.settings

import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.nobuddyorg.pixelbuddy.core.data.crash.CrashReportStore
import io.github.nobuddyorg.pixelbuddy.core.data.settings.PetSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.WorldSettings
import io.github.nobuddyorg.pixelbuddy.core.data.usage.AppUsage
import io.github.nobuddyorg.pixelbuddy.core.data.usage.PhoneUse
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The dizzy pet (#94) in its settings: off until chosen, offered with the usage stats, working while the sky reacts,
 * as soon as chosen.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-420dpi")
class PetDizzyTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val folder = TemporaryFolder()

    private val settings =
        MutableStateFlow(Settings(world = WorldSettings(habits = true), pet = PetSettings(enabled = true)))
    private val pet get() = settings.value.pet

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

    private fun showRoute(usage: AppUsage? = Usage) =
        compose.setContent {
            PixelBuddyTheme {
                SettingsRoute(
                    store = CrashReportStore(folder.newFolder()),
                    appVersion = "1.2.3",
                    settings = settings,
                    onUpdate = { change -> settings.value = change(settings.value) },
                    ioDispatcher = Dispatchers.Unconfined,
                    startPage = SettingsPage.World,
                    appUsage = usage,
                )
            }
        }

    @Test
    fun `dizzy is off until chosen, and can be turned on and off again`() {
        showRoute()
        val toggle = compose.onNodeWithText("Dizzy after a busy phone")
        toggle.performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("gets better by itself", substring = true).assertExists()
        assertFalse(pet.dizzy)

        toggle.performClick()
        assertTrue(pet.dizzy)
        assertTrue(pet.dizzyIn(settings.value.world))
        compose.onNodeWithText("Dizzy needs the sky", substring = true).assertDoesNotExist()

        toggle.performScrollTo().performClick()
        assertFalse(pet.dizzy)
    }

    @Test
    fun `how soon it gets dizzy is chosen in five minutes' steps, from 10 to an hour, once dizzy is on`() {
        showRoute()
        compose.onNodeWithContentDescription("Dizzy from").assertDoesNotExist()

        compose.onNodeWithText("Dizzy after a busy phone").performScrollTo().performClick()
        val after = compose.onNodeWithContentDescription("Dizzy from")
        after.performScrollTo().assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "20 min"))
        compose.onNodeWithText("starts to get dizzy", substring = true).assertExists()
        assertEquals(Duration.ofMinutes(20), pet.dizzyAfter)

        after.performSemanticsAction(SemanticsActions.SetProgress) { it(3f) }
        assertEquals(15, pet.dizzyAfterMinutes)
        after.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "15 min"))
        after.performSemanticsAction(SemanticsActions.SetProgress) { it(0f) }
        assertEquals(10, pet.dizzyAfterMinutes)
        after.performSemanticsAction(SemanticsActions.SetProgress) { it(99f) }
        assertEquals(60, pet.dizzyAfterMinutes)
        after.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "1 h"))
    }

    @Test
    fun `one out of range from a file shows as the nearest that counts`() {
        settings.value =
            Settings(
                world = WorldSettings(habits = true),
                pet = PetSettings(enabled = true, dizzy = true, dizzyAfterMinutes = 300),
            )
        showRoute()

        compose
            .onNodeWithContentDescription("Dizzy from")
            .performScrollTo()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "1 h"))
    }

    @Test
    fun `screenshot how soon it gets dizzy`() {
        settings.value = Settings(world = WorldSettings(habits = true), pet = PetSettings(enabled = true, dizzy = true))
        showRoute()

        compose.onNodeWithText("starts to get dizzy", substring = true).performScrollTo()
        compose.onRoot().captureRoboImage("SettingsScreen_pet_dizzy.png")
    }

    @Test
    @Config(qualifiers = "+de")
    fun `screenshot how soon it gets dizzy in German`() {
        settings.value = Settings(world = WorldSettings(habits = true), pet = PetSettings(enabled = true, dizzy = true))
        showRoute()

        compose.onNodeWithText("fast ohne Pause", substring = true).performScrollTo()
        compose.onRoot().captureRoboImage("Settings_de_pet_dizzy.png")
    }

    @Test
    fun `without the sky reacting it says what dizzy needs, and is never dizzy`() {
        settings.value =
            Settings(world = WorldSettings(habits = false), pet = PetSettings(enabled = true, dizzy = true))
        showRoute()

        compose.onNodeWithText("Dizzy needs the sky", substring = true).performScrollTo().assertIsDisplayed()
        assertFalse(pet.dizzyIn(settings.value.world))
    }

    @Test
    fun `not offered without the usage stats, which tell a busy half hour`() {
        showRoute(usage = null)

        compose.onNodeWithText("Angry when shaken").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Dizzy after a busy phone").assertDoesNotExist()
    }
}
