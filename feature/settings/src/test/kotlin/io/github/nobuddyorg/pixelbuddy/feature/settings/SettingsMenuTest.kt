package io.github.nobuddyorg.pixelbuddy.feature.settings

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The main page's sections and the settings search (#105). */
@RunWith(AndroidJUnit4::class)
class SettingsMenuTest {
    private val resources get() = ApplicationProvider.getApplicationContext<Application>().resources

    private fun find(query: String) = searchSettings(searchItems(SettingsMenu, resources), query)

    @Test
    fun `every page is on the main page or opens from one that is`() {
        val listed = SettingsMenu.map { it.page }.toSet()
        (SettingsPage.entries - SettingsPage.Main).forEach { page ->
            var at = page
            while (at !in listed && at != SettingsPage.Main) at = at.parent
            assertTrue(at in listed, "$page can't be reached from the main page")
        }
    }

    @Test
    fun `each page has one row, in the order of the sections, and Back goes from it to the main page`() {
        val pages = SettingsMenu.map { it.page }
        assertEquals(pages.distinct(), pages)
        SettingsMenu.forEach { assertEquals(SettingsPage.Main, it.page.parent, "${it.page}") }
        SettingsSection.entries.forEach { section -> assertTrue(SettingsMenu.any { it.section == section }) }
        assertEquals(SettingsMenu.sortedBy { it.section }, SettingsMenu)
    }

    @Test
    fun `the search finds a page by its title, where it is`() {
        val weather = find("weather").first()

        assertEquals("Weather", weather.label)
        assertEquals("Home screen", weather.path)
        assertEquals(SettingsPage.Weather, weather.page)
    }

    @Test
    fun `the search finds the settings on a page by their title, with the page they are on`() {
        val shadow = find("shadow").single()

        assertEquals("Clock shadow", shadow.label)
        assertEquals("Look · Clock & typography", shadow.path)
        assertEquals(SettingsPage.Clock, shadow.page)
        // A later word, like apps on home.
        val silent = find("silent").single()
        assertEquals("Ignore silent notifications", silent.label)
        assertEquals(SettingsPage.Notifications, silent.page)
    }

    @Test
    fun `the search finds a page by its keywords, the title shown`() {
        val music = find("music").single()

        assertEquals("Notifications & media", music.label)
        assertEquals(SettingsPage.Notifications, music.page)
        assertEquals(SettingsPage.Wallpaper, find("background").first().page)
        assertEquals(SettingsPage.Calendar, find("appointment").first().page)
        assertEquals(SettingsPage.TimeLimits, find("screen time").first().page)
        // The moving sky lives with the pixel world (#101).
        assertEquals(SettingsPage.World, find("habits").first().page)
        assertEquals(SettingsPage.World, find("satellite").first().page)
        assertEquals("Look · Pixel world", find("moving sky").first().path)
        // So does the pet (#94).
        assertEquals(SettingsPage.World, find("pet").first().page)
        assertEquals(SettingsPage.World, find("cat").first().page)
        // And "Your day" on a tap on the sky (#101).
        assertEquals(SettingsPage.World, find("your day").first().page)
        assertEquals(SettingsPage.World, find("Details on tap").first().page)
    }

    @Test
    fun `pages that open from a page are found and opened directly`() {
        assertEquals(SettingsPage.Licenses, find("licenses").first().page)
        assertEquals(SettingsPage.CrashReports, find("crash rep").first().page)
        assertEquals("More · About", find("crash rep").first().path)
    }

    @Test
    fun `the privacy policy is found on About, also by the word privacy (#75)`() {
        val policy = find("privacy policy").first()

        assertEquals("Privacy policy", policy.label)
        assertEquals("More · About", policy.path)
        assertEquals(SettingsPage.About, policy.page)
        assertEquals(SettingsPage.About, find("privacy").first().page)
    }

    @Test
    fun `the legal notice is found on About`() {
        val notice = find("legal notice").first()

        assertEquals("Legal notice", notice.label)
        assertEquals(SettingsPage.About, notice.page)
        assertEquals(SettingsPage.About, find("imprint").first().page)
    }

    @Test
    fun `nothing is found for nothing or for words no setting has`() {
        assertEquals(emptyList(), find(""))
        assertEquals(emptyList(), find("   "))
        assertEquals(emptyList(), find("xylophone"))
    }

