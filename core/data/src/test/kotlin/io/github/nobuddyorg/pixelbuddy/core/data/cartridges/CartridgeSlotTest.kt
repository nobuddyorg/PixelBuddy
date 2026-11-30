package io.github.nobuddyorg.pixelbuddy.core.data.cartridges

import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import io.github.nobuddyorg.pixelbuddy.core.data.focus.FocusMode
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Cartridge
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeApps
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeCause
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeContent
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgePlace
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.FocusSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.IconStyleSetting
import io.github.nobuddyorg.pixelbuddy.core.data.settings.SettingsRepository
import io.github.nobuddyorg.pixelbuddy.core.data.sky.GeoPoint
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.IconPreset
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

/** The slot on home (#102): each switch one change of the stored settings. */
@OptIn(ExperimentalCoroutinesApi::class) // Virtual time (runCurrent, advanceTimeBy) is still experimental.
class CartridgeSlotTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val chat = AppKey("pkg.chat", "pkg.chat.Main", 0)
    private val maps = AppKey("pkg.maps", "pkg.maps.Main", 0)
    private val mono = IconStyleSetting.of(IconPreset.Mono)

    private val work =
        Cartridge("00000000000000a1", "Work", CartridgeContent(apps = CartridgeApps(favorites = listOf(chat))))
    private val neon = Cartridge("00000000000000b2", "Neon", CartridgeContent(iconStyle = mono))

    /** The time the slot reads, for a focus that is on or over. */
    private var instant = Instant.parse("2026-11-30T10:00:00Z")

    private val clock =
        object : Clock() {
            override fun getZone(): ZoneId = ZoneOffset.UTC

            override fun withZone(zone: ZoneId?): Clock = this

            override fun instant(): Instant = instant
        }

    private var restyled = 0

    /** The Wi-Fi the phone is on, as a test sets it. */
    private val wifi =
        object : WifiSource {
            val now = MutableStateFlow<WifiReading>(WifiReading.NotConnected)

            override fun readings(): Flow<WifiReading> = now
        }

    private fun TestScope.open(job: Job): Pair<SettingsRepository, CartridgeSlot> {
        val settings =
            SettingsRepository.create(
                File(folder.root, "settings.json"),
                StandardTestDispatcher(testScheduler) + job,
            )
        return settings to CartridgeSlot(settings, onIconStyleChanged = { restyled++ }, clock = clock, wifi = wifi)
    }

    @Test
    fun `a cartridge goes in and out, the icons render again only when the style changed`() =
        runTest {
            val job = Job()
            val (settings, slot) = open(job)
            settings.update {
                it.copy(
                    favorites = listOf(maps),
                    cartridges = CartridgeSettings(list = listOf(work, neon)),
                )
            }

            assertEquals(work, slot.insert(work.id))
            assertEquals(listOf(chat), settings.settings.first().favorites)
            assertEquals(0, restyled)
            assertEquals(neon, slot.insert(neon.id))
            assertEquals(mono, settings.settings.first().iconStyle)
            assertEquals(listOf(maps), settings.settings.first().favorites)
            assertEquals(1, restyled)
            slot.eject()
            assertEquals(IconStyleSetting(), settings.settings.first().iconStyle)
            assertEquals(2, restyled)
            slot.eject()
            assertEquals(2, restyled)
            job.cancel()
        }

    @Test
    fun `an unknown cartridge returns nothing and changes nothing`() =
        runTest {
            val job = Job()
            val (settings, slot) = open(job)
            settings.update { it.copy(cartridges = CartridgeSettings(list = listOf(work))) }
            val before = settings.settings.first()

            assertNull(slot.insert("ffffffffffffffff"))

            assertEquals(before, settings.settings.first())
            assertEquals(0, restyled)
            job.cancel()
        }

    @Test
    fun `settling lets a cartridge's focus in once the focus that is on has ended`() =
        runTest {
            val job = Job()
            val (settings, slot) = open(job)
            val study =
                Cartridge("00000000000000c3", "Study", CartridgeContent(focus = FocusSettings(apps = setOf(chat))))
            settings.update {
                it.copy(
                    focus = FocusMode.start(FocusSettings(apps = setOf(maps)), instant, 60),
                    cartridges = CartridgeSettings(list = listOf(study)),
                )
            }

            slot.insert(study.id)
            slot.settle()
            assertEquals(
                setOf(maps),
                settings.settings
                    .first()
                    .focus.apps,
            )

            instant = instant.plusSeconds(2 * 60 * 60)
            slot.settle()
            assertEquals(
                setOf(chat),
                settings.settings
                    .first()
                    .focus.apps,
            )
            assertTrue(
                settings.settings
                    .first()
                    .cartridges.applied
                    .isNotEmpty(),
            )
            job.cancel()
        }

    @Test
    fun `while home watches, joining a cartridge's Wi-Fi puts it in and leaving takes it out`() =
        runTest {
            val job = Job()
            val (settings, slot) = open(job)
            settings.update {
                it.copy(
                    favorites = listOf(maps),
                    cartridges = CartridgeSettings(list = listOf(work.copy(wifi = listOf("Office")), neon)),
                )
            }
            val watching = launch { slot.watch() }
            runCurrent()
            assertNull(
                settings.settings
                    .first()
                    .cartridges.loaded,
            )

            wifi.now.value = WifiReading.Connected("Office")
            advanceTimeBy(CartridgeTriggerWatch.STEADY + 1.seconds)
            val atWork = settings.settings.first()
            assertEquals(work.id, atWork.cartridges.loaded)
            assertEquals(CartridgeCause.Wifi, atWork.cartridges.cause)
            assertEquals(listOf(chat), atWork.favorites)

            wifi.now.value = WifiReading.NotConnected
            advanceTimeBy(CartridgeTriggerWatch.STEADY + 1.seconds)
            assertNull(
                settings.settings
                    .first()
                    .cartridges.loaded,
            )
            assertEquals(listOf(maps), settings.settings.first().favorites)

            // Out of sight, nothing follows the Wi-Fi.
            watching.cancel()
            wifi.now.value = WifiReading.Connected("Office")
            advanceTimeBy(CartridgeTriggerWatch.STEADY + 1.seconds)
            assertNull(
                settings.settings
                    .first()
                    .cartridges.loaded,
            )
            assertEquals(0, wifi.now.subscriptionCount.value)
            job.cancel()
        }

    @Test
    fun `without a Wi-Fi to follow, watching ends at once`() =
        runTest {
            val job = Job()
            val settings =
                SettingsRepository.create(
                    File(folder.root, "settings.json"),
                    StandardTestDispatcher(testScheduler) + job,
                )

            CartridgeSlot(settings, clock = clock).watch()

            assertNull(
                settings.settings
                    .first()
                    .cartridges.loaded,
            )
            job.cancel()
        }

    @Test
    fun `as home starts watching, arriving at a cartridge's place puts it in, also without a Wi-Fi`() =
        runTest {
            val job = Job()
            val settings =
                SettingsRepository.create(
                    File(folder.root, "settings.json"),
                    StandardTestDispatcher(testScheduler) + job,
                )
            val office = GeoPoint(52.52, 13.405)
            val here =
                object : PlaceSource {
                    var at = office

                    override fun canRead() = true

                    override fun remembered() = PlaceFix(at, 30f)

                    override suspend fun fresh() = null
                }
            val slot = CartridgeSlot(settings, clock = clock, places = here)
            settings.update {
                it.copy(
                    favorites = listOf(maps),
                    cartridges =
                        CartridgeSettings(
                            list = listOf(work.copy(place = CartridgePlace(office.latitude, office.longitude)), neon),
                        ),
                )
            }

            var watching = launch { slot.watch() }
            runCurrent()
            val atWork = settings.settings.first()
            assertEquals(work.id, atWork.cartridges.loaded)
            assertEquals(CartridgeCause.Place, atWork.cartridges.cause)
            assertEquals(listOf(chat), atWork.favorites)

            // Left while home was away: it comes out as home shows again.
            watching.cancel()
            here.at = GeoPoint(52.6, 13.405)
            watching = launch { slot.watch() }
            runCurrent()
            assertNull(
                settings.settings
                    .first()
                    .cartridges.loaded,
            )
            assertEquals(listOf(maps), settings.settings.first().favorites)
            watching.cancel()
            job.cancel()
        }
}
