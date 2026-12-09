package io.github.nobuddyorg.pixelbuddy.core.data.apps

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.graphics.Rect
import android.os.Bundle
import android.os.UserHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.cash.turbine.test
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
class AppRepositoryTest {
    private class FakeSource : AppSource {
        var apps = listOf<LauncherApp>()
        val changes = MutableSharedFlow<Unit>(extraBufferCapacity = 8)
        var failure: RuntimeException? = null
        val removed = mutableSetOf<AppKey>()
        val calls = mutableListOf<String>()

        var loads = 0

        override fun loadApps() = apps.also { loads++ }

        override fun changes() = changes

        override fun start(
            component: ComponentName,
            user: UserHandle,
            sourceBounds: Rect?,
            options: Bundle?,
        ) = record("start ${component.packageName}")

        override fun showDetails(
            component: ComponentName,
            user: UserHandle,
            sourceBounds: Rect?,
        ) = record("details ${component.packageName}")

        override fun uninstall(
            packageName: String,
            user: UserHandle,
        ) = record("uninstall $packageName")

        override fun isRemoved(key: AppKey) = key in removed

        var shortcuts: AppShortcuts = AppShortcuts.None

        override fun shortcuts(app: LauncherApp) = shortcuts

        /** The shortcuts pinned to home, by package; a package missing can't be read (#265). */
        val pinned = mutableMapOf<String, Set<String>>()

        override fun pinnedShortcutIds(app: LauncherApp) = pinned[app.key.packageName]

        override fun startShortcut(
            shortcut: AppShortcut,
            sourceBounds: Rect?,
        ) = record("shortcut ${shortcut.id}")

        private fun record(call: String) {
            failure?.let { throw it }
            calls += call
        }
    }

    private val source = FakeSource()
    private val preferences = FakeAppPreferences()

    private fun repository(dispatcher: TestDispatcher) =
        AppRepository(source, preferences, locale = { Locale.GERMANY }, dispatcher = dispatcher)

    @Test
    fun `apps are emitted sorted`() =
        runTest {
            source.apps = listOf(app("Zug"), app("Ärzte"), app("Bahn"))

            repository(StandardTestDispatcher(testScheduler)).home.test {
                assertEquals(listOf("Ärzte", "Bahn", "Zug"), awaitItem().apps.map { it.app.label })
            }
        }

    @Test
    fun `installs and removals are picked up without restart`() =
        runTest {
            source.apps = listOf(app("Bahn"))

            repository(StandardTestDispatcher(testScheduler)).home.test {
                assertEquals(listOf("Bahn"), awaitItem().apps.map { it.app.label })

                source.apps = listOf(app("Bahn"), app("Maps"))
                source.changes.emit(Unit)
                assertEquals(listOf("Bahn", "Maps"), awaitItem().apps.map { it.app.label })

                source.apps = listOf(app("Maps"))
                source.changes.emit(Unit)
                assertEquals(listOf("Maps"), awaitItem().apps.map { it.app.label })
            }
        }

    @Test
    fun `home coming back without a change in between gets its apps without loading them again (#163)`() =
        runTest {
            source.apps = listOf(app("Bahn"))
            var rechecks = 0
            val repository =
                AppRepository(
                    source,
                    preferences,
                    locale = { Locale.GERMANY },
                    dispatcher = StandardTestDispatcher(testScheduler),
                    onReload = { rechecks++ },
                    watch = backgroundScope,
                )

            repeat(3) {
                repository.home.test { assertEquals(listOf("Bahn"), awaitItem().apps.map { it.app.label }) }
            }
            assertEquals(1, source.loads)
            assertEquals(1, rechecks)

            // A change while home is away: loaded again when it comes back.
            source.apps = listOf(app("Bahn"), app("Maps"))
            source.changes.emit(Unit)
            repository.home.test { assertEquals(listOf("Bahn", "Maps"), awaitItem().apps.map { it.app.label }) }
            assertEquals(2, source.loads)
            assertEquals(2, rechecks)

            // And while it is there.
            repository.home.test {
                awaitItem()
                source.apps = listOf(app("Maps"))
                source.changes.emit(Unit)
                assertEquals(listOf("Maps"), awaitItem().apps.map { it.app.label })
            }
            assertEquals(3, source.loads)
        }

