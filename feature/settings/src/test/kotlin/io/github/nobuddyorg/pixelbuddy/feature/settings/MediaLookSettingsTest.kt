package io.github.nobuddyorg.pixelbuddy.feature.settings

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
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
import io.github.nobuddyorg.pixelbuddy.core.data.settings.MediaLook
import io.github.nobuddyorg.pixelbuddy.core.data.settings.NotificationSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Size and spacing of the media controls (#25), on Notifications & media, each automatic until set. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-420dpi")
class MediaLookSettingsTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val folder = TemporaryFolder()

    private val settings = MutableStateFlow(Settings(notifications = NotificationSettings(media = true)))

    private val media get() = settings.value.notifications.mediaLook

    private fun showRoute() =
        compose.setContent {
            SettingsRoute(
                store = CrashReportStore(folder.root),
                appVersion = "1.2.3",
                settings = settings,
                onUpdate = { change -> settings.value = change(settings.value) },
                startPage = SettingsPage.Notifications,
                ioDispatcher = Dispatchers.Unconfined,
            )
        }

    private fun tap(description: String) {
        compose.onNodeWithContentDescription(description).performScrollTo().performClick()
    }

    @Test
    fun `only with the media controls on`() {
        settings.value = Settings()
        showRoute()
        compose.onNodeWithText("MEDIA CONTROLS: SIZE AND SPACING").assertDoesNotExist()

        compose.onNodeWithText("Media controls").performClick()

        compose.onNodeWithText("MEDIA CONTROLS: SIZE AND SPACING").performScrollTo().assertIsDisplayed()
        assertEquals(MediaLook(), media)
    }

    @Test
    fun `minus and plus change sizes and the space above and below, ✕ makes one automatic again`() {
        showRoute()

        tap("Album art: more")
        assertEquals(44, media.artDp)
        tap("Buttons: more")
        assertEquals(21, media.buttonDp)
        tap("Space above: less")
        assertEquals(10, media.gapTopDp)
        tap("Space below: more")
        assertEquals(2, media.gapBottomDp)
        compose.onNodeWithText("44 dp").assertIsDisplayed()

        tap("Album art: back to automatic")
        assertNull(media.artDp)
        assertEquals(MediaLook(buttonDp = 21, gapTopDp = 10, gapBottomDp = 2), media)
    }

    @Test
    fun `the sliders stay in range, title and artist follow the text under the clock until set`() {
        showRoute()
        compose.onNodeWithText("Automatic: like the text under the clock").performScrollTo().assertIsDisplayed()

        compose
            .onNodeWithContentDescription("Album art")
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.SetProgress) { it(500f) }
        assertEquals(MediaLook.ART_DP.last, media.artDp)
        compose
            .onNodeWithContentDescription("Space above")
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.SetProgress) { it(0f) }
        assertEquals(0, media.gapTopDp)
        tap("Title and artist: more")
        assertEquals(true, (media.textSp ?: 0) > 14)
        // Under 0: the favorites come up closer.
        compose
            .onNodeWithContentDescription("Space below")
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.SetProgress) { it(-500f) }
        assertEquals(MediaLook.GAP_BOTTOM_DP.first, media.gapBottomDp)
    }

    @Test
    fun `reset clears only these values`() {
        settings.value =
            Settings(
                notifications = NotificationSettings(media = true, mediaLook = MediaLook(artDp = 64, gapBottomDp = 8)),
            )
        showRoute()

        compose.onNodeWithText("► Reset size and spacing").performScrollTo().performClick()

        assertEquals(MediaLook(), media)
        assertEquals(true, settings.value.notifications.media)
        compose.onNodeWithText("► Reset size and spacing").assertIsNotEnabled()
    }

    private val exact = MediaLook(artDp = 64, buttonDp = 27, textSp = 17, gapTopDp = 24, gapBottomDp = 16)

    @Test
    fun `screenshot size and spacing`() {
        settings.value = Settings(notifications = NotificationSettings(media = true, mediaLook = exact))
        showRoute()
        compose.onNodeWithText("MEDIA CONTROLS: SIZE AND SPACING").performScrollTo()
        compose.onRoot().captureRoboImage("SettingsScreen_media_look.png")
    }

    @Test
    @Config(qualifiers = "+de")
    fun `screenshot size and spacing in German`() {
        settings.value = Settings(notifications = NotificationSettings(media = true, mediaLook = exact))
        showRoute()
        compose.onNodeWithText("MEDIENSTEUERUNG: GRÖSSE UND ABSTÄNDE").performScrollTo()
        compose.onRoot().captureRoboImage("Settings_de_Media_look.png")
    }
}
