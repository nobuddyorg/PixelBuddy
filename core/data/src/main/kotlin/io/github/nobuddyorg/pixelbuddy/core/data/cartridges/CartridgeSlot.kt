package io.github.nobuddyorg.pixelbuddy.core.data.cartridges

import io.github.nobuddyorg.pixelbuddy.core.data.settings.Cartridge
import io.github.nobuddyorg.pixelbuddy.core.data.settings.IconStyleSetting
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.SettingsRepository
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

/**
 * The slot on home (#102): puts cartridges in and out through [CartridgeSwitch], each as one change of the stored
 * settings, and says [onIconStyleChanged] when a switch brought another icon style, so the other icons render ahead.
 * The settings switch them through their own updates.
 */
class CartridgeSlot(
    private val settings: SettingsRepository,
    private val onIconStyleChanged: () -> Unit = {},
    /** The time and its zone, for tests; null for the phone's, read at each switch. */
    private val clock: Clock? = null,
) {
    /** Cartridge [id] in the slot; it is returned, or null if there is no cartridge [id] and nothing changed. */
    suspend fun insert(id: String): Cartridge? =
        change { s, now, zone -> CartridgeSwitch.insert(s, id, now, zone) }.cartridges.current?.takeIf { it.id == id }

    /** Back to the usual setup. */
    suspend fun eject() {
        change(CartridgeSwitch::eject)
    }

    /** What a focus held back goes in or comes back once it has ended (#95); nothing is written otherwise. */
    suspend fun settle() {
        change(CartridgeSwitch::settle)
    }

    private suspend fun change(transform: (Settings, Instant, ZoneId) -> Settings): Settings {
        var style: IconStyleSetting? = null
        val after =
            settings.update { old ->
                style = old.iconStyle
                transform(old, clock?.instant() ?: Instant.now(), clock?.zone ?: ZoneId.systemDefault())
            }
        if (after.iconStyle != style) onIconStyleChanged()
        return after
    }
}
