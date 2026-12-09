package io.github.nobuddyorg.pixelbuddy.feature.home

import android.content.ComponentName
import android.graphics.Rect
import android.os.Bundle
import android.os.UserHandle
import androidx.compose.foundation.layout.Row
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
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppRepository
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppSorter
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppSource
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppState
import io.github.nobuddyorg.pixelbuddy.core.data.apps.HomeApps
import io.github.nobuddyorg.pixelbuddy.core.data.apps.LauncherApp
import io.github.nobuddyorg.pixelbuddy.core.data.apps.Profile
import io.github.nobuddyorg.pixelbuddy.core.data.apps.WorkAppsSwitch
import io.github.nobuddyorg.pixelbuddy.core.data.settings.SettingsRepository
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.IconPreset
import io.github.nobuddyorg.pixelbuddy.core.testing.S24
import io.github.nobuddyorg.pixelbuddy.core.testing.launcherApp
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.emptyFlow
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
import java.util.Locale
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Work apps: their mark on the icon, and the switch that turns them all off and on (#268). */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = S24)
class WorkAppsTest {
    @get:Rule
    val compose = createComposeRule()

    @get:Rule
    val folder = TemporaryFolder()

    private val icons by lazy { FakeIcons.repository(folder.root) }

    private val actions = mutableListOf<AppAction>()

    private val mail = launcherApp("Mail")
    private val workMail = launcherApp("Mail", work = true)
    private val clone = launcherApp("Chat", work = true).copy(profile = Profile.Clone)

    private fun show(
        vararg favorites: LauncherApp,
        labels: Boolean = true,
    ) {
        compose.setContent {
            HomeScreen(
                home = HomeApps(favorites.toList(), AppSorter(Locale.GERMANY).sort(favorites.toList())),
                onAppClick = { _, _ -> },
                onAppAction = { actions += it },
                onOpenSettings = {},
                icon = { app -> AppIcon(app, icons, IconPreset.Default.style) },
                favoriteLabels = labels,
            )
        }
    }

    private fun openMenu(label: String) =
        compose.onAllNodesWithContentDescription(label)[0].performTouchInput { longClick() }

    @Test
    fun `a work app's menu turns all work apps off, a paused one's on again`() {
        val paused = workMail.copy(state = AppState.ProfilePaused)
        show(workMail, launcherApp("Notes", work = true).copy(state = AppState.ProfilePaused))

        openMenu("Mail, work profile")
        compose.onNodeWithText("► Turn off work apps").performClick()
        openMenu("Notes, work profile, Work apps off")
        compose.onNodeWithText("► Turn on work apps").performClick()

        assertEquals(2, actions.size)
        assertEquals(AppAction.SetWorkAppsPaused(workMail, paused = true), actions[0])
        assertEquals(true, (actions[1] as AppAction.SetWorkAppsPaused).app.state == paused.state)
        assertEquals(false, (actions[1] as AppAction.SetWorkAppsPaused).paused)
    }

    @Test
    fun `personal apps and clones have no work switch`() {
        show(mail, clone)

        openMenu("Mail")
        compose.onNodeWithText("► App info").assertIsDisplayed()
        compose.onNodeWithText("work apps", substring = true).assertDoesNotExist()
    }

    @Test
    fun `the mark is drawn on work and clone icons only, not on the personal twin's`() {
        show(mail, workMail, clone, labels = false)
        compose.waitForIdle()

        // TalkBack still says which is which.
        compose.onNodeWithContentDescription("Mail").assertIsDisplayed()
        compose.onNodeWithContentDescription("Mail, work profile").assertIsDisplayed()
        compose.onNodeWithContentDescription("Chat, clone").assertIsDisplayed()
        assertNull(profileSymbol(Profile.Main))
        assertNull(profileSymbol(Profile.Other))
        assertEquals(WorkSymbol, profileSymbol(Profile.Work))
        assertEquals(CloneSymbol, profileSymbol(Profile.Clone))
    }

    @Test
    fun `screenshot a work app next to its personal twin, names off`() {
        show(mail, workMail, clone, labels = false)

        compose.waitForIdle()
        compose.onRoot().captureRoboImage("HomeScreen_work_twin_icons_only.png")
    }

    // Through home's route, with Android's switch faked.

    private val storeJob = Job()

    @After
    fun closeSettings() = storeJob.cancel()

    private fun showRoute(result: WorkAppsSwitch): MutableList<Pair<UserHandle, Boolean>> {
        val asked = mutableListOf<Pair<UserHandle, Boolean>>()
        val settings = SettingsRepository.create(File(folder.root, "settings.json"), TestIo + storeJob)
        runBlocking { settings.addFavorite(workMail.key) }
        val repository = AppRepository(Source(listOf(mail, workMail)), settings, dispatcher = TestIo)
        compose.setContent {
            Row {
                HomeRoute(
                    repository,
                    settings,
                    icons,
                    onOpenSettings = {},
                    workApps = { user, paused ->
                        asked += user to paused
                        result
                    },
                )
            }
        }
        compose.waitUntil { compose.onAllNodesWithText("▲ SEARCH").fetchSemanticsNodes().isNotEmpty() }
        return asked
    }

    @Test
    fun `the switch asks Android for the work app's profile`() {
        val asked = showRoute(WorkAppsSwitch.Pending)

        openMenu("Mail, work profile")
        compose.onNodeWithText("► Turn off work apps").performClick()

        assertEquals(listOf(workMail.user to true), asked)
        // Android shows its own screen, if any: home says nothing.
        assertNull(ShadowToast.getTextOfLatestToast())
    }

    @Test
    fun `a refusal says that only the home app can do it`() {
        showRoute(WorkAppsSwitch.Refused)

        openMenu("Mail, work profile")
        compose.onNodeWithText("► Turn off work apps").performClick()

        compose.waitUntil { ShadowToast.getTextOfLatestToast() != null }
        assertEquals(
            "Work apps can be turned on and off here while PixelBuddy is the home app.",
            ShadowToast.getTextOfLatestToast(),
        )
    }

    private class Source(
        private val apps: List<LauncherApp>,
    ) : AppSource {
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
    }
}
