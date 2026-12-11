package io.github.nobuddyorg.pixelbuddy

import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.graphics.Rect
import android.os.Process
import android.os.SystemClock
import android.os.UserManager
import android.view.MotionEvent
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Appearance
import io.github.nobuddyorg.pixelbuddy.core.data.settings.GestureAction
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Gestures
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.SetupStep
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import leakcanary.DetectLeaksAfterTestSuccess
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Home's main flows on a real Android (#295), with settings like those of the phone the rail broke on in v1.15.0:
 * swipe left opens an app (the system Settings app here), swipe up the search, a triple tap the cartridges, the
 * rail's letters show only while touched, no ▲ Search; some favorites of the apps the emulator has.
 *
 * Every touch goes through Android's real input pipeline, injected with real timing by UiAutomator or as touchscreen
 * events, not through Compose's test input. `HomeFlowsTest` in `:feature:home` runs these flows and more under
 * Robolectric, where a touch never meets the real dispatch: there a view change under a finger that took a gesture
 * detector off home didn't end a drag along the rail, on the phone it did. The outcomes are read as TalkBack reads
 * them: the rail ("Alphabet") says which letter it marks, "Favorites" on the favorites.
 */
@RunWith(AndroidJUnit4::class)
class HomeFlowsOnDeviceTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val device = UiDevice.getInstance(instrumentation)
    private val context = instrumentation.targetContext
    private val pkg = context.packageName

    @get:Rule
    val leaks = DetectLeaksAfterTestSuccess()

    /** The settings before the test, put back after it: the other emulator tests start from their own. */
    private var before: Settings? = null

    /** The favorites' labels, as home shows them. */
    private lateinit var favorites: List<String>

    @Before
    fun showHomeLikeThePhone() {
        val apps =
            context
                .getSystemService(LauncherApps::class.java)
                .getActivityList(null, Process.myUserHandle())
                .filter { it.componentName.packageName != pkg }
        val settingsApp = apps.firstOrNull { it.componentName.packageName == SETTINGS_APP }
        assertNotNull(settingsApp, "no Settings app on this image")
        // Apps every image has one of first, then any others: the search looks for Settings, so it is none of them.
        val chosen =
            apps
                .filter { it.componentName.packageName != SETTINGS_APP }
                .sortedWith(compareBy({ preferred(it) }, { it.label.toString() }))
                .take(FAVORITE_COUNT)
        assertTrue(chosen.size >= 2, "fewer than two apps besides Settings: ${apps.map { it.label }}")
        favorites = chosen.map { it.label.toString() }
        val keys = chosen.map(::keyOf)

        val store = context.appContainer.settings
        runBlocking {
            before = store.settings.first()
            store.update {
                Settings(
                    favorites = keys,
                    gestures =
                        Gestures(
                            swipeUp = GestureAction.Search,
                            swipeDown = GestureAction.Notifications,
                            longPress = GestureAction.Settings,
                            tripleTap = GestureAction.Cartridges,
                            swipeLeft = GestureAction.App,
                            swipeLeftApp = keyOf(settingsApp),
                            searchButton = false,
                        ),
                    appearance = Appearance(railOnlyWhileTouched = true),
                    setup = SetupStep.Done,
                )
            }
            // Home reads the favorites from the apps it found: wait until they are there.
            withTimeout(TIMEOUT_MS) {
                context.appContainer.appRepository.home
                    .first { home -> home.favorites.map { it.key } == keys }
            }
        }

        device.executeShellCommand("cmd role add-role-holder --user 0 android.app.role.HOME $pkg")
        device.pressHome()
        assertTrue(device.wait(Until.hasObject(By.pkg(pkg).depth(0)), TIMEOUT_MS), "PixelBuddy isn't home")
        backToFavorites()
    }

    @After
    fun restoreSettings() {
        val settings = before ?: return
        runBlocking { context.appContainer.settings.update { settings } }
    }

    @Test
    fun aDragAlongTheRailFromTheFavoritesGoesOnThroughSeveralLetters() {
        val letters = lettersWithApps()
        assertTrue(letters.size >= 3, "fewer than three letters with apps: $letters")
        val first = letters.first()
        val middle = letters[letters.size / 2]
        val last = letters.last()
        val rail = railBounds()
        val x = railX(rail)

        // One finger from ★ down the rail. The first letter with apps opens the list of all apps under it; in v1.15.0
        // that ended the drag there (#295), so the rail stayed at the first letter whatever came after.
        val downTime = SystemClock.uptimeMillis()
        var y = railY(rail, Rail.FAVORITES)
        instrumentation.touch(downTime, MotionEvent.ACTION_DOWN, x, y)
        try {
            y = moveAlong(downTime, x, y, railY(rail, middle))
            assertTrue(
                waitFor { railState() == middle },
                "the drag stopped at ${railState()} on its way past $first to $middle",
            )
            y = moveAlong(downTime, x, y, railY(rail, last))
        } finally {
            instrumentation.touch(downTime, MotionEvent.ACTION_UP, x, y)
        }

        assertTrue(waitFor { railState() == last }, "the drag ended at ${railState()} instead of $last")
        assertTrue(waitFor { showsSection(last) }, "the list of all apps doesn't show $last")
    }

    @Test
    fun aTapOnARailLetterShowsItsAppsAndBackTheFavorites() {
        val letters = lettersWithApps()
        assertTrue(letters.isNotEmpty(), "no letter with apps")
        val letter = letters[letters.size / 2]
        val rail = railBounds()

        device.click(railX(rail).toInt(), railY(rail, letter).toInt())

        assertTrue(waitFor { railState() == letter }, "the rail marks ${railState()} instead of $letter")
        assertTrue(waitFor { showsSection(letter) }, "the list of all apps doesn't show $letter")
        device.pressBack()
        assertTrue(waitFor { railState() == FAVORITES_STATE }, "Back led to ${railState()}, not the favorites")
        assertNotNull(device.wait(Until.findObject(By.desc(favorites.first())), TIMEOUT_MS), "no favorites")
    }

    @Test
    fun aSwipeUpOpensTheSearchWhichFindsAnAppAsItIsTyped() {
        // Up the middle of home, away from the rail and the screen's edges (the system's gestures).
        val x = device.displayWidth * 2 / 5
        device.swipe(x, device.displayHeight * 3 / 5, x, device.displayHeight / 4, SWIPE_STEPS)

        val field = device.wait(Until.findObject(By.clazz(EDIT_TEXT)), TIMEOUT_MS)
        assertNotNull(field, "the swipe up didn't open the search")
        field.text = QUERY
        assertTrue(device.wait(Until.hasObject(By.clazz(EDIT_TEXT).text(QUERY)), TIMEOUT_MS), "nothing typed")

        assertNotNull(
            device.wait(Until.findObject(By.desc("Settings")), TIMEOUT_MS),
            "the search doesn't find Settings",
        )
        backToFavorites()
    }

    @Test
    fun aLongPressOnAFavoriteOpensItsMenuAndBackClosesIt() {
        val favorite = device.wait(Until.findObject(By.desc(favorites.first())), TIMEOUT_MS)
        assertNotNull(favorite, "${favorites.first()} isn't on home")

        favorite.longClick()

        assertNotNull(device.wait(Until.findObject(By.textContains(REORDER)), TIMEOUT_MS), "the menu didn't open")
        device.pressBack()
        assertTrue(device.wait(Until.gone(By.textContains(REORDER)), TIMEOUT_MS), "Back didn't close the menu")
        assertTrue(waitFor { railState() == FAVORITES_STATE }, "Back led to ${railState()}, not the favorites")
    }

    @Test
    fun aSwipeLeftOnTheFavoritesOpensItsAppAndHomeComesBack() {
        val favorite = device.wait(Until.findObject(By.desc(favorites.first())), TIMEOUT_MS)
        assertNotNull(favorite, "${favorites.first()} isn't on home")
        val y = favorite.visibleBounds.centerY()
        // Across the first favorite, right to left, starting left of the rail and away from the screen's edges.
        val from = minOf(device.displayWidth * 7 / 10, railBounds().left - device.displayWidth / 20)

        device.swipe(from, y, device.displayWidth / 5, y, SWIPE_STEPS)

        assertTrue(
            device.wait(Until.hasObject(By.pkg(SETTINGS_APP).depth(0)), TIMEOUT_MS),
            "the swipe left didn't open Settings",
        )
        device.pressHome()
        assertTrue(device.wait(Until.hasObject(By.pkg(pkg).depth(0)), TIMEOUT_MS), "Home didn't come back")
        assertTrue(waitFor { railState() == FAVORITES_STATE }, "home came back at ${railState()}, not the favorites")
    }

    // The rail: ★, A–Z and # (no groups are set), in equal cells over the letters' block.

    /** The letters (and #) with apps, top to bottom, from the sections of the list of all apps. */
    private fun lettersWithApps(): List<String> {
        val sections =
            runBlocking {
                context.appContainer.appRepository.home
                    .first()
                    .sections
                    .map { it.key }
            }
        return Rail.KEYS.drop(1).filter { it in sections }
    }

    private fun railBounds(): Rect {
        val rail = device.wait(Until.findObject(By.desc(RAIL)), TIMEOUT_MS)
        assertNotNull(rail, "the rail isn't on home")
        return rail.visibleBounds
    }

    /** On the letters' inner half: their outer half may be in the system's Back strip (#112). */
    private fun railX(rail: Rect) = rail.left + rail.width() / 4f

    /** The middle of [key]'s cell, on the screen. */
    private fun railY(
        rail: Rect,
        key: String,
    ) = rail.top + (Rail.KEYS.indexOf(key) + 0.5f) * rail.height() / Rail.KEYS.size

    /** Moves the finger down since [downTime] from [fromY] to [toY] in steps of a 60 Hz touchscreen; returns [toY]. */
    private fun moveAlong(
        downTime: Long,
        x: Float,
        fromY: Float,
        toY: Float,
    ): Float {
        for (step in 1..DRAG_STEPS) {
            SystemClock.sleep(FRAME_MS)
            instrumentation.touch(downTime, MotionEvent.ACTION_MOVE, x, fromY + (toY - fromY) * step / DRAG_STEPS)
        }
        return toY
    }

    /** What the rail marks, as TalkBack says it: "Favorites" on the favorites, a letter in the list of all apps. */
    private fun railState(): String? =
        runCatching {
            val rail = device.findObject(By.desc(RAIL)) ?: return null
            // The compat wrapper also reads it on Android 10, where it isn't the node's own yet.
            AccessibilityNodeInfoCompat.wrap(rail.accessibilityNodeInfo).stateDescription?.toString()
        }.getOrNull()

    /** The list of all apps shows [letter]'s section: its heading is on screen. */
    private fun showsSection(letter: String) =
        device.findObjects(By.text(letter)).any { found ->
            runCatching { AccessibilityNodeInfoCompat.wrap(found.accessibilityNodeInfo).isHeading }.getOrDefault(false)
        }

    /** Back until home shows the favorites, as after a search or the list; fails if it doesn't. */
    private fun backToFavorites() {
        for (back in 1..BACKS) {
            if (waitFor(SHORT_MS) { railState() == FAVORITES_STATE }) break
            device.pressBack()
        }
        assertTrue(waitFor { railState() == FAVORITES_STATE }, "home doesn't show the favorites: ${railState()}")
        favorites.forEach { label ->
            assertTrue(device.wait(Until.hasObject(By.desc(label)), TIMEOUT_MS), "the favorite $label isn't on home")
        }
    }

    /** Waits up to [timeout] ms for [condition], asking again every [POLL_MS] ms. */
    private fun waitFor(
        timeout: Long = TIMEOUT_MS,
        condition: () -> Boolean,
    ): Boolean {
        val end = SystemClock.uptimeMillis() + timeout
        while (!condition()) {
            if (SystemClock.uptimeMillis() > end) return false
            SystemClock.sleep(POLL_MS)
        }
        return true
    }

    /** Where [app] is in [PREFERRED]; after all of them if it isn't. */
    private fun preferred(app: LauncherActivityInfo) =
        PREFERRED.indexOf(app.componentName.packageName).let { if (it < 0) PREFERRED.size else it }

    private fun keyOf(app: LauncherActivityInfo): AppKey {
        val serial = context.getSystemService(UserManager::class.java).getSerialNumberForUser(app.user)
        return AppKey(app.componentName.packageName, app.componentName.className, serial)
    }

    /** The rail's entries without groups, as home's rail lays them out. */
    private object Rail {
        const val FAVORITES = "★"
        val KEYS = listOf(FAVORITES) + ('A'..'Z').map(Char::toString) + "#"
    }

    private companion object {
        const val SETTINGS_APP = "com.android.settings"
        const val RAIL = "Alphabet"
        const val FAVORITES_STATE = "Favorites"
        const val REORDER = "Reorder favorites"
        const val QUERY = "Sett"
        const val EDIT_TEXT = "android.widget.EditText"
        const val FAVORITE_COUNT = 4
        const val BACKS = 3
        const val SHORT_MS = 1_000L
        const val POLL_MS = 100L

        /** 12 moves 16 ms apart: about 0.2 s per stretch, a quick but ordinary finger. */
        const val DRAG_STEPS = 12
        const val FRAME_MS = 16L

        /** UiAutomator's swipe steps take about 5 ms each: 0.1 s, a flick. */
        const val SWIPE_STEPS = 20

        /** Apps of the emulator images (AOSP and Google's), in the order they are picked as favorites. */
        val PREFERRED =
            listOf(
                "com.android.dialer",
                "com.google.android.dialer",
                "com.android.contacts",
                "com.google.android.contacts",
                "com.android.deskclock",
                "com.google.android.deskclock",
                "com.android.camera2",
                "com.android.calendar",
                "com.google.android.calendar",
                "com.android.messaging",
                "com.google.android.apps.messaging",
            )
    }
}
