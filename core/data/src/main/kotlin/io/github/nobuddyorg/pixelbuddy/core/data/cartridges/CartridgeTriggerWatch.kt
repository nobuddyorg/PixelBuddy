package io.github.nobuddyorg.pixelbuddy.core.data.cartridges

import android.os.SystemClock
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeSettings
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Follows what puts a cartridge in by itself (#102), only while [watch] runs: home runs it while it is on screen, so
 * nothing runs in the background. The Wi-Fi is followed only while a cartridge has one, and where the phone is is
 * looked at only while a cartridge has a place; otherwise nothing is registered or read at all. Each Wi-Fi it sees
 * goes to [onWifi] (null: none), each place fix to [onPlace]; both act only on a change.
 */
class CartridgeTriggerWatch(
    private val cartridges: Flow<CartridgeSettings>,
    /** The Wi-Fi the phone is on; null: no cartridge goes in by its Wi-Fi. */
    private val wifi: WifiSource?,
    /** Where the phone is; null: no cartridge goes in by its place. */
    private val places: PlaceSource? = null,
    private val onPlace: suspend (PlaceFix) -> Unit = {},
    /**
     * A time in nanoseconds that only goes forward, also while the phone sleeps, to space new fixes; for tests. Not
     * [System.nanoTime]: on Android it stops in deep sleep, so half an hour in a pocket would count as a few minutes.
     */
    private val nanoTime: () -> Long = SystemClock::elapsedRealtimeNanos,
    private val onWifi: suspend (ssid: String?) -> Unit,
) {
    /** When a new fix was last asked for in this process, by [nanoTime], and not cut short; null for never. */
    private var lastFix: Long? = null

    /**
     * Until cancelled. The first Wi-Fi counts at once, as home comes on screen; a change while it stays there counts
     * once it has held for [STEADY], so a Wi-Fi that drops for a moment changes nothing. Where the phone is is looked
     * at once, as home comes on screen, after the first Wi-Fi: the Wi-Fi goes first ([CartridgeTriggers.onPlace]).
     */
    suspend fun watch() {
        cartridges
            .map { (it.watchesWifi && wifi != null) to (it.watchesPlace && places != null) }
            .distinctUntilChanged()
            .collectLatest { (byWifi, byPlace) ->
                coroutineScope {
                    var look = byPlace
                    // Where the phone is, once the Wi-Fi has said what it says, or has said nothing in time.
                    val wifiSaid: () -> Unit = {
                        if (look) {
                            look = false
                            launch { lookWhere() }
                        }
                    }
                    if (byWifi) {
                        launch {
                            delay(WIFI_FIRST)
                            wifiSaid()
                        }
                        followWifi(wifiSaid)
                    } else {
                        wifiSaid()
                    }
                }
            }
    }

    /** Follows the Wi-Fi; [said] once the first reading has been handled, or says nothing. */
    private suspend fun followWifi(said: () -> Unit) {
        var last: WifiReading? = null
        (wifi ?: return)
            .readings()
            .onEach { if (it == WifiReading.Unknown) said() }
            // Says nothing, so it neither changes anything nor cuts a change short.
            .filter { it != WifiReading.Unknown }
            .collectLatest { reading ->
                if (reading != last) {
                    if (last != null) delay(STEADY)
                    last = reading
                    onWifi((reading as? WifiReading.Connected)?.ssid)
                }
                said()
            }
    }

    /**
     * Where the phone is, once: a location Android remembers, else a new fix, at most one in 10 minutes
     * ([FIX_INTERVAL_NANOS]), so looking at home often doesn't keep the location on.
     */
    private suspend fun lookWhere() {
        val places = places?.takeIf { it.canRead() } ?: return
        val fix = places.remembered() ?: freshFix(places)
        if (fix != null) onPlace(fix)
    }

    /**
     * A new fix from [places], unless one was asked for less than [FIX_INTERVAL_NANOS] ago. One that came to nothing
     * counts; one cut short because home went first doesn't, so home asks again the next time it shows.
     */
    private suspend fun freshFix(places: PlaceSource): PlaceFix? {
        val now = nanoTime()
        if (lastFix.let { it != null && now - it < FIX_INTERVAL_NANOS }) return null
        // Cut short, fresh() throws, and this isn't counted.
        return places.fresh().also { lastFix = now }
    }

    companion object {
        /** Long enough for a Wi-Fi that drops and comes back, short enough to feel like arriving. */
        val STEADY: Duration = 5.seconds

        /** How long the place waits for the first Wi-Fi: Android says within a second. */
        val WIFI_FIRST: Duration = 2.seconds

        /** At most one new fix in this time, 10 minutes; Android's remembered locations are used in between. */
        const val FIX_INTERVAL_NANOS: Long = 600_000_000_000L
    }
}
