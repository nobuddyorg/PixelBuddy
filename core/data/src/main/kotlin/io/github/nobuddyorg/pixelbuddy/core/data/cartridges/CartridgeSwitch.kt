package io.github.nobuddyorg.pixelbuddy.core.data.cartridges

import io.github.nobuddyorg.pixelbuddy.core.data.focus.FocusMode
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Cartridge
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeCause
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeContent
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgePart
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import java.time.Instant
import java.time.ZoneId

/**
 * Putting cartridges in and out (#102), as pure functions of the settings and the time, like a game save: every
 * switch saves the cartridge that comes out first, so what changed of its parts while it was in is kept in it, and
 * the usual values come back. A focus that is on (#95) is never changed: while one is, the focus part neither goes in
 * nor comes out, and waits until it has ended ([settle]). Nothing runs in between; home settles when it shows.
 */
object CartridgeSwitch {
    /** The cartridges a new one starts with: what home shows, and how it looks. */
    val NEW_PARTS: Set<CartridgePart> = setOf(CartridgePart.Apps, CartridgePart.Look)

    /**
     * Cartridge [id] in the slot, put in by [cause]; the one in before is saved and ejected first. Already in, it only
     * takes the new cause (#102): picked by hand, its Wi-Fi no longer takes it out. Unchanged for an unknown [id].
     */
    fun insert(
        settings: Settings,
        id: String,
        now: Instant,
        zone: ZoneId,
        cause: CartridgeCause = CartridgeCause.Manual,
    ): Settings {
        val cartridge = settings.cartridges.cartridge(id) ?: return settings
        if (settings.cartridges.loaded == id) {
            return settle(settings.withCartridges { it.copy(cause = cause) }, now, zone)
        }
        val out = eject(settings, now, zone)
        val slot = out.cartridges
        val parts = cartridge.parts - held(out, now, zone)
        // Only what isn't kept yet: a usual focus that waits is the usual one, not the focus that is on.
        val usual = slot.usual.with(CartridgeContent.of(out, parts - slot.usual.parts))
        return cartridge.content
            .applyTo(out, parts)
            .copy(cartridges = slot.copy(loaded = id, applied = parts.names, usual = usual, cause = cause))
    }

    /** Back to the usual setup; the cartridge keeps what changed of its parts while it was in. */
    fun eject(
        settings: Settings,
        now: Instant,
        zone: ZoneId,
    ): Settings {
        val slot = settings.cartridges
        val id = slot.loaded ?: return settle(settings, now, zone)
        val applied = slot.appliedParts
        val saved = slot.list.map { if (it.id == id) it.saved(settings, applied) else it }
        val back = applied - held(settings, now, zone)
        val usual = slot.usual
        val restored =
            usual
                .applyTo(settings, back)
                .copy(
                    cartridges =
                        slot.copy(
                            list = saved,
                            loaded = null,
                            applied = emptySet(),
                            cause = CartridgeCause.Manual,
                            usual = usual.only(usual.parts - back),
                        ),
                )
        return settle(restored, now, zone)
    }

    /**
     * The cartridge after the one in the slot, in the user's order; after the last one the usual setup, and from there
     * the first again (#382). With one cartridge it goes in and out.
     */
    fun next(
        settings: Settings,
        now: Instant,
        zone: ZoneId,
    ): Settings {
        val slot = settings.cartridges
        val following = slot.cartridges.getOrNull(slot.cartridges.indexOfFirst { it.id == slot.current?.id } + 1)
        return if (following == null) eject(settings, now, zone) else insert(settings, following.id, now, zone)
    }