    @Test
    fun `a page that isn't offered isn't found`() {
        val items = searchItems(SettingsMenu.filter { it.page != SettingsPage.Widget }, resources)

        assertEquals(emptyList(), searchSettings(items, "widget"))
    }

    @Test
    fun `the advanced page is found by its settings and its words (#110)`() {
        val gap = find("space between apps").first()

        assertEquals("Space between apps", gap.label)
        assertEquals("Look · Advanced", gap.path)
        assertEquals(SettingsPage.Advanced, gap.page)
        assertEquals(SettingsPage.Advanced, find("geek").single().page)
        assertEquals(SettingsPage.Advanced, find("text colour").first().page)
        // The sizes are found on Clock & typography, where their steps are.
        assertEquals(SettingsPage.Clock, find("icon size").first().page)
    }

    @Test
    fun `focus mode is found by its words, its apps and schedules on their own pages (#95)`() {
        assertEquals(SettingsPage.Focus, find("concentrate").single().page)
        assertEquals(SettingsPage.Focus, find("focus").first().page)
        val schedules = find("schedules").single()
        assertEquals(SettingsPage.FocusSchedules, schedules.page)
        assertEquals("Behavior · Focus mode", schedules.path)
        assertEquals(SettingsPage.FocusApps, find("apps to pause").first().page)
    }

    @Test
    fun `the most used apps and the click as the search opens are found where they are`() {
        assertTrue(find("most used").any { it.label == "Most used apps" && it.path == "Behavior · Search on home" })
        assertEquals(SettingsPage.Search, find("frequent").single().page)
        val vibrate = find("vibrat").first { it.label == "Vibrate when the search opens" }
        assertEquals("Behavior · Gestures", vibrate.path)
        assertEquals(SettingsPage.Gestures, vibrate.page)
        assertEquals(SettingsPage.Gestures, find("haptic").single().page)
    }

    @Test
    @Config(qualifiers = "+de")
    fun `in German the most used apps and the click are found by German words`() {
        assertTrue(find("meist genutzt").any { it.label == "Meist genutzte Apps" && it.page == SettingsPage.Search })
        assertEquals(SettingsPage.Search, find("häufig").single().page)
        assertTrue(find("vibrieren").any { it.label == "Beim Öffnen der Suche vibrieren" })
        assertEquals(SettingsPage.Gestures, find("Haptik").single().page)
    }

    @Test
    fun `app groups are found by their words and their settings (#91)`() {
        assertEquals(SettingsPage.Groups, find("folders").single().page)
        val placement = find("where groups show").first()
        assertEquals(SettingsPage.Groups, placement.page)
        assertEquals("Home screen · App groups", placement.path)
    }

    @Test
    @Config(qualifiers = "+de")
    fun `in German app groups are found by German words`() {
        assertEquals(SettingsPage.Groups, find("Ordner").first().page)
        assertEquals(SettingsPage.Groups, find("Gruppen").first().page)
    }

    @Test
    @Config(qualifiers = "+de")
    fun `in German focus mode is found by German words`() {
        assertEquals(SettingsPage.Focus, find("Ablenkung").first { it.page == SettingsPage.Focus }.page)
        assertEquals(SettingsPage.FocusSchedules, find("Zeitpläne").single().page)
    }

    @Test
    @Config(qualifiers = "+de")
    fun `in German the advanced page is found by German words`() {
        assertEquals(SettingsPage.Advanced, find("abstande").first().page)
        val colour = find("Textfarbe").first { it.label == "Textfarbe" }
        assertEquals("Aussehen · Erweitert", colour.path)
    }

    @Test
    @Config(qualifiers = "+de")
    fun `in German it finds German words, accents forgiven`() {
        val shadow = find("schatten").single()

        assertEquals("Schatten der Uhr", shadow.label)
        assertEquals("Aussehen · Uhr & Schrift", shadow.path)
        assertEquals(SettingsPage.Notifications, find("Musik").first().page)
        assertEquals(SettingsPage.Clock, find("textgrosse").first().page)
        assertEquals(SettingsPage.About, find("Datenschutz").first().page)
        assertEquals("Datenschutzerklärung", find("Datenschutzerklarung").first().label)
        assertEquals("Impressum", find("Impressum").first().label)
        assertEquals(SettingsPage.TimeLimits, find("Bildschirmzeit").first().page)
    }
}
