package io.github.nobuddyorg.pixelbuddy.feature.home

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.SensorBuilder
import org.robolectric.shadows.SensorEventBuilder
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The accelerometer behind the pet's anger: read only while asked for and home is resumed. */
@RunWith(AndroidJUnit4::class)
class ShakesTest {
    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val manager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val sensors = shadowOf(manager)
    private val accelerometer =
        SensorBuilder
            .newBuilder()
            .setType(
                Sensor.TYPE_ACCELEROMETER,
            ).build()
            .also(sensors::addSensor)
    private var enabled by mutableStateOf(true)
    private var count = 0

    private fun show() {
        compose.setContent { count = rememberShakes(enabled).value }
        compose.waitForIdle()
    }

    private fun jolt(atMs: Long) {
        val event =
            SensorEventBuilder
                .newBuilder(accelerometer, floatArrayOf(3 * SensorManager.GRAVITY_EARTH, 0f, 0f))
                .setTimestamp(atMs * 1_000_000)
                .build()
        sensors.sendSensorEventToListeners(event)
    }

    @Test
    fun `three jolts are one shake`() {
        show()
        assertTrue(sensors.listeners.isNotEmpty())

        listOf(0L, 300L, 600L).forEach(::jolt)
        compose.waitForIdle()

        assertEquals(1, count)
    }

    @Test
    fun `turned off, the sensor isn't read`() {
        enabled = false
        show()

        listOf(0L, 300L, 600L).forEach(::jolt)
        compose.waitForIdle()

        assertEquals(0, count)
        assertFalse(sensors.listeners.isNotEmpty())
    }
}
