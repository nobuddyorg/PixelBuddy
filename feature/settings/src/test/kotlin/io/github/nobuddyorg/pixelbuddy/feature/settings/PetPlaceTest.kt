package io.github.nobuddyorg.pixelbuddy.feature.settings

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.nobuddyorg.pixelbuddy.core.data.crash.CrashReportStore
import io.github.nobuddyorg.pixelbuddy.core.data.settings.PetScale
import io.github.nobuddyorg.pixelbuddy.core.data.settings.PetSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.PetSide
import io.github.nobuddyorg.pixelbuddy.core.data.settings.PetSkin
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Where the pixel pet stands on home and how big it is (#94), on a page of its own from the pet's settings. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-420dpi")
class PetPlaceTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val folder = TemporaryFolder()

    private val settings = MutableStateFlow(Settings(pet = PetSettings(enabled = true)))
    private val pet get() = settings.value.pet

    private fun showRoute(start: SettingsPage = SettingsPage.World) =
        compose.setContent {
            PixelBuddyTheme {
                SettingsRoute(
                    store = CrashReportStore(folder.newFolder()),
                    appVersion = "1.2.3",
                    settings = settings,
                    onUpdate = { change -> settings.value = change(settings.value) },
                    ioDispatcher = Dispatchers.Unconfined,
                    startPage = start,
                )
            }
        }

    @Test
    fun `the pet's settings open its position and size, as usual until changed, and Back returns`() {
        showRoute()
        compose.onNodeWithText("As usual: bottom left, normal size").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Position and size").performClick()

        compose.onNodeWithText("Pet position and size").assertIsDisplayed()
        compose.onNodeWithText("Reset position and size", substring = true).assertDoesNotExist()

        Espresso.pressBack()
        compose.onNodeWithText("Position and size").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `its side, size, height and edges are set here, and reset together`() {
        showRoute(SettingsPage.PetPlace)

        compose.onNodeWithText("Right").performClick()
        assertEquals(PetSide.End, pet.side)
        compose.onNodeWithText("Large").performClick()
        assertEquals(PetScale.Large, pet.size)
        compose.onNodeWithContentDescription("Up and down").performScrollTo().performSemanticsAction(
            SemanticsActions.SetProgress,
        ) { it(3f) }
        assertEquals(6, pet.liftDp)
        compose.onNodeWithText("raised 6 dp").assertIsDisplayed()

        // The edges are automatic until set: at the end, the left one is a little before ▲ Search.
        compose.onNodeWithText("Automatic: a little before ▲ Search").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("Left edge: more").performScrollTo().performClick()
        assertEquals(4, pet.startEdgeDp)
        compose.onNodeWithContentDescription("Right edge: more").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Right edge: more").performClick()
        assertEquals(8, pet.endEdgeDp)
        compose.onNodeWithContentDescription("Left edge: back to automatic").performClick()
        assertNull(pet.startEdgeDp)

        assertTrue(pet.placed)
        compose.onNodeWithText("► Reset position and size").performScrollTo().performClick()
        assertEquals(PetSettings(enabled = true), pet)
        assertFalse(pet.placed)
    }

    @Test
    fun `lowered, it says so`() {
        showRoute(SettingsPage.PetPlace)
        compose.onNodeWithContentDescription("Up and down").performScrollTo().performSemanticsAction(
            SemanticsActions.SetProgress,
        ) { it(-4f) }

        assertEquals(-8, pet.liftDp)
        compose.onNodeWithText("lowered 8 dp").assertIsDisplayed()
    }

    @Test
    fun `the pet's settings say what was changed`() {
        settings.value =
            Settings(pet = PetSettings(enabled = true, side = PetSide.End, size = PetScale.Small, liftDp = 4))
        showRoute()

        compose.onNodeWithText("Right · Small · raised 4 dp").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `screenshot the pet's position and size`() {
        settings.value =
            Settings(
                pet =
                    PetSettings(
                        enabled = true,
                        skin = PetSkin.Mint,
                        side = PetSide.End,
                        size = PetScale.Large,
                        liftDp = 8,
                        startEdgeDp = 120,
                    ),
            )
        showRoute(SettingsPage.PetPlace)

        compose.onRoot().captureRoboImage("SettingsScreen_pet_place.png")
    }

    @Test
    @Config(qualifiers = "+de")
    fun `screenshot the pet's position and size in German`() {
        showRoute(SettingsPage.PetPlace)

        compose.onRoot().captureRoboImage("Settings_de_pet_place.png")
    }
}
