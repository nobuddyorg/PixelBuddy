package io.github.nobuddyorg.pixelbuddy.feature.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppGroup
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppRepository
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppSorter
import io.github.nobuddyorg.pixelbuddy.core.data.apps.FavoriteRef
import io.github.nobuddyorg.pixelbuddy.core.data.apps.GroupIcon
import io.github.nobuddyorg.pixelbuddy.core.data.apps.GroupOpening
import io.github.nobuddyorg.pixelbuddy.core.data.apps.GroupSettings
import io.github.nobuddyorg.pixelbuddy.core.data.apps.HomeApps
import io.github.nobuddyorg.pixelbuddy.core.data.apps.HomeFavorite
import io.github.nobuddyorg.pixelbuddy.core.data.apps.HomeList
import io.github.nobuddyorg.pixelbuddy.core.data.apps.LauncherApp
import io.github.nobuddyorg.pixelbuddy.core.data.notifications.AppNotification
import io.github.nobuddyorg.pixelbuddy.core.data.settings.SettingsRepository
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.IconPreset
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
import java.io.File
import java.util.Locale
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** App groups (#91) among the favorites, and the one entry with all groups. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-420dpi")
class FavoriteGroupsTest {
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
    private val apps = listOf(firefox, signal, threema, chess, maps)

    private val chats = AppGroup("chats", "Chats", GroupIcon.Chat, listOf(threema.key, signal.key))
    private val games = AppGroup("games", "Spiele", GroupIcon.Games, listOf(chess.key))

    private val launched = mutableListOf<LauncherApp>()
    private val edited = mutableListOf<String>()
    private val moved = mutableListOf<Pair<FavoriteRef, Int>>()
    private val removed = mutableListOf<FavoriteRef>()
    private var resetKey by mutableIntStateOf(0)
    private var shown by mutableStateOf(HomeApps())

    /** Home with Firefox, the chats, all groups and the maps as favorites, in that order. */
    private fun home(opening: GroupOpening = GroupOpening.InList): HomeApps {
        val settings = GroupSettings(listOf(chats, games), opening = opening)
        val visible = sorter.sort(apps)
        val groups = HomeList.groups(visible, settings, sorter)
        return HomeApps(
            favorites = listOf(firefox, maps),
            apps = visible,
            groups = groups,
            sections = HomeList.arrange(visible, groups, settings, sorter),
            groupOpening = opening,
            favoriteItems =
                listOfNotNull(
                    HomeFavorite.App(firefox),
                    HomeFavorite.Group(groups.first { it.id == "chats" }),
                    HomeFavorite.AllGroups.of(groups),
                    HomeFavorite.App(maps),
                ),
        )
    }

    private fun show(
        home: HomeApps = home(),
        favoriteLabels: Boolean = true,
        notifications: List<AppNotification> = emptyList(),
        setContent: (@Composable () -> Unit) -> Unit = compose::setContent,
    ) {
        shown = home
        setContent {
            HomeScreen(
                home = shown,
                onAppClick = { app, _ -> launched += app },
                onAppAction = {},
                onOpenSettings = {},
                resetKey = resetKey,
                icon = { app -> AppIcon(app, icons, IconPreset.Default.style) },
                favoriteLabels = favoriteLabels,
                notifications = notifications,
                onEditGroup = { edited += it.id },
                onEditGroups = { edited += "all" },
                onMoveFavorite = { ref, offset -> moved += ref to offset },
                onRemoveFavorite = { removed += it },
            )
        }
    }

    private fun row(description: String) = compose.onNodeWithContentDescription(description)

    private fun rows(label: String) = compose.onAllNodesWithContentDescription(label).fetchSemanticsNodes().size

    private fun hasState(state: String) = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, state)

    private fun pane(title: String) = compose.onNode(SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, title))

    private fun SemanticsNodeInteraction.top() = fetchSemanticsNode().boundsInRoot.top

    private fun menu(description: String) = row(description).performTouchInput { longClick() }

    private val chatsRow = "Chats, group, 2 apps"
    private val allRow = "Groups, 2 groups"

    @Test
    fun `a favorite group opens in place, its apps under it, and Home closes it`() {
        show()
        row(chatsRow).assert(hasState("Closed"))
        assertEquals(0, rows("Signal"))

        row(chatsRow).performClick()

        row(chatsRow).assert(hasState("Open"))
        val order = listOf("Firefox", chatsRow, "Signal", "Threema", allRow, "Maps").map { row(it).top() }
        assertEquals(order.sorted(), order)
        row("Signal").performClick()
        assertEquals(listOf(signal), launched)

        resetKey++
        compose.waitForIdle()
        row(chatsRow).assert(hasState("Closed"))
        assertEquals(0, rows("Signal"))
    }

    @Test
    fun `all groups open in place, each of them in turn, apart from the same group beside it`() {
        show()

        row(allRow).performClick()

        row(allRow).assert(hasState("Open"))
        // The chats are there twice now: the favorite, and among all groups.
        assertEquals(2, rows(chatsRow))
        row("Spiele, group, 1 app").performClick()
        assertEquals(1, rows("Chess"))
        compose.onAllNodesWithContentDescription(chatsRow)[1].performClick()
        assertEquals(1, rows("Signal"))
        compose.onAllNodesWithContentDescription(chatsRow)[0].assert(hasState("Closed")).performClick()
        // Open twice, each has its own rows and menus.
        assertEquals(2, rows("Signal"))
        compose.onAllNodesWithContentDescription("Signal")[1].performTouchInput { longClick() }
        pane("Signal").assertIsDisplayed()
        Espresso.pressBack()

        row(allRow).performClick()
        assertEquals(1, rows("Signal"))
        assertEquals(0, rows("Chess"))
    }

    @Test
    fun `groups open among the favorites stay open across a rotation (#250)`() {
        val restoration = StateRestorationTester(compose)
        show(setContent = restoration::setContent)
        row(chatsRow).performClick()

        restoration.emulateSavedInstanceStateRestore()

        row(chatsRow).assert(hasState("Open"))
        assertEquals(1, rows("Signal"))
    }

    @Test
    fun `its menu moves a favorite group, takes it off the favorites or edits it`() {
        show()

        listOf("► Move up", "► Move down", "► Remove from favorites", "► Edit group").forEach { entry ->
            menu(chatsRow)
            pane("Chats").assertIsDisplayed()
            compose.onNodeWithText(entry).performClick()
            pane("Chats").assertDoesNotExist()
        }

        val ref = FavoriteRef.Group("chats")
        assertEquals(listOf<Pair<FavoriteRef, Int>>(ref to -1, ref to 1), moved)
        assertEquals(listOf<FavoriteRef>(ref), removed)
        assertEquals(listOf("chats"), edited)
        row(chatsRow).assert(hasState("Closed"))
    }

    @Test
    fun `the menu of all groups leads to their settings, a group inside is edited by a long press`() {
        show()

        menu(allRow)
        pane("Groups").assertIsDisplayed()
        compose.onNodeWithText("► Remove from favorites").performClick()
        menu(allRow)
        compose.onNodeWithText("► Edit groups").performClick()
        row(allRow).performClick()
        menu("Spiele, group, 1 app")

        assertEquals(listOf<FavoriteRef>(FavoriteRef.Group(null)), removed)
        assertEquals(listOf("all", "games"), edited)
    }

    @Test
    fun `groups are reordered with the other favorites`() {
        show()
        menu(chatsRow)
        compose.onNodeWithText("► Reorder favorites").performClick()

        listOf("Firefox", "Chats", "Groups", "Maps").forEach { compose.onNodeWithText(it).assertIsDisplayed() }
        compose.onRoot().captureRoboImage("HomeScreen_favorite_groups_reorder.png")
    }

    @Test
    fun `without names of favorites groups and what they hold show only icons, TalkBack still names them`() {
        show(favoriteLabels = false)
        row(chatsRow).performClick()
        row(allRow).performClick()

        listOf("Chats", "Groups", "Spiele", "Signal").forEach { compose.onNodeWithText(it).assertDoesNotExist() }
        assertEquals(1, rows("Signal"))
        assertEquals(1, rows("Spiele, group, 1 app"))
    }

    @Test
    fun `a closed group's dot counts its apps' notifications, all groups those of every group`() {
        fun from(app: LauncherApp) =
            AppNotification(
                key = app.label,
                packageName = app.component.packageName,
                user = app.user,
                title = app.label,
                text = "",
                postedAt = 0,
                clearable = true,
            )
        show(notifications = listOf(from(signal), from(chess), from(maps)))

        row("$chatsRow, 1 notification").assertIsDisplayed()
        row("$allRow, 2 notifications").performClick()
        row(allRow).assertIsDisplayed()
    }

    @Test
    fun `without its last app a group leaves the favorites`() {
        show()
        shown = home().without(setOf(signal.key, threema.key))
        compose.waitForIdle()

        assertEquals(0, rows(chatsRow))
        row("Groups, 1 group").assertIsDisplayed()
    }

    // As a pop-up

    private fun tapBeside() {
        compose.onRoot().performTouchInput { click(Offset(width / 2f, height * 0.05f)) }
        compose.waitForIdle()
    }

    @Test
    fun `as a pop-up, a favorite group opens over the favorites, an app started from it closes it`() {
        show(home(GroupOpening.PopUp))

        row(chatsRow).performClick()

        pane("Chats").assertIsDisplayed()
        assertEquals(0, rows("Firefox"))
        row("Threema").performClick()
        assertEquals(listOf(threema), launched)
        pane("Chats").assertDoesNotExist()
        row(chatsRow).assert(hasState("Closed"))
    }

    @Test
    fun `from all groups' pop-up a group opens, Back goes back to all, a tap beside closes both`() {
        show(home(GroupOpening.PopUp))

        row(allRow).performClick()
        pane("Groups").assertIsDisplayed()
        compose.onNode(hasText("Groups") and isHeading()).assertIsDisplayed()
        row("Spiele, group, 1 app").performClick()
        pane("Spiele").assertIsDisplayed()
        pane("Groups").assertDoesNotExist()

        Espresso.pressBack()
        pane("Groups").assertIsDisplayed()
        Espresso.pressBack()
        pane("Groups").assertDoesNotExist()

        row(allRow).performClick()
        row(chatsRow).performClick()
        tapBeside()
        pane("Chats").assertDoesNotExist()
        pane("Groups").assertDoesNotExist()
        row("Firefox").assertIsDisplayed()

        row(allRow).performClick()
        resetKey++
        compose.waitForIdle()
        pane("Groups").assertDoesNotExist()
    }

    @Test
    fun `a swipe over the pop-up doesn't reach home`() {
        show(home(GroupOpening.PopUp))
        row(chatsRow).performClick()

        compose.onRoot().performTouchInput { swipeUp(startY = height * 0.9f, endY = height * 0.3f) }
        compose.waitForIdle()
        pane("Chats").assertIsDisplayed()

        Espresso.pressBack()
        row("Firefox").assertIsDisplayed()
        compose.onNode(hasContentDescription("Search") and isHeading()).assertDoesNotExist()
        compose.onNodeWithText("▲ SEARCH").assertIsDisplayed()
    }

    @Test
    fun `favorite groups are accessible`() {
        show()
        row(chatsRow).performClick()
        row(allRow).performClick()
        compose.assertAccessible(48 * compose.density.density)
        menu(allRow)
        compose.assertAccessible(48 * compose.density.density)
    }

    @Test
    fun `screenshot all groups open among the favorites`() {
        show()
        row(allRow).performClick()
        row("Spiele, group, 1 app").performClick()
        compose.onRoot().captureRoboImage("HomeScreen_favorite_groups.png")
    }

    @Test
    @Config(qualifiers = "+de")
    fun `screenshot all groups as a pop-up in German`() {
        show(home(GroupOpening.PopUp))
        row("Gruppen, 2 Gruppen").performClick()
        compose.onRoot().captureRoboImage("HomeScreen_favorite_groups_popup_de.png")
    }

    @Test
    fun `screenshot a favorite group's menu`() {
        show()
        menu(chatsRow)
        compose.onNodeWithText("► Edit group").assertIsDisplayed()
        compose.waitForIdle()
        pane("Chats").captureRoboImage("AppMenu_favorite_group.png")
    }

    // With the stored settings.

    private val storeJob = Job()

    @After
    fun closeSettings() = storeJob.cancel()

    @Test
    fun `the route moves and removes a favorite group and opens the groups' settings`() {
        val settings = SettingsRepository.create(File(folder.root, "settings.json"), TestIo + storeJob)
        runBlocking {
            settings.update { s ->
                s
                    .withGroups { it.withGroup(chats).withGroup(games) }
                    .withFavorite(firefox.key)
                    .withFavoriteGroup("chats")
                    .withFavoriteGroup(null)
            }
        }
        val pages = mutableListOf<HomeSettingsPage>()
        val repository = AppRepository(FakeAppSource(apps), settings, dispatcher = TestIo)
        compose.setContent {
            HomeRoute(repository, settings, icons, onOpenSettings = {}, onOpenSettingsAt = { pages += it })
        }

        fun order() = runBlocking { settings.settings.first() }.favoriteOrder
        compose.assertWhenIdle { rows(chatsRow) == 1 }

        menu(chatsRow)
        compose.onNodeWithText("► Move up").performClick()
        val (chat, all) = listOf("chats", null).map(FavoriteRef::Group)
        compose.assertWhenIdle { order() == listOf(chat, FavoriteRef.App(firefox.key), all) }
        compose.assertWhenIdle { row(chatsRow).top() < row("Firefox").top() }
        menu(chatsRow)
        compose.onNodeWithText("► Remove from favorites").performClick()
        compose.assertWhenIdle { order() == listOf(FavoriteRef.App(firefox.key), all) }
        // Only off the favorites: it is a group still.
        assertTrue(runBlocking { settings.groups.first() }.group("chats") != null)
        menu(allRow)
        compose.onNodeWithText("► Edit groups").performClick()
        assertEquals(listOf(HomeSettingsPage.Groups), pages)
    }
}
