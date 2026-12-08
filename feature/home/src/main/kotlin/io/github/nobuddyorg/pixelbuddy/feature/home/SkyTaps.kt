package io.github.nobuddyorg.pixelbuddy.feature.home

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerInputScope

/**
 * Taps on empty space while a triple tap does something: like `detectTapGestures`, but up to three taps count, each
 * within the double-tap timeout of the one before, and once no further tap comes the count says what it was. So a
 * single tap waits as long as with a double tap, and a double tap as long again. Without [onDoubleTap], two taps are
 * one. A press held for the long-press timeout is a long press, also as the second or third.
 */
internal suspend fun PointerInputScope.detectTaps(
    onTap: (Offset) -> Unit,
    onDoubleTap: (() -> Unit)?,
    onTripleTap: () -> Unit,
    onLongPress: () -> Unit,
) = awaitEachGesture {
    val first = awaitFirstDown()
    first.consume()
    var count = 0
    while (true) {
        when (awaitRelease()) {
            Release.Up -> {
                count++
            }

            Release.LongPress -> {
                onLongPress()
                consumeUntilUp()
                return@awaitEachGesture
            }

            Release.Cancelled -> {
                return@awaitEachGesture
            }
        }
        if (count == TAPS) break
        val next = withTimeoutOrNull(viewConfiguration.doubleTapTimeoutMillis) { awaitFirstDown() } ?: break
        next.consume()
    }
    when {
        count == TAPS -> onTripleTap()
        count == 2 && onDoubleTap != null -> onDoubleTap()
        else -> onTap(first.position)
    }
}

private const val TAPS = 3

private enum class Release { Up, LongPress, Cancelled }

/** How the press that is down ends: let go, held long enough for a long press, or taken by another gesture. */
private suspend fun AwaitPointerEventScope.awaitRelease(): Release {
    var cancelled = false
    val up =
        withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
            waitForUpOrCancellation().also { if (it == null) cancelled = true }
        }
    up?.consume()
    return when {
        up != null -> Release.Up
        cancelled -> Release.Cancelled
        else -> Release.LongPress
    }
}

/** After a long press, nothing else gets the rest of it. */
private suspend fun AwaitPointerEventScope.consumeUntilUp() {
    do {
        val event = awaitPointerEvent()
        event.changes.forEach { it.consume() }
    } while (event.changes.any { it.pressed })
}
