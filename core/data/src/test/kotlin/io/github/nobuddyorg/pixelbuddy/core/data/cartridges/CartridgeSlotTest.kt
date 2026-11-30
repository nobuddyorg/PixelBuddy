package io.github.nobuddyorg.pixelbuddy.core.data.cartridges

import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import io.github.nobuddyorg.pixelbuddy.core.data.focus.FocusMode
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Cartridge
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeApps
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeContent
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.FocusSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.IconStyleSetting
import io.github.nobuddyorg.pixelbuddy.core.data.settings.SettingsRepository
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.IconPreset
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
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

/** The slot on home (#102): each switch one change of the stored settings. */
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

    private fun TestScope.open(job: Job): Pair<SettingsRepository, CartridgeSlot> {
        val settings =
            SettingsRepository.create(
                File(folder.root, "settings.json"),
                StandardTestDispatcher(testScheduler) + job,
            )
        return settings to CartridgeSlot(settings, onIconStyleChanged = { restyled++ }, clock = clock)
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
}