    @Test
    fun `hidden apps are filtered out of the list and the favorites`() =
        runTest {
            val maps = app("Maps")
            source.apps = listOf(app("Bahn"), maps)
            preferences.favorites.value = listOf(maps.key)

            repository(StandardTestDispatcher(testScheduler)).home.test {
                assertEquals(2, awaitItem().apps.size)

                preferences.hidden.value = setOf(maps.key)
                val home = awaitItem()
                assertEquals(listOf("Bahn"), home.apps.map { it.app.label })
                assertEquals(emptyList(), home.favorites)
                // Only the search finds it.
                assertEquals(listOf("Maps"), home.hidden.map { it.app.label })
            }
        }

    @Test
    fun `without some apps they are nowhere on home, not as the last app either (#95)`() {
        val (maps, bahn, game) = listOf(app("Maps"), app("Bahn"), app("Game"))
        val sorted = AppSorter(Locale.GERMANY).sort(listOf(maps, bahn, game))
        val home =
            HomeApps(
                favorites = listOf(maps, bahn),
                apps = sorted.filter { it.app != game },
                hidden = sorted.filter { it.app == game },
                last = maps,
            )

        val focused = home.without(setOf(maps.key, game.key))

        assertEquals(listOf(bahn), focused.favorites)
        assertEquals(listOf("Bahn"), focused.apps.map { it.app.label })
        assertEquals(emptyList(), focused.hidden)
        assertEquals(null, focused.last)
        assertEquals(maps, home.without(setOf(bahn.key)).last)
        assertTrue(home.without(emptySet()) === home)
    }

    @Test
    fun `renamed apps show and sort by their new name everywhere, and keep their own (#99)`() =
        runTest {
            val (bahn, maps, zug) = listOf(app("Bahn"), app("Maps"), app("Zug"))
            source.apps = listOf(bahn, maps, zug)
            preferences.favorites.value = listOf(zug.key, maps.key)
            var loads = 0
            val repository =
                AppRepository(
                    source,
                    preferences,
                    locale = { Locale.GERMANY },
                    dispatcher = StandardTestDispatcher(testScheduler),
                    onReload = { loads++ },
                )

            repository.home.test {
                assertEquals(listOf("Bahn", "Maps", "Zug"), awaitItem().apps.map { it.app.label })

                preferences.labels.value = mapOf(zug.key to "Abfahrt", maps.key to "Karten")
                val home = awaitItem()
                assertEquals(listOf("Abfahrt", "Bahn", "Karten"), home.apps.map { it.app.label })
                assertEquals(listOf("A", "B", "K"), home.apps.map { it.section })
                assertEquals(listOf("Abfahrt", "Karten"), home.favorites.map { it.label })
                val renamed = home.favorites.first()
                assertEquals("Zug", renamed.originalLabel)
                assertTrue(renamed.isRenamed)
                assertEquals(zug.key, renamed.key)
                assertFalse(
                    home.apps
                        .single { it.app.key == bahn.key }
                        .app.isRenamed,
                )

                // A hidden app keeps its name: the search finds it by that.
                preferences.hidden.value = setOf(maps.key)
                assertEquals(listOf("Karten"), awaitItem().hidden.map { it.app.label })

                preferences.labels.value = emptyMap()
                assertEquals(listOf("Bahn", "Zug"), awaitItem().apps.map { it.app.label })
            }
            // A new name only sorts again: the apps aren't loaded again for it.
            assertEquals(1, loads)
        }

