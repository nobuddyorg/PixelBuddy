package io.github.nobuddyorg.pixelbuddy.core.data.apps

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.nobuddyorg.pixelbuddy.core.testing.launcherApp
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** How the list of all apps shows the groups (#91). */
@RunWith(AndroidJUnit4::class)
class HomeListTest {
    private val sorter = AppSorter(Locale.GERMANY)

    private val signal = launcherApp("Signal")
    private val threema = launcherApp("Threema")
    private val chess = launcherApp("Chess")
    private val maps = launcherApp("Maps")
    private val zug = launcherApp("Zug")
    private val visible = sorter.sort(listOf(signal, threema, chess, maps, zug, launcherApp("1Password")))

    private val chats = AppGroup("chats", "Chats", GroupIcon.Chat, listOf(threema.key, signal.key))
    private val games = AppGroup("games", "Spiele", GroupIcon.Games, listOf(chess.key))
    private val empty = AppGroup("empty", "Ärzte")

    private fun arrange(settings: GroupSettings): List<ListSection> =
        HomeList.arrange(visible, HomeList.groups(visible, settings, sorter), settings, sorter)

    /** Each section as its key and its items: apps by label, groups as "[name]". */
    private fun List<ListSection>.shown(): List<Pair<String, List<String>>> =
        map { section ->
            section.key to
                section.items.map { item ->
                    when (item) {
                        is ListItem.App -> item.entry.app.label
                        is ListItem.Group -> "[${item.group.name}]"
                    }
                }
        }

    @Test
    fun `groups come by name with their apps in list order, empty ones too`() {
        val groups = HomeList.groups(visible, GroupSettings(listOf(games, chats, empty)), sorter)

        assertEquals(listOf("Ärzte", "Chats", "Spiele"), groups.map { it.name })
        assertEquals(listOf(signal, threema), groups[1].apps)
        assertEquals(emptyList(), groups[0].apps)
        assertEquals(GroupIcon.Chat, groups[1].icon)
    }

    @Test
    fun `a group's apps not shown on home aren't in it, nor groups without an id`() {
        val hidden = visible.filterNot { it.app == signal }
        val damaged = AppGroup("", "No id", apps = listOf(zug.key))

        val twice = chats.copy(name = "Twice")

        val groups = HomeList.groups(hidden, GroupSettings(listOf(chats, damaged, twice)), sorter)

        assertEquals(listOf("Chats"), groups.map { it.name })
        assertEquals(listOf(threema), groups.single().apps)
    }

    @Test
    fun `at the top, the groups have a section of their own before the letters, their apps only in them`() {
        val sections = arrange(GroupSettings(listOf(chats, games, empty)))

        assertEquals(
            listOf(
                ListSection.GROUPS to listOf("[Chats]", "[Spiele]"),
                "M" to listOf("Maps"),
                "Z" to listOf("Zug"),
                "#" to listOf("1Password"),
            ),
            sections.shown(),
        )
    }

    @Test
    fun `at the bottom, after the letters`() {
        val sections = arrange(GroupSettings(listOf(chats), placement = GroupPlacement.Bottom))

        assertEquals(
            listOf("C", "M", "Z", "#", ListSection.GROUPS),
            sections.map { it.key },
        )
        assertEquals(listOf("Chess"), sections.first().items.map { (it as ListItem.App).entry.app.label })
    }

    @Test
    fun `sorted, each group is under its name's letter among the apps, before an app of the same name`() {
        val zugGroup = AppGroup("zug", "Zug", apps = listOf(chess.key))
        val digits = AppGroup("digits", "123", apps = listOf(maps.key))
        val sections = arrange(GroupSettings(listOf(chats, zugGroup, digits), GroupPlacement.Sorted))

        assertEquals(
            listOf(
                "C" to listOf("[Chats]"),
                "Z" to listOf("[Zug]", "Zug"),
                "#" to listOf("[123]", "1Password"),
            ),
            sections.shown(),
        )
    }

    @Test
    fun `in German an umlaut sorts with its letter, a group last in the list too`() {
        val doctors = AppGroup("doctors", "Ärzte", apps = listOf(maps.key))
        val last = AppGroup("last", "Zz", apps = listOf(zug.key))

        val sections = arrange(GroupSettings(listOf(last, doctors), GroupPlacement.Sorted, appsInList = true))

        assertEquals(
            listOf(
                "A" to listOf("[Ärzte]"),
                "C" to listOf("Chess"),
                "M" to listOf("Maps"),
                "S" to listOf("Signal"),
                "T" to listOf("Threema"),
                "Z" to listOf("Zug", "[Zz]"),
                "#" to listOf("1Password"),
            ),
            sections.shown(),
        )
    }

    @Test
    fun `grouped apps keep their place in the list too when chosen`() {
        val sections = arrange(GroupSettings(listOf(chats), appsInList = true))

        assertEquals(
            listOf(ListSection.GROUPS, "C", "M", "S", "T", "Z", "#"),
            sections.map { it.key },
        )
        val signals = sections.single { it.key == "S" }.items
        assertEquals(listOf("Signal"), signals.map { (it as ListItem.App).entry.app.label })
    }

    @Test
    fun `without groups the list is as it was, by section`() {
        assertEquals(ListSection.of(visible), arrange(GroupSettings()))
        assertEquals(
            visible.groupBy { it.section }.map { (key, apps) -> key to apps.map { it.app.label } },
            ListSection.of(visible).shown(),
        )
        assertEquals(ListSection.of(visible), HomeApps(apps = visible).sections)
    }

    @Test
    fun `without some apps their group loses them, and goes once none is left (#95)`() {
        val settings = GroupSettings(listOf(chats, games))
        val groups = HomeList.groups(visible, settings, sorter)
        val sections = HomeList.arrange(visible, groups, settings, sorter)
        val home = HomeApps(apps = visible, groups = groups, sections = sections)

        val focused = home.without(setOf(signal.key, chess.key, zug.key))

        assertEquals(listOf(listOf(threema), emptyList()), focused.groups.map { it.apps })
        assertEquals(
            listOf(ListSection.GROUPS to listOf("[Chats]"), "M" to listOf("Maps"), "#" to listOf("1Password")),
            focused.sections.shown(),
        )
        // A group without any of them stays as it was.
        assertTrue(home.without(setOf(maps.key)).groups[1] === groups[1])
    }

    @Test
    fun `in the user's own order groups and their apps come as stored, each group's choice first`() {
        val settings =
            GroupSettings(listOf(games, chats, empty), order = GroupOrder.Custom, appOrder = GroupOrder.Custom)

        val groups = HomeList.groups(visible, settings, sorter)

        assertEquals(listOf("Spiele", "Chats", "Ärzte"), groups.map { it.name })
        assertEquals(listOf(threema, signal), groups[1].apps)
        assertEquals(
            "[Spiele]" to "[Chats]",
            arrange(settings)
                .shown()
                .first()
                .second
                .let { it[0] to it[1] },
        )
        val byName = settings.withAppOrder("chats", GroupOrder.Name)
        assertEquals(listOf(signal, threema), HomeList.groups(visible, byName, sorter)[1].apps)
        // Only the apps in them in their own order, the groups A–Z.
        val appsOnly = settings.copy(order = GroupOrder.Name)
        assertEquals(listOf("Ärzte", "Chats", "Spiele"), HomeList.groups(visible, appsOnly, sorter).map { it.name })
        assertEquals(listOf(threema, signal), HomeList.groups(visible, appsOnly, sorter)[1].apps)
    }

    @Test
    fun `among the apps, groups in the user's own order stay under their letters`() {
        val byName = GroupSettings(listOf(games, chats), GroupPlacement.Sorted)

        assertEquals(arrange(byName).shown(), arrange(byName.copy(order = GroupOrder.Custom)).shown())
    }
}
