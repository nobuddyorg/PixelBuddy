package io.github.nobuddyorg.pixelbuddy.core.data.cartridges

import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Accent
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Cartridge
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeApps
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeCause
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeContent
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeLook
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Sky
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame

/** What puts a cartridge in by itself (#102): its Wi-Fi, acting only when the Wi-Fi changes. */
class CartridgeTriggersTest {
    private fun key(name: String) = AppKey("pkg.$name", "pkg.$name.Main", 0)

    private val maps = key("maps")
    private val chat = key("chat")

    // Monday 30 November 2026, 10:00 in UTC.
    private val now = Instant.parse("2026-11-30T10:00:00Z")
    private val zone = ZoneOffset.UTC

    private val work =
        Cartridge(
            "00000000000000a1",
            "Work",
            CartridgeContent(apps = CartridgeApps(favorites = listOf(chat))),
            wifi = listOf("Office", "Office 5G"),
        )
    private val night =
        Cartridge("00000000000000b2", "Night", CartridgeContent(look = CartridgeLook(sky = Sky.Night)))
    private val home =
        Cartridge(
            "00000000000000c3",
            "Home",
            CartridgeContent(look = CartridgeLook(accent = Accent.Green)),
            wifi = listOf("Home"),
        )

    /** The usual setup, nothing in, no Wi-Fi seen. */
    private val usual =
        Settings(favorites = listOf(maps), cartridges = CartridgeSettings(list = listOf(work, night, home)))

    private fun Settings.onWifi(ssid: String?) = CartridgeTriggers.onWifi(this, ssid, now, zone)

    private fun Settings.pick(id: String) = CartridgeSwitch.insert(this, id, now, zone)

    /** Everything but the cartridges themselves. */
    private fun Settings.live() = copy(cartridges = CartridgeSettings())

    @Test
    fun `joining a cartridge's Wi-Fi puts it in, leaving it takes it out again`() {
        val atWork = usual.onWifi("Office")

        assertEquals(work.id, atWork.cartridges.loaded)
        assertEquals(CartridgeCause.Wifi, atWork.cartridges.cause)
        assertEquals(work.id, atWork.cartridges.seenWifi)
        assertEquals(listOf(chat), atWork.favorites)

        val left = atWork.onWifi(null)
        assertNull(left.cartridges.loaded)
        assertNull(left.cartridges.seenWifi)
        assertEquals(usual.live(), left.live())
    }

    @Test
    fun `the same cartridge's Wi-Fi again writes nothing, also another of its networks`() {
        val atWork = usual.onWifi("Office")

        assertSame(atWork, atWork.onWifi("Office"))
        assertSame(atWork, atWork.onWifi("Office 5G"))
        assertSame(usual, usual.onWifi(null))
        assertSame(usual, usual.onWifi("Café"))
    }

    @Test
    fun `a cartridge picked by hand stays until the Wi-Fi changes, and leaving doesn't take it out`() {
        val byHand = usual.onWifi("Office").pick(night.id)

        assertSame(byHand, byHand.onWifi("Office"))
        val left = byHand.onWifi(null)
        assertEquals(night.id, left.cartridges.loaded)
        assertEquals(CartridgeCause.Manual, left.cartridges.cause)
        assertEquals(Sky.Night, left.appearance.sky)

        // The next Wi-Fi of a cartridge wins over it: the newest change counts.
        val atHome = left.onWifi("Home")
        assertEquals(home.id, atHome.cartridges.loaded)
        assertEquals(CartridgeCause.Wifi, atHome.cartridges.cause)
    }

    @Test
    fun `the cartridge in, picked again by hand, no longer comes out with its Wi-Fi`() {
        val atWork = usual.onWifi("Office").pick(work.id)

        val left = atWork.onWifi(null)

        assertEquals(work.id, left.cartridges.loaded)
        assertEquals(listOf(chat), left.favorites)
    }

    @Test
    fun `from one cartridge's Wi-Fi to another's, the first comes out and the second goes in`() {
        val atHome = usual.onWifi("Office").onWifi("Home")

        assertEquals(home.id, atHome.cartridges.loaded)
        assertEquals(home.id, atHome.cartridges.seenWifi)
        assertEquals(listOf(maps), atHome.favorites)
        assertEquals(Accent.Green, atHome.appearance.accent)
        assertEquals(usual.live(), atHome.onWifi(null).live())
    }

    @Test
    fun `a Wi-Fi of no cartridge counts as leaving, a cartridge already in by hand only changes how it got in`() {
        val atWork = usual.onWifi("Office")
        assertNull(atWork.onWifi("Café").cartridges.loaded)

        val picked = usual.pick(work.id)
        val joined = picked.onWifi("Office")
        assertEquals(picked.live(), joined.live())
        assertEquals(CartridgeCause.Wifi, joined.cartridges.cause)
    }

    @Test
    fun `a Wi-Fi in two cartridges, as from an older file, puts in the first`() {
        val twice = usual.withCartridges { it.copy(list = listOf(night.copy(wifi = listOf("Home")), work, home)) }

        assertEquals(night.id, CartridgeTriggers.wifiMatch(twice.cartridges, "Home"))
        assertNull(CartridgeTriggers.wifiMatch(twice.cartridges, null))
        assertNull(CartridgeTriggers.wifiMatch(twice.cartridges, "Lab"))
    }

    @Test
    fun `the Wi-Fi of a deleted cartridge counts as gone`() {
        val atWork = usual.onWifi("Office")
        val gone = atWork.withCartridges { it.copy(list = listOf(night, home)) }

        val left = gone.onWifi("Office")

        assertNull(left.cartridges.seenWifi)
        assertNull(left.cartridges.loaded)
    }
}
