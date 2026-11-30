package io.github.nobuddyorg.pixelbuddy.core.data.cartridges

import io.github.nobuddyorg.pixelbuddy.core.data.settings.Cartridge
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeSettings
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.seconds

/** Following the Wi-Fi while home is on screen (#102): only while a cartridge has one, and calm about short drops. */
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
}
