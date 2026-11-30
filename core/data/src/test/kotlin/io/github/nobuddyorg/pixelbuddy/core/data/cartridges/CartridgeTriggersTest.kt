package io.github.nobuddyorg.pixelbuddy.core.data.cartridges

import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Accent
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Cartridge
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeApps
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeCause
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeContent
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeLook
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgePlace
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Sky
import io.github.nobuddyorg.pixelbuddy.core.data.sky.GeoPoint
import kotlinx.serialization.json.Json
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * What puts a cartridge in by itself (#102): its Wi-Fi or its place, acting only when what it sees changes. An NFC tag
 * puts its cartridge in as picked by hand.
 */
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

    // Places

    /** The office, in Berlin. */
    private val office = GeoPoint(52.52, 13.405)

    /** [meters] north of [from]. */
    private fun north(
        meters: Double,
        from: GeoPoint = office,
    ) = GeoPoint(from.latitude + meters / METERS_PER_DEGREE, from.longitude)

    /** A fix [meters] north of the office, [accuracy] metres off. */
    private fun at(
        meters: Double,
        accuracy: Float = 20f,
    ) = PlaceFix(north(meters), accuracy)

    private fun placeAt(
        point: GeoPoint,
        radius: Int = CartridgePlace.DEFAULT_RADIUS,
    ) = CartridgePlace(point.latitude, point.longitude, radius)

    /** Work goes in at the office, Home 2 km north of it; Work's Wi-Fi is "Office". */
    private val places =
        usual.withCartridges {
            it
                .withPlace(work.id, placeAt(office))
                .withPlace(home.id, placeAt(north(2_000.0)))
        }

    private fun Settings.onPlace(fix: PlaceFix) = CartridgeTriggers.onPlace(this, fix, now, zone)

    @Test
    fun `the distance between two points along the Earth`() {
        fun assertNear(
            expected: Double,
            actual: Double,
        ) = assertTrue(abs(expected - actual) <= expected * 0.01, "$actual, not about $expected")

        assertNear(100.0, CartridgeTriggers.distanceMeters(office, north(100.0)))
        assertNear(METERS_PER_DEGREE, CartridgeTriggers.distanceMeters(GeoPoint(0.0, 0.0), GeoPoint(1.0, 0.0)))
        // At 60° north a degree east is half as long.
        assertNear(METERS_PER_DEGREE / 2, CartridgeTriggers.distanceMeters(GeoPoint(60.0, 0.0), GeoPoint(60.0, 1.0)))
        // Alexanderplatz to Potsdam's main station, straight: about 27.6 km.
        val alex = GeoPoint(52.5219, 13.4132)
        val potsdam = GeoPoint(52.3917, 13.0669)
        assertNear(27_570.0, CartridgeTriggers.distanceMeters(alex, potsdam))
        assertEquals(0.0, CartridgeTriggers.distanceMeters(potsdam, potsdam))
    }

    @Test
    fun `arriving at a cartridge's place puts it in, leaving takes it out again`() {
        val arrived = places.onPlace(at(50.0))

        assertEquals(work.id, arrived.cartridges.loaded)
        assertEquals(CartridgeCause.Place, arrived.cartridges.cause)
        assertEquals(work.id, arrived.cartridges.seenPlace)
        assertEquals(listOf(chat), arrived.favorites)
        // Still there: nothing is written.
        assertSame(arrived, arrived.onPlace(at(-30.0)))

        val left = arrived.onPlace(at(1_000.0))
        assertNull(left.cartridges.loaded)
        assertNull(left.cartridges.seenPlace)
        assertEquals(places.live(), left.live())
    }

    @Test
    fun `a fix near the edge doesn't take it out and put it in again`() {
        val arrived = places.onPlace(at(240.0))
        assertEquals(work.id, arrived.cartridges.loaded)

        // Just outside its 250 m, as fixes wander: it stays, up to 100 m more, or as far as the fix may be off.
        assertSame(arrived, arrived.onPlace(at(300.0)))
        assertSame(arrived, arrived.onPlace(at(345.0)))
        assertSame(arrived, arrived.onPlace(at(420.0, accuracy = 200f)))

        val left = arrived.onPlace(at(360.0))
        assertNull(left.cartridges.loaded)
        // Coming back counts only within the place's radius.
        assertSame(left, left.onPlace(at(300.0)))
        assertEquals(work.id, left.onPlace(at(200.0)).cartridges.loaded)
    }

    @Test
    fun `a fix that may be more than 500 m off changes nothing`() {
        assertSame(places, places.onPlace(at(0.0, accuracy = 600f)))
        assertSame(places, places.onPlace(at(0.0, accuracy = Float.POSITIVE_INFINITY)))

        val arrived = places.onPlace(at(0.0, accuracy = 500f))
        assertEquals(work.id, arrived.cartridges.loaded)
        assertSame(arrived, arrived.onPlace(at(5_000.0, accuracy = 900f)))
    }

    @Test
    fun `the nearest of two places the phone is at wins, and the one it was at stays`() {
        // Night's place overlaps the office's, 300 m north of it, with a radius of 500 m.
        val both = places.withCartridges { it.withPlace(night.id, placeAt(north(300.0), radius = 500)) }

        assertEquals(work.id, both.onPlace(at(100.0)).cartridges.loaded)
        assertEquals(night.id, both.onPlace(at(200.0)).cartridges.loaded)

        // Once at Night's, moving nearer the office doesn't switch: Night's place still holds.
        val atNight = both.onPlace(at(400.0))
        assertEquals(night.id, atNight.cartridges.loaded)
        assertSame(atNight, atNight.onPlace(at(0.0)))
    }

    @Test
    fun `the Wi-Fi goes first, and leaving it at a place puts the place's cartridge in`() {
        val onWifi = places.onWifi("Home")
        assertEquals(home.id, onWifi.cartridges.loaded)

        // At the office on Home's Wi-Fi (a hotspot, say): the place is seen, but puts nothing in.
        val atOffice = onWifi.onPlace(at(0.0))
        assertEquals(work.id, atOffice.cartridges.seenPlace)
        assertEquals(home.id, atOffice.cartridges.loaded)
        assertEquals(CartridgeCause.Wifi, atOffice.cartridges.cause)

        // Off the Wi-Fi, still at the office: Home comes out, Work goes in by its place.
        val offWifi = atOffice.onWifi(null)
        assertEquals(work.id, offWifi.cartridges.loaded)
        assertEquals(CartridgeCause.Place, offWifi.cartridges.cause)
        assertEquals(listOf(chat), offWifi.favorites)
        assertEquals(Accent.Orange, offWifi.appearance.accent)
    }

    @Test
    fun `a cartridge with both keeps going in by its place once its Wi-Fi is gone`() {
        val atWork = places.onWifi("Office").onPlace(at(0.0))
        assertEquals(CartridgeCause.Wifi, atWork.cartridges.cause)

        val offWifi = atWork.onWifi(null)

        assertEquals(work.id, offWifi.cartridges.loaded)
        assertEquals(CartridgeCause.Place, offWifi.cartridges.cause)
        assertEquals(atWork.live(), offWifi.live())
        assertNull(offWifi.onPlace(at(1_000.0)).cartridges.loaded)
    }

    @Test
    fun `leaving a place while on a cartridge's Wi-Fi puts the Wi-Fi's cartridge in`() {
        // As after an import: Work in by its place, while this phone is on Home's Wi-Fi.
        val inByPlace =
            places
                .onPlace(at(0.0))
                .withCartridges { it.copy(seenWifi = home.id) }

        val left = inByPlace.onPlace(at(1_000.0))

        assertEquals(home.id, left.cartridges.loaded)
        assertEquals(CartridgeCause.Wifi, left.cartridges.cause)
        assertEquals(Accent.Green, left.appearance.accent)
    }

    @Test
    fun `a cartridge picked by hand stays until the place changes, and leaving doesn't take it out`() {
        val byHand = places.onPlace(at(0.0)).pick(night.id)

        assertSame(byHand, byHand.onPlace(at(10.0)))
        val left = byHand.onPlace(at(1_000.0))
        assertEquals(night.id, left.cartridges.loaded)
        assertEquals(Sky.Night, left.appearance.sky)

        // Arriving at the next place wins over it.
        val atHome = left.onPlace(PlaceFix(north(2_000.0), 20f))
        assertEquals(home.id, atHome.cartridges.loaded)
        assertEquals(CartridgeCause.Place, atHome.cartridges.cause)
    }

    @Test
    fun `a cartridge put in with its NFC tag at a place counts as picked by hand, and leaving doesn't take it out`() {
        // As CartridgeTagActivity does it: through CartridgeSlot.insert, as picked by hand.
        fun Settings.tag(id: String) = CartridgeSwitch.insert(this, id, now, zone, CartridgeCause.Manual)

        // The place's own cartridge, its tag held at the place: it no longer comes out with the place.
        val ownTag = places.onPlace(at(0.0)).tag(work.id)
        assertEquals(CartridgeCause.Manual, ownTag.cartridges.cause)
        assertSame(ownTag, ownTag.onPlace(at(10.0)))
        val leftOwn = ownTag.onPlace(at(1_000.0))
        assertEquals(work.id, leftOwn.cartridges.loaded)
        assertEquals(listOf(chat), leftOwn.favorites)

        // Another cartridge's tag at the place, on Home's Wi-Fi: leaving neither takes it out nor puts Home in.
        val nightTag =
            places
                .onPlace(at(0.0))
                .withCartridges { it.copy(seenWifi = home.id) }
                .tag(night.id)
        val left = nightTag.onPlace(at(1_000.0))
        assertEquals(night.id, left.cartridges.loaded)
        assertEquals(CartridgeCause.Manual, left.cartridges.cause)
        assertNull(left.cartridges.seenPlace)
        assertEquals(Sky.Night, left.appearance.sky)
    }

    @Test
    fun `a Wi-Fi removed while the phone was on it doesn't keep places out`() {
        val atHome = PlaceFix(north(2_000.0), 20f)
        // On Work's Wi-Fi, then all of Work's Wi-Fi is removed: nothing follows it for Work any more.
        val removed =
            places
                .onWifi("Office")
                .withCartridges { it.withoutWifi(work.id, "Office").withoutWifi(work.id, "Office 5G") }

        val arrived = removed.onPlace(atHome)

        assertEquals(home.id, arrived.cartridges.loaded)
        assertEquals(CartridgeCause.Place, arrived.cartridges.cause)
        // Also as this phone kept it through an import of a Work without a Wi-Fi.
        val imported = removed.withCartridges { it.copy(seenWifi = work.id) }
        assertEquals(home.id, imported.onPlace(atHome).cartridges.loaded)
    }

    @Test
    fun `a place removed while the phone was at it doesn't come back in as a Wi-Fi is left`() {
        // Home in by its place, then Work by its Wi-Fi; then Home's place is removed.
        val onWifi = places.onPlace(PlaceFix(north(2_000.0), 20f)).onWifi("Office")
        assertEquals(work.id, onWifi.cartridges.loaded)
        val removed = onWifi.withCartridges { it.withPlace(home.id, null) }

        val left = removed.onWifi(null)

        assertNull(left.cartridges.loaded)
        assertEquals(places.live(), left.live())
        // Also as this phone kept it through an import of a Home without a place.
        val imported = removed.withCartridges { it.copy(seenPlace = home.id) }
        assertNull(imported.onWifi(null).cartridges.loaded)
    }

    @Test
    fun `a place from a file counts with the nearest of the four radii, also one that would never match`() {
        fun fromFile(radius: Int): Settings {
            val place =
                Json.decodeFromString<CartridgePlace>(
                    """{"latitude":${office.latitude},"longitude":${office.longitude},"radiusMeters":$radius}""",
                )
            return usual.withCartridges { it.withCartridge(work.copy(place = place)) }
        }

        // 0 m, or less, as 100 m.
        assertEquals(work.id, fromFile(0).onPlace(at(90.0)).cartridges.loaded)
        assertEquals(work.id, fromFile(-5).onPlace(at(90.0)).cartridges.loaded)
        // 300 m as 250 m.
        assertNull(fromFile(300).onPlace(at(280.0)).cartridges.loaded)
        assertEquals(work.id, fromFile(300).onPlace(at(240.0)).cartridges.loaded)
    }

    @Test
    fun `the place of a deleted cartridge counts as gone`() {
        val arrived = places.onPlace(at(0.0))
        val gone = arrived.withCartridges { it.copy(list = listOf(night, home)) }

        val left = gone.onPlace(at(0.0))

        assertNull(left.cartridges.seenPlace)
        assertNull(left.cartridges.loaded)
    }

    private companion object {
        /** One degree along a meridian, on the Earth's mean radius. */
        const val METERS_PER_DEGREE = 111_195.08
    }
}
