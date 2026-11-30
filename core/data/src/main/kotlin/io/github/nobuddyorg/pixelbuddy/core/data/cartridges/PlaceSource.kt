package io.github.nobuddyorg.pixelbuddy.core.data.cartridges

import android.content.Context
import android.location.Location
import android.location.LocationManager
import android.os.Build
import io.github.nobuddyorg.pixelbuddy.core.data.location.accuracyMeters
import io.github.nobuddyorg.pixelbuddy.core.data.location.currentLocation
import io.github.nobuddyorg.pixelbuddy.core.data.location.preciseLocationOn
import io.github.nobuddyorg.pixelbuddy.core.data.location.recentLocation
import io.github.nobuddyorg.pixelbuddy.core.data.sky.GeoPoint
import java.util.concurrent.TimeUnit

/** Where the phone is, for a cartridge's place (#102): [point], about [accuracyMeters] off. */
data class PlaceFix(
    val point: GeoPoint,
    val accuracyMeters: Float,
)

/**
 * Where the phone is (#102), read only when asked: by home as it comes on screen, and when a place is saved. Nothing
 * follows it, and nothing reads it in the background.
 */
interface PlaceSource {
    /** Android tells where the phone is: precise location is allowed and location is on. */
    fun canRead(): Boolean

    /**
     * Where Android last saw the phone, at most 5 minutes ago and at most [CartridgeTriggers.MAX_ACCURACY_METERS] off;
     * null for none. It asks for no fix, so it costs nothing.
     */
    fun remembered(): PlaceFix?

    /** One new fix, within 10 s; null if none came. Android may show its location indicator meanwhile. */
    suspend fun fresh(): PlaceFix?
}

/**
 * [PlaceSource] on the platform [LocationManager], like the weather's location (no Google Play services): a location
 * Android remembers, or one new fix. Precise location only: the approximate one can be kilometres off, too far to tell
 * home from work.
 */
class PlatformPlaceSource(
    private val context: Context,
) : PlaceSource {
    private val manager = context.getSystemService(LocationManager::class.java)

    override fun canRead(): Boolean = context.preciseLocationOn(manager)

    override fun remembered(): PlaceFix? {
        if (manager == null || !canRead()) return null
        val providers =
            buildList {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) add(LocationManager.FUSED_PROVIDER)
                add(LocationManager.GPS_PROVIDER)
                add(LocationManager.NETWORK_PROVIDER)
                add(LocationManager.PASSIVE_PROVIDER)
            }
        return manager.recentLocation(providers, MAX_AGE_NANOS, CartridgeTriggers.MAX_ACCURACY_METERS)?.fix()
    }

    override suspend fun fresh(): PlaceFix? {
        if (manager == null || !canRead()) return null
        // Wi-Fi and cell towers answer in a moment, also indoors; the satellites only where there are no others.
        val providers =
            buildList {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) add(LocationManager.FUSED_PROVIDER)
                add(LocationManager.NETWORK_PROVIDER)
                add(LocationManager.GPS_PROVIDER)
            }
        return manager.currentLocation(context, providers, FIX_TIMEOUT_MILLIS)?.fix()
    }

    private companion object {
        val MAX_AGE_NANOS = TimeUnit.MINUTES.toNanos(5)
        const val FIX_TIMEOUT_MILLIS = 10_000L
    }
}

/** This location as a fix. */
private fun Location.fix(): PlaceFix = PlaceFix(GeoPoint(latitude, longitude), accuracyMeters)
