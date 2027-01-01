package io.github.nobuddyorg.pixelbuddy.feature.home

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppGroup
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppSorter
import io.github.nobuddyorg.pixelbuddy.core.data.apps.GroupIcon
import io.github.nobuddyorg.pixelbuddy.core.data.apps.GroupSettings
import io.github.nobuddyorg.pixelbuddy.core.data.apps.HomeApps
import io.github.nobuddyorg.pixelbuddy.core.data.apps.HomeList
import io.github.nobuddyorg.pixelbuddy.core.data.settings.ButtonIcon
import io.github.nobuddyorg.pixelbuddy.core.data.settings.ButtonSide
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Gesture
import io.github.nobuddyorg.pixelbuddy.core.data.settings.GestureAction
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Gestures
import io.github.nobuddyorg.pixelbuddy.core.data.settings.HomeButton
import io.github.nobuddyorg.pixelbuddy.core.data.settings.PetSkin
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PetColors
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PetMood
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelSymbol
import io.github.nobuddyorg.pixelbuddy.core.testing.assertAccessible
import io.github.nobuddyorg.pixelbuddy.core.testing.launcherApp
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.Locale
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The round floating button on home (#382): what it does, and that it covers nothing. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel7)
class FloatingButtonTest {
    @get:Rule
    val compose = createComposeRule()

    private val names = listOf("Calculator", "Camera", "Chess", "Clock", "Files", "Mail", "Maps", "Music", "Notes")
    private val apps = names.map { launcherApp(it) }

    private val done = mutableListOf<String>()
    private var gestures by mutableStateOf(Gestures())

    private fun home(favorites: Int): HomeApps {
        val sorter = AppSorter(Locale.ENGLISH)
        val visible = sorter.sort(apps)
        val settings =
            GroupSettings(listOf(AppGroup("play", "Games", GroupIcon.Games, listOf(launcherApp("Chess").key))))
        val groups = HomeList.groups(visible, settings, sorter)
        return HomeApps(
            favorites = apps.take(favorites),
            apps = visible,
            groups = groups,
            sections = HomeList.arrange(visible, groups, settings, sorter),
            groupOpening = settings.opening,
        )
    }

    /** Home's gestures as they are by default, with the button on. */
    private fun on(change: HomeButton.() -> HomeButton = { this }) =
        Gestures(button = HomeButton(enabled = true).change())

    private fun show(
        gestures: Gestures = on(),
        favorites: Int = 3,
        petAtEnd: Boolean? = null,
    ) {
        this.gestures = gestures
        compose.setContent {
            HomeScreen(
                home = home(favorites),
                onAppClick = { app, _ -> done += app.label },
                onAppAction = {},
                onOpenSettings = { done += "settings" },
                gestures = this.gestures,
                icon = { PixelSymbol(GroupIcon.Star.pixels, 48.dp) },
                onOpenNotifications = { done.add("notifications") },
                onOpenQuickSettings = { done.add("quick settings") },
                onLock = { done += "lock" },
                onPowerMenu = { done += "power menu" },
                onScreenshot = { done += "screenshot" },
                onMissingApp = { done += "no app" },
                onMissingGroup = { done += "no group" },
                pet =
                    petAtEnd?.let { fromEnd ->
                        { lane, paused ->
                            HomePet(
                                mood = PetMood.Happy,
                                colors = PetColors(PetSkin.Plum.body, PetSkin.Plum.shade),
                                name = null,
                                still = true,
                                lane = lane,
                                fromEnd = fromEnd,
                                paused = paused,
                            )
                        }
                    },
                petPlace = PetPlace(fromEnd = petAtEnd == true),
            )
        }
        compose.waitForIdle()
    }

    private fun button() = compose.onNodeWithTag(FLOATING_BUTTON_TAG)

    private fun bounds() = button().fetchSemanticsNode().boundsInRoot

    private fun swipeUp(dp: Float) =
        button().performTouchInput {
            down(center)
            repeat(10) { moveBy(Offset(0f, -dp * density / 10), delayMillis = 20) }
            // Rests first, so it is no flick.
            advanceEventTime(300)
            move()
            up()
        }

    private fun searchOpen() =
        compose.onAllNodes(hasSetTextAction(), useUnmergedTree = false).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun `there is none until it is switched on`() {
        show(Gestures())
        button().assertDoesNotExist()

        gestures = on()
        button().assertIsDisplayed()
    }

    @Test
    fun `a tap, a swipe up and a long press each do their own, and nothing of home's`() {
        show(
            on()
                .with(Gesture.ButtonTap, GestureAction.Lock)
                .with(Gesture.ButtonSwipeUp, GestureAction.PowerMenu)
                .with(Gesture.ButtonLongPress, GestureAction.Screenshot),
        )

        button().performTouchInput { click() }
        assertEquals(listOf("lock"), done)
        swipeUp(60f)
        assertEquals(listOf("lock", "power menu"), done)
        button().performTouchInput { longClick() }
        assertEquals(listOf("lock", "power menu", "screenshot"), done)
        assertFalse(searchOpen())

        // Too short for a swipe, too far for a tap; sideways and down do nothing.
        swipeUp(24f)
        button().performTouchInput {
            down(center)
            moveBy(Offset(-200f, 0f))
            up()
        }
        button().performTouchInput {
            down(center)
            moveBy(Offset(0f, 60 * density))
            up()
        }
        assertEquals(listOf("lock", "power menu", "screenshot"), done)
        assertFalse(searchOpen())
    }

    @Test
    fun `its actions work on home's gestures too`() {
        show(Gestures(doubleTap = GestureAction.QuickSettings))
        compose.onRoot().performTouchInput {
            click(Offset(centerX, 12 * density))
            advanceEventTime(100)
            click(Offset(centerX, 12 * density))
        }
        compose.waitForIdle()
        assertEquals(listOf("quick settings"), done)
    }

    @Test
    fun `a button whose long press does nothing takes a long hold as a tap`() {
        show(on().with(Gesture.ButtonTap, GestureAction.Lock).with(Gesture.ButtonLongPress, GestureAction.Nothing))
        button().performTouchInput { longClick() }
        assertEquals(listOf("lock"), done)
    }

    @Test
    fun `TalkBack names what a tap does and offers the swipe and the long press`() {
        show(
            on()
                .with(Gesture.ButtonTap, GestureAction.Lock)
                .with(Gesture.ButtonSwipeUp, GestureAction.PowerMenu)
                .with(Gesture.ButtonLongPress, GestureAction.App, launcherApp("Maps").key),
        )
        button().assertContentDescriptionEquals("Lock screen")
        val config = button().fetchSemanticsNode().config
        val swipe = config[SemanticsActions.CustomActions].single()
        assertEquals("Power menu", swipe.label)
        assertEquals("Open Maps", config[SemanticsActions.OnLongClick].label)
        compose.runOnIdle {
            config[SemanticsActions.OnClick].action?.invoke()
            swipe.action()
            config[SemanticsActions.OnLongClick].action?.invoke()
        }
        assertEquals(listOf("lock", "power menu", "Maps"), done)
        compose.assertAccessible(48 * compose.density.density)

        // Without a tap it says what it is, and offers only what it does.
        gestures =
            on()
                .with(Gesture.ButtonTap, GestureAction.Nothing)
                .with(Gesture.ButtonSwipeUp, GestureAction.Nothing)
                .with(Gesture.ButtonLongPress, GestureAction.Nothing)
        button().assertContentDescriptionEquals("Floating button")
        val none = button().fetchSemanticsNode().config
        assertEquals(
            listOf(null, null, null),
            listOf(
                none.getOrNull(SemanticsActions.OnClick),
                none.getOrNull(SemanticsActions.OnLongClick),
                none.getOrNull(SemanticsActions.CustomActions),
            ),
        )
    }

    @Test
    fun `a group opens as a pop-up, also where a tap on groups opens them in the list`() {
        show(on().with(Gesture.ButtonTap, GestureAction.Group, group = "play"))
        button().performClick()
        pane("Games").assertExists()
        compose.onNodeWithContentDescription("Chess").performClick()
        assertEquals(listOf("Chess"), done)
        pane("Games").assertDoesNotExist()

        // All groups, and from there one of them; Back goes the same way.
        gestures = on().with(Gesture.ButtonTap, GestureAction.Group)
        button().performClick()
        pane("Groups").assertExists()
        compose.onNodeWithContentDescription("Games, group, 1 app").performClick()
        pane("Games").assertExists()
        Espresso.pressBack()
        pane("Groups").assertExists()
        Espresso.pressBack()
        pane("Groups").assertDoesNotExist()

        gestures = on().with(Gesture.ButtonTap, GestureAction.Group, group = "deleted")
        button().performClick()
        assertEquals("no group", done.last())
    }

    private fun pane(title: String) =
        compose.onNode(
            SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, title),
        )

    @Test
    fun `it is only on the favorites, not in the list of all apps`() {
        show()
        button().performClick()
        compose.onNode(hasText("A") or hasText("C")).assertExists()
        button().assertDoesNotExist()

        Espresso.pressBack()
        button().assertIsDisplayed()
    }

    // Where it is.

    private fun rail() = compose.onNodeWithContentDescription("Alphabet").fetchSemanticsNode().boundsInRoot

    /** The letters of "▲ Search" itself: its touch target is as wide as the row. */
    private fun searchLabel(): Rect =
        compose.onNodeWithText("▲ SEARCH", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot

    /** Nothing it could cover: the letters, "▲ Search" and, scrolled to the end, the last favorite. */
    private fun assertCoversNothing() {
        val button = bounds()
        assertFalse(button.overlaps(rail()), "the letters")
        assertFalse(button.overlaps(searchLabel()), "▲ Search")
        compose.onNode(hasScrollToNodeAction()).performScrollToIndex(names.lastIndex)
        compose.waitForIdle()
        val last = compose.onNodeWithContentDescription(names.last()).fetchSemanticsNode().boundsInRoot
        assertFalse(bounds().overlaps(last), "the last favorite: ${bounds()} $last")
        assertTrue(
            button.bottom <=
                compose
                    .onRoot()
                    .fetchSemanticsNode()
                    .boundsInRoot.bottom,
        )
    }

    @Test
    fun `it covers neither the letters nor Search nor the last favorite`() {
        show(favorites = names.size)
        assertCoversNothing()
        // At the bottom right, before the letters.
        val density = compose.density.density
        assertEquals(rail().left - HomeButton.SIDE_DP * density, bounds().right, 1f)
        gestures = on { copy(side = ButtonSide.Start) }
        assertCoversNothing()
        assertEquals(HomeButton.SIDE_DP * density, bounds().left, 1f)
        gestures = on { copy(sideDp = 120) }
        assertCoversNothing()
        gestures = on { copy(bottomDp = 24) }
        assertCoversNothing()
    }

    @Test
    @Config(qualifiers = "w320dp-h480dp", fontScale = 2f)
    fun `on a small screen with the largest font it covers nothing either`() {
        show(favorites = names.size)
        assertCoversNothing()
        gestures = on { copy(side = ButtonSide.Start) }
        assertCoversNothing()
        // Farther up than the screen is high, it stays on it.
        gestures = on { copy(bottomDp = HomeButton.MAX_BOTTOM_DP, sideDp = HomeButton.MAX_SIDE_DP) }
        button().assertIsDisplayed()
        assertFalse(bounds().overlaps(rail()))
    }

    private fun spot(
        bar: Int = 48,
        label: Int? = 100,
        petAtEnd: Boolean? = null,
        atEnd: Boolean = true,
        side: Int = 8,
        bottom: Int = 0,
    ) = ButtonSpot.of(
        row = 320,
        bar = bar,
        label = label,
        petAtEnd = petAtEnd,
        size = 48,
        atEnd = atEnd,
        side = side,
        bottom = bottom,
        gap = 8,
        rowHeight = 64,
    )

    @Test
    fun `it goes above the row where it would cover Search or the pet, and the favorites make room`() {
        // Beside both: in the row, and the list is as it was.
        assertEquals(ButtonSpot(start = 264, bottom = 0, petTo = 256), spot(petAtEnd = false))
        assertEquals(ButtonSpot(start = 8, bottom = 0, petFrom = 64), spot(atEnd = false))
        // Over the label, or where the pet stands: above the row, with room under the last favorite.
        assertEquals(ButtonSpot(start = 192, bottom = 48, clear = 48), spot(side = 80))
        assertEquals(ButtonSpot(start = 264, bottom = 48, clear = 48), spot(petAtEnd = true))
        // A little higher: as much more room, until a whole row fits below it.
        assertEquals(28, spot(bottom = 28).clear)
        assertEquals(108, spot(bottom = 108).clear)
        assertEquals(0, spot(bottom = 112).clear)
        // No row at all: the list ends at the bottom.
        assertEquals(48, spot(bar = 0, label = null).clear)
    }

    @Test
    fun `the pet's lane ends at the button`() {
        assertEquals(PetLane.Span(16, 240), spot(label = null, petAtEnd = false).beside(PetLane.Span(16, 290)))
        assertEquals(
            PetLane.Span(64, 242),
            spot(label = null, petAtEnd = true, atEnd = false).beside(PetLane.Span(16, 290)),
        )
        assertEquals(PetLane.Span(16, 290), spot(bottom = 100).beside(PetLane.Span(16, 290)))
    }

    // Pictures.

    @Test
    fun `screenshot the floating button`() {
        show(on().with(Gesture.ButtonTap, GestureAction.Lock), favorites = 5)
        compose.onRoot().captureRoboImage("FloatingButton.png")
    }

    @Test
    fun `screenshot the floating button on the left, higher up, with an icon of its own`() {
        show(on { copy(side = ButtonSide.Start, bottomDp = 120, icon = ButtonIcon.Heart) }, favorites = 3)
        compose.onRoot().captureRoboImage("FloatingButton_left.png")
    }

    @Test
    fun `screenshot the floating button beside the pet`() {
        show(on().with(Gesture.ButtonTap, GestureAction.PowerMenu), petAtEnd = false)
        compose.onRoot().captureRoboImage("FloatingButton_pet.png")
    }
}
