package io.github.nobuddyorg.pixelbuddy.core.data.cartridges

import io.github.nobuddyorg.pixelbuddy.core.data.settings.Cartridge
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgePlace
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeSettings
import io.github.nobuddyorg.pixelbuddy.core.data.sky.GeoPoint
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * Following the Wi-Fi while home is on screen (#102): only while a cartridge has one, and calm about short drops. And
 * where the phone is, once as home comes on screen, after the Wi-Fi.
 */
@OptIn(ExperimentalCoroutinesApi::class) // Virtual time (runCurrent, advanceTimeBy) is still experimental.
class CartridgeTriggerWatchTest {
    private val work = Cartridge("00000000000000a1", "Work", wifi = listOf("Office"))

    /** The Wi-Fi the phone is on, as a test sets it; who follows it shows in its subscribers. */
    private val wifi =
        object : WifiSource {
            val now = MutableStateFlow<WifiReading>(WifiReading.Connected("Office"))

            override fun readings(): Flow<WifiReading> = now
        }

    private val cartridges = MutableStateFlow(CartridgeSettings(list = listOf(work)))

    /** What the watch said, in order; null: no Wi-Fi. */
    private val seen = mutableListOf<String?>()

    private fun TestScope.startWatching() {
        backgroundScope.launch { CartridgeTriggerWatch(cartridges, wifi) { seen += it }.watch() }
        runCurrent()
    }

    private val following get() = wifi.now.subscriptionCount.value

    @Test
    fun `nothing is followed while no cartridge has a Wi-Fi`() =
        runTest {
            cartridges.value = CartridgeSettings(list = listOf(work.copy(wifi = emptyList())))
            startWatching()
            assertEquals(0, following)
            assertEquals(emptyList(), seen)

            // One gets a Wi-Fi: it is followed from now, and the Wi-Fi counts at once.
            cartridges.value = CartridgeSettings(list = listOf(work))
            runCurrent()
            assertEquals(1, following)
            assertEquals(listOf<String?>("Office"), seen)

            cartridges.value = CartridgeSettings()
            runCurrent()
            assertEquals(0, following)
        }

    @Test
    fun `the first Wi-Fi counts at once, a later change once it has held for 5 seconds`() =
        runTest {
            startWatching()
            assertEquals(listOf<String?>("Office"), seen)

            wifi.now.value = WifiReading.NotConnected
            advanceTimeBy(4.9.seconds)
            assertEquals(listOf<String?>("Office"), seen)
            advanceTimeBy(0.2.seconds)
            assertEquals(listOf("Office", null), seen)

            wifi.now.value = WifiReading.Connected("Home")
            advanceTimeBy(5.1.seconds)
            assertEquals(listOf("Office", null, "Home"), seen)
        }

    @Test
    fun `a Wi-Fi that drops for a moment changes nothing`() =
        runTest {
            startWatching()

            wifi.now.value = WifiReading.NotConnected
            advanceTimeBy(3.seconds)
            wifi.now.value = WifiReading.Connected("Office")
            advanceTimeBy(10.seconds)

            assertEquals(listOf<String?>("Office"), seen)
        }

    @Test
    fun `an unknown Wi-Fi says nothing, and doesn't cut a change short`() =
        runTest {
            wifi.now.value = WifiReading.Unknown
            startWatching()
            assertEquals(emptyList(), seen)

            wifi.now.value = WifiReading.Connected("Office")
            runCurrent()
            assertEquals(listOf<String?>("Office"), seen)
            wifi.now.value = WifiReading.NotConnected
            advanceTimeBy(2.seconds)
            wifi.now.value = WifiReading.Unknown
            advanceTimeBy(3.1.seconds)

            assertEquals(listOf("Office", null), seen)
        }

    @Test
    fun `nothing is followed once watching stops`() =
        runTest {
            val watching = backgroundScope.launch { CartridgeTriggerWatch(cartridges, wifi) { seen += it }.watch() }
            runCurrent()
            assertEquals(1, following)

            watching.cancel()
            runCurrent()

            assertEquals(0, following)
        }

    // Places

    private val office = GeoPoint(52.52, 13.405)

    private val atOffice = PlaceFix(office, 20f)

    /** Where the phone is, as a test sets it; a new fix takes a moment, like Android's. */
    private val place =
        object : PlaceSource {
            var allowed = true
            var remembered: PlaceFix? = null
            var fresh: PlaceFix? = atOffice
            var reads = 0
            var fixes = 0

            override fun canRead() = allowed

            override fun remembered(): PlaceFix? {
                reads++
                return remembered
            }

            override suspend fun fresh(): PlaceFix? {
                fixes++
                delay(1.seconds)
                return fresh
            }
        }

    private val placed = work.copy(place = CartridgePlace(office.latitude, office.longitude))

    /** What the watch said, Wi-Fi and places, in order. */
    private val said = mutableListOf<String>()

    /** Home comes on screen with [watch]; it goes when the returned job is cancelled. */
    private fun TestScope.show(
        watch: CartridgeTriggerWatch,
        wait: Boolean = true,
    ) = backgroundScope.launch { watch.watch() }.also { if (wait) advanceTimeBy(2.seconds) }

    private fun TestScope.watchWithPlaces(source: WifiSource? = wifi) =
        CartridgeTriggerWatch(
            cartridges,
            source,
            place,
            onPlace = { said += "place ${it.accuracyMeters}" },
            nanoTime = { testScheduler.currentTime * 1_000_000 },
        ) { said += "Wi-Fi $it" }

    @Test
    fun `where the phone is is looked at once as home comes on screen, after the first Wi-Fi`() =
        runTest {
            cartridges.value = CartridgeSettings(list = listOf(placed))
            show(watchWithPlaces())

            assertEquals(listOf("Wi-Fi Office", "place 20.0"), said)
            assertEquals(1, place.fixes)

            // While home stays, only the Wi-Fi is followed.
            wifi.now.value = WifiReading.NotConnected
            advanceTimeBy(10.minutes)
            assertEquals(listOf("Wi-Fi Office", "place 20.0", "Wi-Fi null"), said)
            assertEquals(1, place.reads)
        }

    @Test
    fun `a Wi-Fi that says nothing holds the place up for 2 seconds at most`() =
        runTest {
            cartridges.value = CartridgeSettings(list = listOf(placed))
            val silent =
                object : WifiSource {
                    override fun readings(): Flow<WifiReading> = flow { awaitCancellation() }
                }
            show(watchWithPlaces(silent), wait = false)

            advanceTimeBy(1.9.seconds)
            assertEquals(0, place.reads)
            advanceTimeBy(1.2.seconds)
            assertEquals(listOf("place 20.0"), said)
        }

    @Test
    fun `an unknown Wi-Fi doesn't hold the place up, and without a Wi-Fi the place is looked at at once`() =
        runTest {
            cartridges.value = CartridgeSettings(list = listOf(placed))
            wifi.now.value = WifiReading.Unknown
            show(watchWithPlaces(), wait = false)
            runCurrent()
            assertEquals(1, place.reads)

            place.reads = 0
            cartridges.value = CartridgeSettings(list = listOf(placed.copy(wifi = emptyList())))
            runCurrent()
            assertEquals(1, place.reads)
            assertEquals(0, following)
        }

    @Test
    fun `a location Android remembers needs no new fix, and a new one is asked for at most every 10 minutes`() =
        runTest {
            cartridges.value = CartridgeSettings(list = listOf(placed))
            val watch = watchWithPlaces()
            place.remembered = PlaceFix(office, 80f)
            show(watch).cancel()
            assertEquals(listOf("Wi-Fi Office", "place 80.0"), said)
            assertEquals(0, place.fixes)

            place.remembered = null
            show(watch).cancel()
            assertEquals(1, place.fixes)
            // Home again within 10 minutes: no new fix, so nothing about the place.
            advanceTimeBy(5.minutes)
            show(watch).cancel()
            assertEquals(1, place.fixes)
            assertEquals(listOf("Wi-Fi Office", "place 80.0", "Wi-Fi Office", "place 20.0", "Wi-Fi Office"), said)

            advanceTimeBy(5.minutes)
            show(watch).cancel()
            assertEquals(2, place.fixes)
            // One that came to nothing counts too: looking at home often doesn't keep the location on.
            place.fresh = null
            advanceTimeBy(10.minutes)
            show(watch).cancel()
            show(watch).cancel()
            assertEquals(3, place.fixes)
        }

    @Test
    fun `a new fix cut short as home goes doesn't count, so home asks again as it shows`() =
        runTest {
            cartridges.value = CartridgeSettings(list = listOf(placed))
            val watch = watchWithPlaces()

            // An app opened at once: home goes half a second in, the fix takes a second.
            val shown = show(watch, wait = false)
            advanceTimeBy(0.5.seconds)
            shown.cancel()
            assertEquals(1, place.fixes)
            assertEquals(listOf("Wi-Fi Office"), said)

            show(watch).cancel()
            assertEquals(2, place.fixes)
            assertEquals(listOf("Wi-Fi Office", "Wi-Fi Office", "place 20.0"), said)
        }

    @Test
    fun `nothing is read without a place, or without precise location`() =
        runTest {
            show(watchWithPlaces())
            assertEquals(0, place.reads)

            place.allowed = false
            cartridges.value = CartridgeSettings(list = listOf(placed))
            advanceTimeBy(5.seconds)
            assertEquals(0, place.reads)
            assertEquals(0, place.fixes)
            assertTrue(said.none { it.startsWith("place") })
        }
}
