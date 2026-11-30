package io.github.nobuddyorg.pixelbuddy.core.data.cartridges

import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeSettings
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Follows what puts a cartridge in by itself (#102), only while [watch] runs: home runs it while it is on screen, so
 * nothing runs in the background. The Wi-Fi is followed only while a cartridge has one; otherwise nothing is
 * registered at all. Each Wi-Fi it sees goes to [onWifi] (null: none), which acts only on a change.
 */
class CartridgeTriggerWatch(
    private val cartridges: Flow<CartridgeSettings>,
    private val wifi: WifiSource,
    private val onWifi: suspend (ssid: String?) -> Unit,
) {
    /**
     * Until cancelled. The first Wi-Fi counts at once, as home comes on screen; a change while it stays there counts
     * once it has held for [STEADY], so a Wi-Fi that drops for a moment changes nothing.
     */
    suspend fun watch() {
        cartridges.map { it.watchesWifi }.distinctUntilChanged().collectLatest { byWifi -> if (byWifi) followWifi() }
    }

    private suspend fun followWifi() {
        var last: WifiReading? = null
        wifi
            .readings()
            // Says nothing, so it neither changes anything nor cuts a change short.
            .filter { it != WifiReading.Unknown }
            .collectLatest { reading ->
                if (reading == last) return@collectLatest
                if (last != null) delay(STEADY)
                last = reading
                onWifi((reading as? WifiReading.Connected)?.ssid)
            }
    }

    companion object {
        /** Long enough for a Wi-Fi that drops and comes back, short enough to feel like arriving. */
        val STEADY: Duration = 5.seconds
    }
}
