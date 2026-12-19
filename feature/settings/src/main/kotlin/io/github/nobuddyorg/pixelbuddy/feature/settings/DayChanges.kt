package io.github.nobuddyorg.pixelbuddy.feature.settings

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Clock
import java.time.Duration
import java.time.LocalDate
import java.time.ZonedDateTime

// The local date for the world of the day (#329): only the phone's date and time zone, nothing read or sent.

/**
 * Today's local date, for the world of the day (#329): the next one from local midnight, also while the screen stays
 * on across it, and at once when the date, the time or the time zone is set. Listens only while the screen is
 * visible (started), and only where it is called: no background work. Without a [clock], the phone's, in the time
 * zone it has at that moment.
 */
@Composable
fun rememberToday(clock: Clock? = null): LocalDate {
    val context = LocalContext.current
    val now = remember(clock) { { if (clock == null) ZonedDateTime.now() else ZonedDateTime.now(clock) } }
    val days = remember(context, now) { localDays(dateChanges(context), now) }
    val today by days.collectAsStateWithLifecycle(initialValue = now().toLocalDate())
    return today
}

/**
 * The date of [now], at once and then each time it changes: at the next local midnight, and whenever [changes] says
 * the date, the time or the time zone was set. The wait is at most an hour, so a clock that moved without a word (or
 * a wait that slept with the phone) is caught up too; a date that stays the same isn't emitted again.
 */
internal fun localDays(
    changes: Flow<Unit>,
    now: () -> ZonedDateTime,
): Flow<LocalDate> =
    channelFlow {
        val set = Channel<Unit>(Channel.CONFLATED)
        launch { changes.collect { set.trySend(Unit) } }
        while (true) {
            val time = now()
            send(time.toLocalDate())
            val wait = Duration.between(time, nextMidnight(time)).coerceIn(MIN_WAIT, MAX_WAIT)
            withTimeoutOrNull(wait.toMillis()) { set.receive() }
        }
    }.distinctUntilChanged()

/**
 * When the day after [time] starts where it is: local midnight, or the first moment of that day where a change of
 * the clocks skips midnight. Also when the wallpaper kept in sync takes the next world while home is out of sight.
 */
fun nextMidnight(time: ZonedDateTime): ZonedDateTime = time.toLocalDate().plusDays(1).atStartOfDay(time.zone)

/** Emits when the date, the time or the time zone is set (e.g. on a flight); listens only while collected. */
internal fun dateChanges(context: Context): Flow<Unit> =
    callbackFlow {
        val receiver =
            object : BroadcastReceiver() {
                override fun onReceive(
                    context: Context,
                    intent: Intent,
                ) {
                    trySend(Unit)
                }
            }
        ContextCompat.registerReceiver(context, receiver, DATE_SET, ContextCompat.RECEIVER_NOT_EXPORTED)
        awaitClose { context.unregisterReceiver(receiver) }
    }

private val DATE_SET =
    IntentFilter().apply {
        addAction(Intent.ACTION_DATE_CHANGED)
        addAction(Intent.ACTION_TIME_CHANGED)
        addAction(Intent.ACTION_TIMEZONE_CHANGED)
    }

/** Never sooner than this after a wake: a wait that ends a moment before midnight looks again just after it. */
private val MIN_WAIT = Duration.ofSeconds(1)
private val MAX_WAIT = Duration.ofHours(1)
