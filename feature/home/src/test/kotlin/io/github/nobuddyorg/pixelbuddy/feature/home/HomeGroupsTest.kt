package io.github.nobuddyorg.pixelbuddy.feature.home

import android.content.ComponentName
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.width
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppGroup
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppRepository
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppSorter
import io.github.nobuddyorg.pixelbuddy.core.data.apps.GroupIcon
import io.github.nobuddyorg.pixelbuddy.core.data.apps.GroupOpening
import io.github.nobuddyorg.pixelbuddy.core.data.apps.GroupPlacement
import io.github.nobuddyorg.pixelbuddy.core.data.apps.GroupSettings
import io.github.nobuddyorg.pixelbuddy.core.data.apps.HomeApps
import io.github.nobuddyorg.pixelbuddy.core.data.apps.HomeList
import io.github.nobuddyorg.pixelbuddy.core.data.apps.LauncherApp
import io.github.nobuddyorg.pixelbuddy.core.data.notifications.AppNotification
import io.github.nobuddyorg.pixelbuddy.core.data.settings.GestureAction
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Gestures
import io.github.nobuddyorg.pixelbuddy.core.data.settings.SettingsRepository
import io.github.nobuddyorg.pixelbuddy.core.data.usage.LimitState
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.IconPreset
import io.github.nobuddyorg.pixelbuddy.core.rail.GroupsOnRail
import io.github.nobuddyorg.pixelbuddy.core.rail.Rail
import io.github.nobuddyorg.pixelbuddy.core.testing.FakeAppSource
import io.github.nobuddyorg.pixelbuddy.core.testing.assertAccessible
import io.github.nobuddyorg.pixelbuddy.core.testing.launcherApp
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowToast
import java.io.File
import java.time.Duration
import java.util.Locale
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What TalkBack says of a group's header: open or closed. */
private val GroupStates = listOf("Open", "Closed", "Geöffnet", "Geschlossen")

/** App groups in the list of all apps and in the long-press menu (#91). */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-420dpi")
class HomeGroupsTest {
    @get:Rule
    val compose = createComposeRule()

    @get:Rule
    val folder = TemporaryFolder()

    private val icons by lazy { FakeIcons.repository(folder.root) }
    private val sorter = AppSorter(Locale.GERMANY)

    private val firefox = launcherApp("Firefox")
    private val signal = launcherApp("Signal")
    private val threema = launcherApp("Threema")
    private val chess = launcherApp("Chess")
    private val maps = launcherApp("Maps")
    private val zug = launcherApp("Zug")
    private val apps = listOf(firefox, signal, threema, chess, maps, zug)

    private val chats = AppGroup("chats", "Chats", GroupIcon.Chat, listOf(threema.key, signal.key))
    private val games = AppGroup("games", "Spiele", GroupIcon.Games, listOf(chess.key))
    private val work = AppGroup("work", "Arbeit", GroupIcon.Work)

    private val actions = mutableListOf<AppAction>()
    private val launched = mutableListOf<LauncherApp>()
    private val edited = mutableListOf<String>()
    private var resetKey by mutableIntStateOf(0)
    private var closeSearch by mutableIntStateOf(0)

    /** Home as the repository makes it: the groups in [settings] with the apps that show. */
    private fun home(
        settings: GroupSettings = GroupSettings(listOf(chats, games, work)),
        hidden: List<LauncherApp> = emptyList(),
        all: List<LauncherApp> = apps,
    ): HomeApps {
        val visible = sorter.sort(all - hidden.toSet())
        val groups = HomeList.groups(visible, settings, sorter)
        return HomeApps(
            favorites = listOf(firefox),
            apps = visible,
            hidden = sorter.sort(hidden),
            groups = groups,
            sections = HomeList.arrange(visible, groups, settings, sorter),
            groupOpening = settings.opening,
        )
    }

    private var shown by mutableStateOf(HomeApps())

    /** The most used apps in the search; null while they are off. */
    private var mostUsed by mutableStateOf<List<LauncherApp>?>(null)