    @Test
    fun `favorites keep the user's order`() =
        runTest {
            val (bahn, maps, zug) = listOf(app("Bahn"), app("Maps"), app("Zug"))
            source.apps = listOf(bahn, maps, zug)
            preferences.favorites.value = listOf(zug.key, bahn.key)

            repository(StandardTestDispatcher(testScheduler)).home.test {
                assertEquals(listOf("Zug", "Bahn"), awaitItem().favorites.map { it.label })

                preferences.favorites.value = listOf(bahn.key, maps.key, zug.key)
                assertEquals(listOf("Bahn", "Maps", "Zug"), awaitItem().favorites.map { it.label })
            }
        }

    @Test
    fun `shortcuts pinned to home show among the favorites at their place, only for apps home shows (#265)`() =
        runTest {
            val (bahn, maps, chat) = listOf(app("Bahn"), app("Maps"), app("Chat"))
            source.apps = listOf(bahn, maps, chat)
            preferences.favorites.value = listOf(bahn.key, maps.key)
            preferences.favoriteShortcuts.value =
                listOf(
                    FavoriteShortcut(chat.key, "anna", "Anna", position = 1),
                    FavoriteShortcut(maps.key, "home", "", position = 5),
                )

            repository(StandardTestDispatcher(testScheduler)).home.test {
                val home = awaitItem()
                // A blank name is the app's.
                assertEquals(listOf("Bahn", "Anna", "Maps", "Maps"), home.favoriteItems.map { it.label })
                assertEquals(listOf("Bahn", "Maps"), home.favorites.map { it.label })
                val anna = home.favoriteItems[1] as HomeFavorite.Shortcut
                assertEquals(AppShortcut(chat, "anna", "Anna", pinned = true), anna.shortcut)
                assertEquals(FavoriteRef.Shortcut(chat.key, "anna"), anna.ref)

                // Like the app itself, a hidden app's shortcut leaves home.
                preferences.hidden.value = setOf(chat.key)
                assertEquals(listOf("Bahn", "Maps", "Maps"), awaitItem().favoriteItems.map { it.label })
            }
        }

    @Test
    fun `without some apps their shortcuts leave the favorites too (#95, #265)`() {
        val (maps, chat) = listOf(app("Maps"), app("Chat"))
        val anna = HomeFavorite.Shortcut(AppShortcut(chat, "anna", "Anna", pinned = true))
        val home = HomeApps(favorites = listOf(maps), favoriteItems = listOf(HomeFavorite.App(maps), anna))

        assertEquals(listOf<HomeFavorite>(HomeFavorite.App(maps)), home.without(setOf(chat.key)).favoriteItems)
        assertEquals(listOf<HomeFavorite>(anna), home.without(setOf(maps.key)).favoriteItems)
    }

    @Test
    fun `favorite shortcuts no longer pinned go at the next load, unless that can't be known (#265)`() =
        runTest {
            val (chat, paused, unknown) = listOf(app("Chat"), app("Mail", userSerial = 10), app("Notes"))
            source.apps = listOf(chat, paused.copy(state = AppState.ProfilePaused), unknown)
            source.pinned["pkg.chat"] = setOf("anna")
            source.pinned["pkg.mail"] = emptySet()
            val kept = FavoriteShortcut(chat.key, "anna", "Anna", position = 0)
            val inPausedProfile = FavoriteShortcut(paused.key, "inbox", "Inbox", position = 1)
            val unreadable = FavoriteShortcut(unknown.key, "list", "List", position = 2)
            preferences.favoriteShortcuts.value =
                listOf(kept, FavoriteShortcut(chat.key, "deleted", "Bob", position = 3), inPausedProfile, unreadable)

            repository(StandardTestDispatcher(testScheduler)).home.test {
                awaitItem()
                cancelAndIgnoreRemainingEvents()
            }

            assertEquals(listOf(kept, inPausedProfile, unreadable), preferences.favoriteShortcuts.value)
        }

    @Test
    fun `a favorite stored twice shows once (#226)`() =
        runTest {
            val (bahn, maps) = listOf(app("Bahn"), app("Maps"))
            source.apps = listOf(bahn, maps)
            preferences.favorites.value = listOf(maps.key, bahn.key, maps.key)

            repository(StandardTestDispatcher(testScheduler)).home.test {
                assertEquals(listOf("Maps", "Bahn"), awaitItem().favorites.map { it.label })
            }
        }

