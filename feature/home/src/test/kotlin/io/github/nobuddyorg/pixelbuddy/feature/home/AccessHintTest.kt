package io.github.nobuddyorg.pixelbuddy.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.nobuddyorg.pixelbuddy.core.data.notifications.NotificationAccess
import io.github.nobuddyorg.pixelbuddy.core.data.settings.NotificationSettings
import io.github.nobuddyorg.pixelbuddy.core.designsystem.BatteryState
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyColors
import io.github.nobuddyorg.pixelbuddy.core.testing.assertAccessible
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDateTime
import kotlin.test.assertEquals
import kotlin.test.assertNull

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-420dpi")
class AccessHintTest {
    @get:Rule
    val compose = createComposeRule()

    private val dots = NotificationSettings(dots = true)
    private val media = NotificationSettings(media = true)

    @Test
    fun `nothing to say while no feature needs the access`() {
        NotificationAccess.entries.forEach { access ->
            assertNull(accessHint(NotificationSettings(), access, waited = true))
        }
    }

    @Test
    fun `a missing access is said at once, for the dots and the media controls`() {
        assertEquals(AccessHint.Missing, accessHint(dots, NotificationAccess.NotGranted, waited = false))
        assertEquals(AccessHint.Missing, accessHint(media, NotificationAccess.NotGranted, waited = false))
    }

    @Test
    fun `a listener that isn't connected matters only for the dots, and only after a while`() {
        assertNull(accessHint(dots, NotificationAccess.Disconnected, waited = false))
        assertEquals(AccessHint.Disconnected, accessHint(dots, NotificationAccess.Disconnected, waited = true))
        // Media controls need only the grant.
        assertNull(accessHint(media, NotificationAccess.Disconnected, waited = true))
    }

    @Test
    fun `connected there is nothing to say`() {
        assertNull(accessHint(dots.copy(media = true), NotificationAccess.Connected, waited = true))
    }

    private fun show(
        hint: AccessHint,
        align: Alignment.Horizontal = Alignment.Start,
        onClick: () -> Unit = {},
    ) = compose.setContent {
        Column(Modifier.background(PixelBuddyColors.Navy).padding(32.dp), horizontalAlignment = align) {
            HomeHeader(
                LocalDateTime.of(2026, 11, 6, 21, 45),
                true,
                BatteryState(58, charging = false),
                {},
                {},
                align = align,
            )
            AccessHintLine(hint, onClick, align = align)
        }
    }

    @Test
    fun `the hint opens the notification settings`() {
        var opened = 0
        show(AccessHint.Missing) { opened++ }

        compose.onNodeWithText("► Notification access missing: tap to allow").performClick()

        assertEquals(1, opened)
    }

    @Test
    fun `without the usage access the hint opens the time limits`() {
        var opened = 0
        show(AccessHint.UsageMissing) { opened++ }

        compose
            .onNodeWithText("► Usage access missing: tap to allow")
            .assert(
                SemanticsMatcher("opens the time limit settings") {
                    it.config.getOrNull(SemanticsActions.OnClick)?.label == "Open time limit settings"
                },
            ).performClick()

        assertEquals(1, opened)
    }

    @Test
    fun `the hint is accessible`() {
        show(AccessHint.Disconnected)

        compose.onNodeWithText("► Notification access not connected: tap to fix").assertIsDisplayed()
        compose.assertAccessible(48 * compose.density.density)
    }

    @Test
    fun `screenshot access hint`() {
        show(AccessHint.Missing)

        compose.onRoot().captureRoboImage("HomeHeader_access_hint.png")
    }

    @Test
    @Config(qualifiers = "+de")
    fun `screenshot access hint in German, centred`() {
        show(AccessHint.Disconnected, align = Alignment.CenterHorizontally)

        val hint = "► Benachrichtigungszugriff nicht verbunden: Tippen, um das zu beheben"
        compose.onNodeWithText(hint).assertIsDisplayed()
        compose.onRoot().captureRoboImage("HomeHeader_access_hint_de.png")
    }

    @Test
    @Config(qualifiers = "+de")
    fun `screenshot usage access hint in German`() {
        show(AccessHint.UsageMissing)

        compose.onNodeWithText("► Zugriff auf Nutzungsdaten fehlt: Tippen, um ihn zu erlauben").assertIsDisplayed()
        compose.onRoot().captureRoboImage("HomeHeader_usage_hint_de.png")
    }
}
