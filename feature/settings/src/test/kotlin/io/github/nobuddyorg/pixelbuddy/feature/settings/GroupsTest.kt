package io.github.nobuddyorg.pixelbuddy.feature.settings

import android.content.ComponentName
import android.os.Process
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppCategory
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppGroup
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import io.github.nobuddyorg.pixelbuddy.core.data.apps.FavoriteRef
import io.github.nobuddyorg.pixelbuddy.core.data.apps.GroupIcon
import io.github.nobuddyorg.pixelbuddy.core.data.apps.GroupOpening
import io.github.nobuddyorg.pixelbuddy.core.data.apps.GroupOrder
import io.github.nobuddyorg.pixelbuddy.core.data.apps.GroupPlacement
import io.github.nobuddyorg.pixelbuddy.core.data.apps.GroupSettings
import io.github.nobuddyorg.pixelbuddy.core.data.apps.LauncherApp
import io.github.nobuddyorg.pixelbuddy.core.data.crash.CrashReportStore
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import io.github.nobuddyorg.pixelbuddy.core.testing.assertAccessible
import io.github.nobuddyorg.pixelbuddy.core.testing.launcherApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Settings → App groups (#91). */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-420dpi")
class GroupsTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val folder = TemporaryFolder()

    private val chess = launcherApp("Chess")
    private val maps = launcherApp("Maps")
    private val signal = launcherApp("Signal")
    private val teams = launcherApp("Teams", work = true)
    private val bloat = launcherApp("Bloat")

    private val chats = AppGroup("chats", "Chats", GroupIcon.Chat, listOf(signal.key, maps.key))
    private val games = AppGroup("games", "Spiele", GroupIcon.Games, listOf(chess.key))

    private val settings = MutableStateFlow(Settings())
    private val groups get() = settings.value.groups
    private var done = 0

    private fun groups(vararg groups: AppGroup) {
        settings.value = settings.value.withGroups { GroupSettings(groups.toList()) }
    }

    private fun showRoute(
        editGroupOf: String? = null,
        newGroupWith: String? = null,
        apps: List<LauncherApp> = listOf(chess, maps, signal, teams),
        setContent: (@Composable () -> Unit) -> Unit = compose::setContent,
    ) = setContent {
        SettingsRoute(
            store = CrashReportStore(folder.root),
            appVersion = "1.2.3",
            settings = settings,
            onUpdate = { change -> settings.value = change(settings.value) },
            hiddenApps = flowOf(listOf(bloat)),
            apps = flowOf(apps),
            ioDispatcher = Dispatchers.Unconfined,
            editGroupOf = editGroupOf,
            newGroupWith = newGroupWith,
            onDone = { done++ },
        )
    }

    private fun open(title: String) = compose.onNodeWithText(title).performScrollTo().performClick()

    private fun nameField() = compose.onNode(hasSetTextAction() and hasContentDescription("Group name"))

    private fun assertName(name: String) =
        nameField().assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString(name)))

    /** The main page's row for the groups says [summary]. */
    private fun assertRow(summary: String) {
        compose.onNodeWithText("App groups").performScrollTo()
        assertEquals(
            listOf("App groups", summary),
            compose
                .onNode(hasText("App groups") and hasClickAction())
                .fetchSemanticsNode()
                .config[SemanticsProperties.Text]
                .map { it.text },
        )
    }

    /** Lets the name typed be stored, once typing pauses. */
    private fun pause() {
        compose.mainClock.advanceTimeBy(1_000)
        compose.waitForIdle()
    }

    @Test
    fun `no groups at first, a new one opens its editor with its name selected, stored once typing pauses`() {
        showRoute()
        assertRow("None yet")
        open("App groups")
        compose.onNodeWithText("No groups yet.").assertIsDisplayed()

        compose.onNodeWithText("► New group").performScrollTo().performClick()

        compose.onNodeWithText("Edit group").assertIsDisplayed()
        nameField()
            .assertIsFocused()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.TextSelectionRange, TextRange(0, 9)))
        assertName("New group")
        assertEquals(listOf("New group"), groups.groups.map { it.name })
        assertEquals(emptyList(), groups.groups.single().apps)
        compose.onNodeWithText("No apps yet.").assertIsDisplayed()

        compose.mainClock.autoAdvance = false
        nameField().performTextReplacement("Spiele")
        compose.mainClock.advanceTimeBy(100)
        // Not a write per letter.
        assertEquals("New group", groups.groups.single().name)
        pause()
        assertEquals("Spiele", groups.groups.single().name)
        compose.mainClock.autoAdvance = true

        Espresso.pressBack()
        compose.onNodeWithText("Spiele").assertIsDisplayed()
        compose.onNodeWithText("0 apps").assertIsDisplayed()
        Espresso.pressBack()
        assertRow("1 group")
    }

    @Test
    fun `leaving the editor stores the name typed last, a blank one keeps the name it has`() {
        groups(games)
        showRoute()
        open("App groups")
        open("Spiele")
        nameField().assertIsDisplayed()
        assertName("Spiele")

        nameField().performTextReplacement("  Games  ")
        compose.onNodeWithText("◄ Back").performClick()
        assertEquals("Games", groups.group("games")?.name)

        open("Games")
        nameField().performTextClearance()
        compose.onNodeWithText("Group name").assertIsDisplayed()
        Espresso.pressBack()
        pause()
        assertEquals("Games", groups.group("games")?.name)
    }

    @Test
    fun `a symbol is chosen from the pixel symbols`() {
        groups(games)
        showRoute()
        open("App groups")
        open("Spiele")

        compose.onNodeWithContentDescription("Games").assertIsSelected()
        compose.onNodeWithContentDescription("Health").performScrollTo().performClick()

        assertEquals(GroupIcon.Health, groups.group("games")?.icon)
        compose.onNodeWithContentDescription("Health").assertIsSelected()
    }

    @Test
    fun `apps are added and moved from another group, taken out by their switch or ✕`() {
        groups(chats, games)
        showRoute()
        open("App groups")
        // By name, with the apps they hold.
        compose.onNodeWithText("2 apps").assertIsDisplayed()
        compose.onNodeWithText("1 app").assertIsDisplayed()
        open("Spiele")
        open("► Add or remove apps")

        compose.onNodeWithText("Apps in the group").assertIsDisplayed()
        // Hidden and work apps too; one in another group says which.
        compose.onNodeWithText("Chess").assertIsOn()
        compose.onNodeWithText("Bloat").assertIsOff()
        compose.onNodeWithText("Teams (work)").assertIsOff()
        compose.onNode(hasText("Maps") and hasText("In Chats")).assertIsOff()
        compose.onNodeWithText("Maps").performClick()
        compose.onNodeWithText("Teams (work)").performScrollTo().performClick()

        assertEquals(listOf(chess.key, maps.key, teams.key), groups.group("games")?.apps)
        assertEquals(listOf(signal.key), groups.group("chats")?.apps)
        compose.onNodeWithText("Maps").assertIsOn()
        compose.onNodeWithText("Chess").performClick()
        assertEquals(listOf(maps.key, teams.key), groups.group("games")?.apps)

        Espresso.pressBack()
        compose.onNodeWithText("Edit group").assertIsDisplayed()
        compose.onNodeWithContentDescription("Remove Teams (work) from the group").performScrollTo().performClick()
        assertEquals(listOf(maps.key), groups.group("games")?.apps)
    }

    @Test
    fun `deleting a group asks first, Keep keeps it, its apps stay`() {
        groups(chats, games)
        showRoute()
        open("App groups")
        open("Chats")

        open("► Delete group")
        compose.onNodeWithText("Delete Chats?").assertIsDisplayed()
        compose.onNodeWithText("Its apps stay installed and go back to the list.").assertIsDisplayed()
        compose.onNodeWithText("► Keep").performClick()
        assertEquals(2, groups.groups.size)
        // Back while it asks is "Keep" too.
        open("► Delete group")
        Espresso.pressBack()
        compose.onNodeWithText("Delete Chats?").assertDoesNotExist()
        compose.onNodeWithText("Edit group").assertIsDisplayed()

        open("► Delete group")
        compose.onNodeWithText("► Delete").performClick()

        assertEquals(listOf("games"), groups.groups.map { it.id })
        compose.onNodeWithText("Your groups".uppercase()).assertIsDisplayed()
        compose.onNodeWithText("Chats").assertDoesNotExist()
    }

    // Across a configuration change (#250).

    @Test
    fun `a group's editor, the name typed in it and its delete question survive a rotation (#250)`() {
        groups(chats, games)
        val restoration = StateRestorationTester(compose)
        showRoute(setContent = restoration::setContent)
        open("App groups")
        open("Spiele")
        nameField().performTextReplacement("Games")

        restoration.emulateSavedInstanceStateRestore()

        compose.onNodeWithText("Edit group").assertIsDisplayed()
        assertName("Games")
        open("► Delete group")
        restoration.emulateSavedInstanceStateRestore()
        // The question names the group as stored: the typed name is stored when the editor is left.
        compose.onNodeWithText("Delete Spiele?").assertIsDisplayed()
        compose.onNodeWithText("► Keep").performClick()
        assertEquals(2, groups.groups.size)
    }

    @Test
    fun `the order of a group's apps stays as it was when the page opened, also across a rotation (#250)`() {
        groups(games)
        val restoration = StateRestorationTester(compose)
        showRoute(setContent = restoration::setContent)
        open("App groups")
        open("Spiele")
        open("► Add or remove apps")

        fun top(label: String) =
            compose
                .onNodeWithText(label)
                .fetchSemanticsNode()
                .boundsInRoot.top

        // Chess is in the group, so first; then the others A to Z. Signal switched on keeps its place.
        compose.onNodeWithText("Signal").performClick()
        restoration.emulateSavedInstanceStateRestore()

        compose.onNodeWithText("Signal").assertIsOn()
        assertTrue(top("Chess") < top("Maps"))
        assertTrue(top("Maps") < top("Signal"))
    }

    @Test
    fun `where the groups show, how they open and whether their apps stay in the list are set for all`() {
        groups(chats)
        showRoute()
        open("App groups")

        compose.onNodeWithText("At the top").assertIsSelected()
        // The row says that it is selected; the pointer is only shown, not said (#157).
        compose.onNodeWithText("►").assertDoesNotExist()
        compose.onNodeWithText("A–Z with the apps").performScrollTo().performClick()
        compose.onNodeWithText("Unfold in the list").assertIsSelected()
        compose.onNodeWithText("As a pop-up").performScrollTo().performClick()
        compose.onNodeWithText("As a pop-up").assertIsSelected()
        compose
            .onNodeWithText("Grouped apps in the list too")
            .performScrollTo()
            .assertIsOff()
            .performClick()

        assertEquals(GroupPlacement.Sorted, groups.placement)
        assertEquals(GroupOpening.PopUp, groups.opening)
        assertEquals(true, groups.appsInList)
        compose.onNodeWithText("Grouped apps in the list too").assertIsOn()
    }

    @Test
    fun `opened from a group on home, its editor shows at once and Back goes back home`() {
        groups(chats, games)
        showRoute(editGroupOf = "chats")

        assertName("Chats")
        compose.onNodeWithText("Maps").assertIsDisplayed()
        // Its apps' page and back stay in the settings.
        open("► Add or remove apps")
        compose.onNodeWithText("◄ Back").performClick()
        assertEquals(0, done)
        nameField().performTextReplacement("Talk")

        compose.onNodeWithText("◄ Back").performClick()

        assertEquals(1, done)
        assertEquals("Talk", groups.group("chats")?.name)
    }

    @Test
    fun `a group gone meanwhile goes back home at once`() {
        groups(games)
        showRoute(editGroupOf = "chats")
        compose.waitForIdle()

        assertEquals(1, done)
    }

    @Test
    fun `from an app's menu, one new group holds the app, its name ready to type`() {
        groups(chats)
        showRoute(newGroupWith = chess.key.id)
        compose.waitForIdle()

        nameField().assertIsFocused()
        assertName("New group")
        compose.onNodeWithText("Chess").assertIsDisplayed()
        assertEquals(2, groups.groups.size)
        val made = groups.groups.last()
        assertEquals(listOf(chess.key), made.apps)
        // Other changes don't make another.
        settings.value = settings.value.copy(favorites = listOf(maps.key))
        compose.waitForIdle()
        assertEquals(2, groups.groups.size)

        compose.onNodeWithText("◄ Back").performClick()
        assertEquals(1, done)
    }

    @Test
    fun `deleting a group made from home goes back there`() {
        showRoute(newGroupWith = maps.key.id)
        compose.waitForIdle()

        open("► Delete group")
        compose.onNodeWithText("► Delete").performClick()

        assertEquals(emptyList(), groups.groups)
        assertEquals(1, done)
    }

    @Test
    fun `an app gone meanwhile makes no group`() {
        showRoute(newGroupWith = "pkg.gone/pkg.gone.Main/0")
        compose.waitForIdle()

        assertEquals(emptyList(), groups.groups)
        assertEquals(1, done)
    }

    // Suggested groups (#91)

    private val sudoku = launcherApp("Sudoku").copy(category = AppCategory.Games)
    private val mail = launcherApp("Mail").copy(category = AppCategory.Social)
    private val audio =
        listOf(
            "Podcasts",
            "Radio",
            "Spotify",
        ).map { launcherApp(it).copy(category = AppCategory.Audio) }

    /** The apps home shows, A–Z, some with a category: one app alone, Maps, is no group. */
    private val categorized =
        listOf(
            chess.copy(category = AppCategory.Games),
            mail,
            maps.copy(category = AppCategory.Maps),
            signal.copy(category = AppCategory.Social),
            sudoku,
            teams,
        )

    @Test
    fun `groups are suggested from the apps' categories, made only with a tap, each on its own`() {
        showRoute(apps = categorized)
        open("App groups")

        compose.onNodeWithText("SUGGESTIONS").performScrollTo().assertIsDisplayed()
        // Most apps first, a tie in the categories' order; one app alone is no group.
        compose.onNode(hasText("Games") and hasText("2 apps: Chess, Sudoku")).assertIsDisplayed()
        compose.onNode(hasText("Communication") and hasText("2 apps: Mail, Signal")).assertIsDisplayed()
        compose.onNodeWithText("Maps & travel").assertDoesNotExist()
        assertEquals(emptyList(), groups.groups)

        compose.onNodeWithText("Games").performClick()

        assertEquals(listOf("Games"), groups.groups.map { it.name })
        assertEquals(GroupIcon.Games, groups.groups.single().icon)
        assertEquals(listOf(chess.key, sudoku.key), groups.groups.single().apps)
        compose.onNodeWithText("2 apps: Chess, Sudoku").assertDoesNotExist()
        // One left: nothing to add all of.
        compose.onNodeWithText("► Add all").assertDoesNotExist()
        compose.onNodeWithText("Communication").performScrollTo().performClick()
        assertEquals(listOf("Games", "Communication"), groups.groups.map { it.name })
        compose.onNodeWithText("SUGGESTIONS").assertDoesNotExist()
        compose.onNodeWithText("Communication").assertIsDisplayed()
    }

    @Test
    fun `all suggestions are added at once, and a group of the same name is suggested no more`() {
        groups(AppGroup("mine", "games", GroupIcon.Folder))
        showRoute(apps = categorized + launcherApp("Navi").copy(category = AppCategory.Maps))
        open("App groups")
        compose.onNodeWithText("Games").assertDoesNotExist()

        open("► Add all")

        assertEquals(listOf("games", "Communication", "Maps & travel"), groups.groups.map { it.name })
        assertEquals(GroupIcon.Travel, groups.groups.last().icon)
        compose.onNodeWithText("SUGGESTIONS").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "+de")
    fun `suggestions are named in the language shown`() {
        showRoute(apps = categorized)
        open("App-Gruppen")

        compose.onNode(hasText("Kommunikation") and hasText("2 Apps: Mail, Signal")).performScrollTo()
        open("► Alle hinzufügen")

        assertEquals(listOf("Spiele", "Kommunikation"), groups.groups.map { it.name })
    }

    @Test
    fun `screenshot the suggestions`() {
        groups(chats.copy(apps = listOf(maps.key)))
        showRoute(apps = categorized + audio)
        open("App groups")
        compose.onNodeWithText("SUGGESTIONS").performScrollTo()

        compose.onRoot().captureRoboImage("SettingsScreen_groups_suggestions.png")
    }

    @Test
    fun `the groups' pages are accessible`() {
        groups(chats, games)
        showRoute(apps = categorized + audio)
        open("App groups")
        compose.onNodeWithText("SUGGESTIONS").performScrollTo()
        compose.assertAccessible(48 * compose.density.density)
        compose
            .onNode(hasText("Music & audio") and hasClickAction())
            .assert(SemanticsMatcher("a tap adds it") { it.config[SemanticsActions.OnClick].label == "Add as a group" })
        open("Chats")
        compose.assertAccessible(48 * compose.density.density)
        open("► Add or remove apps")
        compose.assertAccessible(48 * compose.density.density)
    }

    @Test
    fun `screenshot the groups`() {
        groups(chats, games, AppGroup("empty", "Arbeit", GroupIcon.Work))
        showRoute()
        open("App groups")
        compose.onRoot().captureRoboImage("SettingsScreen_groups.png")
    }

    @Test
    fun `screenshot a group's editor`() {
        groups(chats, games, AppGroup("empty", "Arbeit", GroupIcon.Work))
        showRoute()
        open("App groups")
        open("Chats")
        compose.onRoot().captureRoboImage("SettingsScreen_group_editor.png")
    }

    @Test
    fun `screenshot deleting a group`() {
        groups(chats, games, AppGroup("empty", "Arbeit", GroupIcon.Work))
        showRoute()
        open("App groups")
        open("Chats")
        open("► Delete group")
        compose.onRoot().captureRoboImage("SettingsScreen_group_delete.png")
    }

    @Test
    fun `a group and the entry with all groups join the favorites by their switch, and leave by it`() {
        groups(chats, games)
        showRoute()
        open("App groups")
        compose
            .onNodeWithText("All groups as a favorite")
            .performScrollTo()
            .assertIsOff()
            .performClick()
        compose.onNodeWithText("All groups as a favorite").assertIsOn()
        compose.onNodeWithText("Spiele").performScrollTo().performClick()
        compose
            .onNodeWithText("Among the favorites")
            .performScrollTo()
            .assertIsOff()
            .performClick()
            .assertIsOn()

        assertEquals(
            listOf(FavoriteRef.Group(null), FavoriteRef.Group("games")),
            settings.value.favoriteOrder,
        )
        compose.onNodeWithText("Among the favorites").performClick().assertIsOff()
        assertEquals(listOf<FavoriteRef>(FavoriteRef.Group(null)), settings.value.favoriteOrder)
    }

    /** The buttons that move a row, as TalkBack names them. */
    private fun move(
        label: String,
        up: Boolean,
    ) = compose.onNodeWithContentDescription("Move $label ${if (up) "up" else "down"}")

    @Test
    fun `in the user's own order the groups are moved with their buttons, by name there are none`() {
        groups(games, chats)
        showRoute()
        open("App groups")

        fun top(label: String) =
            compose
                .onNodeWithText(label)
                .fetchSemanticsNode()
                .positionInRoot.y
        assertTrue(top("Chats") < top("Spiele"))
        move("Chats", up = false).assertDoesNotExist()

        compose.onAllNodesWithText("Your own order")[0].performScrollTo().performClick()

        assertEquals(GroupOrder.Custom, groups.order)
        assertEquals(GroupOrder.Name, groups.appOrder)
        assertTrue(top("Spiele") < top("Chats"))
        move("Spiele", up = true).assertDoesNotExist()
        move("Chats", up = false).assertDoesNotExist()
        move("Chats", up = true).performScrollTo().performClick()
        assertEquals(listOf("chats", "games"), groups.groups.map { it.id })
        assertTrue(top("Chats") < top("Spiele"))
    }

    @Test
    fun `a group's apps go by the order for all groups until it has its own, and are moved in the user's own`() {
        groups(chats)
        showRoute()
        open("App groups")
        open("Chats")
        // By name: Maps, Signal; stored the other way around.
        compose.onNodeWithText("As for all groups: A–Z").assertIsSelected()
        move("Maps", up = false).assertDoesNotExist()

        open("Your own order")

        assertEquals(GroupOrder.Custom, groups.group("chats")?.appOrder)
        move("Signal", up = false).performScrollTo().performClick()
        assertEquals(listOf(maps.key, signal.key), groups.group("chats")?.apps)
        move("Signal", up = true).assertExists()

        Espresso.pressBack()
        compose.onAllNodesWithText("Your own order")[1].performScrollTo().performClick()
        assertEquals(GroupOrder.Custom, groups.appOrder)
        open("Chats")
        open("As for all groups: Your own order")
        assertEquals(null, groups.group("chats")?.appOrder)
        move("Signal", up = true).assertExists()
        open("A–Z")
        assertEquals(GroupOrder.Name, groups.group("chats")?.appOrder)
        move("Signal", up = true).assertDoesNotExist()
    }

    private fun showOwnOrder() {
        groups(games, chats, AppGroup("empty", "Arbeit", GroupIcon.Work))
        settings.value = settings.value.withGroups { it.copy(order = GroupOrder.Custom, appOrder = GroupOrder.Custom) }
        showRoute()
        open("App groups")
    }

    @Test
    fun `screenshot the groups in the user's own order`() {
        showOwnOrder()
        compose.assertAccessible(48 * compose.density.density)
        compose.onRoot().captureRoboImage("SettingsScreen_groups_own_order.png")
    }

    @Test
    fun `screenshot a group's editor with its apps in the user's own order`() {
        showOwnOrder()
        open("Chats")
        compose.onNodeWithText("► Delete group").performScrollTo()
        compose.assertAccessible(48 * compose.density.density)
        compose.onRoot().captureRoboImage("SettingsScreen_group_editor_own_order.png")
    }
}
