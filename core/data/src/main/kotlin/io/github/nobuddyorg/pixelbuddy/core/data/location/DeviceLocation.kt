package io.github.nobuddyorg.pixelbuddy.core.data.location

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.CancellationSignal
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/*
 * The phone's location on the platform LocationManager, shared by the weather (#11) and cartridge places (#102): no
 * Google Play services, nothing in the background. Both ask for one location when they need one, never for updates.
 */

/**
 * The newest location Android remembers from [providers], younger than [maxAgeNanos] and at most [maxAccuracyMeters]
 * off; null for none. It asks for no fix, so it costs nothing.
 */
@Suppress("MissingPermission") // The callers check the location permission first.
fun LocationManager.recentLocation(
    providers: List<String>,
    maxAgeNanos: Long,
    maxAccuracyMeters: Float = Float.POSITIVE_INFINITY,
): Location? {
    val now = SystemClock.elapsedRealtimeNanos()
    return providers
        .mapNotNull { provider -> runCatching { getLastKnownLocation(provider) }.getOrNull() }
        .filter { now - it.elapsedRealtimeNanos < maxAgeNanos && it.accuracyMeters <= maxAccuracyMeters }
        .maxByOrNull { it.elapsedRealtimeNanos }
}

/** How far off this location may be; one without an accuracy could be anywhere around. */
val Location.accuracyMeters: Float get() = if (hasAccuracy()) accuracy else Float.POSITIVE_INFINITY

/**
 * One new location from the first of [providers] that is on, within [timeoutMillis]; null if none came. The passive
 * provider is skipped: it only hears what other apps ask for.
 */
@Suppress("MissingPermission") // The callers check the location permission first.
suspend fun LocationManager.currentLocation(
    context: Context,
    providers: List<String>,
    timeoutMillis: Long,
): Location? {
    val provider =
        providers.firstOrNull {
            it != LocationManager.PASSIVE_PROVIDER && runCatching { isProviderEnabled(it) }.getOrDefault(false)
        }
            ?: return null
    return withTimeoutOrNull(timeoutMillis) {
        suspendCancellableCoroutine { continuation ->
            val cancel = CancellationSignal()
            continuation.invokeOnCancellation { cancel.cancel() }
            LocationManagerCompat.getCurrentLocation(
                this@currentLocation,
                provider,
                cancel,
                ContextCompat.getMainExecutor(context),
            ) {
                if (continuation.isActive) continuation.resume(it)
            }
        }
    }
}

/**
 * Android tells PixelBuddy where the phone is, and the Wi-Fi's name (#102): precise location is allowed and location
 * is on ([manager]).
 */
internal fun Context.preciseLocationOn(manager: LocationManager?): Boolean =
    ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED &&
        manager != null &&
        LocationManagerCompat.isLocationEnabled(manager)
