package io.github.nobuddyorg.pixelbuddy.core.rail

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

/** The alphabet by itself (#385); on home and beside the settings' lists it has their tests too. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-420dpi")
class AlphabetRailTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val picked = mutableListOf<String>()

    private fun show(entries: List<RailEntry>) {
        compose.setContent {
            Box(Modifier.height(800.dp)) { AlphabetRail(entries, selected = "A", onSelect = { picked += it }) }
        }
        compose.waitForIdle()
    }

    private fun rail() = compose.onNodeWithContentDescription("Alphabet")

    private fun actions() = rail().fetchSemanticsNode().config[SemanticsActions.CustomActions]

    @Test
    fun `a drag picks each letter with apps it comes to once`() {
        // A, B without apps, C and #, in equal cells.
        show(listOf(RailEntry("A", true), RailEntry("B", false), RailEntry("C", true), RailEntry("#", true)))
        rail().performTouchInput { down(percentOffset(0.5f, 0.1f)) }
        listOf(0.15f, 0.6f, 0.65f, 0.9f).forEach { y ->
            rail().performTouchInput { moveTo(percentOffset(0.5f, y)) }
            compose.waitForIdle()
        }
        rail().performTouchInput { up() }
        compose.waitForIdle()
        assertEquals(listOf("A", "C", "#"), picked)
    }

    @Test
    fun `TalkBack offers what the entries stand for, and picks them`() {
        show(Rail.entries(setOf("C"), onlyWithApps = true, groups = GroupsOnRail.Bottom))
        assertEquals(listOf("Favorites", "Apps with C", "Groups"), actions().map { it.label })
        compose.runOnIdle { actions()[1].action() }
        assertEquals(listOf("C"), picked)
    }
}