    /**
     * Once no focus is on: the focus part of the cartridge in the slot goes in, if a focus held it back, and a usual
     * focus that waited comes back if nothing covers it. Unchanged while a focus is on, or with nothing waiting.
     */
    fun settle(
        settings: Settings,
        now: Instant,
        zone: ZoneId,
    ): Settings {
        val slot = settings.cartridges
        // In the slot, but gone from the list (a damaged file): out, so the usual setup comes back.
        if (slot.loaded != null && slot.current == null) return eject(settings, now, zone)
        if (focusOn(settings, now, zone)) return settings
        val applied = slot.appliedParts
        val cartridge = slot.current
        val waiting = cartridge?.parts.orEmpty() - applied
        val back = slot.usual.parts - applied - waiting
        if (waiting.isEmpty() && back.isEmpty()) return settings
        val restored = slot.usual.applyTo(settings, back)
        val kept = slot.usual.only(slot.usual.parts - back)
        val usual = kept.with(CartridgeContent.of(restored, waiting - kept.parts))
        val put = cartridge?.content?.applyTo(restored, waiting) ?: restored
        return put.copy(cartridges = slot.copy(applied = (applied + waiting).names, usual = usual))
    }

    /**
     * A new cartridge [id] named [name] with [parts] as they are now, put in at once: home looks as it did, and what
     * changes from now on is kept in it. Unchanged once no more fit ([CartridgeSettings.MAX_CARTRIDGES]), for an id
     * that isn't valid or is taken, and for a blank name.
     */
    fun create(
        settings: Settings,
        id: String,
        name: String,
        parts: Set<CartridgePart>,
        now: Instant,
        zone: ZoneId,
    ): Settings {
        val slot = settings.cartridges
        val clean = Cartridge.clean(name)
        if (slot.isFull || !Cartridge.isValidId(id) || slot.cartridge(id) != null || clean == null) return settings
        val made = Cartridge(id, clean, CartridgeContent.of(settings, parts))
        return insert(settings.copy(cartridges = slot.copy(list = slot.list + made)), id, now, zone)
    }

    /**
     * Cartridge [id] changes [parts] from now on. A part turned on starts as the usual value; for the cartridge in the
     * slot it is ejected and put in again, so a part turned off brings the usual value back. It keeps how it got in:
     * one its Wi-Fi put in still comes out when the phone leaves it.
     */
    fun withParts(
        settings: Settings,
        id: String,
        parts: Set<CartridgePart>,
        now: Instant,
        zone: ZoneId,
    ): Settings {
        val before = settings.cartridges.cartridge(id) ?: return settings
        if (before.parts == parts) return settings
        val inSlot = settings.cartridges.loaded == id
        val cause = settings.cartridges.cause
        val base = if (inSlot) eject(settings, now, zone) else settings
        val cartridge = base.cartridges.cartridge(id) ?: return settings
        val added = parts - cartridge.parts
        // Out of the slot, what is set now; ejected, the usual value, also a focus that waits.
        val start =
            CartridgeContent.of(base, added).let { if (inSlot) it.with(base.cartridges.usual.only(added)) else it }
        val changed = cartridge.copy(content = cartridge.content.only(parts).with(start))
        val updated = base.withCartridges { it.withCartridge(changed) }
        return if (inSlot) insert(updated, id, now, zone, cause) else updated
    }

    /**
     * Without cartridge [id]; ejected first if it is in, so the usual setup comes back. Its Wi-Fi and its place are
     * forgotten too.
     */
    fun delete(
        settings: Settings,
        id: String,
        now: Instant,
        zone: ZoneId,
    ): Settings {
        val out = if (settings.cartridges.loaded == id) eject(settings, now, zone) else settings
        return out.withCartridges { slot ->
            slot.copy(
                list = slot.list.filterNot { it.id == id },
                seenWifi = slot.seenWifi.takeUnless { it == id },
                seenPlace = slot.seenPlace.takeUnless { it == id },
            )
        }
    }

    /** What a focus that is on keeps as it is. */
    private fun held(
        settings: Settings,
        now: Instant,
        zone: ZoneId,
    ): Set<CartridgePart> = if (focusOn(settings, now, zone)) setOf(CartridgePart.Focus) else emptySet()

    private fun focusOn(
        settings: Settings,
        now: Instant,
        zone: ZoneId,
    ): Boolean = FocusMode.at(settings.focus, now, zone) != null

    /** This cartridge with what [settings] have now of its [parts]. */
    private fun Cartridge.saved(
        settings: Settings,
        parts: Set<CartridgePart>,
    ): Cartridge = copy(content = content.with(CartridgeContent.of(settings, parts)))

    private val Set<CartridgePart>.names: Set<String> get() = mapTo(LinkedHashSet()) { it.name }
}