    @Test
    fun `favorites that aren't launchable right now are skipped but kept`() =
        runTest {
            val maps = app("Maps")
            source.apps = listOf(app("Bahn"))
            preferences.favorites.value = listOf(maps.key)

            repository(StandardTestDispatcher(testScheduler)).home.test {
                assertEquals(emptyList(), awaitItem().favorites)
            }
            assertEquals(listOf(maps.key), preferences.favorites.value)
        }

    @Test
    fun `entries of uninstalled apps are forgotten`() =
        runTest {
            val (maps, gone) = listOf(app("Maps"), app("Gone"))
            source.apps = listOf(maps)
            source.removed += gone.key
            preferences.favorites.value = listOf(gone.key, maps.key)
            preferences.hidden.value = setOf(gone.key)

            repository(StandardTestDispatcher(testScheduler)).home.test {
                assertEquals(listOf("Maps"), awaitItem().favorites.map { it.label })
                cancelAndIgnoreRemainingEvents()
            }
            assertEquals(listOf(setOf(gone.key)), preferences.forgotten)
            assertEquals(listOf(maps.key), preferences.favorites.value)
            assertEquals(emptySet(), preferences.hidden.value)
        }

    @Test
    fun `other stores of per-app data forget uninstalled apps too, not apps only away for now`() =
        runTest {
            val (maps, gone, away) = listOf(app("Maps"), app("Gone"), app("Work", userSerial = 10))
            source.apps = listOf(maps)
            source.removed += gone.key
            val counts = FakeAppData(setOf(maps.key, gone.key, away.key))
            val repository =
                AppRepository(
                    source,
                    preferences,
                    locale = { Locale.GERMANY },
                    dispatcher = StandardTestDispatcher(testScheduler),
                    appData = listOf(counts),
                )

            repository.home.test {
                awaitItem()
                cancelAndIgnoreRemainingEvents()
            }
            // The work app's profile is paused, say: it stays.
            assertEquals(setOf(maps.key, away.key), counts.stored)
        }

    private class FakeAppData(
        var stored: Set<AppKey>,
    ) : PerAppData {
        override suspend fun storedApps() = stored

        override suspend fun forget(apps: Set<AppKey>) {
            stored -= apps
        }
    }

    @Test
    fun `groups come with the apps home shows, by name, and the list shows them where chosen (#91)`() =
        runTest {
            val (bahn, maps, zug, chat) = listOf(app("Bahn"), app("Maps"), app("Zug"), app("Chat"))
            source.apps = listOf(zug, maps, bahn, chat)
            val travel = AppGroup("travel", "Unterwegs", GroupIcon.Travel, listOf(zug.key, bahn.key, maps.key))
            preferences.groups.value = GroupSettings(listOf(travel, AppGroup("empty", "Arbeit")))

            repository(StandardTestDispatcher(testScheduler)).home.test {
                val home = awaitItem()
                assertEquals(listOf("Arbeit", "Unterwegs"), home.groups.map { it.name })
                // In list order, and only in their group.
                assertEquals(listOf(bahn, maps, zug), home.groups[1].apps)
                assertEquals(listOf(ListSection.GROUPS, "C"), home.sections.map { it.key })
                // Every app home shows, for the search and the settings.
                assertEquals(4, home.apps.size)

                // A hidden app keeps its group, but doesn't show in it.
                preferences.hidden.value = setOf(maps.key)
                assertEquals(listOf(bahn, zug), awaitItem().groups[1].apps)
                assertEquals(setOf(zug.key, bahn.key, maps.key), preferences.groups.value.apps)

                preferences.groups.value = preferences.groups.value.copy(placement = GroupPlacement.Sorted)
                assertEquals(listOf("C", "U"), awaitItem().sections.map { it.key })
            }
        }

