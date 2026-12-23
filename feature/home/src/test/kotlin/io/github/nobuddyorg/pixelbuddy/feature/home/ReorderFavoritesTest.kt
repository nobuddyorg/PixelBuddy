package io.github.nobuddyorg.pixelbuddy.feature.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppShortcut
import io.github.nobuddyorg.pixelbuddy.core.data.apps.HomeFavorite
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyTheme
import io.github.nobuddyorg.pixelbuddy.core.testing.launcherApp
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs
import kotlin.math.sign
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Dragging favorites into another order (#69), with a host that stores each move like home does. */
@RunWith(AndroidJUnit4::class)
class ReorderFavoritesTest {
    @get:Rule
    val compose = createComposeRule()

    private var favorites by mutableStateOf<List<HomeFavorite>>(
        listOf("Signal", "Firefox", "Maps", "Telefon").map { HomeFavorite.App(launcherApp(it)) },
    )
    private val moves = mutableListOf<Pair<String, Int>>()

    private fun show(modifier: Modifier = Modifier) =
        compose.setContent {
            PixelBuddyTheme {
                ReorderFavorites(
                    modifier = modifier,
                    favorites = favorites,
                    icon = { Box(Modifier.size(48.dp)) },
                    onMove = { app, offset ->
                        moves += app.label to offset
                        favorites =
                            favorites.toMutableList().apply { add(indexOf(app) + offset, removeAt(indexOf(app))) }
                    },
                )
            }
        }

    private fun top(label: String) =
        compose
            .onNodeWithText(label)
            .fetchSemanticsNode()
            .boundsInRoot.top

    private fun order(): List<String> =
        compose
            .onAllNodesWithText("", substring = true)
            .fetchSemanticsNodes()
            .sortedBy { it.boundsInRoot.top }
            .mapNotNull { it.config.getOrNull(SemanticsProperties.Text)?.joinToString() }

    /** Signal's grip, pressed and moved down by one row of [rowHeight], then let go if [release]. */
    private fun dragSignalDownOneRow(
        rowHeight: Float,
        release: Boolean,
    ) {
        compose.onNodeWithContentDescription("Move Signal").performTouchInput {
            down(center)
            repeat(10) { moveBy(Offset(0f, rowHeight / 8)) }
            if (release) up()
        }
    }

    @Test
    fun `the same row dragged twice moves the others while held, both times (#232)`() {
        show()
        val firefoxAt = top("Firefox")
        val rowHeight = top("Firefox") - top("Signal")

        dragSignalDownOneRow(rowHeight, release = true)
        compose.waitForIdle()
        assertEquals(listOf("Firefox", "Signal", "Maps", "Telefon"), order())

        val mapsAt = top("Maps")
        dragSignalDownOneRow(rowHeight, release = false)
        compose.waitForIdle()
        // Before the finger lifts, Maps has made room: it moved up into Signal's place.
        assertTrue(top("Maps") < mapsAt, "Maps moved up while Signal is held")
        compose.onNodeWithContentDescription("Move Signal").performTouchInput { up() }
        compose.waitForIdle()

        assertEquals(listOf("Signal" to 1, "Signal" to 1), moves)
        assertEquals(listOf("Firefox", "Maps", "Signal", "Telefon"), order())
        assertEquals(firefoxAt - rowHeight, top("Firefox"))
    }

    @Test
    fun `a shortcut among the favorites moves like an app (#265)`() {
        val chat = HomeFavorite.Shortcut(AppShortcut(launcherApp("Signal"), "anna", "Chat with Anna", pinned = true))
        favorites = favorites.take(2) + chat + favorites.drop(2)
        show()
        val rowHeight = top("Firefox") - top("Signal")

        compose.onNodeWithContentDescription("Move Chat with Anna").performTouchInput {
            down(center)
            repeat(10) { moveBy(Offset(0f, -rowHeight / 8)) }
            up()
        }
        compose.waitForIdle()

        assertEquals(listOf("Chat with Anna" to -1), moves)
        assertEquals(listOf("Signal", "Chat with Anna", "Firefox", "Maps", "Telefon"), order())
    }

    /** More favorites than fit; [label] is dragged [rows] rows, a quarter at a time. */
    private fun dragInALongList(
        label: String,
        rows: Int,
    ) {
        favorites = (1..10).map { HomeFavorite.App(launcherApp("App$it")) }
        show(Modifier.height(300.dp))
        val rowHeight = top("App2") - top("App1")
        val grip = compose.onNodeWithContentDescription("Move $label").fetchSemanticsNode()
        val from = grip.boundsInRoot.center
        val at = top(label)
        compose.onRoot().performTouchInput { down(from) }
        repeat(abs(rows) * 4) {
            compose.onRoot().performTouchInput { moveBy(Offset(0f, rows.sign * rowHeight / 4)) }
            compose.waitForIdle()
        }
        // With the finger, less the touch slop.
        assertEquals(at + rows * rowHeight, top(label), rowHeight / 2)
        compose.onRoot().performTouchInput { up() }
        compose.waitForIdle()
        assertEquals(listOf(label to rows), moves)
        assertEquals(at + rows * rowHeight, top(label), 1f)
    }

    @Test
    fun `in a list longer than the screen, the first row dragged down stays under the finger`() =
        dragInALongList("App1", 2)

    @Test
    fun `in a list longer than the screen, a row dragged to the top stays in sight`() = dragInALongList("App3", -2)
}
