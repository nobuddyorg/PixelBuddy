package io.github.nobuddyorg.pixelbuddy.feature.home

import android.content.ComponentName
import android.graphics.Rect
import android.os.Bundle
import android.os.UserHandle
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppRepository
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppShortcut
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppShortcuts
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppSorter
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppSource
import io.github.nobuddyorg.pixelbuddy.core.data.apps.FavoriteRef
import io.github.nobuddyorg.pixelbuddy.core.data.apps.FavoriteShortcut
import io.github.nobuddyorg.pixelbuddy.core.data.apps.HomeApps
import io.github.nobuddyorg.pixelbuddy.core.data.apps.HomeFavorite
import io.github.nobuddyorg.pixelbuddy.core.data.apps.LauncherApp
import io.github.nobuddyorg.pixelbuddy.core.data.settings.SettingsRepository
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.IconPreset
import io.github.nobuddyorg.pixelbuddy.core.testing.S24
import io.github.nobuddyorg.pixelbuddy.core.testing.assertAccessible
import io.github.nobuddyorg.pixelbuddy.core.testing.launcherApp
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.emptyFlow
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

/** Shortcuts pinned to home among the favorites (#265). */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = S24)
class FavoriteShortcutsTest {
    @get:Rule
    val compose = createComposeRule()

    @get:Rule
    val folder = TemporaryFolder()

    private val icons by lazy { FakeIcons.repository(folder.root) }

    private val actions = mutableListOf<AppAction>()

    private val signal = launcherApp("Signal")
    private val maps = launcherApp("Maps")
    private val firefox = launcherApp("Firefox")
    private val anna = AppShortcut(signal, "anna", "Chat with Anna", pinned = true)

    private fun show(
        favorites: List<HomeFavorite>,
        shortcuts: AppShortcuts = AppShortcuts.None,
        labels: Boolean = true,
    ) {
        val apps = listOf(signal, maps, firefox)
        compose.setContent {
            HomeScreen(
                home =
                    HomeApps(
                        favorites = favorites.filterIsInstance<HomeFavorite.App>().map { it.app },
                        apps = AppSorter(Locale.GERMANY).sort(apps),
                        favoriteItems = favorites,
                    ),
                onAppClick = { _, _ -> },
                onAppAction = { actions += it },
                onOpenSettings = {},
                icon = { app -> AppIcon(app, icons, IconPreset.Default.style) },
                shortcuts = { shortcuts },
                favoriteShortcutIcon = { shortcut ->
                    ShortcutIcon(shortcut, icons, IconPreset.Default.style, size = 48.dp)
                },
                favoriteLabels = labels,
            )
        }
    }

    private val mixed = listOf(HomeFavorite.App(maps), HomeFavorite.Shortcut(anna), HomeFavorite.App(firefox))

    private fun openMenu(label: String) =
        compose.onAllNodesWithContentDescription(label)[0].performTouchInput { longClick() }

