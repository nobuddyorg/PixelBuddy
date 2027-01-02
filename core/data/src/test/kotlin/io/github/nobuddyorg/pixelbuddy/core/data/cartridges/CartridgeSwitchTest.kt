package io.github.nobuddyorg.pixelbuddy.core.data.cartridges

import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import io.github.nobuddyorg.pixelbuddy.core.data.focus.FocusMode
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Accent
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Appearance
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Cartridge
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeApps
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeCause
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeContent
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeLook
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgePart
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeRest
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.FocusBehavior
import io.github.nobuddyorg.pixelbuddy.core.data.settings.FocusSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.IconStyleSetting
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.SizeStep
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Sky
import io.github.nobuddyorg.pixelbuddy.core.data.settings.WorldSettings
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.IconPreset
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Putting cartridges in and out (#102), like a game save. */
class CartridgeSwitchTest {
    private fun key(name: String) = AppKey("pkg.$name", "pkg.$name.Main", 0)

    private val maps = key("maps")
    private val chat = key("chat")
    private val game = key("game")
    private val mail = key("mail")

    // Monday 30 November 2026, 10:00 in UTC.
    private val now = Instant.parse("2026-11-30T10:00:00Z")
    private val zone = ZoneOffset.UTC

    private val workId = "00000000000000a1"
    private val nightId = "00000000000000b2"

    /** The complete look of [appearance], as a cartridge saves it. */
    private fun lookOf(appearance: Appearance) = CartridgeLook.of(Settings(appearance = appearance))

    /** Work: other favorites and a cyan look. */
    private val work =
        Cartridge(
            workId,
            "Work",
            CartridgeContent(
                apps = CartridgeApps(favorites = listOf(chat, mail)),
                look = lookOf(Appearance(accent = Accent.Cyan, sky = Sky.Ocean)),
            ),
        )

    /** Night: only a dark look. */
    private val night =
        Cartridge(
            nightId,
            "Night",
            CartridgeContent(look = lookOf(Appearance(accent = Accent.Lavender, sky = Sky.Night))),
        )

    /** The usual setup, with both cartridges out. */
    private val usual =
        Settings(
            favorites = listOf(maps),
            hidden = setOf(game),
            appearance = Appearance(accent = Accent.Orange, sky = Sky.Dusk),
            cartridges = CartridgeSettings(list = listOf(work, night)),
        )

    private fun Settings.insert(
        id: String,
        at: Instant = now,
    ) = CartridgeSwitch.insert(this, id, at, zone)

    private fun Settings.eject(at: Instant = now) = CartridgeSwitch.eject(this, at, zone)

    private fun Settings.settle(at: Instant = now) = CartridgeSwitch.settle(this, at, zone)

    private fun Settings.withParts(
        id: String,
        vararg parts: CartridgePart,
    ) = CartridgeSwitch.withParts(this, id, parts.toSet(), now, zone)

    /** Everything but the cartridges themselves. */
    private fun Settings.live() = copy(cartridges = CartridgeSettings())

    private fun Settings.saved(id: String) = cartridges.cartridge(id)!!.content

    @Test
    fun `putting a cartridge in changes only its parts`() {
        val inSlot = usual.insert(workId)

        assertEquals(listOf(chat, mail), inSlot.favorites)
        assertEquals(emptySet(), inSlot.hidden)
        assertEquals(Accent.Cyan, inSlot.appearance.accent)
        assertEquals(Sky.Ocean, inSlot.appearance.sky)
        assertEquals(usual.iconStyle, inSlot.iconStyle)
        assertEquals(usual.gestures, inSlot.gestures)
        assertEquals(work, inSlot.cartridges.current)
        assertEquals(setOf(CartridgePart.Apps, CartridgePart.Look), inSlot.cartridges.appliedParts)
        assertEquals(CartridgeContent.of(usual, work.parts), inSlot.cartridges.usual)
    }

    @Test
    fun `a cartridge saved without the week in skies leaves it on, so its days stay, in and out (#228)`() {
        val weekOn = usual.copy(world = WorldSettings(habits = true, week = true))
        val calm =
            Cartridge(
                "00000000000000c3",
                "Calm",
                CartridgeContent(
                    rest = CartridgeRest.of(Settings(world = WorldSettings(habits = true, details = true))),
                ),
            )
        val settings = weekOn.withCartridges { it.copy(list = it.list + calm) }

        val inSlot = settings.insert(calm.id)

        assertTrue(inSlot.world.details)
        assertTrue(inSlot.world.keepsWeek)
        assertTrue(inSlot.eject().world.keepsWeek)
    }

    @Test
    fun `the next cartridge goes round, the usual setup between the last and the first (#382)`() {
        fun Settings.next() = CartridgeSwitch.next(this, now, zone)
        val first = usual.next()
        assertEquals(usual.insert(workId), first)
        val second = first.next()
        assertEquals(nightId, second.cartridges.loaded)
        val none = second.next()
        assertNull(none.cartridges.current)
        assertEquals(usual.live(), none.live())
        assertEquals(workId, none.next().cartridges.loaded)

        val without = Settings()
        assertEquals(without, without.next())
    }

    @Test
    fun `ejecting brings the usual setup back exactly`() {
        val out = usual.insert(workId).eject()

        assertEquals(usual.live(), out.live())
        assertNull(out.cartridges.current)
        assertEquals(emptySet(), out.cartridges.applied)
        assertEquals(CartridgeContent(), out.cartridges.usual)
        assertEquals(usual.cartridges.list, out.cartridges.list)
        // Nothing in: nothing changes.
        assertEquals(usual, usual.eject())
    }

    @Test
    fun `a look an older version saved brings its colours, and is the complete look once it comes out`() {
        val old = CartridgeLook(accent = Accent.Green, sky = Sky.Forest)
        val settings =
            usual
                .copy(appearance = usual.appearance.copy(clockSize = SizeStep.Large))
                .withCartridges { it.withCartridge(night.copy(content = CartridgeContent(look = old))) }

        val inSlot = settings.insert(nightId)
        assertEquals(Accent.Green, inSlot.appearance.accent)
        assertEquals(SizeStep.Large, inSlot.appearance.clockSize)

        val out = inSlot.let { it.copy(appearance = it.appearance.copy(clockSize = SizeStep.Small)) }.eject()
        assertEquals(SizeStep.Large, out.appearance.clockSize)
        val saved = out.saved(nightId).look?.appearance
        assertEquals(Accent.Green, saved?.accent)
        assertEquals(SizeStep.Small, saved?.clockSize)
        assertEquals(SizeStep.Small, out.insert(nightId).appearance.clockSize)
    }

    @Test
    fun `what changes while it is in is kept in the cartridge`() {
        val changed =
            usual
                .insert(
                    workId,
                ).withFavorite(game)
                .let { it.copy(appearance = it.appearance.copy(scanlines = true)) }

        val out = changed.eject()

        assertEquals(listOf(maps), out.favorites)
        assertEquals(false, out.appearance.scanlines)
        assertEquals(listOf(chat, mail, game), out.saved(workId).apps?.favorites)
        assertEquals(true, out.saved(workId).look?.scanlines)
        // And it is there the next time.
        val again = out.insert(workId)
        assertEquals(listOf(chat, mail, game), again.favorites)
        assertEquals(true, again.appearance.scanlines)
    }

    @Test
    fun `changes to other parts while it is in stay after eject`() {
        val mono = IconStyleSetting.of(IconPreset.Mono)

        val out = usual.insert(workId).copy(iconStyle = mono).eject()

        assertEquals(mono, out.iconStyle)
        assertNull(out.saved(workId).iconStyle)
    }

    @Test
    fun `switching saves the first, puts back what only it changed, then puts in the second`() {
        val green = usual.insert(workId).let { it.copy(appearance = it.appearance.copy(accent = Accent.Green)) }

        val nightIn = green.insert(nightId)

        assertEquals(listOf(maps), nightIn.favorites)
        assertEquals(setOf(game), nightIn.hidden)
        assertEquals(Accent.Lavender, nightIn.appearance.accent)
        assertEquals(Sky.Night, nightIn.appearance.sky)
        assertEquals(Accent.Green, nightIn.saved(workId).look?.accent)
        assertEquals(night, nightIn.cartridges.current)
        assertEquals(usual.live(), nightIn.eject().live())
    }

    @Test
    fun `a part changed by hand between two cartridges isn't lost to an old usual value`() {
        val appsOnly = usual.withParts(workId, CartridgePart.Apps).insert(workId)
        val pink = appsOnly.copy(appearance = appsOnly.appearance.copy(accent = Accent.Pink))

        val out = pink.insert(nightId).eject()

        assertEquals(Accent.Pink, out.appearance.accent)
        assertEquals(listOf(maps), out.favorites)
    }

    @Test
    fun `putting the same cartridge in again changes nothing, nor does an unknown one`() {
        val inSlot = usual.insert(workId)

        assertEquals(inSlot, inSlot.insert(workId))
        assertTrue(usual.insert("ffffffffffffffff") === usual)
        assertTrue(inSlot.insert("") === inSlot)
    }

    /** Game paused, the usual way, with a focus started by hand now for an hour. */
    private val focusing =
        usual.copy(focus = FocusMode.start(FocusSettings(apps = setOf(game)), now, 60))

    /** Study: focus mode pausing the chat, hidden. */
    private val study =
        Cartridge(
            "00000000000000c3",
            "Study",
            CartridgeContent(focus = FocusSettings(apps = setOf(chat), behavior = FocusBehavior.Hide)),
        )

    private val later = now.plus(Duration.ofHours(2))

    @Test
    fun `a focus that is on is never changed, the cartridge's focus waits until it has ended`() {
        val withStudy = focusing.withCartridges { it.copy(list = it.list + study) }

        val inSlot = withStudy.insert(study.id)

        assertEquals(withStudy.focus, inSlot.focus)
        assertEquals(emptySet(), inSlot.cartridges.appliedParts)
        assertEquals(study, inSlot.cartridges.current)
        assertEquals(inSlot, inSlot.settle())

        val settled = inSlot.settle(later)
        assertEquals(setOf(chat), settled.focus.apps)
        assertEquals(FocusBehavior.Hide, settled.focus.behavior)
        // What is on stays: the focus started by hand, over by now.
        assertEquals(withStudy.focus.session, settled.focus.session)
        assertEquals(setOf(CartridgePart.Focus), settled.cartridges.appliedParts)
        assertEquals(settled, settled.settle(later))
        assertEquals(setOf(game), settled.eject(later).focus.apps)
    }

    @Test
    fun `ejected while a focus is on, the cartridge's focus stays until it has ended, then the usual one comes back`() {
        val inSlot = usual.withCartridges { it.copy(list = it.list + study) }.insert(study.id)
        assertEquals(setOf(chat), inSlot.focus.apps)
        val started = inSlot.copy(focus = FocusMode.start(inSlot.focus, now, 60))

        val out = started.eject()

        assertEquals(setOf(chat), out.focus.apps)
        assertNotNull(FocusMode.at(out.focus, now, zone))
        assertNull(out.cartridges.current)
        assertEquals(setOf(CartridgePart.Focus), out.cartridges.usual.parts)
        // Another cartridge meanwhile leaves it waiting too.
        val nightIn = out.insert(nightId)
        assertEquals(setOf(chat), nightIn.focus.apps)
        assertEquals(setOf(CartridgePart.Focus, CartridgePart.Look), nightIn.cartridges.usual.parts)
        assertEquals(
            setOf(CartridgePart.Focus),
            nightIn
                .eject()
                .cartridges.usual.parts,
        )

        val back = out.settle(later)
        assertEquals(usual.focus.apps, back.focus.apps)
        assertEquals(CartridgeContent(), back.cartridges.usual)
        assertEquals(usual.focus.apps, nightIn.settle(later).focus.apps)
        // The cartridge kept its focus, without what was on.
        assertEquals(FocusSettings(apps = setOf(chat), behavior = FocusBehavior.Hide), back.saved(study.id).focus)
    }

    @Test
    fun `a new cartridge copies the favorites and look as they are and goes in, at eight no more are made`() {
        val id = Cartridge.newId()

        val made = CartridgeSwitch.create(usual, id, "  Travel ", CartridgeSwitch.NEW_PARTS, now, zone)

        assertEquals(usual.live(), made.live())
        val travel = made.cartridges.current!!
        assertEquals("Travel", travel.name)
        assertEquals(id, travel.id)
        assertEquals(CartridgeContent.of(usual, CartridgeSwitch.NEW_PARTS), travel.content)
        assertEquals(listOf(workId, nightId, id), made.cartridges.list.map { it.id })
        // Made while another one is in: a copy of what home shows, and that one is saved first.
        val fromWork =
            CartridgeSwitch.create(
                usual.insert(workId),
                Cartridge.newId(),
                "Copy",
                setOf(CartridgePart.Apps),
                now,
                zone,
            )
        assertEquals(listOf(chat, mail), fromWork.favorites)
        assertEquals(
            listOf(chat, mail),
            fromWork.cartridges.current
                ?.content
                ?.apps
                ?.favorites,
        )
        assertEquals(usual.live(), fromWork.eject().live())

        val full =
            usual.withCartridges { slot ->
                slot.copy(
                    list =
                        (1..CartridgeSettings.MAX_CARTRIDGES).map {
                            Cartridge(
                                it.toString().padStart(16, '0'),
                                "C$it",
                            )
                        },
                )
            }
        assertTrue(CartridgeSwitch.create(full, id, "Ninth", CartridgeSwitch.NEW_PARTS, now, zone) === full)
        assertTrue(CartridgeSwitch.create(usual, "nothex", "Bad", CartridgeSwitch.NEW_PARTS, now, zone) === usual)
        assertTrue(CartridgeSwitch.create(usual, workId, "Taken", CartridgeSwitch.NEW_PARTS, now, zone) === usual)
        assertTrue(CartridgeSwitch.create(usual, id, " ", CartridgeSwitch.NEW_PARTS, now, zone) === usual)
    }

    @Test
    fun `turning a part off for the cartridge in brings the usual value back, turning one on copies it`() {
        val mono = IconStyleSetting.of(IconPreset.Mono)
        val inSlot = usual.copy(iconStyle = mono).insert(workId)

        val noLook = inSlot.withParts(workId, CartridgePart.Apps)

        assertEquals(Accent.Orange, noLook.appearance.accent)
        assertEquals(listOf(chat, mail), noLook.favorites)
        assertNull(noLook.saved(workId).look)
        assertEquals(work, noLook.cartridges.current?.copy(content = work.content))
        assertEquals(setOf(CartridgePart.Apps), noLook.cartridges.appliedParts)

        val icons = noLook.withParts(workId, CartridgePart.Apps, CartridgePart.Icons)
        assertEquals(mono, icons.saved(workId).iconStyle)
        assertEquals(setOf(CartridgePart.Apps, CartridgePart.Icons), icons.cartridges.appliedParts)
        assertEquals(usual.live().copy(iconStyle = mono), icons.eject().live())
        // The same parts: the very same settings.
        assertTrue(icons.withParts(workId, CartridgePart.Apps, CartridgePart.Icons) === icons)

        // A cartridge that is out copies what is set now, and nothing else changes.
        val nightApps = usual.withParts(nightId, CartridgePart.Look, CartridgePart.Apps)
        assertEquals(CartridgeApps(listOf(maps), setOf(game)), nightApps.saved(nightId).apps)
        assertEquals(usual.live(), nightApps.live())
        assertTrue(usual.withParts("ffffffffffffffff", CartridgePart.Apps) === usual)
    }

    @Test
    fun `deleting the cartridge in ejects it first, one that is out just goes`() {
        val deleted = CartridgeSwitch.delete(usual.insert(workId), workId, now, zone)

        assertEquals(usual.live(), deleted.live())
        assertEquals(listOf(night), deleted.cartridges.list)
        assertNull(deleted.cartridges.loaded)

        val nightGone = CartridgeSwitch.delete(usual.insert(workId), nightId, now, zone)
        assertEquals(listOf(chat, mail), nightGone.favorites)
        assertEquals(listOf(workId), nightGone.cartridges.list.map { it.id })
    }

    @Test
    fun `a cartridge in the slot that is gone from the list comes out when home settles`() {
        val inSlot = usual.insert(workId)
        val gone = inSlot.withCartridges { it.copy(list = listOf(night)) }

        val settled = gone.settle()

        assertEquals(usual.live(), settled.live())
        assertNull(settled.cartridges.loaded)
        assertEquals(listOf(night), settled.cartridges.list)
    }

    @Test
    fun `a cartridge keeps how it got in until it comes out, also when its parts change (#102)`() {
        val byWifi = CartridgeSwitch.insert(usual, workId, now, zone, CartridgeCause.Wifi)
        assertEquals(CartridgeCause.Wifi, byWifi.cartridges.cause)
        assertEquals(CartridgeCause.Wifi, byWifi.withParts(workId, CartridgePart.Apps).cartridges.cause)
        // Picked by hand while it is in: its Wi-Fi no longer takes it out, and nothing else changes.
        val byHand = byWifi.insert(workId)
        assertEquals(CartridgeCause.Manual, byHand.cartridges.cause)
        assertEquals(byWifi.live(), byHand.live())
        // Out, and in again by another cartridge.
        assertEquals(CartridgeCause.Manual, byWifi.eject().cartridges.cause)
        assertEquals(CartridgeCause.Manual, byWifi.insert(nightId).cartridges.cause)
    }

    @Test
    fun `a deleted cartridge's Wi-Fi and place are forgotten (#102)`() {
        val seen = usual.withCartridges { it.copy(seenWifi = workId, seenPlace = workId) }

        val deleted = CartridgeSwitch.delete(seen, workId, now, zone).cartridges
        assertNull(deleted.seenWifi)
        assertNull(deleted.seenPlace)
        val other = CartridgeSwitch.delete(seen, nightId, now, zone).cartridges
        assertEquals(workId, other.seenWifi)
        assertEquals(workId, other.seenPlace)
    }
}