    private fun show(
        home: HomeApps = home(),
        paused: Set<AppKey> = emptySet(),
        limits: Map<AppKey, LimitState> = emptyMap(),
        notifications: List<AppNotification> = emptyList(),
        setContent: (@Composable () -> Unit) -> Unit = compose::setContent,
    ) {
        shown = home
        setContent {
            HomeScreen(
                home = shown,
                onAppClick = { app, _ -> launched += app },
                onAppAction = { actions += it },
                onOpenSettings = {},
                resetKey = resetKey,
                // The list of all apps by a double tap, away from the rail.
                gestures = Gestures(doubleTap = GestureAction.AllApps),
                icon = { app -> AppIcon(app, icons, IconPreset.Default.style) },
                onEditGroup = { edited += it.id },
                mostUsed = mostUsed,
                notifications = notifications,
                marks = AppMarks(limits = limits, paused = paused),
                closeSearch = closeSearch,
            )
        }
    }

    private fun openList() {
        compose.onRoot().performTouchInput { doubleClick(Offset(width / 2f, height * 0.8f)) }
        compose.waitForIdle()
    }

    private fun group(name: String) = compose.onNode(hasContentDescription(name, substring = true) and isGroup())

    private fun isGroup() =
        SemanticsMatcher("is a group") { node ->
            node.config.getOrNull(SemanticsProperties.StateDescription) in GroupStates
        }

