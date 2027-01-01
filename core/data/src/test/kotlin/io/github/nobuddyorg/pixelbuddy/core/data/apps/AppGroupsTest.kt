package io.github.nobuddyorg.pixelbuddy.core.data.apps

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** App groups (#91): one group per app, names, symbols. */
class AppGroupsTest {
    private fun key(name: String) = AppKey("pkg.$name", "pkg.$name.Main", 0)

    private val signal = key("signal")
    private val threema = key("threema")
    private val chess = key("chess")
    private val maps = key("maps")
    private val chats = AppGroup("chats", "Chats", GroupIcon.Chat, listOf(signal, threema))
    private val games = AppGroup("games", "Games", GroupIcon.Games, listOf(chess))
    private val settings = GroupSettings(listOf(chats, games))

    @Test
    fun `no groups, at the top, in the list, grouped apps only in their group until the user chooses otherwise`() {
        val defaults = GroupSettings()

        assertEquals(emptyList(), defaults.groups)
        assertEquals(GroupPlacement.Top, defaults.placement)
        assertEquals(false, defaults.appsInList)
        assertEquals(GroupOpening.InList, defaults.opening)
        assertEquals(GroupIcon.Folder, AppGroup("x").icon)
        assertEquals(setOf(signal, threema, chess), settings.apps)
    }

    @Test
    fun `an app goes into one group, out of any other, and null takes it out`() {
        val moved = settings.withApp(signal, "games")

        assertEquals(listOf(threema), moved.group("chats")?.apps)
        // At the end of its new group.
        assertEquals(listOf(chess, signal), moved.group("games")?.apps)
        assertEquals(moved, moved.withApp(signal, "games"))
        val out = moved.withApp(signal, null)
        assertEquals(setOf(threema, chess), out.apps)
        val only = settings.withApp(maps, "chats").withApp(signal, null).withApp(threema, null)
        assertEquals(listOf(maps), only.group("chats")?.apps)
    }

    @Test
    fun `an unknown group changes nothing, it may have been deleted meanwhile`() {
        assertEquals(settings, settings.withApp(signal, "gone"))
        assertEquals(settings, settings.withApp(signal, ""))
        assertNull(settings.group(""))
        assertNull(settings.group("gone"))
    }

    @Test
    fun `a group added takes its apps from the others, and one with its id is replaced`() {
        val work = AppGroup("work", "Work", GroupIcon.Work, listOf(threema, maps, maps))

        val added = settings.withGroup(work)

        assertEquals(listOf("chats", "games", "work"), added.groups.map { it.id })
        assertEquals(listOf(signal), added.group("chats")?.apps)
        // Each app once.
        assertEquals(listOf(threema, maps), added.group("work")?.apps)
        val replaced = added.withGroup(games.copy(name = "Spiele", apps = listOf(chess, signal)))
        assertEquals(listOf("chats", "games", "work"), replaced.groups.map { it.id })
        assertEquals("Spiele", replaced.group("games")?.name)
        assertEquals(emptyList(), replaced.group("chats")?.apps)
    }

    @Test
    fun `names are cleaned up and cut, a blank one keeps the name the group has`() {
        assertEquals("Spiele", settings.renamed("games", "  Spiele \n").group("games")?.name)
        assertEquals("x".repeat(AppGroup.MAX_NAME), settings.renamed("games", "x".repeat(50)).group("games")?.name)
        assertEquals(settings, settings.renamed("games", "  "))
        assertEquals(settings, settings.renamed("gone", "Name"))
        assertEquals("Fun 🎲", settings.renamed("games", "Fun 🎲").group("games")?.shownName)
    }

    @Test
    fun `a group without a name shows a mark instead`() {
        assertEquals("■", AppGroup("x", " ").shownName)
        assertEquals(ListSection.GROUPS, AppGroup("x").shownName)
        assertEquals("Games", games.shownName)
    }

    @Test
    fun `symbols are chosen per group`() {
        val changed = settings.withIcon("games", GroupIcon.Health)

        assertEquals(GroupIcon.Health, changed.group("games")?.icon)
        assertEquals(GroupIcon.Chat, changed.group("chats")?.icon)
    }

    @Test
    fun `a deleted group's apps go back to the list, uninstalled apps leave their group, which stays`() {
        val deleted = settings.without("chats")

        assertEquals(listOf("games"), deleted.groups.map { it.id })
        assertEquals(setOf(chess), deleted.apps)
        val cleaned = settings.withoutApps(setOf(chess, maps))
        assertEquals(listOf("chats", "games"), cleaned.groups.map { it.id })
        assertEquals(emptyList(), cleaned.group("games")?.apps)
        assertTrue(settings.withoutApps(setOf(maps)) === settings)
    }

    @Test
    fun `an app listed twice by a damaged file is in the first group, never one without an id`() {
        val damaged =
            GroupSettings(
                listOf(
                    AppGroup("", "No id", apps = listOf(signal)),
                    chats,
                    games.copy(apps = listOf(chess, signal)),
                ),
            )

        assertEquals(mapOf(signal to chats, threema to chats, chess to damaged.groups[2]), damaged.groupOf)
        // Moving it puts it in one place again.
        assertEquals(listOf(chess), damaged.withApp(signal, "chats").group("games")?.apps)
    }

    @Test
    fun `new groups get ids of their own`() {
        val ids = List(20) { AppGroup.newId() }

        assertEquals(ids, ids.distinct())
        assertTrue(ids.none(String::isBlank))
    }

    @Test
    fun `every symbol is 8 by 8 pixels and each one looks different`() {
        GroupIcon.entries.forEach { icon ->
            assertEquals(8, icon.pixels.size, "$icon")
            icon.pixels.forEach { row ->
                assertEquals(8, row.length, "$icon")
                assertTrue(row.all { it == '.' || it == 'X' }, "$icon")
            }
            assertTrue(icon.pixels.any { 'X' in it }, "$icon")
        }
        assertEquals(
            GroupIcon.entries.size,
            GroupIcon.entries
                .map { it.pixels }
                .distinct()
                .size,
        )
    }
}
