package io.github.nobuddyorg.pixelbuddy.feature.home

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlin.math.sqrt

/**
 * Tells a shake of the phone from carrying it about: [JOLTS] jolts of more than [JOLT_G] times gravity within
 * [WINDOW_NANOS], then nothing for [QUIET_NANOS], so one shake counts once. A pure function of the accelerometer's
 * readings, for tests.
 */
internal class ShakeDetector {
    private val jolts = ArrayDeque<Long>()
    private var lastShake = Long.MIN_VALUE / 2

    /** One reading at [nanos] (the sensor's clock) of [x], [y] and [z] in m/s²; true when it completes a shake. */
    fun onReading(
        nanos: Long,
        x: Float,
        y: Float,
        z: Float,
    ): Boolean {
        val g = sqrt(x * x + y * y + z * z) / SensorManager.GRAVITY_EARTH
        if (g < JOLT_G || nanos - lastShake < QUIET_NANOS) return false
        // One jolt is a few readings above the limit; only one of them counts.
        if (jolts.lastOrNull()?.let { nanos - it < JOLT_NANOS } == true) return false
        jolts.addLast(nanos)
        while (jolts.isNotEmpty() && nanos - jolts.first() > WINDOW_NANOS) jolts.removeFirst()
        if (jolts.size < JOLTS) return false
        jolts.clear()
        lastShake = nanos
        return true
    }

    companion object {
        /** A jolt: more than this many times gravity. Walking or putting the phone down stays well below. */
        const val JOLT_G: Float = 2.2f

        const val JOLTS: Int = 3
        const val WINDOW_NANOS: Long = 1_000_000_000

        /** Readings closer than this belong to the same jolt. */
        const val JOLT_NANOS: Long = 100_000_000

        /** After a shake, the next counts only after this. */
        const val QUIET_NANOS: Long = 2_000_000_000
    }
}

/**
 * How often the phone was shaken while [enabled] and home is resumed; the accelerometer is read only then,
 * needs no permission and nothing of it is kept. Starts at 0.
 */
@Composable
internal fun rememberShakes(enabled: Boolean): State<Int> {
    val context = LocalContext.current
    val shakes = remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(context, enabled) {
        val manager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = manager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val listener =
            object : SensorEventListener {
                val detector = ShakeDetector()

                override fun onSensorChanged(event: SensorEvent) {
                    val (x, y, z) = event.values
                    if (detector.onReading(event.timestamp, x, y, z)) shakes.intValue++
                }

                override fun onAccuracyChanged(
                    sensor: Sensor?,
                    accuracy: Int,
                ) = Unit
            }
        if (enabled && sensor != null) manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        onPauseOrDispose { manager?.unregisterListener(listener) }
    }
    return shakes
}