    private fun hasState(state: String) = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, state)

    private fun rows(label: String) = compose.onAllNodesWithContentDescription(label).fetchSemanticsNodes().size

    private fun hasPaneTitle(title: String) = SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, title)

    private fun top(node: SemanticsNodeInteraction) = node.fetchSemanticsNode().boundsInRoot.top

    /** Where a section's label is. */
    private fun label(text: String) = top(compose.onNode(hasText(text) and isHeading()))

    /** Where an app's row is. */
    private fun appAt(label: String) = top(compose.onNodeWithContentDescription(label))

    /** Where a group's header is. */
    private fun groupAt(name: String) = top(group(name))

    @Test
    fun `groups show at the top of the list, closed, their apps only in them, and open in place`() {
        show()
        openList()

        compose.onNode(hasText("GROUPS") and isHeading()).assertIsDisplayed()
        // The rail marks their ■, which TalkBack names, not "■".
        compose.onNodeWithContentDescription("Alphabet").assert(hasState("Groups"))
        // By name; one without apps isn't shown.
        group("Chats").assert(hasContentDescription("Chats, group, 2 apps")).assert(hasState("Closed"))
        group("Spiele").assert(hasContentDescription("Spiele, group, 1 app"))
        assertEquals(0, compose.onAllNodesWithContentDescription("Arbeit", substring = true).fetchSemanticsNodes().size)
        assertTrue(groupAt("Chats") < groupAt("Spiele"))
        assertTrue(groupAt("Spiele") < appAt("Firefox"))
        assertEquals(0, rows("Signal"))

        group("Chats").performClick()

        group("Chats").assert(hasState("Open"))
        // Under it, in list order, with the app below them after.
        assertTrue(groupAt("Chats") < appAt("Signal"))
        assertTrue(appAt("Signal") < appAt("Threema"))
        assertTrue(appAt("Threema") < groupAt("Spiele"))
        compose.onNodeWithContentDescription("Signal").performClick()
        assertEquals(listOf(signal), launched)

        group("Chats").performClick()
        assertEquals(0, rows("Signal"))
    }

    @Test
    fun `grouped apps keep their letter too when chosen, each row with its own menu`() {
        show(home(GroupSettings(listOf(chats), appsInList = true)))
        openList()
        assertEquals(1, rows("Signal"))

        group("Chats").performClick()
        assertEquals(2, rows("Signal"))
        compose.onAllNodesWithContentDescription("Signal")[0].performTouchInput { longClick() }

        assertEquals(1, compose.onAllNodes(hasPaneTitle("Signal")).fetchSemanticsNodes().size)
    }

    @Test
    fun `sorted, the groups sit among the apps under the letter of their name`() {
        show(home(GroupSettings(listOf(chats, games, work), GroupPlacement.Sorted)))
        openList()

        compose.onNodeWithText("GROUPS").assertDoesNotExist()
        // Chats under C, Spiele under S: the apps in them aren't among the letters.
        assertTrue(label("C") < groupAt("Chats"))
        assertTrue(groupAt("Chats") < label("F"))
        assertTrue(label("S") < groupAt("Spiele"))
        assertTrue(groupAt("Spiele") < label("Z"))
    }

    @Test
    fun `at the bottom, the groups come after the letters`() {
        show(home(GroupSettings(listOf(chats), GroupPlacement.Bottom)))
        openList()
        compose.onNodeWithText("Zug").assertExists()

        assertTrue(appAt("Zug") < label("GROUPS"))
    }

    @Test
    fun `open groups stay open after Back and Home`() {
        show()
        openList()
        group("Spiele").performClick()

        compose.onNodeWithText("◄ BACK").performClick()
        resetKey++
        compose.waitForIdle()
        openList()

        group("Spiele").assert(hasState("Open"))
        assertEquals(1, rows("Chess"))
    }

    @Test
    fun `open groups stay open across a rotation (#250)`() {
        val restoration = StateRestorationTester(compose)
        show(setContent = restoration::setContent)
        openList()
        group("Spiele").performClick()

        restoration.emulateSavedInstanceStateRestore()

        group("Spiele").assert(hasState("Open"))
        assertEquals(1, rows("Chess"))
    }

    @Test
    fun `a long press on a group edits it`() {
        show()
        openList()

        group("Spiele").performTouchInput { longClick() }

        assertEquals(listOf("games"), edited)
        group("Spiele").assert(hasState("Closed"))
    }

    @Test
    fun `the menu adds an app to a group, moves it, takes it out or starts a new group`() {
        show()

        compose.onAllNodesWithContentDescription("Firefox")[0].performTouchInput { longClick() }
        compose.onNodeWithText("► Add to group").performClick()
        // Every group by name, empty ones too, then a new one; the menu's own entries are gone.
        listOf("► Arbeit", "► Chats", "► Spiele", "► New group").forEach {
            compose.onNodeWithText(it).assertIsDisplayed()
        }
        compose.onNodeWithText("► Hide").assertDoesNotExist()
        compose.onNodeWithText("► Chats").performClick()
        compose.onNode(hasPaneTitle("Firefox")).assertDoesNotExist()

        openList()
        group("Chats").performClick()
        compose.onNodeWithContentDescription("Signal").performTouchInput { longClick() }
        compose.onNodeWithText("► Change group").assertIsDisplayed()
        // Under it, the group the app is in.
        compose.onNode(hasText("Chats") and hasAnyAncestor(hasPaneTitle("Signal"))).assertIsDisplayed()
        compose.onNodeWithText("► Change group").performClick()
        compose.onNodeWithText("► Chats").assertDoesNotExist()
        compose.onNodeWithText("► Spiele").performClick()

        compose.onNodeWithContentDescription("Threema").performTouchInput { longClick() }
        compose.onNodeWithText("► Change group").performClick()
        compose.onNodeWithText("► Remove from Chats").performClick()

        compose.onNodeWithContentDescription("Maps").performTouchInput { longClick() }
        compose.onNodeWithText("► Add to group").performClick()
        compose.onNodeWithText("► New group").performClick()

        assertEquals(
            listOf(
                AppAction.SetGroup(firefox, "chats"),
                AppAction.SetGroup(signal, "games"),
                AppAction.SetGroup(threema, null),
                AppAction.NewGroup(maps),
            ),
            actions,
        )
    }

    @Test
    fun `a hidden app keeps its group but is in none, and its menu offers none, until it shows again`() {
        show(home(hidden = listOf(signal)))
        openList()

        group("Chats").assert(hasContentDescription("Chats, group, 1 app")).performClick()
        assertEquals(0, rows("Signal"))
        compose.onNodeWithText("◄ BACK").performClick()
        compose.onNodeWithText("▲ SEARCH").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("sig")
        compose.onNodeWithContentDescription("Signal, Hidden").performTouchInput { longClick() }

        compose.onNodeWithText("► Show again").assertIsDisplayed()
        compose.onNodeWithText("► Add to group").assertDoesNotExist()
        compose.onNodeWithText("► Change group").assertDoesNotExist()
    }

    @Test
    fun `a focus hides apps from their group and its count, paused ones keep their look and time (#95, #97)`() {
        val limit = LimitState(Duration.ofMinutes(25), Duration.ofMinutes(30))
        show(
            home().without(setOf(signal.key, chess.key)),
            paused = setOf(threema.key),
            limits = mapOf(threema.key to limit),
        )
        openList()

        // Without any app left, a group isn't shown.
        assertEquals(0, compose.onAllNodesWithContentDescription("Spiele", substring = true).fetchSemanticsNodes().size)
        group("Chats").assert(hasContentDescription("Chats, group, 1 app")).performClick()

        assertEquals(0, rows("Signal"))
        compose
            .onNodeWithContentDescription("Threema, paused for focus")
            .assertIsDisplayed()
            .assert(hasState("5 min of 30 min left today"))
    }

    @Test
    fun `the search lists the groups while it lists every app, not with the most used apps`() {
        show()
        compose.onNodeWithText("▲ SEARCH").performClick()

        compose.onNode(hasText("GROUPS") and isHeading()).assertIsDisplayed()
        group("Chats").performClick()
        compose.onNodeWithContentDescription("Signal").performClick()
        assertEquals(listOf(signal), launched)
        // Opening it ended the search.
        compose.onNodeWithText("▲ SEARCH").performClick()
        // The group stayed open.
        group("Chats").assert(hasState("Open"))

        Espresso.pressBack()
        mostUsed = listOf(maps)
        compose.onNodeWithText("▲ SEARCH").performClick()
        compose.onNodeWithText("MOST USED").assertIsDisplayed()
        compose.onNodeWithText("GROUPS").assertDoesNotExist()
    }

    @Test
    fun `groups are accessible`() {
        show()
        openList()
        group("Chats").performClick()

        compose.assertAccessible(48 * compose.density.density)
        group("Chats").assert(
            SemanticsMatcher("a long press edits it") {
                it.config.getOrNull(SemanticsActions.OnLongClick)?.label == "Edit group"
            },
        )
        compose.onAllNodesWithContentDescription("Firefox")[0].performTouchInput { longClick() }
        compose.onNodeWithText("► Add to group").performClick()
        compose.assertAccessible(48 * compose.density.density)
    }

    @Test
    fun `screenshot groups at the top, one open`() {
        show()
        openList()
        group("Chats").performClick()

        compose.onRoot().captureRoboImage("HomeScreen_groups.png")
    }

    @Test
    fun `screenshot groups sorted among the apps`() {
        show(home(GroupSettings(listOf(chats, games), GroupPlacement.Sorted, appsInList = true)))
        openList()
        group("Spiele").performClick()

        compose.onRoot().captureRoboImage("HomeScreen_groups_sorted.png")
    }

    /** The menu [title] opens right under the row [description], not over it. */
    private fun assertMenuUnder(
        description: String,
        title: String = description,
    ) {
        val row = compose.onNodeWithContentDescription(description)
        val bottom = row.fetchSemanticsNode().let { it.positionOnScreen.y + it.size.height }
        row.performTouchInput { longClick() }
        // Only an entry of the menu is sure to be laid out with it.
        compose.onNodeWithText("► Hide").assertIsDisplayed()
        compose.waitForIdle()
        assertEquals(
            bottom,
            compose
                .onNode(hasPaneTitle(title))
                .fetchSemanticsNode()
                .positionOnScreen.y,
            absoluteTolerance = 2f * compose.density.density,
        )
        Espresso.pressBack()
        compose.waitForIdle()
    }

    @Test
    fun `an app's menu opens under its row among the favorites, in the list, in a group and in the search`() {
        show()
        assertMenuUnder("Firefox")

        openList()
        group("Chats").performClick()
        assertMenuUnder("Signal")
        assertMenuUnder("Firefox")

        compose.onNodeWithText("▲ SEARCH").performClick()
        compose.waitForIdle()
        compose.onNode(hasSetTextAction()).performTextInput("fire")
        assertMenuUnder("Firefox")
    }

    @Test
    fun `screenshot the menu's group choice`() {
        show()
        compose.onAllNodesWithContentDescription("Firefox")[0].performTouchInput { longClick() }
        compose.onNodeWithText("► Add to group").performClick()
        compose.onNodeWithText("► New group").assertIsDisplayed()
        compose.waitForIdle()

        compose.onNode(hasPaneTitle("Firefox")).captureRoboImage("AppMenu_groups.png")
    }

    @Test
    @Config(qualifiers = "+de")
    fun `screenshot groups in German`() {
        show()
        openList()
        group("Chats").performClick()
        compose.onNode(hasText("GRUPPEN") and isHeading()).assertIsDisplayed()
        compose.onNodeWithContentDescription("Alphabet").assert(hasState("Gruppen"))
        compose.onRoot().captureRoboImage("HomeScreen_groups_de.png")
    }

    @Test
    @Config(qualifiers = "+de")
    fun `screenshot a grouped app's menu in German`() {
        show()
        openList()
        group("Chats").performClick()
        compose.onNodeWithContentDescription("Signal").performTouchInput { longClick() }
        compose.onNodeWithText("► Gruppe ändern").assertIsDisplayed()
        compose.onNode(hasPaneTitle("Signal")).captureRoboImage("AppMenu_group_de.png")
        compose.onNodeWithText("► Gruppe ändern").performClick()
        compose.onNodeWithText("► Aus Chats entfernen").assertIsDisplayed()
        compose.onNodeWithText("► Neue Gruppe").assertIsDisplayed()
    }

    // Groups that open as a pop-up

    private val popUps = GroupSettings(listOf(chats, games, work), opening = GroupOpening.PopUp)

    private fun popUp(name: String) = compose.onNode(hasPaneTitle(name))

    /** A tap on home beside the pop-up, above it. */
    private fun tapBeside() {
        compose.onRoot().performTouchInput { click(Offset(width / 2f, height * 0.1f)) }
        compose.waitForIdle()
    }

    @Test
    fun `as a pop-up, a group opens over the list, which stays as it was, and an app started from it closes it`() {
        show(home(popUps))
        openList()

        group("Chats").assert(hasState("Closed")).performClick()

        popUp("Chats").assertIsDisplayed()
        compose.onNode(hasText("Chats") and isHeading()).assertIsDisplayed()
        // Only its apps are there for TalkBack, in list order.
        assertTrue(appAt("Signal") < appAt("Threema"))
        assertEquals(0, rows("Firefox"))
        compose.onNodeWithContentDescription("Signal").performClick()

        assertEquals(listOf(signal), launched)
        popUp("Chats").assertDoesNotExist()
        group("Chats").assert(hasState("Closed"))
        assertEquals(0, rows("Signal"))
    }

    @Test
    fun `Back, a tap beside it and Home close the pop-up, a tap on its name doesn't`() {
        show(home(popUps))
        openList()

        group("Chats").performClick()
        compose.onNode(hasText("Chats") and isHeading()).performTouchInput { click() }
        popUp("Chats").assertIsDisplayed()
        Espresso.pressBack()
        popUp("Chats").assertDoesNotExist()
        // Back closed only the pop-up.
        group("Chats").performClick()
        tapBeside()
        popUp("Chats").assertDoesNotExist()
        group("Chats").performClick()
        resetKey++
        compose.waitForIdle()
        popUp("Chats").assertDoesNotExist()
        openList()
        popUp("Chats").assertDoesNotExist()
        assertEquals(emptyList(), launched)
    }

    @Test
    fun `an app's menu opens in the pop-up, which goes with its last app and stays away`() {
        show(home(popUps))
        openList()
        group("Spiele").performClick()

        compose.onNodeWithContentDescription("Chess").performTouchInput { longClick() }
        compose.onNodeWithText("► Hide").performClick()
        assertEquals(listOf<AppAction>(AppAction.Hide(chess)), actions)
        popUp("Spiele").assertIsDisplayed()
        shown = home(popUps, hidden = listOf(chess))
        compose.waitForIdle()
        popUp("Spiele").assertDoesNotExist()

        shown = home(popUps)
        compose.waitForIdle()
        popUp("Spiele").assertDoesNotExist()
        group("Spiele").assertIsDisplayed()
    }

    @Test
    fun `the pop-up stays open across a rotation`() {
        val restoration = StateRestorationTester(compose)
        show(home(popUps), setContent = restoration::setContent)
        openList()
        group("Chats").performClick()

        restoration.emulateSavedInstanceStateRestore()

        popUp("Chats").assertIsDisplayed()
    }

    @Test
    fun `a paused app keeps the pop-up open until it is opened anyway`() {
        show(home(popUps), paused = setOf(threema.key))
        openList()
        group("Chats").performClick()

        compose.onNodeWithContentDescription("Threema, paused for focus").performClick()
        popUp("Chats").assertIsDisplayed()
        closeSearch++
        compose.waitForIdle()

        popUp("Chats").assertDoesNotExist()
    }

    @Test
    fun `a group the search finds pops up over the search, which ends with an app started from it`() {
        show(home(popUps))
        compose.onNodeWithText("▲ SEARCH").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("chats")

        compose.onNode(hasText("Chats") and !hasSetTextAction()).performClick()
        popUp("Chats").assertIsDisplayed()
        Espresso.pressBack()
        popUp("Chats").assertDoesNotExist()
        // The search and what was typed are still there.
        compose.onNode(hasSetTextAction()).assert(hasText("chats"))
        compose.onNode(hasText("Chats") and !hasSetTextAction()).performClick()
        compose.onNodeWithContentDescription("Signal").performClick()

        assertEquals(listOf(signal), launched)
        popUp("Chats").assertDoesNotExist()
        compose.onNode(hasSetTextAction()).assertDoesNotExist()
    }

    @Test
    fun `the pop-up is accessible`() {
        show(home(popUps))
        openList()
        group("Chats").performClick()

        compose.assertAccessible(48 * compose.density.density)
        popUp("Chats").performSemanticsAction(SemanticsActions.Dismiss)
        popUp("Chats").assertDoesNotExist()
    }

    @Test
    fun `screenshot a group as a pop-up`() {
        show(home(popUps))
        openList()
        group("Chats").performClick()

        compose.onRoot().captureRoboImage("HomeScreen_group_pop_up.png")
    }

    @Test
    @Config(qualifiers = "w891dp-h411dp-land-420dpi", fontScale = 2f)
    fun `screenshot a large group as a pop-up in landscape with the largest font, it scrolls`() {
        val many = (1..20).map { launcherApp("Chat $it") }
        val large = AppGroup("large", "Everybody I ever talk to", GroupIcon.Chat, many.map { it.key })
        show(home(GroupSettings(listOf(large), opening = GroupOpening.PopUp), all = apps + many))
        openList()
        group("Everybody").performClick()

        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasContentDescription("Chat 20"))
        compose.onNodeWithContentDescription("Chat 20").assertIsDisplayed()
        compose.onRoot().captureRoboImage("HomeScreen_group_pop_up_large.png")
    }

    // The rail (#91)

    /** What TalkBack offers on the rail: its entries. */
    private fun railActions() =
        compose
            .onNodeWithContentDescription("Alphabet")
            .fetchSemanticsNode()
            .config[SemanticsActions.CustomActions]
            .map { it.label }

    /** Where [key] is on the rail of [keys], in the rail's coordinates. */
    private fun TouchInjectionScope.railAt(
        key: String,
        keys: List<String>,
    ) = Offset(centerX, (keys.indexOf(key) + 0.5f) * height / keys.size)

    private fun tapRail(
        key: String,
        keys: List<String>,
    ) = compose.onNodeWithContentDescription("Alphabet").performTouchInput { click(railAt(key, keys)) }

    @Test
    fun `the rail's square leads to the groups at the top, right below the favorites, and is never faded`() {
        show()
        val keys = Rail.keys(GroupsOnRail.Top)
        // The letters with apps: those in groups aren't among them.
        assertEquals(listOf("Favorites", "Groups", "Apps with F", "Apps with M", "Apps with Z"), railActions())
        assertEquals(listOf("★", "■", "A"), keys.take(3))

        tapRail("■", keys)

        compose.onNode(hasText("GROUPS") and isHeading()).assertIsDisplayed()
        group("Chats").assertIsDisplayed()
        compose.onNodeWithContentDescription("Alphabet").assert(hasState("Groups"))
        tapRail("Z", keys)
        compose.onNodeWithContentDescription("Alphabet").assert(hasState("Z"))
        // TalkBack's Groups goes there too.
        compose.runOnIdle {
            compose
                .onNodeWithContentDescription("Alphabet")
                .fetchSemanticsNode()
                .config[SemanticsActions.CustomActions]
                .first { it.label == "Groups" }
                .action()
        }
        compose.onNodeWithContentDescription("Alphabet").assert(hasState("Groups"))
    }

    @Test
    fun `at the bottom the square comes after #, sorted A–Z there is none, nor without groups to show`() {
        // Enough apps that the groups at the bottom are off screen at first.
        val many = apps + ('A'..'Y').map { launcherApp("$it App") }
        show(home(GroupSettings(listOf(chats, games), GroupPlacement.Bottom), all = many))
        val keys = Rail.keys(GroupsOnRail.Bottom)
        assertEquals("Groups", railActions().last())
        assertEquals(listOf("#", "■"), keys.takeLast(2))

        tapRail("■", keys)

        compose.onNode(hasText("GROUPS") and isHeading()).assertIsDisplayed()
        group("Spiele").assertIsDisplayed()
        compose.onNodeWithContentDescription("Alphabet").assert(hasState("Groups"))

        shown = home(GroupSettings(listOf(chats, games), GroupPlacement.Sorted))
        compose.waitForIdle()
        assertEquals(
            listOf("Favorites", "Apps with C", "Apps with F", "Apps with M", "Apps with S"),
            railActions().take(5),
        )
        assertTrue("Groups" !in railActions())
        shown = home(GroupSettings(listOf(work)))
        compose.waitForIdle()
        assertTrue("Groups" !in railActions())
    }

    @Test
    fun `screenshot the rail's square, dragged`() {
        show()
        val keys = Rail.keys(GroupsOnRail.Top)
        compose.onNodeWithContentDescription("Alphabet").performTouchInput {
            down(railAt("C", keys))
            moveTo(railAt("■", keys))
        }
        compose.onNodeWithContentDescription("Alphabet").assert(hasState("Groups"))

        compose.onRoot().captureRoboImage("HomeScreen_rail_groups.png")
        compose.onNodeWithContentDescription("Alphabet").performTouchInput { up() }
    }

    // The search (#91)

    private fun search(query: String) {
        compose.onNodeWithText("▲ SEARCH").performClick()
        compose.onNode(hasSetTextAction()).performTextInput(query)
    }

    @Test
    fun `the search finds a group by its name and opens it in the list of all apps, at its place`() {
        // Enough apps that the groups at the bottom are off screen at first.
        val many = apps + ('A'..'Y').map { launcherApp("$it App") }
        show(home(GroupSettings(listOf(chats, games, work), GroupPlacement.Bottom), all = many))
        search("spi")

        compose.onNode(hasText("GROUPS") and isHeading()).assertIsDisplayed()
        // With how many apps it shows; one without any isn't found.
        compose.onNodeWithContentDescription("Spiele, 1 app").assertIsDisplayed().performClick()

        group("Spiele").assertIsDisplayed().assert(hasState("Open"))
        compose.onNodeWithContentDescription("Chess").assertIsDisplayed()
        compose.onNodeWithText("◄ BACK").assertIsDisplayed()
        compose.onNodeWithContentDescription("Alphabet").assert(hasState("Groups"))
        compose.onNodeWithText("▲ SEARCH").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("arb")
        compose.onNodeWithText("No apps found").assertIsDisplayed()
    }

    @Test
    fun `sorted among the apps, a group found opens under its letter`() {
        show(home(GroupSettings(listOf(chats, games), GroupPlacement.Sorted)))
        search("chats")
        compose.onNodeWithContentDescription("Chats, 2 apps").performClick()

        group("Chats").assert(hasState("Open"))
        compose.onNodeWithContentDescription("Signal").assertIsDisplayed()
        compose.onNodeWithContentDescription("Alphabet").assert(hasState("C"))
    }

    @Test
    fun `Enter opens the best group while no app matches, an app otherwise`() {
        show()
        search("chat")
        compose.onNode(hasSetTextAction()).performImeAction()

        group("Chats").assert(hasState("Open"))
        assertEquals(emptyList(), launched)

        compose.onNodeWithText("◄ BACK").performClick()
        search("ch")
        compose.onNodeWithContentDescription("Chats, 2 apps").assertIsDisplayed()
        compose.onNode(hasSetTextAction()).performImeAction()
        assertEquals(listOf(chess), launched)
    }

    @Test
    fun `a search result says which group its app is in, the list of every app doesn't`() {
        show()
        search("sig")

        compose.onNode(hasText("Signal") and hasText("Chats", substring = true)).assertIsDisplayed()
        compose.onNode(hasSetTextAction()).performTextClearance()
        group("Chats").performClick()
        compose.onNode(hasText("Signal") and hasText("Chats", substring = true)).assertDoesNotExist()
    }

    @Test
    fun `screenshot a group found by the search`() {
        show()
        // Chess, which says its group, and the group Chats.
        search("ch")
        compose.onNode(hasText("GROUPS") and isHeading()).assertIsDisplayed()
        compose.onRoot().captureRoboImage("HomeScreen_search_groups.png")
    }

    @Test
    fun `a long group's name after a result leaves the app's name half the row`() {
        val jobs = launcherApp("Bundesagentur für Arbeit Jobsuche")
        val forms = AppGroup("forms", "Government, forms and services", GroupIcon.Work, listOf(jobs.key))
        assertEquals(AppGroup.MAX_NAME, forms.name.length)
        show(home(GroupSettings(listOf(forms)), all = apps + jobs))
        search("bund")

        // Both too long: each gets half and ends in "…". Before, the group's name took 70 % like "Last used": the
        // app's kept a few letters, and its match could end up in the "…" (#114).
        val name = compose.onNode(hasText(jobs.label), useUnmergedTree = true).getBoundsInRoot()
        val note = compose.onNode(hasText("  " + forms.name), useUnmergedTree = true).getBoundsInRoot()
        assertTrue(name.width >= note.width, "${jobs.label} is ${name.width} wide, its group ${note.width}")
        compose.onRoot().captureRoboImage("HomeScreen_search_groups_long.png")
    }

    // Notification dots (#24, #92)

    private fun notification(
        app: LauncherApp,
        title: String,
    ) = AppNotification(
        key = app.label + "/" + title,
        packageName = app.component.packageName,
        user = app.user,
        title = title,
        text = "",
        postedAt = 0,
        clearable = true,
    )

    @Test
    fun `a closed group's dot counts its apps' notifications, open its apps show theirs, paused ones none`() {
        show(
            notifications =
                listOf(
                    notification(signal, "Ada"),
                    notification(signal, "Bo"),
                    notification(threema, "Cy"),
                    notification(chess, "Your move"),
                ),
            paused = setOf(chess.key),
        )
        openList()

        group("Chats").assert(hasContentDescription("Chats, group, 2 apps, 3 notifications"))
        // Paused by a focus, its notifications would only call it back (#95).
        group("Spiele").assert(hasContentDescription("Spiele, group, 1 app"))
        group("Chats").performClick()

        group("Chats").assert(hasContentDescription("Chats, group, 2 apps"))
        compose.onNodeWithContentDescription("Signal, 2 notifications").assertIsDisplayed()
        compose.onNodeWithContentDescription("Threema, 1 notification").assertIsDisplayed()
    }

    @Test
    fun `a closed group counts a notification once, also with two of its package's activities in it`() {
        // One package, two entry points, like an office app's documents and its sheets.
        val docs = launcherApp("Office")
        val sheets =
            docs.copy(
                key = docs.key.copy(activityName = "pkg.office.Sheets"),
                label = "Sheets",
                originalLabel = "Sheets",
                component = ComponentName("pkg.office", "pkg.office.Sheets"),
            )
        val office = AppGroup("office", "Büro", GroupIcon.Work, listOf(docs.key, sheets.key))
        show(
            home(GroupSettings(listOf(office)), all = apps + docs + sheets),
            notifications = listOf(notification(docs, "Shared with you")),
        )
        openList()

        group("Büro").assert(hasContentDescription("Büro, group, 2 apps, 1 notification"))
    }

    @Test
    fun `screenshot a closed group's dot`() {
        show(notifications = listOf(notification(signal, "Ada"), notification(threema, "Cy")))
        openList()
        group("Chats").assert(hasContentDescription("Chats, group, 2 apps, 2 notifications"))

        compose.onRoot().captureRoboImage("HomeScreen_groups_dot.png")
    }

    // With the stored settings.

    private val storeJob = Job()

    @After
    fun closeSettings() = storeJob.cancel()

    @Test
    fun `the route puts an app into a group and says where, and opens the editors`() {
        val settings = SettingsRepository.create(File(folder.root, "settings.json"), TestIo + storeJob)
        runBlocking { settings.update { it.withGroups { g -> g.withGroup(chats) } } }
        val editors = mutableListOf<String>()
        val newWith = mutableListOf<LauncherApp>()
        val repository = AppRepository(FakeAppSource(apps), settings, dispatcher = TestIo)
        compose.setContent {
            HomeRoute(
                repository,
                settings,
                icons,
                onOpenSettings = {},
                onEditGroup = { editors += it },
                onNewGroup = { newWith += it },
            )
        }
        compose.assertWhenIdle { compose.onAllNodesWithText("▲ SEARCH").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("▲ SEARCH").performClick()
        compose.assertWhenIdle { rows("Maps") > 0 }

        compose.onNodeWithContentDescription("Maps").performTouchInput { longClick() }
        compose.onNodeWithText("► Add to group").performClick()
        compose.onNodeWithText("► Chats").performClick()

        compose.assertWhenIdle {
            runBlocking { settings.groups.first() }.group("chats")?.apps?.contains(maps.key) ==
                true
        }
        assertEquals("Maps is in Chats now", ShadowToast.getTextOfLatestToast())
        compose.assertWhenIdle { rows("Maps") == 0 }
        group("Chats").assert(hasContentDescription("Chats, group, 3 apps")).performTouchInput { longClick() }
        assertEquals(listOf("chats"), editors)
        group("Chats").performClick()
        compose.onNodeWithContentDescription("Zug").performTouchInput { longClick() }
        compose.onNodeWithText("► Add to group").performClick()
        compose.onNodeWithText("► New group").performClick()
        assertEquals(listOf(zug), newWith)
    }
}
