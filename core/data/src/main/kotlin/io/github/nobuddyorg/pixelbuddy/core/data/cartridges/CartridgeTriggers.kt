package io.github.nobuddyorg.pixelbuddy.core.data.cartridges

import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeCause
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import java.time.Instant
import java.time.ZoneId

/**
 * What puts a cartridge in by itself (#102), as pure functions of the settings, like [CartridgeSwitch]. A trigger acts
 * only when what it sees changes: joining a cartridge's Wi-Fi puts it in, leaving it takes out what that Wi-Fi put in.
 * So the newest change wins, and a cartridge picked by hand stays until the next one. An NFC tag counts as picked by
 * hand: it goes in through [CartridgeSlot.insert]. A focus that is on stays as it is ([CartridgeSwitch]).
 */
object CartridgeTriggers {
    /** The cartridge the Wi-Fi [ssid] puts in, the first in the list; null for none, also with no Wi-Fi. */
    fun wifiMatch(
        cartridges: CartridgeSettings,
        ssid: String?,
    ): String? = ssid?.let { name -> cartridges.cartridges.firstOrNull { name in it.wifi }?.id }

    /**
     * The phone is on the Wi-Fi [ssid], or on none (null), as home looks. Unchanged while that is the same cartridge's
     * Wi-Fi as last time ([CartridgeSettings.seenWifi]), so nothing is written then.
     */
    fun onWifi(
        settings: Settings,
        ssid: String?,
        now: Instant,
        zone: ZoneId,
    ): Settings {
        val seen = settings.cartridges.seenWifi
        val match = wifiMatch(settings.cartridges, ssid)
        if (match == seen) return settings
        return changed(
            settings.withCartridges { it.copy(seenWifi = match) },
            CartridgeCause.Wifi,
            seen,
            match,
            now,
            zone,
        )
    }

    /**
     * A trigger of [cause] saw cartridge [match] instead of [before] (null: none). What it put in for [before] comes
     * out, unless something else put another one in meanwhile, then [match] goes in. Places can share this later.
     */
    private fun changed(
        settings: Settings,
        cause: CartridgeCause,
        before: String?,
        match: String?,
        now: Instant,
        zone: ZoneId,
    ): Settings {
        val slot = settings.cartridges
        val putIn = before != null && slot.loaded == before && slot.cause == cause
        val out = if (putIn) CartridgeSwitch.eject(settings, now, zone) else settings
        return if (match != null) CartridgeSwitch.insert(out, match, now, zone, cause) else out
    }
}
