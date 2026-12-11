package io.github.nobuddyorg.pixelbuddy

import android.app.Activity
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.nobuddyorg.pixelbuddy.core.data.settings.RetroLevel
import io.github.nobuddyorg.pixelbuddy.core.data.settings.SetupStep
import io.github.nobuddyorg.pixelbuddy.core.testing.S24
import io.github.nobuddyorg.pixelbuddy.core.testing.flowKey
import io.github.nobuddyorg.pixelbuddy.core.testing.flowLabel
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals

/** The setup on a fresh install (#276, #295), step by step through the app, and home with what was chosen. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = FlowApp::class, qualifiers = S24)
class SetupFlowTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val flow = AppFlow(compose)

    /** Waits for [text] in some text on screen, however it is capitalized. */
    private fun step(text: String) =
        flow.waitFor("the step $text") {
            compose.onAllNodes(hasText(text, substring = true, ignoreCase = true)).fetchSemanticsNodes().isNotEmpty()
        }

    /** Taps the app [label] in the setup's list of apps, scrolled to first. */
    private fun pick(label: String) {
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(label))
        compose.onNodeWithText(label).performClick()
        compose.waitForIdle()
    }

    @Test
    fun `the whole setup on a fresh install lands on home with what was chosen`() {
        flow.openHome()

        step("Setup · 1 of 5")
        compose.onNodeWithText("► Make PixelBuddy the home app").performClick()
        // Android's own question, answered with Back: PixelBuddy isn't the home app yet.
        flow.answerHome(Activity.RESULT_CANCELED)
        step("You can change that later in the phone's settings.")
        compose.onNodeWithText("► Not now").performClick()

        step("Setup · 2 of 5")
        pick(flowLabel(3))
        pick(flowLabel(1))
        compose.onNodeWithText("► Next").performClick()

        step("How retro?")
        compose.onNodeWithText("Clean").performClick()

        step("Setup · 4 of 5")
        compose.onNodeWithText("Fixed place").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("Berlin")
        step("Land Berlin, Deutschland")
        compose.onNodeWithText("Land Berlin, Deutschland").performClick()

        step("How home works")
        compose.onNodeWithText("► Done").performClick()

        flow.waitFor("home") { flow.paneShows("Home screen") }
        // The favorites in the order they were picked, the weather of the place, the clean look.
        val tops =
            listOf(flowLabel(3), flowLabel(1)).map {
                compose
                    .onAllNodes(hasContentDescription(it))[0]
                    .fetchSemanticsNode()
                    .boundsInRoot.top
            }
        assertEquals(tops.sorted(), tops)
        flow.waitFor("the weather") { flow.shows("Cloudy", substring = true) }
        val stored = flow.stored
        assertEquals(SetupStep.Done, stored.setup)
        assertEquals(listOf(flowKey(3), flowKey(1)), stored.favorites)
        assertEquals("Berlin", stored.weather.place?.name)
        assertEquals(RetroLevel.Clean, RetroLevel.of(stored))
    }
}
