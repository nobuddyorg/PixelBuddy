package io.github.nobuddyorg.pixelbuddy.feature.home

import android.app.Application
import android.app.SearchManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.ContextWrapper
import android.content.Intent
import android.content.IntentFilter
import android.os.Process
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppListEntry
import io.github.nobuddyorg.pixelbuddy.core.data.apps.LauncherApp
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Gestures
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
class SearchInTest {
    @get:Rule
    val compose = createComposeRule()

    private val context: Application = ApplicationProvider.getApplicationContext()

    private fun installed(
        packageName: String,
        work: Boolean = false,
    ) = AppListEntry(
        LauncherApp(
            key = AppKey(packageName, "$packageName.Main", if (work) 10 else 0),
            label = packageName,
            component = ComponentName(packageName, "$packageName.Main"),
            user = Process.myUserHandle(),
            isMainProfile = !work,
        ),
        section = "P",
    )

    @Test
    fun `only installed apps with their switch on are offered, in a fixed order`() {
        val apps =
            listOf(
                installed("com.spotify.music"),
                installed("com.android.vending"),
                installed("com.google.android.youtube", work = true),
                installed("pkg.other"),
            )
        assertEquals(listOf(SearchIn.PlayStore, SearchIn.Spotify), SearchIn.offered(Gestures(), apps, mapsApp = false))
        assertEquals(
            listOf(SearchIn.Maps, SearchIn.PlayStore, SearchIn.Spotify),
            SearchIn.offered(Gestures(), apps, mapsApp = true),
        )
        assertEquals(
            listOf(SearchIn.PlayStore),
            SearchIn.offered(Gestures(searchSpotify = false, searchMaps = false), apps, mapsApp = true),
        )
        val allOff = Gestures(searchMaps = false, searchPlayStore = false, searchSpotify = false, searchYouTube = false)
        assertEquals(emptyList(), SearchIn.offered(allOff, apps, mapsApp = true))
        assertEquals(
            listOf(SearchIn.YouTube),
            SearchIn.offered(Gestures(), listOf(installed("com.google.android.youtube")), mapsApp = false),
        )
    }

    @Test
    fun `the map is offered once an app opens map searches`() {
        assertFalse(context.hasMapsApp())

        val maps = ComponentName("org.example.maps", "org.example.maps.Search")
        val packages = shadowOf(context.packageManager)
        packages.addActivityIfNotPresent(maps)
        packages.addIntentFilterForActivity(
            maps,
            IntentFilter(Intent.ACTION_VIEW).apply {
                addCategory(Intent.CATEGORY_DEFAULT)
                addDataScheme("geo")
            },
        )

        assertTrue(context.hasMapsApp())
    }

    @Test
    fun `each app gets the query in its own search, in a task of its own`() {
        context.searchIn(SearchIn.Maps, "pizza & pasta")
        val map = shadowOf(context).nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, map.action)
        // Any maps app: the phone's default one, or a choice.
        assertNull(map.`package`)
        assertEquals("geo:0,0?q=pizza%20%26%20pasta", map.dataString)

        context.searchIn(SearchIn.PlayStore, "pixel & art")
        val store = shadowOf(context).nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, store.action)
        assertEquals("com.android.vending", store.`package`)
        assertEquals("https://play.google.com/store/search?q=pixel%20%26%20art&c=apps", store.dataString)
        assertEquals(Intent.FLAG_ACTIVITY_NEW_TASK, store.flags and Intent.FLAG_ACTIVITY_NEW_TASK)

        context.searchIn(SearchIn.YouTube, "lofi beats")
        val youTube = shadowOf(context).nextStartedActivity
        assertEquals(Intent.ACTION_SEARCH, youTube.action)
        assertEquals("com.google.android.youtube", youTube.`package`)
        assertEquals("lofi beats", youTube.getStringExtra(SearchManager.QUERY))

        context.searchIn(SearchIn.Spotify, "lofi beats")
        val spotify = shadowOf(context).nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, spotify.action)
        assertEquals("com.spotify.music", spotify.`package`)
        assertEquals("spotify:search:lofi%20beats", spotify.dataString)
    }

    @Test
    fun `an app that can't take it leaves the search to its website`() {
        val noApps =
            object : ContextWrapper(context) {
                override fun startActivity(intent: Intent) {
                    if (intent.`package` != null || intent.scheme == "geo") throw ActivityNotFoundException()
                    super.startActivity(intent)
                }
            }
        val websites =
            SearchIn.entries.map { target ->
                noApps.searchIn(target, "a b")
                shadowOf(context).nextStartedActivity.also { assertNull(it.`package`) }.dataString
            }
        assertEquals(
            listOf(
                "https://www.google.com/maps/search/?api=1&query=a%20b",
                "https://play.google.com/store/search?q=a%20b&c=apps",
                "https://www.youtube.com/results?search_query=a%20b",
                "https://open.spotify.com/search/a%20b",
            ),
            websites,
        )
    }

    @Test
    fun `the search offers each app below the web search, and Enter still searches the web`() {
        val searchedIn = mutableListOf<Pair<SearchIn, String>>()
        val searchedWeb = mutableListOf<String>()
        compose.setContent {
            SearchPanel(
                apps = emptyList(),
                onLaunch = {},
                entry = { _, app, _, _ -> BasicText(app.label) },
                onWebSearch = { searchedWeb += it },
                searchIn = listOf(SearchIn.Maps, SearchIn.YouTube, SearchIn.Spotify),
                onSearchIn = { target, query -> searchedIn += target to query },
            )
        }
        compose.onNodeWithText("Search YouTube", substring = true).assertDoesNotExist()

        compose.onNode(hasSetTextAction()).performTextInput("lofi ")
        compose.onNodeWithText("► Search the web for “lofi”").assertExists()
        compose.onNodeWithText("► Search the Play Store", substring = true).assertDoesNotExist()
        compose.onNodeWithText("► Search the map for “lofi”").performClick()
        compose.onNodeWithText("► Search YouTube for “lofi”").performClick()
        compose.onNodeWithText("► Search Spotify for “lofi”").performClick()
        assertEquals(
            listOf(SearchIn.Maps to "lofi", SearchIn.YouTube to "lofi", SearchIn.Spotify to "lofi"),
            searchedIn,
        )

        compose.onNode(hasSetTextAction()).performImeAction()
        assertEquals(listOf("lofi"), searchedWeb)
    }
}
