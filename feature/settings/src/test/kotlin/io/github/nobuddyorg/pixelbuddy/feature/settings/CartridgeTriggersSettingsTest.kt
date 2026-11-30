package io.github.nobuddyorg.pixelbuddy.feature.settings

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import io.github.nobuddyorg.pixelbuddy.core.data.cartridges.NfcState
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Accent
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Cartridge
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeApps
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeCause
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeContent
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeLook
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Sky
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.ZoneOffset
import kotlin.test.assertTrue

/**
 * What puts a cartridge in by itself, in its editor (#102): one section for its NFC tag and its Wi-Fi, each where the
 * phone offers it, and none where it offers neither.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-420dpi")
class CartridgeTriggersSettingsTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val chat = AppKey("pkg.chat", "pkg.chat.Main", 0)

    // Both ways set up: a tag was written, and the office's Wi-Fi puts it in.
    private val work =
        Cartridge(
            "00000000000000a1",
            "Work",
            CartridgeContent(
                apps = CartridgeApps(favorites = listOf(chat)),
                look = CartridgeLook(accent = Accent.Cyan, sky = Sky.Ocean),
            ),
            nfcTag = true,
            wifi = listOf("Office"),
        )
    private val night = Cartridge("00000000000000b2", "Night", CartridgeContent(look = CartridgeLook(sky = Sky.Night)))

    private val cartridges = CartridgeSettings(list = listOf(work, night))

    private var page by mutableStateOf(SettingsPage.CartridgeEditor)
    private var nfc by mutableStateOf<CartridgeNfcUi?>(CartridgeNfcUi(NfcState.On))
    private var wifi by mutableStateOf<CartridgeWifiUi?>(CartridgeWifiUi())

    private fun show(slot: CartridgeSettings = cartridges) =
        compose.setContent {
            val state =
                SettingsState(
                    appVersion = "1.2.3",
                    settings = Settings(cartridges = slot),
                    openCartridge = work,
                    cartridgeNfc = nfc,
                    cartridgeWifi = wifi,
                )
            SettingsScreen(page, state, onAction = {}, zone = ZoneOffset.UTC)
        }

    private fun offers(
        nfc: CartridgeNfcUi?,
        wifi: CartridgeWifiUi?,
    ) {
        this.nfc = nfc
        this.wifi = wifi
        compose.waitForIdle()
    }

    private fun count(
        text: String,
        expected: Int,
    ) = compose.onAllNodesWithText(text).assertCountEquals(expected)

    private fun top(text: String): Float =
        compose
            .onNodeWithText(text)
            .fetchSemanticsNode()
            .positionInRoot.y

    private val header = "PUT IT IN BY ITSELF"
    private val intro =
        "Nothing runs in the background to put a cartridge in. " +
            "One you pick by hand stays until the next one goes in by itself."
    private val writeTag = "► Write another tag"
    private val addWifi = "► Add the Wi-Fi you're on"

    @Test
    fun `with NFC and Wi-Fi, one section holds both, the tag first, then the Wi-Fi, before Delete`() {
        show()

        count(header, 1)
        count(intro, 1)
        count(writeTag, 1)
        count(addWifi, 1)
        // The Wi-Fi is part of it, not a section of its own.
        count("WI-FI", 0)
        assertTrue(top(header) < top(intro))
        assertTrue(top(intro) < top("NFC tag"))
        assertTrue(top("NFC tag") < top(writeTag))
        assertTrue(top(writeTag) < top("Wi-Fi"))
        assertTrue(top("Wi-Fi") < top(addWifi))
        assertTrue(top(addWifi) < top("► Delete cartridge"))
    }

    @Test
    fun `with NFC alone, the section has only the tag`() {
        show()
        offers(nfc = CartridgeNfcUi(NfcState.On), wifi = null)

        count(header, 1)
        count(intro, 1)
        count(writeTag, 1)
        count(addWifi, 0)
        count("Wi-Fi", 0)
    }

    @Test
    fun `with Wi-Fi alone, the section has only the Wi-Fi`() {
        show()
        offers(nfc = null, wifi = CartridgeWifiUi())

        count(header, 1)
        count(intro, 1)
        count(addWifi, 1)
        count(writeTag, 0)
        count("NFC tag", 0)
        assertTrue(top(header) < top("Wi-Fi"))
    }

    @Test
    fun `with neither, there is no section`() {
        show()
        offers(nfc = null, wifi = null)

        count(header, 0)
        count(intro, 0)
        count(writeTag, 0)
        count(addWifi, 0)
        compose.onNodeWithText("► Delete cartridge").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `the list says a cartridge has a tag and a Wi-Fi`() {
        page = SettingsPage.Cartridges
        show()

        count("Favorites, Look · NFC tag · Wi-Fi", 1)
        // One without either has no marks.
        count("Look", 1)
    }

    @Test
    fun `the section is accessible`() {
        show()
        compose.onNodeWithText("► Delete cartridge").performScrollTo()
        compose.assertAccessible(48 * compose.density.density)
    }

    // Screenshots

    @Test
    fun `screenshot the editor with a tag and a Wi-Fi`() {
        show()
        compose.onNodeWithText("► Delete cartridge").performScrollTo()
        compose.onRoot().captureRoboImage("SettingsScreen_cartridge_triggers.png")
    }

    @Test
    @Config(qualifiers = "+de")
    fun `screenshot the editor with a tag and a Wi-Fi in German`() {
        show()
        compose.onNodeWithText("► Kassette löschen").performScrollTo()
        compose.onRoot().captureRoboImage("Settings_de_cartridge_triggers.png")
    }

    @Test
    fun `screenshot the list with a tag and a Wi-Fi, the Wi-Fi's cartridge in`() {
        page = SettingsPage.Cartridges
        show(cartridges.copy(loaded = work.id, applied = setOf("Apps", "Look"), cause = CartridgeCause.Wifi))
        compose.onNodeWithText("Put in by its Wi-Fi").performScrollTo()
        compose.onRoot().captureRoboImage("SettingsScreen_cartridges_triggers.png")
    }
}
