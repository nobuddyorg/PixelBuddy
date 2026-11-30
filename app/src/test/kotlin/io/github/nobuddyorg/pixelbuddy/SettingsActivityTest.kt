package io.github.nobuddyorg.pixelbuddy

import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.nobuddyorg.pixelbuddy.feature.home.HomeSettingsPage
import io.github.nobuddyorg.pixelbuddy.feature.settings.SettingsPage
import org.junit.Test
import org.junit.runner.RunWith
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
            ),
            pages,
        )
    }

    @Test
    fun `without a page or with an unknown one they open at the main page`() {
        assertEquals(SettingsPage.Main, SettingsActivity.startPage(Intent()))
        assertEquals(SettingsPage.Main, SettingsActivity.startPage(Intent().putExtra(SettingsActivity.EXTRA_PAGE, "X")))
    }
}
