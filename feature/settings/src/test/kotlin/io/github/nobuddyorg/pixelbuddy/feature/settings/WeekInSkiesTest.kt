package io.github.nobuddyorg.pixelbuddy.feature.settings

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.WorldSettings
import io.github.nobuddyorg.pixelbuddy.core.data.usage.AppUsage
import io.github.nobuddyorg.pixelbuddy.core.data.usage.PhoneUse
import io.github.nobuddyorg.pixelbuddy.core.data.world.SkyWeek
import io.github.nobuddyorg.pixelbuddy.core.data.world.WorldState
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The week in skies (#199) on the pixel world's page: off until chosen, seven small skies, shared only as a picture. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-420dpi")
class WeekInSkiesTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val folder = TemporaryFolder()

    private val app: Application get() = ApplicationProvider.getApplicationContext()

    private val storeJob = Job()

    @After
    fun closeStore() = storeJob.cancel()

    /** Wednesday 2 December 2026, 15:00 in UTC. */
    private val clock = Clock.fixed(Instant.parse("2026-12-02T15:00:00Z"), ZoneOffset.UTC)

    private val settings = MutableStateFlow(Settings(world = WorldSettings(habits = true)))
    private val world get() = settings.value.world

    private val skyWeek by lazy {
        SkyWeek.create(File(folder.root, SkyWeek.FILE_NAME), Dispatchers.IO + storeJob)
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

    /** What home read on the day [back] days ago at [hour] UTC, as [state]. */
    private fun read(
        back: Long,
        state: WorldState,
        hour: Int = 10,
    ) = runBlocking {
        skyWeek.record(
            state,
            clock
                .instant()
                .minus(Duration.ofDays(back))
                .atZone(ZoneOffset.UTC)
                .withHour(hour)
                .toInstant(),
            ZoneOffset.UTC,
        )
    }

    private fun showRoute() =
        compose.setContent {
            PixelBuddyTheme {
                SettingsRoute(
                    store =
                        io.github.nobuddyorg.pixelbuddy.core.data.crash
                            .CrashReportStore(folder.newFolder()),
                    appVersion = "1.2.3",
                    settings = settings,
                    onUpdate = { change -> settings.value = change(settings.value) },
                    ioDispatcher = Dispatchers.Unconfined,
                    startPage = SettingsPage.World,
                    appUsage = Usage,
                    skyWeek = skyWeek,
                    clock = clock,
                )
            }
        }

    /** The strip as TalkBack reads it: every day by name, the oldest first. */
    private fun strip(spoken: String) =
        compose.onNode(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf(spoken)))

    /** Once the days are read from their file, which happens off the main thread, the strip [spoken] shows. */
    private fun stripShown(spoken: String) =
        strip(spoken).also {
            compose.waitUntil {
                compose
                    .onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf(spoken)))
                    .fetchSemanticsNodes()
                    .isNotEmpty()
            }
        }

    /** The share button, once the days are read. */
    private fun shareShown(text: String) =
        compose.onNodeWithText(text).also {
            compose.waitUntil { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
        }

    private val emptyWeek =
        "Thursday: not seen. Friday: not seen. Saturday: not seen. Sunday: not seen. Monday: not seen. " +
            "Tuesday: not seen. Wednesday: not seen"

    @Test
    fun `the week in skies is off until chosen and shows the seven days once on`() {
        showRoute()
        val toggle = compose.onNodeWithText("Week in skies")
        toggle.performScrollTo().assertIsDisplayed()
        assertFalse(world.week)
        compose.onNodeWithText("► Share as picture").assertDoesNotExist()

        toggle.performClick()

        assertTrue(world.week)
        stripShown(emptyWeek).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Today is the last one and still changes", substring = true).assertExists()

        toggle.performScrollTo().performClick()
        assertFalse(world.week)
        strip(emptyWeek).assertDoesNotExist()
    }

    @Test
    fun `each day shows the sky it mostly had, stars after a calm evening, and a day not seen stays empty`() {
        settings.value = Settings(world = WorldSettings(habits = true, week = true))
        read(6, WorldState(clouds = 1))
        read(5, WorldState(clouds = 3))
        read(5, WorldState(clouds = 3))
        read(5, WorldState(clouds = 0))
        read(3, WorldState(clouds = 2))
        read(2, WorldState(clouds = 0))
        read(2, WorldState(clouds = 0, starry = true), hour = 22)
        read(1, WorldState(clouds = 2))
        read(1, WorldState(clouds = 2, starry = true), hour = 21)
        read(0, WorldState(clouds = 0))

        showRoute()

        stripShown(
            "Thursday: a few clouds. Friday: overcast. Saturday: not seen. Sunday: cloudy. Monday: starry night. " +
                "Tuesday: stars between clouds. Wednesday: clear",
        ).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `not offered while the sky doesn't react to the day`() {
        settings.value = Settings(world = WorldSettings(habits = false, week = true))
        showRoute()

        compose.onNodeWithText("Movement").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Week in skies").assertDoesNotExist()
        compose.onNodeWithText("► Share as picture").assertDoesNotExist()
    }

    @Test
    fun `sharing hands the strip to the share sheet as a picture, readable only by the app picked`() {
        settings.value = Settings(world = WorldSettings(habits = true, week = true))
        read(0, WorldState(clouds = 2))
        showRoute()

        shareShown("► Share as picture").performScrollTo().performClick()
        compose.waitUntil { shadowOf(app).peekNextStartedActivity() != null }

        val chooser = shadowOf(app).nextStartedActivity
        assertEquals(Intent.ACTION_CHOOSER, chooser.action)
        assertEquals("Share week in skies", chooser.getCharSequenceExtra(Intent.EXTRA_TITLE).toString())
        @Suppress("DEPRECATION") // getParcelableExtra(String, Class) is API 33+.
        val send = assertNotNull(chooser.getParcelableExtra<Intent>(Intent.EXTRA_INTENT))
        assertEquals(Intent.ACTION_SEND, send.action)
        assertEquals("image/png", send.type)
        assertTrue(send.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        @Suppress("DEPRECATION")
        val uri = assertNotNull(send.getParcelableExtra<Uri>(Intent.EXTRA_STREAM))
        assertEquals("content", uri.scheme)
        assertEquals("${app.packageName}.share", uri.authority)
        assertEquals(uri, send.clipData?.getItemAt(0)?.uri)

        val picture = File(app.cacheDir, "shared/week-in-skies.png")
        val png = picture.readBytes()
        assertEquals(listOf(0x89, 'P'.code, 'N'.code, 'G'.code), png.take(4).map { it.toInt() and 0xFF })
    }

    @Test
    fun `a picture that can't be written is not shared, and nothing breaks (#242)`() {
        settings.value = Settings(world = WorldSettings(habits = true, week = true))
        read(0, WorldState(clouds = 2))
        // A folder where the picture goes: writing it fails, as on a full storage.
        File(app.cacheDir, "shared/week-in-skies.png").mkdirs()
        showRoute()

        shareShown("► Share as picture").performScrollTo().performClick()
        compose.waitForIdle()

        assertNull(shadowOf(app).peekNextStartedActivity())
        compose.onNodeWithText("► Share as picture").assertIsDisplayed()
    }

    @Test
    fun `screenshot the week in skies`() {
        settings.value = Settings(world = WorldSettings(habits = true, week = true))
        // Day by day, as they are read: a read of an earlier day drops the later ones as read ahead of time (#243).
        listOf(1, 3, 3, 2, 0, 1, 2).forEachIndexed { index, clouds ->
            if (index != 2) read(6L - index, WorldState(clouds = clouds))
            if (index == 3) read(3, WorldState(clouds = 0, starry = true), hour = 22)
        }
        showRoute()

        shareShown("► Share as picture").performScrollTo()
        compose.onRoot().captureRoboImage("SettingsScreen_world_week.png")
    }

    @Test
    @Config(qualifiers = "+de")
    fun `screenshot the week in skies in German`() {
        settings.value = Settings(world = WorldSettings(habits = true, week = true))
        read(1, WorldState(clouds = 3))
        read(0, WorldState(clouds = 1))
        showRoute()

        shareShown("► Als Bild teilen").performScrollTo()
        compose.onRoot().captureRoboImage("Settings_de_world_week.png")
    }
}
