package io.github.nobuddyorg.pixelbuddy.core.data.apps

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

/** The favorites with shortcuts pinned to home among them (#265), as the settings store them. */
class StoredFavoritesTest {
    private val maps = AppKey("org.maps", "org.maps.Main", 0)
    private val bahn = AppKey("org.bahn", "org.bahn.Main", 0)
    private val chat = AppKey("org.chat", "org.chat.Main", 0)

    private fun shortcut(
        id: String,
        position: Int,
    ) = FavoriteShortcut(chat, id, id, position)

    @Test
    fun `shortcuts go in at their places, each once, one past the end at the end`() {
        val stored =
            StoredFavorites(
                apps = listOf(maps, bahn, maps),
                shortcuts = listOf(shortcut("far", 9), shortcut("first", 0), shortcut("first", 4)),
            )

        assertEquals(
            listOf(
                FavoriteRef.Shortcut(chat, "first"),
                FavoriteRef.App(maps),
                FavoriteRef.App(bahn),
                FavoriteRef.Shortcut(chat, "far"),
            ),
            stored.order,
        )
    }

    @Test
    fun `an order is stored as the apps and the shortcuts' places, and read back the same`() {
        val anna = shortcut("anna", 0)
        val order = listOf(FavoriteRef.App(maps), anna.ref, FavoriteRef.App(bahn))

        val stored = StoredFavorites(emptyList(), emptyList()).withOrder(order, added = listOf(anna))

        assertEquals(listOf(maps, bahn), stored.apps)
        assertEquals(listOf(anna.copy(position = 1)), stored.shortcuts)
        assertEquals(order, stored.order)
    }

    @Test
    fun `without an app its shortcuts go too, the rest keeps its order`() {
        val other = FavoriteShortcut(maps, "home", "Home", 1)
        val stored = StoredFavorites(listOf(maps, bahn), listOf(other, shortcut("anna", 3)))

        val left = stored.withoutApps(setOf(maps))

        assertEquals(listOf(FavoriteRef.App(bahn), FavoriteRef.Shortcut(chat, "anna")), left.order)
        assertSame(stored, stored.withoutApps(setOf(AppKey("org.x", "org.x.Main", 0))))
        assertEquals(listOf(maps, bahn), stored.withoutShortcuts().apps)
        assertEquals(emptyList(), stored.withoutShortcuts().shortcuts)
        assertEquals(setOf(maps, bahn, chat), stored.appKeys)
    }

    @Test
    fun `groups and the one with all of them have their places too, and keep them as an app goes (#91)`() {
        val order =
            listOf(
                FavoriteRef.Group(null),
                FavoriteRef.App(maps),
                shortcut("anna", 0).ref,
                FavoriteRef.Group("games"),
                FavoriteRef.App(bahn),
            )

        val stored = StoredFavorites(emptyList(), emptyList()).withOrder(order, added = listOf(shortcut("anna", 0)))

        assertEquals(listOf(FavoriteGroup(null, 0), FavoriteGroup("games", 3)), stored.groups)
        assertEquals(listOf(shortcut("anna", 2)), stored.shortcuts)
        assertEquals(order, stored.order)
        // Twice in a damaged file, each shows once.
        assertEquals(
            order,
            stored.copy(groups = stored.groups + FavoriteGroup("games", 0)).order.sortedBy(order::indexOf),
        )
        val left = stored.withoutApps(setOf(maps))
        assertEquals(order - FavoriteRef.App(maps), left.order)
        assertEquals(setOf(maps, bahn, chat), stored.appKeys)
    }
}
