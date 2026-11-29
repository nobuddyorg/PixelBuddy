package io.github.nobuddyorg.pixelbuddy.core.data.settings

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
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
}
