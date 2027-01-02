package io.github.nobuddyorg.pixelbuddy.core.data.cartridges

import io.github.nobuddyorg.pixelbuddy.core.data.settings.Cartridge
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeCause
import io.github.nobuddyorg.pixelbuddy.core.data.settings.IconStyleSetting
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.SettingsRepository
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

/**
 * The slot on home (#102): puts cartridges in and out through [CartridgeSwitch], each as one change of the stored
 * settings, and says [onIconStyleChanged] when a switch brought another icon style, so the other icons render ahead.
 * While home [watch]es, the Wi-Fi and places put cartridges in by themselves ([CartridgeTriggers]). An NFC tag puts its
 * cartridge in through [insert], as picked by hand. The settings switch them through their own updates.
 */
class CartridgeSlot(
    private val settings: SettingsRepository,
    private val onIconStyleChanged: () -> Unit = {},
    /** The time and its zone, for tests; null for the phone's, read at each switch. */
    private val clock: Clock? = null,
    /** The Wi-Fi the phone is on, followed only while home [watch]es; null: no cartridge goes in by its Wi-Fi. */
    wifi: WifiSource? = null,
    /** Where the phone is, looked at as home starts to [watch]; null: no cartridge goes in by its place. */
    places: PlaceSource? = null,
) {
    private val triggers =
        if (wifi != null || places != null) {
            CartridgeTriggerWatch(settings.cartridges, wifi, places, ::onPlace, onWifi = ::onWifi)
        } else {
            null
        }

    /**
     * Cartridge [id] in the slot, put in by [cause]; it is returned, or null if there is no cartridge [id] and nothing
     * changed.
     */
    suspend fun insert(
        id: String,
        cause: CartridgeCause = CartridgeCause.Manual,
    ): Cartridge? =
        change { s, now, zone -> CartridgeSwitch.insert(s, id, now, zone, cause) }
            .cartridges.current
            ?.takeIf { it.id == id }

    /** Back to the usual setup. */
    suspend fun eject() {
        change(CartridgeSwitch::eject)
    }

    /** The next cartridge ([CartridgeSwitch.next]); it is returned, or null for the usual setup. */
    suspend fun next(): Cartridge? = change(CartridgeSwitch::next).cartridges.current

    /** What a focus held back goes in or comes back once it has ended (#95); nothing is written otherwise. */
    suspend fun settle() {
        change(CartridgeSwitch::settle)
    }

    /** The phone is on the Wi-Fi [ssid], or on none (null): a change puts its cartridge in or takes one out. */
    suspend fun onWifi(ssid: String?) {
        change { s, now, zone -> CartridgeTriggers.onWifi(s, ssid, now, zone) }
    }

    /** The phone is where [fix] says: arriving at a place puts its cartridge in, leaving takes it out. */
    suspend fun onPlace(fix: PlaceFix) {
        change { s, now, zone -> CartridgeTriggers.onPlace(s, fix, now, zone) }
    }

    /**
     * Follows the Wi-Fi until cancelled, while a cartridge has one, and looks once where the phone is, while one has a
     * place: home does this only while it is on screen, so nothing runs in the background. Returns at once for a slot
     * made without either.
     */
    suspend fun watch() {
        triggers?.watch()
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