    @Test
    fun `renamed apps sort by their new name in their group too (#99)`() =
        runTest {
            val (bahn, zug) = listOf(app("Bahn"), app("Zug"))
            source.apps = listOf(bahn, zug)
            val travel = AppGroup("travel", "Unterwegs", apps = listOf(bahn.key, zug.key))
            preferences.groups.value = GroupSettings(listOf(travel))
            preferences.labels.value = mapOf(zug.key to "Abfahrt")

            repository(StandardTestDispatcher(testScheduler)).home.test {
                assertEquals(
                    listOf("Abfahrt", "Bahn"),
                    awaitItem()
                        .groups
                        .single()
                        .apps
                        .map { it.label },
                )
            }
        }

    @Test
    fun `uninstalled apps leave their group, apps of a paused profile keep theirs`() =
        runTest {
            val (maps, gone, work) = listOf(app("Maps"), app("Gone"), app("Teams", userSerial = 10))
            source.apps = listOf(maps)
            source.removed += gone.key
            val group = AppGroup("all", "Alle", apps = listOf(gone.key, maps.key, work.key))
            preferences.groups.value = GroupSettings(listOf(group))

            repository(StandardTestDispatcher(testScheduler)).home.test {
                assertEquals(listOf(maps), awaitItem().groups.single().apps)
                cancelAndIgnoreRemainingEvents()
            }
            assertEquals(
                listOf(maps.key, work.key),
                preferences.groups.value.groups
                    .single()
                    .apps,
            )
        }

    @Test
    fun `hidden apps are listed for the settings`() =
        runTest {
            val (bahn, maps) = listOf(app("Bahn"), app("Maps"))
            source.apps = listOf(maps, bahn)
            preferences.hidden.value = setOf(maps.key)

            repository(StandardTestDispatcher(testScheduler)).hiddenApps.test {
                assertEquals(listOf("Maps"), awaitItem().map { it.label })

                preferences.hidden.value = setOf(maps.key, bahn.key)
                assertEquals(listOf("Bahn", "Maps"), awaitItem().map { it.label })
            }
        }

    @Test
    fun `unchanged reloads are not emitted again`() =
        runTest {
            source.apps = listOf(app("Bahn"))

            repository(StandardTestDispatcher(testScheduler)).home.test {
                awaitItem()
                source.changes.emit(Unit)
                expectNoEvents()
            }
        }

    @Test
    fun `launch, app info and uninstall reach the system`() {
        val maps = app("Maps")
        val repository = AppRepository(source, preferences)

        assertEquals(LaunchResult.Launched, repository.launch(maps))
        assertEquals(LaunchResult.Launched, repository.openDetails(maps))
        assertEquals(LaunchResult.Launched, repository.uninstall(maps))

        assertEquals(listOf("start pkg.maps", "details pkg.maps", "uninstall pkg.maps"), source.calls)
    }

    @OptIn(ExperimentalCoroutinesApi::class) // runCurrent is still experimental.
    @Test
    fun `the last app is kept only while home shows it, and forgotten once it doesn't (#160)`() =
        runTest {
            val maps = app("Maps")
            val history = InMemoryLaunchHistory()
            val repository = AppRepository(source, preferences, history = history)
            val shown = MutableStateFlow(false)
            val keeping = launch { repository.keepLastAppWhile(shown) }
            runCurrent()

            repository.launch(maps)
            assertNull(history.last.value)

            shown.value = true
            runCurrent()
            repository.launch(maps)
            assertEquals(maps.key, history.last.value)

            shown.value = false
            runCurrent()
            assertNull(history.last.value)
            keeping.cancel()
        }

