package io.github.nobuddyorg.pixelbuddy.core.data.cartridges

import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeCause
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import io.github.nobuddyorg.pixelbuddy.core.data.sky.GeoPoint
import java.time.Instant
import java.time.ZoneId
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * What puts a cartridge in by itself (#102), as pure functions of the settings, like [CartridgeSwitch]. A trigger acts
 * only when what it sees changes: joining a cartridge's Wi-Fi or arriving at its place puts it in, leaving takes out
 * what that trigger put in. So the newest change wins, and a cartridge picked by hand stays until the next one. An NFC
 * tag counts as picked by hand: it goes in through [CartridgeSlot.insert]. The Wi-Fi goes first: while the phone is on
 * a cartridge's Wi-Fi, a place puts nothing in. A focus that is on stays as it is ([CartridgeSwitch]).
 */
object CartridgeTriggers {
    /**
     * How much farther than its radius the place the phone was at still counts, at least: a fix near the edge, a little
     * off each time, would otherwise take the cartridge out and put it in again.
     */
    const val HYSTERESIS_METERS: Double = 100.0

    /** A fix less accurate than this says nothing about places: the phone could be anywhere around. */
    const val MAX_ACCURACY_METERS: Float = 500f

    /** The Earth's mean radius. */
    private const val EARTH_RADIUS_METERS = 6_371_008.8

    /** The cartridge the Wi-Fi [ssid] puts in, the first in the list; null for none, also with no Wi-Fi. */
    fun wifiMatch(
        cartridges: CartridgeSettings,
        ssid: String?,
    ): String? = ssid?.let { name -> cartridges.cartridges.firstOrNull { name in it.wifi }?.id }

    /**
     * The phone is on the Wi-Fi [ssid], or on none (null), as home looks. Unchanged while that is the same cartridge's
     * Wi-Fi as last time ([CartridgeSettings.seenWifi]), so nothing is written then. Leaving it takes out what it put
     * in, and the place the phone is at puts its cartridge back in, while that cartridge still has the place.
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
            still = settings.cartridges.placeHolds,
            stillBy = CartridgeCause.Place,
            now = now,
            zone = zone,
        )
    }

    /** The distance from [a] to [b] in metres, along the Earth's surface. */
    fun distanceMeters(
        a: GeoPoint,
        b: GeoPoint,
    ): Double {
        val north = Math.toRadians(b.latitude - a.latitude)
        val east = Math.toRadians(b.longitude - a.longitude)
        val h =
            sin(north / 2).pow(2) +
                cos(Math.toRadians(a.latitude)) * cos(Math.toRadians(b.latitude)) * sin(east / 2).pow(2)
        return 2 * EARTH_RADIUS_METERS * asin(sqrt(min(1.0, h)))
    }

    /**
     * The cartridge whose place the phone is at by [fix]: the one it was at last time ([CartridgeSettings.seenPlace])
     * while it is still within its radius and [HYSTERESIS_METERS] (or the fix's accuracy, if that is more), else the
     * nearest whose radius it is in; null for none.
     */
    fun placeMatch(
        cartridges: CartridgeSettings,
        fix: PlaceFix,
    ): String? {
        // Each place's cartridge, how far the phone is from it, and its radius.
        val places =
            cartridges.cartridges.mapNotNull { cartridge ->
                // Cleaned as saved: one from a file (#21) may have any radius, and one of 0 m would never match.
                cartridge.place?.clean()?.let {
                    Triple(cartridge.id, distanceMeters(it.point, fix.point), it.radiusMeters)
                }
            }
        val margin = max(HYSTERESIS_METERS, fix.accuracyMeters.toDouble())
        val seen = places.firstOrNull { it.first == cartridges.seenPlace }
        if (seen != null && seen.second <= seen.third + margin) return seen.first
        return places.filter { (_, distance, radius) -> distance <= radius }.minByOrNull { it.second }?.first
    }

    /**
     * The phone is where [fix] says, as home looks; a fix less accurate than [MAX_ACCURACY_METERS] changes nothing.
     * Unchanged while that is the same cartridge's place as last time ([CartridgeSettings.seenPlace]). The Wi-Fi goes
     * first: while the phone is on a cartridge's Wi-Fi ([CartridgeSettings.seenWifi]), arriving puts nothing in, and
     * leaving puts that Wi-Fi's cartridge in once the place's comes out. Only while that cartridge still has a Wi-Fi:
     * one seen before its last Wi-Fi was removed would keep every place out.
     */
    fun onPlace(
        settings: Settings,
        fix: PlaceFix,
        now: Instant,
        zone: ZoneId,
    ): Settings {
        if (fix.accuracyMeters > MAX_ACCURACY_METERS) return settings
        val slot = settings.cartridges
        val seen = slot.seenPlace
        val match = placeMatch(slot, fix)
        if (match == seen) return settings
        val wifi = slot.wifiHolds
        return changed(
            settings.withCartridges { it.copy(seenPlace = match) },
            CartridgeCause.Place,
            seen,
            match.takeIf { wifi == null },
            still = wifi,
            stillBy = CartridgeCause.Wifi,
            now = now,
            zone = zone,
        )
    }

    /**
     * The cartridge whose Wi-Fi the phone was on ([CartridgeSettings.seenWifi]), while it still has a Wi-Fi; null for
     * none. One whose Wi-Fi was removed since, or that an import (#21) brought without it, no longer counts.
     */
    private val CartridgeSettings.wifiHolds: String?
        get() = seenWifi?.takeIf { cartridge(it)?.wifi?.isNotEmpty() == true }

    /** Like [wifiHolds], for the place: the cartridge whose place the phone was at, while it still has the place. */
    private val CartridgeSettings.placeHolds: String?
        get() = seenPlace?.takeIf { cartridge(it)?.place != null }

    /**
     * A trigger of [cause] saw cartridge [match] instead of [before] (null: none). What it put in for [before] comes
     * out, unless something else put another one in meanwhile, then [match] goes in. Taken out with no [match], the
     * cartridge the other trigger still sees ([still]) goes in by it ([stillBy]).
     */
    private fun changed(
        settings: Settings,
        cause: CartridgeCause,
        before: String?,
        match: String?,
        still: String?,
        stillBy: CartridgeCause,
        now: Instant,
        zone: ZoneId,
    ): Settings {
        val slot = settings.cartridges
        val putIn = before != null && slot.loaded == before && slot.cause == cause
        val out = if (putIn) CartridgeSwitch.eject(settings, now, zone) else settings
        return when {
            match != null -> CartridgeSwitch.insert(out, match, now, zone, cause)
            putIn && still != null -> CartridgeSwitch.insert(out, still, now, zone, stillBy)
            else -> out
        }
    }
}
