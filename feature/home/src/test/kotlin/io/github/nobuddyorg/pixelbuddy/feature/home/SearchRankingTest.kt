package io.github.nobuddyorg.pixelbuddy.feature.home

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppShortcut
import io.github.nobuddyorg.pixelbuddy.core.data.contacts.Contact
import io.github.nobuddyorg.pixelbuddy.core.search.AppSearch
import io.github.nobuddyorg.pixelbuddy.core.testing.launcherApp
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.assertEquals

@RunWith(AndroidJUnit4::class)
class SearchRankingTest {
    private val firefox = launcherApp("Firefox")

    @Test
    fun `shortcuts match by their label, best first, at most five`() {
        val shortcuts =
            listOf("Private tab", "New tab", "Tabs", "Scan", "Tab 1", "Tab 2", "Tab 3", "Tab 4")
                .map { AppShortcut(firefox, it, it) }
                .let { list -> AppSearch.index(list) { it.label } }

        val ranked = rankShortcuts(shortcuts, "tab")

        assertEquals(listOf("Tabs", "Tab 1", "Tab 2", "Tab 3", "Tab 4"), ranked.map { it.first.label })
        assertEquals(listOf(0..2), ranked.first().second)
        assertEquals(emptyList(), rankShortcuts(shortcuts, "zzz"))
    }

    @Test
    fun `contacts matching like apps come first and highlighted, the provider's other finds after`() {
        val contacts = listOf(Contact(1, "a", "Bob (Robert)"), Contact(2, "b", "Robert Smith"))

        val ranked = rankContacts(contacts, "rob")

        assertEquals(listOf("Robert Smith", "Bob (Robert)"), ranked.map { it.first.name })
        assertEquals(listOf(0..2), ranked[0].second)
        // "(Robert)" starts with a bracket: matched inside, still found.
        assertEquals(2, ranked.size)
    }

    @Test
    fun `of many contacts the best five show, wherever the provider put them`() {
        val names = listOf("Anna Max", "Bernd Maxwell", "Nick", "Clara Max", "Max Mueller", "Dora Max", "Max")
        val contacts = names.mapIndexed { i, name -> Contact(i.toLong(), "$i", name) }

        val ranked = rankContacts(contacts, "max")

        assertEquals(
            listOf("Max", "Max Mueller", "Anna Max", "Dora Max", "Bernd Maxwell"),
            ranked.map { it.first.name },
        )
    }

    @Test
    fun `pages are found by label or keyword, highlighted only on the label`() {
        val pages =
            AppSearch.index(
                listOf("Wi-Fi" to "wlan, internet", "Bluetooth" to "headphones"),
                { AppSearch.keywords(it.second) },
            ) { it.first }

        val byLabel = searchWithAliases(pages, "wi")
        val byKeyword = searchWithAliases(pages, "wlan")
        val both = searchWithAliases(pages, "i")

        assertEquals(listOf("Wi-Fi" to listOf(0..1)), byLabel.map { it.first.first to it.second })
        assertEquals(listOf("Wi-Fi" to emptyList<IntRange>()), byKeyword.map { it.first.first to it.second })
        // Each page once, even if label and keywords match.
        assertEquals(both.map { it.first }.distinct(), both.map { it.first })
    }

    @Test
    fun `every settings page has its texts`() {
        assertEquals(SystemPages.size, SystemPages.map { it.action }.distinct().size)
    }
}
