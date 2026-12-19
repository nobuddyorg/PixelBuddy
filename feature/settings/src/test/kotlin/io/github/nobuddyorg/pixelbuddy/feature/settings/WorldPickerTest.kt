package io.github.nobuddyorg.pixelbuddy.feature.settings

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performCustomAccessibilityActionWithLabel
import androidx.compose.ui.test.performScrollTo
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.nobuddyorg.pixelbuddy.core.data.crash.CrashReportStore
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Appearance
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Backdrop
import io.github.nobuddyorg.pixelbuddy.core.data.settings.MovingSkyMode
import io.github.nobuddyorg.pixelbuddy.core.data.settings.MovingSkySettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.WorldSettings
import io.github.nobuddyorg.pixelbuddy.core.designsystem.BackdropBuilds
import io.github.nobuddyorg.pixelbuddy.core.designsystem.LocalBackdropBuilds
import io.github.nobuddyorg.pixelbuddy.core.testing.S24
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.ZoneOffset
import kotlin.test.assertEquals

/**
 * The world picker's cards (#337): every world as a card with its name and its landmark, the current one marked, a
 * tap opening its full preview over the sky with the time of day, a surprise and "Choose"; and what TalkBack reads.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = S24)
class WorldPickerTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val folder = TemporaryFolder()

    private val settings = MutableStateFlow(Settings())
    private val appearance get() = settings.value.appearance

    /** [content] with the worlds built in their first frame, so the pictures show them. */
    private fun setWorlds(content: @Composable () -> Unit) =
        compose.setContent {
            CompositionLocalProvider(
                LocalBackdropBuilds provides BackdropBuilds.Now,
                content = content,
            )
        }

    private fun showRoute() =
        setWorlds {
            SettingsRoute(
                store = CrashReportStore(folder.newFolder("crashes")),
                appVersion = "1.2.3",
                settings = settings,
                onUpdate = { change -> settings.value = change(settings.value) },
                favoriteApps = flowOf(emptyList()),
                apps = flowOf(emptyList()),
                ioDispatcher = Dispatchers.Unconfined,
                startPage = SettingsPage.Wallpaper,
            )
        }

    private val actions = mutableListOf<SettingsAction>()

    private fun showScreen(state: SettingsState) =
        setWorlds { SettingsScreen(SettingsPage.Wallpaper, state, onAction = { actions += it }, zone = ZoneOffset.UTC) }

    private fun state(
        appearance: Appearance = Appearance(backdrop = Backdrop.HauntedMansion),
        preview: Backdrop? = null,
        background: BackgroundUi = BackgroundUi(),
    ) = SettingsState(
        appVersion = "1.2.3",
        settings =
            Settings(
                appearance = appearance,
                world = WorldSettings(enabled = true),
            ),
        background = background,
        worldPreview = preview,
    )

    private fun card(backdrop: Backdrop) = compose.onNodeWithContentDescription(backdropName(backdrop))

    private fun backdropName(backdrop: Backdrop): String = compose.activity.getString(backdrop.label)

    private val choose get() = compose.onNodeWithContentDescription("Choose")

    @Test
    fun `every world is a card with its name, and only the current one is marked as chosen`() {
        settings.value = Settings(appearance = Appearance(backdrop = Backdrop.PirateIsland))
        showRoute()

        Backdrop.entries.forEach { backdrop ->
            val node = card(backdrop).performScrollTo().assertIsDisplayed()
            if (backdrop == Backdrop.PirateIsland) {
                node.assertIsSelected().assert(
                    SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Chosen"),
                )
            } else {
                node.assertIsNotSelected()
            }
        }
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun `TalkBack reads a world's card as a button that previews it, and can choose it right away`() {
        showRoute()
        val pirate = card(Backdrop.PirateIsland).performScrollTo()

        pirate.assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        pirate.assert(SemanticsMatcher("tap previews") { it.config[SemanticsActions.OnClick].label == "Preview" })
        // None is chosen with a tap, and has nothing to preview.
        card(Backdrop.None).assert(
            SemanticsMatcher("tap chooses") { it.config[SemanticsActions.OnClick].label == "Choose" },
        )

        pirate.performCustomAccessibilityActionWithLabel("Choose")

        assertEquals(Backdrop.PirateIsland, appearance.backdrop)
        compose.onNodeWithText("Time of day").assertDoesNotExist()
        card(Backdrop.PirateIsland).assertIsSelected()
    }

    @Test
    fun `a card opens the world's full preview, and Choose makes it home's world and goes back to the cards`() {
        showRoute()
        card(Backdrop.HauntedMansion).performScrollTo().performClick()

        // The preview: its name, the time of day and its buttons; the page under it is gone.
        compose.onNodeWithText("Time of day").assertIsDisplayed()
        compose.onNodeWithText("Haunted mansion").assertIsDisplayed()
        compose.onNodeWithContentDescription("Show a surprise").assertIsDisplayed()
        compose.onNodeWithText("Backdrop").assertDoesNotExist()
        assertEquals(Backdrop.None, appearance.backdrop)

        choose.performClick()

        assertEquals(Backdrop.HauntedMansion, appearance.backdrop)
        compose.onNodeWithText("Time of day").assertDoesNotExist()
        card(Backdrop.HauntedMansion).assertIsDisplayed().assertIsSelected()
    }

    @Test
    fun `Back leaves the preview without choosing, and the page is where it was`() {
        showRoute()
        card(Backdrop.Space).performScrollTo().performClick()
        compose.onNodeWithText("Time of day").assertIsDisplayed()

        Espresso.pressBack()

        assertEquals(Backdrop.None, appearance.backdrop)
        compose.onNodeWithText("Time of day").assertDoesNotExist()
        card(Backdrop.Space).assertIsDisplayed()

        card(Backdrop.Space).performClick()
        compose.onNodeWithContentDescription("Back").performClick()
        assertEquals(Backdrop.None, appearance.backdrop)
        card(Backdrop.Space).assertIsDisplayed()
    }

    @Test
    fun `None is chosen with a tap, without a preview`() {
        settings.value = Settings(appearance = Appearance(backdrop = Backdrop.Desert))
        showRoute()

        card(Backdrop.None).performScrollTo().performClick()

        assertEquals(Backdrop.None, appearance.backdrop)
        compose.onNodeWithText("Time of day").assertDoesNotExist()
        card(Backdrop.None).assertIsSelected()
    }

    @Test
    fun `the preview shows the world at day, dusk and night, and the current world can't be chosen again`() {
        showScreen(state(preview = Backdrop.HauntedMansion))

        compose.onNodeWithText("Day").assertIsSelected()
        compose.onNodeWithText("Night").performClick().assertIsSelected()
        compose.onNodeWithText("Day").assertIsNotSelected()
        compose.onNodeWithContentDescription("Chosen").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Choose").assertDoesNotExist()
    }

    @Test
    fun `a surprise plays at once in the preview`() {
        showScreen(state(preview = Backdrop.PirateIsland))
        compose.waitForIdle()

        compose.onNodeWithContentDescription("Show a surprise").performClick()

        compose.onNodeWithText(compose.activity.getString(R.string.world_preview_no_surprise)).assertDoesNotExist()
    }

    @Test
    fun `your own picture is a card too, and without a picture it asks for one`() {
        showScreen(state(background = BackgroundUi(available = true)))

        compose
            .onNodeWithContentDescription("Your own picture")
            .performScrollTo()
            .assertIsNotSelected()
            .performClick()

        assertEquals(listOf<SettingsAction>(SettingsAction.PickBackground), actions)
    }

    @Test
    fun `without a picture store there is no card for your own picture`() {
        showScreen(state())
        card(Backdrop.MushroomLand).performScrollTo()
        compose.onNodeWithContentDescription("Your own picture").assertDoesNotExist()
    }

    @Test
    fun `screenshot the world cards`() {
        showScreen(state())
        card(Backdrop.HauntedMansion).performScrollTo()
        compose.onRoot().captureRoboImage("SettingsScreen_world_cards.png")
    }

    @Test
    fun `screenshot the last world cards`() {
        showScreen(state(background = BackgroundUi(available = true)))
        compose.onNodeWithContentDescription("Your own picture").performScrollTo()
        compose.onRoot().captureRoboImage("SettingsScreen_world_cards_end.png")
    }

    @Test
    @Config(qualifiers = "+de")
    fun `screenshot the world cards in German`() {
        showScreen(state())
        card(Backdrop.HauntedMansion).performScrollTo()
        compose.onRoot().captureRoboImage("Settings_de_world_cards.png")
    }

    private val calm =
        Appearance(
            backdrop = Backdrop.HauntedMansion,
            movingSky = MovingSkySettings(MovingSkyMode.Calm),
        )

    @Test
    fun `screenshot a world's full preview by day`() {
        showScreen(state(calm, preview = Backdrop.PirateIsland))
        compose.onRoot().captureRoboImage("SettingsScreen_world_preview_day.png")
    }

    @Test
    fun `screenshot a world's full preview at night, with the moon`() {
        showScreen(state(calm, preview = Backdrop.ArabianNights))
        compose.onNodeWithText("Night").performClick()
        compose.onRoot().captureRoboImage("SettingsScreen_world_preview_night.png")
    }

    @Test
    @Config(qualifiers = "+de")
    fun `screenshot a world's full preview at dusk in German`() {
        showScreen(state(calm, preview = Backdrop.HauntedMansion))
        compose.onNodeWithText("Dämmerung").performClick()
        compose.onRoot().captureRoboImage("Settings_de_world_preview_dusk.png")
    }
}
