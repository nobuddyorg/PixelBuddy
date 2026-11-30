package io.github.nobuddyorg.pixelbuddy.core.weather

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Build
import androidx.core.content.ContextCompat
import io.github.nobuddyorg.pixelbuddy.core.data.location.currentLocation
import io.github.nobuddyorg.pixelbuddy.core.data.location.recentLocation
import java.util.concurrent.TimeUnit

/** The phone's approximate location, if the user allowed it. */
fun interface LocationSource {
    suspend fun approximate(): Coordinates?
}

/**
 * [LocationSource] on the platform [LocationManager] with the coarse location permission only: a recent last
 * known location, or else one fresh fix. No Google Play services, no updates in the background.
 */
class PlatformLocationSource(
    private val context: Context,
) : LocationSource {
    private val manager = context.getSystemService(LocationManager::class.java)

    override suspend fun approximate(): Coordinates? {
        if (manager == null || !hasPermission()) return null
        val location =
            manager.recentLocation(providers(), MAX_AGE_NANOS)
                ?: manager.currentLocation(context, providers(), FIX_TIMEOUT_MILLIS)
                ?: return null
        return Coordinates(location.latitude, location.longitude).rounded()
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
    }
}
