package io.github.nobuddyorg.pixelbuddy.core.data.cartridges

import android.Manifest
import android.app.Application
import android.location.Location
import android.location.LocationManager
import android.os.Looper
import android.os.SystemClock
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.nobuddyorg.pixelbuddy.core.data.sky.GeoPoint
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import java.util.concurrent.TimeUnit
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Where the phone is, for a cartridge's place (#102): only with precise location and location on, a location Android
 * remembers if it is recent and close enough, else one new fix when asked.
 */
@OptIn(ExperimentalCoroutinesApi::class) // Virtual time (runCurrent) is still experimental.
@RunWith(AndroidJUnit4::class)
class PlaceSourceTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val manager = app.getSystemService(LocationManager::class.java)

    @Before
    fun clock() {
        // Locations from minutes ago need a phone that has been on that long.
        SystemClock.setCurrentTimeMillis(TimeUnit.HOURS.toMillis(10))
    }

    private fun allow(
        precise: Boolean = true,
        locationOn: Boolean = true,
    ) {
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_COARSE_LOCATION)
        if (precise) shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION)
        shadowOf(manager).setLocationEnabled(locationOn)
    }

    /** A location at the office from [provider], [ageMinutes] old and [accuracy] metres off (null: not said). */
    private fun location(
        provider: String = LocationManager.NETWORK_PROVIDER,
        ageMinutes: Long = 1,
        accuracy: Float? = 40f,
    ) = Location(provider).apply {
        latitude = 52.52
        longitude = 13.405
        if (accuracy != null) this.accuracy = accuracy
        time = System.currentTimeMillis()
        elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos() - TimeUnit.MINUTES.toNanos(ageMinutes)
    }

    private val atOffice = PlaceFix(GeoPoint(52.52, 13.405), 40f)

    @Test
    fun `nothing without precise location, or with location off`() =
        runTest {
            shadowOf(manager).simulateLocation(location())
            val source = PlatformPlaceSource(app)

            allow(precise = false)
            assertFalse(source.canRead())
            assertNull(source.remembered())
            assertNull(source.fresh())

            allow(locationOn = false)
            assertFalse(source.canRead())
            assertNull(source.remembered())
            assertNull(source.fresh())

            allow()
            assertTrue(source.canRead())
            assertEquals(atOffice, source.remembered())
        }

    @Test
    fun `a location Android remembers counts only if recent and close enough`() {
        allow()
        val source = PlatformPlaceSource(app)

        shadowOf(manager).simulateLocation(location(ageMinutes = 4))
        assertEquals(atOffice, source.remembered())

        shadowOf(manager).simulateLocation(location(ageMinutes = 6))
        assertNull(source.remembered())

        shadowOf(manager).simulateLocation(location(accuracy = 800f))
        assertNull(source.remembered())

        // Without an accuracy, it could be anywhere around.
        shadowOf(manager).simulateLocation(location(accuracy = null))
        assertNull(source.remembered())

        // The newest of the providers that is good enough.
        shadowOf(manager).simulateLocation(location(LocationManager.GPS_PROVIDER, ageMinutes = 2, accuracy = 8f))
        assertEquals(PlaceFix(GeoPoint(52.52, 13.405), 8f), source.remembered())
    }

    @Test
    fun `a new fix comes from the first provider that is on`() =
        runTest {
            allow()
            shadowOf(manager).setProviderEnabled(LocationManager.FUSED_PROVIDER, false)
            shadowOf(manager).setProviderEnabled(LocationManager.NETWORK_PROVIDER, true)
            val source = PlatformPlaceSource(app)

            val fix = async { source.fresh() }
            runCurrent()
            shadowOf(manager).simulateLocation(location(ageMinutes = 0, accuracy = 25f))
            shadowOf(Looper.getMainLooper()).idle()

            assertEquals(PlaceFix(GeoPoint(52.52, 13.405), 25f), fix.await())
        }

    @Test
    fun `no fix without a provider that is on`() =
        runTest {
            allow()
            listOf(LocationManager.FUSED_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)
                .forEach { shadowOf(manager).setProviderEnabled(it, false) }

            assertNull(PlatformPlaceSource(app).fresh())
        }
}
