package io.github.nobuddyorg.pixelbuddy

import android.content.pm.LauncherApps
import android.os.Process
import android.os.SystemClock
import android.os.UserManager
import android.util.Log
import android.view.MotionEvent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Backdrop
import io.github.nobuddyorg.pixelbuddy.core.data.settings.IconStyleSetting
import io.github.nobuddyorg.pixelbuddy.core.data.settings.MovingSkyMode
import io.github.nobuddyorg.pixelbuddy.core.data.settings.MovingSkySettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.PetSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.SetupStep
import io.github.nobuddyorg.pixelbuddy.core.data.settings.TemperatureUnit
import io.github.nobuddyorg.pixelbuddy.core.data.settings.WeatherPlace
import io.github.nobuddyorg.pixelbuddy.core.data.settings.WeatherSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.WorldSettings
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.IconPreset
import io.github.nobuddyorg.pixelbuddy.core.weather.Coordinates
import io.github.nobuddyorg.pixelbuddy.core.weather.WeatherCache
import io.github.nobuddyorg.pixelbuddy.core.weather.WeatherReport
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * The README screenshots (#71): PixelBuddy on an emulator with real installed apps, so every icon is a real app icon
 * drawn by PixelBuddy. Only runs when asked (`-Pandroid.testInstrumentationRunnerArguments.readmeScreenshots=true`,
 * see .github/workflows/readme-screenshots.yml); the PNGs land in [OUTPUT_DIR] on the device.
 *
 * Time, battery, weather and the status bar are fixed, so the pictures only change when PixelBuddy or the system
 * image's apps do. The app icons are only used on the device; the repository only gets the screenshots.
 */
@RunWith(AndroidJUnit4::class)
class ReadmeScreenshots {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val device = UiDevice.getInstance(instrumentation)
    private val context = instrumentation.targetContext
    private val pkg = context.packageName

    @Before
    fun prepare() {
        assumeTrue(
            "README screenshots only on request",
            InstrumentationRegistry.getArguments().getString(ARGUMENT) == "true",
        )
        shell("rm -rf $OUTPUT_DIR")
        shell("mkdir -p $OUTPUT_DIR")
        fixDevice()
        runBlocking {
            context.appContainer.settings.update {
                it.copy(
                    setup = SetupStep.Done,
                    favorites = favoriteApps(),
                    iconStyle = IconStyleSetting(),
                    weather = WeatherSettings(enabled = true, unit = TemperatureUnit.Celsius, place = BERLIN),
                )
            }
        }
        // A fresh report, so home shows it without going online.
        WeatherCache(File(context.noBackupFilesDir, "weather.json")).write(
            WeatherReport(
                temperatureCelsius = 4.0,
                weatherCode = CLEAR_SKY,
                isDay = false,
                coordinates = Coordinates(BERLIN.latitude, BERLIN.longitude).rounded(),
                fetchedAt = Instant.now(),
            ),
        )
        shell("cmd role add-role-holder --user 0 android.app.role.HOME $pkg")
        device.pressHome()
        assertTrue(device.wait(Until.hasObject(By.pkg(pkg).depth(0)), TIMEOUT_MS), "PixelBuddy isn't home")
    }

    @After
    fun restore() {
        if (InstrumentationRegistry.getArguments().getString(ARGUMENT) != "true") return
        demo("exit")
        shell("appops set $pkg $USAGE_STATS default")
        shell("dumpsys battery reset")
        shell("wm density reset")
        shell("wm size reset")
        shell("settings put global auto_time 1")
        shell("settings put global auto_time_zone 1")
    }

    @Test
    fun captureTheReadmeScreens() {
        assertNotNull(device.wait(Until.findObject(By.desc(RAIL)), TIMEOUT_MS), "home didn't show")
        renderIcons()
        snap("home")

        holdOnRail(letter = 'C') { snap("rail") }
        device.pressHome()

        device.findObject(By.textContains("SEARCH")).click()
        val field = device.wait(Until.findObject(By.focused(true)), TIMEOUT_MS)
        assertNotNull(field, "the search field isn't focused")
        field.text = "ca"
        snap("search")
        device.pressBack()
        device.pressBack()
        device.pressHome()

        // The moving sky (#81) on a clear night at 21:45: the moon, stars, clouds; it never stands still, so the
        // shot is taken when waiting for that gives up.
        moveSky(MovingSkySettings(MovingSkyMode.Lively))
        snap("home-moving-sky")
        moveSky(MovingSkySettings())

        // The pixel world (#101): the calm moving sky, the pet and the sky that reacts to the day. Nothing was used in
        // the three hours before 21:45 on the clock set back, so the evening is calm: the stars are out and the pet
        // naps. The usage access is allowed from the shell, as a person would in Android's settings, and taken back.
        shell("appops set $pkg $USAGE_STATS allow")
        showWorld(on = true)
        snap("home-world")
        // The same evening with a retro world over the sky (#303).
        showBackdrop(Backdrop.PirateIsland)
        snap("home-retro-world")
        showBackdrop(Backdrop.None)
        showWorld(on = false)
        shell("appops set $pkg $USAGE_STATS default")

        runBlocking {
            context.appContainer.settings.update { it.copy(iconStyle = IconStyleSetting(IconPreset.NeonLines.name)) }
        }
        renderIcons()
        showBackdrop(Backdrop.SynthwaveHighway)
        snap("home-neon")
        showBackdrop(Backdrop.None)

        longPressEmptySpace()
        assertNotNull(device.wait(Until.findObject(By.text("App icons")), TIMEOUT_MS), "settings didn't open")
        device.findObject(By.text("App icons")).click()
        device.wait(Until.findObject(By.text("Style of all icons")), TIMEOUT_MS).click()
        assertNotNull(device.wait(Until.findObject(By.textContains("Apply")), TIMEOUT_MS), "no icon editor")
        snap("icon-editor")
        device.pressBack()
        device.pressBack()
        device.pressBack()
    }

    /** A screen like a Galaxy S24, Fri 6 Nov 21:45 in Berlin, 58 % battery and a tidy status bar. */
    private fun fixDevice() {
        shell("wm size 1080x2340")
        shell("wm density $DENSITY")
        shell("settings put global auto_time 0")
        shell("settings put global auto_time_zone 0")
        shell("settings put system time_12_24 24")
        shell("cmd alarm set-timezone ${ZONE.id}")
        shell("dumpsys battery unplug")
        shell("dumpsys battery set status $BATTERY_DISCHARGING")
        shell("dumpsys battery set level $BATTERY")
        shell("settings put global sysui_demo_allowed 1")
        demo("enter")
        resetClockAndStatusBar()
    }

    /** Back to 21:45 (rendering icons takes minutes on an emulator) and the status bar as set; before every shot. */
    private fun resetClockAndStatusBar() {
        shell("cmd alarm set-time ${TIME.atZone(ZONE).toInstant().toEpochMilli()}")
        val clock = shell("date +%H:%M").trim()
        if (clock != "21:45") Log.w(TAG, "The time couldn't be set, the screenshots show $clock")
        demo("clock", "hhmm" to "2145")
        demo("battery", "level" to "$BATTERY", "plugged" to "false")
        demo("network", "wifi" to "show", "level" to "4")
        demo("network", "mobile" to "hide")
        demo("notifications", "visible" to "false")
        demo("status", "volume" to "hide", "bluetooth" to "hide", "alarm" to "hide")
    }

    /** Well-known apps of the system image first, then others, so home shows icons people recognize. */
    private fun favoriteApps(): List<AppKey> {
        val user = Process.myUserHandle()
        val serial = context.getSystemService(UserManager::class.java).getSerialNumberForUser(user)
        val activities =
            context
                .getSystemService(LauncherApps::class.java)
                .getActivityList(null, user)
                .filter { it.componentName.packageName != pkg }
        Log.i(TAG, "Apps: " + activities.joinToString { "${it.label} (${it.componentName.packageName})" })
        val ranked =
            activities.sortedWith(
                compareBy(
                    { PREFERRED.indexOf(it.componentName.packageName).let { i -> if (i < 0) Int.MAX_VALUE else i } },
                    { it.label.toString() },
                ),
            )
        return ranked.take(FAVORITES).map {
            AppKey(it.componentName.packageName, it.componentName.className, serial)
        }
    }

    /** Touches the rail at ★, drags to [letter] and holds there while [whileHeld] runs, like a finger would. */
    private fun holdOnRail(
        letter: Char,
        whileHeld: () -> Unit,
    ) {
        val rail = device.findObject(By.desc(RAIL)).visibleBounds
        // ★, A–Z, #: every entry has the same height.
        val cell = rail.height() / RAIL_ENTRIES.toFloat()
        val x = rail.exactCenterX()
        val startY = rail.top + cell / 2
        val endY = rail.top + (letter - 'A' + 1.5f) * cell
        val downTime = SystemClock.uptimeMillis()
        instrumentation.touch(downTime, MotionEvent.ACTION_DOWN, x, startY)
        for (step in 1..DRAG_STEPS) {
            instrumentation.touch(downTime, MotionEvent.ACTION_MOVE, x, startY + (endY - startY) * step / DRAG_STEPS)
            SystemClock.sleep(DRAG_STEP_MS)
        }
        try {
            whileHeld()
        } finally {
            instrumentation.touch(downTime, MotionEvent.ACTION_UP, x, endY)
        }
    }

    private fun longPressEmptySpace() {
        val x = device.displayWidth / 2
        val y = device.displayHeight * 4 / 5
        device.swipe(x, y, x, y, LONG_PRESS_STEPS)
    }

    /**
     * Renders every app's icon in the style now set, into the cache home reads, and waits for it. Waiting for the
     * screen to stop changing isn't enough: neon icons render in the background for a while before the first shows.
     */
    private fun renderIcons() =
        runBlocking {
            val container = context.appContainer
            container.iconRepository.prewarm(
                apps =
                    container.appRepository.home
                        .first()
                        .apps
                        .map { it.app },
                styles = container.settings.iconStyles.first(),
                densityDpi = DENSITY,
                iconDp =
                    container.settings.appearance
                        .first()
                        .look.iconDp,
            )
        }

    /** Saves the screen as [name].png once it stops changing: icons rendered, animations over. */
    private fun snap(name: String) {
        resetClockAndStatusBar()
        device.waitForIdle()
        waitUntilStill()
        shell("screencap -p $OUTPUT_DIR/$name.png")
    }

    /** Neon icons take a while in a debug build on an emulator; a blinking text cursor never settles, hence the cap. */
    private fun waitUntilStill() {
        val deadline = SystemClock.uptimeMillis() + STILL_TIMEOUT_MS
        var previous = instrumentation.uiAutomation.takeScreenshot()
        while (SystemClock.uptimeMillis() < deadline) {
            SystemClock.sleep(STILL_INTERVAL_MS)
            val current = instrumentation.uiAutomation.takeScreenshot()
            val still = previous != null && current != null && previous.sameAs(current)
            previous?.recycle()
            previous = current
            if (still) break
        }
        previous?.recycle()
    }

    private fun demo(
        command: String,
        vararg extras: Pair<String, String>,
    ) {
        val args = extras.joinToString(" ") { (key, value) -> "-e $key $value" }
        shell("am broadcast -a com.android.systemui.demo -e command $command $args")
    }

    private fun shell(command: String): String = device.executeShellCommand(command)

    private fun moveSky(sky: MovingSkySettings) =
        runBlocking {
            context.appContainer.settings.update { it.copy(appearance = it.appearance.copy(movingSky = sky)) }
        }

    /** A retro world over home's sky, or none. */
    private fun showBackdrop(backdrop: Backdrop) =
        runBlocking {
            context.appContainer.settings.update { it.copy(appearance = it.appearance.copy(backdrop = backdrop)) }
        }

    /** The pixel world with its calm moving sky, the pet and the sky reacting to the day; or all of it off again. */
    private fun showWorld(on: Boolean) =
        runBlocking {
            context.appContainer.settings.update {
                it.copy(
                    appearance =
                        it.appearance.copy(
                            movingSky = if (on) MovingSkySettings(MovingSkyMode.Calm) else MovingSkySettings(),
                        ),
                    world = WorldSettings(habits = on),
                    pet = PetSettings(enabled = on),
                )
            }
        }

    private companion object {
        const val TAG = "ReadmeScreenshots"
        const val ARGUMENT = "readmeScreenshots"
        const val OUTPUT_DIR = "/data/local/tmp/readme-screenshots"
        const val RAIL = "Alphabet"
        const val RAIL_ENTRIES = 28
        const val FAVORITES = 7
        const val DENSITY = 450
        const val BATTERY = 58
        const val BATTERY_DISCHARGING = 3
        const val CLEAR_SKY = 0

        /** The app op behind Android's usage access. */
        const val USAGE_STATS = "GET_USAGE_STATS"
        const val TIMEOUT_MS = 10_000L
        const val STILL_TIMEOUT_MS = 20_000L
        const val STILL_INTERVAL_MS = 1_500L
        const val DRAG_STEPS = 10
        const val DRAG_STEP_MS = 30L

        /** Swipe steps of about 5 ms each, standing still: a long press. */
        const val LONG_PRESS_STEPS = 200

        val ZONE: ZoneId = ZoneId.of("Europe/Berlin")
        val TIME: LocalDateTime = LocalDateTime.of(2026, 11, 6, 21, 45)
        val BERLIN = WeatherPlace("Berlin", country = "Germany", latitude = 52.52, longitude = 13.41)

        val PREFERRED =
            listOf(
                "com.android.chrome",
                "com.google.android.apps.maps",
                "com.google.android.gm",
                "com.google.android.youtube",
                "com.google.android.apps.photos",
                "com.google.android.dialer",
                "com.google.android.apps.messaging",
                "com.google.android.calendar",
                "com.google.android.deskclock",
            )
    }
}
