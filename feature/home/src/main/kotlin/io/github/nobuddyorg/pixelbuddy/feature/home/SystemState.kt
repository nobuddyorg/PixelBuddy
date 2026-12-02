package io.github.nobuddyorg.pixelbuddy.feature.home

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleStartEffect
import io.github.nobuddyorg.pixelbuddy.core.designsystem.BatteryState
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import java.time.Clock
import java.time.ZonedDateTime

/**
 * The current minute, updated by `ACTION_TIME_TICK` only while home is visible (started); no background work.
 * Time, time-zone and 12/24 h changes also refresh it. Without a [clock], the phone's, in the time zone it has at
 * that moment. With its offset, so it is the real instant also in the hour the clocks go back (#151): a local time
 * alone would be the earlier of the two.
 */
@Composable
fun rememberCurrentTime(clock: Clock? = null): State<ZonedDateTime> {
    val context = LocalContext.current
    val now = { if (clock == null) ZonedDateTime.now() else ZonedDateTime.now(clock) }
    val state = remember { mutableStateOf(now()) }
    LifecycleStartEffect(clock) {
        state.value = now()
        val receiver = register(context, TIME_EVENTS) { state.value = now() }
        onStopOrDispose { context.unregisterReceiver(receiver) }
    }
    return state
}

/** Whether the user chose the 24-hour clock; re-read whenever home becomes visible. */
@Composable
fun rememberIs24Hour(): State<Boolean> {
    val context = LocalContext.current
    val state = remember { mutableStateOf(DateFormat.is24HourFormat(context)) }
    LifecycleStartEffect(Unit) {
        state.value = DateFormat.is24HourFormat(context)
        val receiver = register(context, TIME_EVENTS) { state.value = DateFormat.is24HourFormat(context) }
        onStopOrDispose { context.unregisterReceiver(receiver) }
    }
    return state
}

/** Battery from the sticky `ACTION_BATTERY_CHANGED` broadcast (no permission), only while home is visible. */
@Composable
fun rememberBatteryState(): State<BatteryState?> {
    val context = LocalContext.current
    val state = remember { mutableStateOf<BatteryState?>(null) }
    LifecycleStartEffect(Unit) {
        val receiver =
            object : BroadcastReceiver() {
                override fun onReceive(
                    context: Context,
                    intent: Intent,
                ) {
                    state.value = HeaderFormat.battery(intent)
                }
            }
        val sticky =
            ContextCompat.registerReceiver(
                context,
                receiver,
                IntentFilter(Intent.ACTION_BATTERY_CHANGED),
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
        HeaderFormat.battery(sticky)?.let { state.value = it }
        onStopOrDispose { context.unregisterReceiver(receiver) }
    }
    return state
}

/**
 * Emits when the time or the time zone is set, e.g. on a flight, so the day of the time limits (#97) follows; listens
 * only while collected, while home is visible. Not every minute: the limits don't need that.
 */
internal fun timeChanges(context: Context): Flow<Unit> =
    callbackFlow {
        val receiver = register(context, TIME_SET) { trySend(Unit) }
        awaitClose { context.unregisterReceiver(receiver) }
    }.conflate()

private val TIME_SET =
    IntentFilter().apply {
        addAction(Intent.ACTION_TIME_CHANGED)
        addAction(Intent.ACTION_TIMEZONE_CHANGED)
    }

private val TIME_EVENTS =
    IntentFilter().apply {
        addAction(Intent.ACTION_TIME_TICK)
        addAction(Intent.ACTION_TIME_CHANGED)
        addAction(Intent.ACTION_TIMEZONE_CHANGED)
    }

private fun register(
    context: Context,
    filter: IntentFilter,
    onEvent: () -> Unit,
): BroadcastReceiver {
    val receiver =
        object : BroadcastReceiver() {
            override fun onReceive(
                context: Context,
                intent: Intent,
            ) = onEvent()
        }
    ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
    return receiver
}
