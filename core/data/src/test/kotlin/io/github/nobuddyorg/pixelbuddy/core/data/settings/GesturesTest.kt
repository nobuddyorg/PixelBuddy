package io.github.nobuddyorg.pixelbuddy.core.data.settings

import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GesturesTest {
    @Test
    fun `nothing locks by default and the double tap is off`() {
        assertFalse(Gestures().usesLock)
        assertEquals(GestureAction.Nothing, Gestures().doubleTap)
    }

    @Test
    fun `any gesture set to lock uses the lock service`() {
        assertTrue(Gestures(doubleTap = GestureAction.Lock).usesLock)
        assertTrue(Gestures(swipeUp = GestureAction.Lock).usesLock)
        assertTrue(Gestures(swipeDown = GestureAction.Lock).usesLock)
        assertTrue(Gestures(swipeUp = GestureAction.Settings, longPress = GestureAction.Lock).usesLock)
        assertTrue(Gestures(swipeLeft = GestureAction.Lock).usesLock)
        assertTrue(Gestures(swipeRight = GestureAction.Lock).usesLock)
    }

    @Test
    fun `a long press forced to open the settings doesn't lock`() {
        // No swipe opens the settings, so the long press does, whatever is stored.
        assertFalse(Gestures(longPress = GestureAction.Lock).usesLock)
    }

    @Test
    fun `the search button hides only while a gesture opens the search`() {
        assertTrue(Gestures().showsSearchButton)
        // The swipe up opens the search by default.
        assertFalse(Gestures(searchButton = false).showsSearchButton)
        assertTrue(Gestures(searchButton = false, swipeUp = GestureAction.Nothing).showsSearchButton)
        assertFalse(
            Gestures(searchButton = false, swipeUp = GestureAction.Nothing, doubleTap = GestureAction.Search)
                .showsSearchButton,
        )
        assertFalse(
            Gestures(searchButton = false, swipeUp = GestureAction.Settings, longPress = GestureAction.Search)
                .showsSearchButton,
        )
    }

    @Test
    fun `a swipe down to the notifications doesn't count as opening the search`() {
        // It opens the search only where the shade can't be pulled, which isn't sure.
        val gestures = Gestures(swipeUp = GestureAction.Nothing, swipeDown = GestureAction.Notifications)

        assertFalse(gestures.opensSearch)
        assertTrue(gestures.copy(searchButton = false).showsSearchButton)
    }

    @Test
    fun `a long press forced to open the settings doesn't open the search`() {
        // No swipe opens the settings, so the long press does, whatever is stored.
        assertFalse(Gestures(swipeUp = GestureAction.Nothing, longPress = GestureAction.Search).opensSearch)
    }

    @Test
    fun `a gesture to the list of all apps doesn't count as opening the search, so the button stays`() {
        // The A-to-Z list is an alternative to the search, not a way to it (#117).
        val gestures = Gestures(swipeUp = GestureAction.AllApps, searchButton = false)

        assertFalse(gestures.opensSearch)
        assertTrue(gestures.showsSearchButton)
        assertEquals(GestureAction.AllApps, gestures.action(Gesture.SwipeUp))
        assertNull(gestures.app(Gesture.SwipeUp))
        // With the double tap opening the search, the button may hide again.
        assertFalse(gestures.copy(doubleTap = GestureAction.Search).showsSearchButton)
    }

    // Sideways swipes and opening an app (#96)

    private val clock = AppKey("pkg.clock", "pkg.clock.Main", 0)
    private val notes = AppKey("pkg.notes", "pkg.notes.Main", 0)

    @Test
    fun `the sideways swipes do nothing by default`() {
        assertEquals(GestureAction.Nothing, Gestures().swipeLeft)
        assertEquals(GestureAction.Nothing, Gestures().swipeRight)
        assertEquals(emptySet(), Gestures().appKeys)
        Gesture.entries.forEach { assertNull(Gestures().app(it), it.name) }
    }

    @Test
    fun `a sideways swipe to the settings frees the long press`() {
        val gestures = Gestures(swipeLeft = GestureAction.Settings, longPress = GestureAction.Lock)

        assertEquals(GestureAction.Lock, gestures.effectiveLongPress)
        assertTrue(gestures.usesLock)
        assertEquals(GestureAction.Settings, Gestures(swipeRight = GestureAction.Settings).effectiveLongPress)
    }

    @Test
    fun `a sideways swipe can open the search, so the button may hide`() {
        val gestures =
            Gestures(swipeUp = GestureAction.Nothing, swipeRight = GestureAction.Search, searchButton = false)

        assertTrue(gestures.opensSearch)
        assertFalse(gestures.showsSearchButton)
    }

    @Test
    fun `every gesture can open its own app`() {
        fun key(gesture: Gesture) = AppKey("pkg.${gesture.name}", "Main", 0)
        // The swipe up keeps the settings reachable, so the long press is free.
        var gestures = Gestures(swipeUp = GestureAction.Settings, button = HomeButton(enabled = true))
        val others = Gesture.entries - Gesture.SwipeUp
        others.forEach { gestures = gestures.with(it, GestureAction.App, key(it)) }

        others.forEach { gesture ->
            assertEquals(GestureAction.App, gestures.action(gesture), gesture.name)
            assertEquals(key(gesture), gestures.app(gesture), gesture.name)
        }
        assertEquals(others.map(::key).toSet(), gestures.appKeys)

        // Now no swipe opens the settings: the long press does, and so opens no app.
        gestures = gestures.with(Gesture.SwipeUp, GestureAction.App, key(Gesture.SwipeUp))
        assertEquals(key(Gesture.SwipeUp), gestures.app(Gesture.SwipeUp))
        assertEquals(GestureAction.Settings, gestures.action(Gesture.LongPress))
        assertNull(gestures.app(Gesture.LongPress))
        assertEquals(Gesture.entries.size, gestures.appKeys.size)
    }

    @Test
    fun `an app is kept only while the gesture opens one`() {
        val opens = Gestures().with(Gesture.SwipeLeft, GestureAction.App, clock)
        assertEquals(clock, opens.app(Gesture.SwipeLeft))
        assertEquals(clock, opens.swipeLeftApp)

        val locks = opens.with(Gesture.SwipeLeft, GestureAction.Lock, notes)
        assertEquals(GestureAction.Lock, locks.swipeLeft)
        assertNull(locks.swipeLeftApp)
        assertEquals(emptySet(), locks.appKeys)
    }

    @Test
    fun `the actions read as stored, the long press as used`() {
        val gestures =
            Gestures(
                swipeUp = GestureAction.Notifications,
                swipeDown = GestureAction.Search,
                swipeLeft = GestureAction.Lock,
                swipeRight = GestureAction.Settings,
                doubleTap = GestureAction.Search,
                tripleTap = GestureAction.Cartridges,
                longPress = GestureAction.Nothing,
            )

        assertEquals(
            listOf(
                GestureAction.Notifications,
                GestureAction.Search,
                GestureAction.Lock,
                GestureAction.Settings,
                GestureAction.Search,
                GestureAction.Cartridges,
                GestureAction.Nothing,
            ),
            Gesture.entries.filterNot { it.onButton }.map(gestures::action),
        )
    }

    @Test
    fun `uninstalled apps are dropped, the gesture still says it opens an app`() {
        val gestures =
            Gestures(swipeUp = GestureAction.Settings)
                .with(Gesture.SwipeDown, GestureAction.App, notes)
                .with(Gesture.SwipeLeft, GestureAction.App, clock)
                .with(Gesture.SwipeRight, GestureAction.App, clock)
                .with(Gesture.DoubleTap, GestureAction.App, clock)
                .with(Gesture.TripleTap, GestureAction.App, clock)
                .with(Gesture.LongPress, GestureAction.App, clock)

        val after = gestures.without(setOf(clock))

        assertEquals(setOf(notes), after.appKeys)
        assertEquals(GestureAction.App, after.swipeRight)
        assertNull(after.app(Gesture.SwipeRight))
        assertEquals(notes, after.app(Gesture.SwipeDown))
        assertEquals(gestures, gestures.without(setOf(AppKey("pkg.other", "Main", 0))))
    }

    @Test
    fun `without locking, a gesture that locks does nothing, and the others stay`() {
        val locks = Gesture.entries.fold(Gestures()) { all, gesture -> all.with(gesture, GestureAction.Lock) }
        val nothing = Gesture.entries.fold(Gestures()) { all, gesture -> all.with(gesture, GestureAction.Nothing) }
        assertEquals(nothing, locks.withoutLockService())

        val others = Gestures(swipeLeft = GestureAction.Settings).with(Gesture.DoubleTap, GestureAction.App, clock)
        assertEquals(others, others.withoutLockService())
    }

    @Test
    fun `the settings refer to the apps the gestures open`() {
        val settings = Settings(gestures = Gestures().with(Gesture.DoubleTap, GestureAction.App, clock))

        assertEquals(setOf(clock), settings.appKeys)
    }

    private val lockActions =
        setOf(GestureAction.Lock, GestureAction.PowerMenu, GestureAction.Screenshot, GestureAction.Recents)

    @Test
    fun `locking, the power menu, screenshots and the recent apps need the lock service, nothing else does (#382)`() {
        GestureAction.entries.forEach { action ->
            val gestures = Gestures(doubleTap = action)
            assertEquals(action in lockActions, gestures.needsLockService, "$action")
            assertEquals(action in lockActions, Settings(gestures = gestures).needsLockService, "$action")
            // Where there is no service, just these do nothing.
            val left = if (action in lockActions) GestureAction.Nothing else action
            assertEquals(left, gestures.withoutLockService().doubleTap, "$action")
        }
        assertFalse(Gestures(doubleTap = GestureAction.PowerMenu).usesLock)
    }

    @Test
    fun `the floating button is off at first and its gestures count only while it is on (#382)`() {
        val off =
            Gestures()
                .with(
                    Gesture.ButtonTap,
                    GestureAction.Lock,
                ).with(Gesture.ButtonSwipeUp, GestureAction.Search)
        assertFalse(Gestures().button.enabled)
        assertEquals(GestureAction.Nothing, off.action(Gesture.ButtonTap))
        assertFalse(off.needsLockService || off.usesLock)
        assertTrue(off.copy(swipeUp = GestureAction.Nothing, searchButton = false).showsSearchButton)

        val on = off.copy(button = off.button.copy(enabled = true))
        assertEquals(GestureAction.Lock, on.action(Gesture.ButtonTap))
        assertTrue(on.needsLockService && on.usesLock)
        assertFalse(on.copy(swipeUp = GestureAction.Nothing, searchButton = false).showsSearchButton)
        // Its settings aren't the way to the settings: it can be turned off at any time.
        assertEquals(
            GestureAction.Settings,
            on.with(Gesture.ButtonTap, GestureAction.Settings).action(Gesture.LongPress),
        )
    }

    @Test
    fun `switched on as it is, the floating button needs no lock service (#382)`() {
        assertFalse(Gestures(button = HomeButton(enabled = true)).needsLockService)
    }

    @Test
    fun `the button shows the icon of what a tap does until another is picked (#382)`() {
        val button = Gestures().with(Gesture.ButtonTap, GestureAction.PowerMenu).button
        assertEquals(ButtonIcon.Power, button.shownIcon)
        assertEquals(ButtonIcon.Heart, button.copy(icon = ButtonIcon.Heart).shownIcon)
        // Each action has its own.
        assertEquals(
            GestureAction.entries.size,
            GestureAction.entries
                .map(ButtonIcon::of)
                .toSet()
                .size,
        )
        ButtonIcon.entries.forEach { icon ->
            assertEquals(8, icon.pixels.size, icon.name)
            assertTrue(icon.pixels.all { it.length == 8 }, icon.name)
        }
    }

    @Test
    fun `a group is kept only while the gesture opens one (#382)`() {
        Gesture.entries.forEach { gesture ->
            val start = Gestures(swipeUp = GestureAction.Settings, button = HomeButton(enabled = true))
            // Keeps the long press free to choose: the settings are on a swipe whichever gesture this is.
            val free = start.with(Gesture.SwipeDown, GestureAction.Settings)
            val one = free.with(gesture, GestureAction.Group, group = "g1", app = clock)
            assertEquals("g1", one.group(gesture), "$gesture")
            assertEquals(emptySet(), one.appKeys)
            assertNull(free.with(gesture, GestureAction.Group).group(gesture))
            assertNull(one.with(gesture, GestureAction.Lock, group = "g1").group(gesture))
            assertEquals(free.with(gesture, GestureAction.Lock), one.with(gesture, GestureAction.Lock))
        }
    }
}