    private fun hasPaneTitle(title: String) = SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, title)

    @Test
    fun `a shortcut among the favorites shows where it was put and opens like one from its app's menu`() {
        show(mixed)

        compose.onNodeWithText("Chat with Anna").assertIsDisplayed()
        // TalkBack says whose shortcut it is.
        compose.onNodeWithContentDescription("Chat with Anna, shortcut of Signal").performClick()

        assertEquals(listOf<AppAction>(AppAction.OpenShortcut(anna)), actions)
        val tops =
            listOf("Maps", "Chat with Anna", "Firefox").map {
                compose
                    .onNodeWithText(it)
                    .fetchSemanticsNode()
                    .boundsInRoot.top
            }
        assertEquals(tops.sorted(), tops)
    }

    @Test
    fun `its menu moves it, takes it off the favorites, or off home`() {
        show(mixed)

        openMenu("Chat with Anna, shortcut of Signal")
        compose.onNode(hasPaneTitle("Chat with Anna")).assertIsDisplayed()
        compose.onNodeWithText("► Move up").performClick()
        openMenu("Chat with Anna, shortcut of Signal")
        compose.onNodeWithText("► Move down").performClick()
        openMenu("Chat with Anna, shortcut of Signal")
        compose.onNodeWithText("► Remove from favorites").performClick()
        openMenu("Chat with Anna, shortcut of Signal")
        compose.onNodeWithText("► Remove from home").performClick()

        assertEquals(
            listOf(
                AppAction.MoveFavoriteShortcut(anna, -1),
                AppAction.MoveFavoriteShortcut(anna, 1),
                AppAction.RemoveFavoriteShortcut(anna),
                AppAction.RemoveShortcut(anna),
            ),
            actions,
        )
    }

    @Test
    fun `reordering from its menu shows the grips, with the shortcut among the apps`() {
        show(mixed)

        openMenu("Chat with Anna, shortcut of Signal")
        compose.onNodeWithText("► Reorder favorites").performClick()

        compose.onNodeWithContentDescription("Move Chat with Anna").assertIsDisplayed()
        compose.onNodeWithContentDescription("Move Maps").assertIsDisplayed()
    }

    @Test
    fun `an app's place among the favorites counts its shortcuts`() {
        show(mixed)

        openMenu("Firefox")

        // Last of three: it can only go up.
        compose.onNodeWithText("► Move up").assertIsDisplayed()
        compose.onAllNodesWithText("► Move down").fetchSemanticsNodes().let { assertEquals(0, it.size) }
    }

    @Test
    fun `a pinned shortcut that is no favorite can become one from its app's menu`() {
        val ben = AppShortcut(signal, "ben", "Chat with Ben", pinned = true)
        show(mixed + HomeFavorite.App(signal), shortcuts = AppShortcuts.Available(listOf(anna, ben)))

        openMenu("Signal")
        compose.waitUntil { compose.onAllNodesWithText("Chat with Ben").fetchSemanticsNodes().isNotEmpty() }
        // Anna is one already.
        compose.onNodeWithContentDescription("Add Chat with Anna to favorites").assertDoesNotExist()
        compose.onNodeWithContentDescription("Add Chat with Ben to favorites").performClick()

        assertEquals(listOf<AppAction>(AppAction.AddFavoriteShortcut(ben)), actions)
    }

    @Test
    fun `without names it is an icon, still named for TalkBack, and home stays accessible`() {
        show(mixed, labels = false)

        compose.onNodeWithText("Chat with Anna").assertDoesNotExist()
        compose.onNodeWithContentDescription("Chat with Anna, shortcut of Signal").assertIsDisplayed()
        compose.assertAccessible(48 * compose.density.density)
    }

    @Test
    fun `screenshot a shortcut among the favorites`() {
        show(mixed)

        compose.waitForIdle()
        compose.onRoot().captureRoboImage("HomeScreen_favorite_shortcut.png")
    }

    // With the stored settings and a pinned shortcut.

    private val storeJob = Job()

    @After
    fun closeSettings() = storeJob.cancel()

    private val source = Source(listOf(signal, maps))

    private fun showRoute(vararg shortcuts: FavoriteShortcut): SettingsRepository {
        val settings = SettingsRepository.create(File(folder.root, "settings.json"), TestIo + storeJob)
        runBlocking {
            settings.addFavorite(maps.key)
            shortcuts.forEach { settings.addFavoriteShortcut(it) }
        }
        val repository = AppRepository(source, settings, dispatcher = TestIo)
        compose.setContent { HomeRoute(repository, settings, icons, onOpenSettings = {}) }
        compose.waitUntil { compose.onAllNodesWithText("▲ SEARCH").fetchSemanticsNodes().isNotEmpty() }
        return settings
    }

    private fun order(settings: SettingsRepository) = runBlocking { settings.settings.first().favoriteOrder }

    @Test
    fun `a stored favorite shortcut opens, moves, and leaves home with its pin`() {
        val settings = showRoute(FavoriteShortcut(signal.key, "anna", "Chat with Anna"))
        val annaRef = FavoriteRef.Shortcut(signal.key, "anna")

        compose.onNodeWithContentDescription("Chat with Anna, shortcut of Signal").performClick()
        compose.waitUntil { source.calls.isNotEmpty() }
        assertEquals(listOf("start anna"), source.calls)

        openMenu("Chat with Anna, shortcut of Signal")
        compose.onNodeWithText("► Move up").performClick()
        compose.waitUntil { order(settings).first() == annaRef }

        openMenu("Chat with Anna, shortcut of Signal")
        compose.onNodeWithText("► Remove from home").performClick()
        compose.waitUntil { order(settings) == listOf(FavoriteRef.App(maps.key)) }
        assertEquals(listOf("start anna", "unpin anna"), source.calls)
    }

    @Test
    fun `taken off the favorites it stays pinned, and comes back from its app's menu`() {
        val settings = showRoute(FavoriteShortcut(signal.key, "anna", "Chat with Anna"))
        source.shortcuts = AppShortcuts.Available(listOf(anna))

        openMenu("Chat with Anna, shortcut of Signal")
        compose.onNodeWithText("► Remove from favorites").performClick()
        compose.waitUntil { order(settings) == listOf(FavoriteRef.App(maps.key)) }
        assertEquals(emptyList(), source.calls)

        compose.onNodeWithText("▲ SEARCH").performClick()
        compose.waitUntil { compose.onAllNodesWithContentDescription("Signal").fetchSemanticsNodes().isNotEmpty() }
        openMenu("Signal")
        compose.onNodeWithContentDescription("Add Chat with Anna to favorites").performClick()
        compose.waitUntil { order(settings).last() == FavoriteRef.Shortcut(signal.key, "anna") }
    }

    private class Source(
        private val apps: List<LauncherApp>,
    ) : AppSource {
        val calls = mutableListOf<String>()
        var shortcuts: AppShortcuts = AppShortcuts.None

        override fun loadApps() = apps

        override fun changes() = emptyFlow<Unit>()

        override fun start(
            component: ComponentName,
            user: UserHandle,
            sourceBounds: Rect?,
            options: Bundle?,
        ) = Unit

        override fun showDetails(
            component: ComponentName,
            user: UserHandle,
            sourceBounds: Rect?,
        ) = Unit

        override fun uninstall(
            packageName: String,
            user: UserHandle,
        ) = Unit

        override fun isRemoved(key: AppKey) = false

        override fun shortcuts(app: LauncherApp) = shortcuts

        override fun startShortcut(
            shortcut: AppShortcut,
            sourceBounds: Rect?,
        ) {
            calls += "start ${shortcut.id}"
        }

        override fun unpinShortcut(shortcut: AppShortcut) {
            calls += "unpin ${shortcut.id}"
        }
    }
}
