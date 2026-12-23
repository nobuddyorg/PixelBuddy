package io.github.nobuddyorg.pixelbuddy.feature.settings

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.core.graphics.createBitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.nobuddyorg.pixelbuddy.core.data.background.BackgroundStore
import io.github.nobuddyorg.pixelbuddy.core.data.crash.CrashReportStore
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Appearance
import io.github.nobuddyorg.pixelbuddy.core.data.settings.BackgroundPicture
import io.github.nobuddyorg.pixelbuddy.core.data.settings.BackgroundSource
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.WallpaperSync
import io.github.nobuddyorg.pixelbuddy.core.designsystem.BackgroundLook
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyStyle
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyTheme
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.ZoneOffset
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The phone's wallpaper as home's background (#266), chosen next to the sky and a picture. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-420dpi")
class PhoneWallpaperSettingsTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val folder = TemporaryFolder()

    private val settings = MutableStateFlow(Settings())
    private val appearance get() = settings.value.appearance

    /** Whether the settings are open; false takes them away, like a rotation or Back. */
    private var open by mutableStateOf(true)

    private fun showRoute(io: CoroutineDispatcher = Dispatchers.Unconfined) {
        val store = CrashReportStore(folder.newFolder("crashes"))
        val backgrounds = BackgroundStore(folder.newFolder("backgrounds"))
        compose.setContent {
            if (open) {
                SettingsRoute(
                    store = store,
                    appVersion = "1.2.3",
                    settings = settings,
                    onUpdate = { change -> settings.value = change(settings.value) },
                    favoriteApps = flowOf(emptyList()),
                    apps = flowOf(emptyList()),
                    ioDispatcher = io,
                    backgrounds = backgrounds,
                )
            }
        }
    }

    private fun open(vararg rows: String) = rows.forEach { compose.onNodeWithText(it).performScrollTo().performClick() }

    /** Whether the sync can be set to [label]: its choice is on the page. */
    private fun syncOffers(label: String): Boolean =
        compose.onAllNodes(hasText(label)).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun `the sky until the phone's wallpaper is chosen, which turns the sync onto the home screen off`() {
        settings.value = Settings(appearance = Appearance(wallpaperSync = WallpaperSync.Both))
        showRoute()
        open("Sky & wallpaper")
        compose.onNodeWithText("Sky").assertIsSelected()
        assertTrue(syncOffers("Both"))

        compose.onNodeWithText("Phone's wallpaper").performScrollTo().performClick()

        assertEquals(BackgroundSource.PhoneWallpaper, appearance.background.source)
        assertEquals(WallpaperSync.Lock, appearance.wallpaperSync)
        compose.onNodeWithText("Phone's wallpaper").assertIsSelected()
        compose.onNodeWithText("a live one too", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Darker").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Make it retro").assertDoesNotExist()
        // The sync offers only the lock screen now, and says why.
        assertEquals(false, syncOffers("Both"))
        compose.onNodeWithText("Lock screen").performScrollTo().assertIsSelected()
        compose.onNodeWithText("only kept on the lock screen", substring = true).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `back to the sky, every sync can be chosen again`() {
        settings.value = Settings(appearance = Appearance(background = BackgroundPicture(phoneWallpaper = true)))
        showRoute()
        open("Sky & wallpaper")

        compose.onNodeWithText("Sky").performScrollTo().performClick()

        assertEquals(BackgroundSource.Sky, appearance.background.source)
        assertTrue(syncOffers("Both"))
        assertNull(appearance.background.image)
    }

    @Test
    fun `a picture picked becomes the background when the settings close before it is stored`() {
        val slowIo = StandardTestDispatcher()
        showRoute(slowIo)
        open("Sky & wallpaper", "Your picture")
        val picture = folder.newFile("holiday.png")
        picture.outputStream().use {
            createBitmap(8, 8).apply { eraseColor(Color.CYAN) }.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        val activity = shadowOf(compose.activity)
        val request = activity.nextStartedActivityForResult
        activity.receiveResult(request.intent, Activity.RESULT_OK, Intent().setData(Uri.fromFile(picture)))
        compose.waitForIdle()
        assertNull(appearance.background.image)

        open = false
        compose.waitForIdle()
        slowIo.scheduler.advanceUntilIdle()
        compose.waitForIdle()

        assertNotNull(appearance.background.image)
    }

    @Test
    fun `a picture still needs picking first, also from the phone's wallpaper`() {
        val actions = mutableListOf<SettingsAction>()
        compose.setContent {
            SettingsScreen(
                SettingsPage.Wallpaper,
                SettingsState(
                    appVersion = "1.2.3",
                    settings = Settings(appearance = Appearance(background = BackgroundPicture(phoneWallpaper = true))),
                    background = BackgroundUi(available = true),
                ),
                onAction = { actions += it },
                zone = ZoneOffset.UTC,
            )
        }

        compose.onNodeWithText("Your picture").performScrollTo().performClick()

        assertEquals(listOf<SettingsAction>(SettingsAction.PickBackground), actions)
    }

    @Test
    fun `screenshot the phone's wallpaper as background`() {
        val picture = BackgroundPicture(phoneWallpaper = true)
        val state =
            SettingsState(
                appVersion = "1.2.3",
                settings = Settings(appearance = Appearance(background = picture)),
                background = BackgroundUi(available = true),
            )
        compose.setContent {
            PixelBuddyTheme(
                PixelBuddyStyle(background = BackgroundLook(null, retro = false, dim = picture.dim / 100f)),
            ) {
                SettingsScreen(SettingsPage.Wallpaper, state, onAction = {}, zone = ZoneOffset.UTC)
            }
        }
        compose.onRoot().captureRoboImage("SettingsScreen_background_phone_wallpaper.png")
    }
}
