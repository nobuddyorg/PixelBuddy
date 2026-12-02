package io.github.nobuddyorg.pixelbuddy.core.weather

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.SystemClock
import androidx.core.content.ContextCompat
import io.github.nobuddyorg.pixelbuddy.core.data.location.currentLocation
import io.github.nobuddyorg.pixelbuddy.core.data.location.recentLocation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/** The phone's approximate location, if the user allowed it. */
fun interface LocationSource {
    /**
     * Where the phone is, roughly. Only with [mayAskForFix] may it ask Android for a new fix when it knows of no
     * recent one (#165): a report that is still fresh needs no new fix.
     */
    suspend fun approximate(mayAskForFix: Boolean): Coordinates?
}

/**
 * [LocationSource] on the platform [LocationManager] with the coarse location permission only: a recent last
 * known location, or else one fresh fix, at most one in 10 minutes (#165), like the cartridges' places. No Google
 * Play services, no updates in the background. The last known location is read off the main thread.
 */
class PlatformLocationSource(
    private val context: Context,
    /** The clock the throttle counts on; [SystemClock.elapsedRealtime] counts on in deep sleep too. */
    private val elapsedRealtime: () -> Long = SystemClock::elapsedRealtime,
) : LocationSource {
    private val manager = context.getSystemService(LocationManager::class.java)

    /** When the last new fix was asked for, on [elapsedRealtime]; null for none yet. */
    @Volatile
    private var lastFixAt: Long? = null

    override suspend fun approximate(mayAskForFix: Boolean): Coordinates? {
        if (manager == null || !hasPermission()) return null
        val location =
            withContext(Dispatchers.IO) { manager.recentLocation(providers(), MAX_AGE_NANOS) }
                ?: newFix(mayAskForFix)
                ?: return null
        return Coordinates(location.latitude, location.longitude).rounded()
    }

    private suspend fun newFix(mayAskForFix: Boolean): Location? {
        val now = elapsedRealtime()
        if (!mayAskForFix || lastFixAt?.let { now - it < FIX_INTERVAL_MILLIS } == true) return null
        lastFixAt = now
        return manager?.currentLocation(context, providers(), FIX_TIMEOUT_MILLIS)
    }

    private fun hasPermission() =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    private fun providers(): List<String> =
        buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) add(LocationManager.FUSED_PROVIDER)
            add(LocationManager.NETWORK_PROVIDER)
            add(LocationManager.PASSIVE_PROVIDER)
        }

    private companion object {
        val MAX_AGE_NANOS = TimeUnit.HOURS.toNanos(1)
        const val FIX_TIMEOUT_MILLIS = 10_000L
        val FIX_INTERVAL_MILLIS = TimeUnit.MINUTES.toMillis(10)
    }
}