    @Test
    fun `system actions on a removed or disabled app fail without crashing`() {
        val repository = AppRepository(source, preferences)
        listOf(
            ActivityNotFoundException("gone"),
            SecurityException("profile locked"),
            IllegalStateException("disabled"),
            IllegalArgumentException("unknown user"),
        ).forEach { error ->
            source.failure = error

            listOf<(LauncherApp) -> LaunchResult>(
                { repository.launch(it) },
                { repository.openDetails(it) },
            ).forEach { action ->
                val result = action(app("Maps"))
                assertIs<LaunchResult.Failed>(result)
                assertEquals(error, result.reason)
            }
            assertIs<LaunchResult.Failed>(repository.uninstall(app("Maps")))
        }
        assertTrue(source.calls.isEmpty())
    }

    @Test
    fun `shortcuts come from the source and start through it`() =
        runTest {
            val repository = repository(StandardTestDispatcher(testScheduler))
            val shortcut = AppShortcut(app("Signal"), "compose", "New message")
            source.shortcuts = AppShortcuts.Available(listOf(shortcut))

            assertEquals(AppShortcuts.Available(listOf(shortcut)), repository.shortcuts(shortcut.app))
            assertEquals(LaunchResult.Launched, repository.launch(shortcut))
            assertEquals(listOf("shortcut compose"), source.calls)
        }

    @Test
    fun `a shortcut that is gone fails without throwing`() {
        val repository = AppRepository(source, preferences)
        source.failure = ActivityNotFoundException("gone")

        val result = repository.launch(AppShortcut(app("Signal"), "compose", "New message"))

        assertTrue(result is LaunchResult.Failed)
    }

    @Test
    fun `a source without shortcuts offers none and can't start one`() {
        val plain =
            object : AppSource by source {
                override fun shortcuts(app: LauncherApp) = super.shortcuts(app)

                override fun startShortcut(
                    shortcut: AppShortcut,
                    sourceBounds: Rect?,
                ) = super.startShortcut(shortcut, sourceBounds)
            }

        assertEquals(AppShortcuts.None, plain.shortcuts(app("Signal")))
        val result = AppRepository(plain, preferences).launch(AppShortcut(app("Signal"), "compose", "New message"))
        assertTrue(result is LaunchResult.Failed)
    }

    @Test
    fun `the search's shortcuts default to each app's, and stop at the first refusal`() =
        runTest {
            val repository = AppRepository(source, preferences, dispatcher = StandardTestDispatcher(testScheduler))
            val signal = app("Signal")
            val compose = AppShortcut(signal, "compose", "New message")
            source.shortcuts = AppShortcuts.Available(listOf(compose))

            assertEquals(
                AppShortcuts.Available(listOf(compose, compose)),
                repository.allShortcuts(listOf(signal, app("Maps"))),
            )
            source.shortcuts = AppShortcuts.NeedsHomeApp
            assertEquals(AppShortcuts.NeedsHomeApp, repository.allShortcuts(listOf(signal)))
        }

    @Test
    fun `a started app is the last one on home, unless hidden or it failed to start`() =
        runTest {
            val maps = app("Maps")
            val bank = app("Bank")
            source.apps = listOf(maps, bank)
            val repository =
                AppRepository(source, preferences, dispatcher = StandardTestDispatcher(testScheduler))

            repository.home.test {
                assertEquals(null, awaitItem().last)
                repository.launch(maps)
                assertEquals(maps, awaitItem().last)

                source.failure = ActivityNotFoundException("gone")
                repository.launch(bank)
                preferences.hidden.value = setOf(maps.key)
                assertEquals(null, expectMostRecentItem().last)
            }
        }

    @Test
    fun `every load reports the installed apps, hidden ones included`() =
        runTest {
            val loaded = mutableListOf<List<String>>()
            val repository =
                AppRepository(
                    source,
                    preferences,
                    dispatcher = StandardTestDispatcher(testScheduler),
                    onLoaded = { apps -> loaded += apps.map { it.label } },
                )
            source.apps = listOf(app("Maps"), app("Bank"))
            preferences.hidden.value = setOf(app("Bank").key)

            repository.home.test { awaitItem() }

            // As loaded: sorting comes after, with the names the user gave apps (#99).
            assertEquals(setOf("Bank", "Maps"), loaded.last().toSet())
        }
}
