package io.github.nobuddyorg.pixelbuddy

import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import io.github.nobuddyorg.pixelbuddy.feature.home.HomeSettingsPage
import io.github.nobuddyorg.pixelbuddy.feature.settings.SettingsPage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import kotlin.test.assertEquals

@RunWith(AndroidJUnit4::class)
class SettingsActivityTest {
    @Test
    fun `the settings can open at the notification page`() {
        val intent = Intent().putExtra(SettingsActivity.EXTRA_PAGE, SettingsPage.Notifications.name)

        assertEquals(SettingsPage.Notifications, SettingsActivity.startPage(intent))
    }

    @Test
    fun `a long press on home opens the settings at the page of what was pressed (#105)`() {
        val pages =
            HomeSettingsPage.entries.map { at ->
                val page = with(MainActivity) { at.page }
                SettingsActivity.startPage(Intent().putExtra(SettingsActivity.EXTRA_PAGE, page.name))
            }

        assertEquals(
            listOf(
                SettingsPage.Clock,
                SettingsPage.Weather,
                SettingsPage.Calendar,
                SettingsPage.Notifications,
                SettingsPage.TimeLimits,
                SettingsPage.Focus,
                SettingsPage.Cartridges,
                SettingsPage.World,
                SettingsPage.Groups,
            ),
            pages,
        )
    }

    @Test
    fun `changes still waiting when the settings screen is recreated are stored, in order (#259)`() {
        val container = ApplicationProvider.getApplicationContext<PixelBuddyApp>().appContainer
        val screen = Robolectric.buildActivity(SettingsActivity::class.java).setup()

        // As the screen sends them: one after the other, the screen turned before they are stored.
        (1..5).forEach { step -> container.updateSettings { it.copy(favorites = List(step) { app(it) }) } }
        screen.recreate()
        screen.destroy()
        runBlocking { container.lastSettingsUpdate?.join() }

        assertEquals(List(5) { app(it) }, runBlocking { container.settings.settings.first() }.favorites)
    }

    private fun app(index: Int) = AppKey("pkg.$index", "pkg.$index.Main", 0)

    @Test
    fun `without a page or with an unknown one they open at the main page`() {
        assertEquals(SettingsPage.Main, SettingsActivity.startPage(Intent()))
        assertEquals(SettingsPage.Main, SettingsActivity.startPage(Intent().putExtra(SettingsActivity.EXTRA_PAGE, "X")))
    }
}
