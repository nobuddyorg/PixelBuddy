package io.github.nobuddyorg.pixelbuddy.feature.home

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppListEntry
import io.github.nobuddyorg.pixelbuddy.core.testing.launcherApp
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.assertEquals

/** What the search's list shows first, and what it marks as Enter's target. */
@RunWith(AndroidJUnit4::class)
class SearchPanelTest {
    @get:Rule
    val compose = createComposeRule()

    private var apps by mutableStateOf(emptyList<AppListEntry>())
    private var hits by mutableStateOf(emptyList<SearchHit>())

    /** The rows marked as what Enter opens. */
    private val marked = mutableSetOf<String>()
    private val opened = mutableListOf<String>()

    private fun entries(labels: List<String>) = labels.map { AppListEntry(launcherApp(it), it.take(1)) }

    private fun show(labels: List<String>) {
        apps = entries(labels)
        compose.setContent {
            SearchPanel(
                apps = apps,
                onLaunch = { opened += it.label },
                entry = { _, app, _, top ->
                    if (top) marked += app.label
                    BasicText("app ${app.label}")
                },
                onWebSearch = { opened += "web $it" },
                moreResults = { hits },
            )
        }
    }

    private fun type(query: String) {
        compose.onNode(hasSetTextAction()).performTextReplacement(query)
        compose.waitForIdle()
    }

    private fun scrollTo(index: Int) {
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(index)
        compose.waitForIdle()
    }

    private fun contact(i: Int) = SearchHit("contact/$i", HitKind.Contact, "Contact $i") {}

    private val calendars = (1..40).map { "Calendar $it" }

    @Test
    fun `with a letter deleted, the better results above the old first one show`() {
        show(calendars + "Camera")
        type("cam")
        compose.onNodeWithText("app Camera").assertIsDisplayed()

        type("ca")

        compose.onNodeWithText("app Calendar 1").assertIsDisplayed()
    }

    @Test
    fun `results start at the top although the list of all apps was scrolled`() {
        show(calendars)
        scrollTo(35)

        type("ca")

        compose.onNodeWithText("app Calendar 1").assertIsDisplayed()
    }

    @Test
    fun `contacts that load later show above a settings page, unless the list was scrolled`() {
        val setting = SearchHit("setting", HitKind.Setting, "Settings page") {}
        hits = listOf(setting)
        show(emptyList())
        type("rob")

        hits = (1..30).map(::contact) + setting
        compose.waitForIdle()
        compose.onNodeWithText("Contact 1").assertIsDisplayed()

        scrollTo(20)
        hits = (1..29).map(::contact) + setting
        compose.waitForIdle()
        compose.onNodeWithText("Contact 20").assertIsDisplayed()
    }

    @Test
    fun `apps that load later show from the best one`() {
        show(listOf("Camera"))
        type("ca")

        apps = entries(calendars + "Camera")
        compose.waitForIdle()

        compose.onNodeWithText("app Calendar 1").assertIsDisplayed()
    }

    @Test
    fun `only what Enter opens is marked, so not a guess at a typo`() {
        show(listOf("Spotify", "Spotlight"))
        type("spotfy")
        compose.onNodeWithText("app Spotify").assertIsDisplayed()
        compose.onNode(hasSetTextAction()).performImeAction()

        assertEquals(emptySet(), marked)

        type("spot")
        compose.onNode(hasSetTextAction()).performImeAction()

        assertEquals(setOf("Spotify"), marked)
        assertEquals(listOf("web spotfy", "Spotify"), opened)
    }
}
