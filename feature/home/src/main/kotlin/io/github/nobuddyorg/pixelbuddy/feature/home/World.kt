package io.github.nobuddyorg.pixelbuddy.feature.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import io.github.nobuddyorg.pixelbuddy.core.data.settings.WorldSettings
import io.github.nobuddyorg.pixelbuddy.core.data.usage.AppUsage
import io.github.nobuddyorg.pixelbuddy.core.data.usage.PhoneUse
import io.github.nobuddyorg.pixelbuddy.core.data.world.CalmWorld
import io.github.nobuddyorg.pixelbuddy.core.data.world.WorldSignals
import io.github.nobuddyorg.pixelbuddy.core.data.world.WorldState
import io.github.nobuddyorg.pixelbuddy.core.designsystem.SkyHabit
import kotlinx.coroutines.delay
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

/**
 * Recent use of the phone for the calm world (#101), through [source]: read when home becomes visible and again every
 * [CalmWorld.REFRESH] while it stays visible, never while it is hidden; nothing at all unless the sky [reacts] to the
 * day. Null without the access or before the first read. Kept in memory only, until the next read.
 */
@Composable
internal fun rememberPhoneUse(
    source: AppUsage?,
    reacts: Boolean,
    clock: Clock?,
): State<PhoneUse?> {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    return produceState<PhoneUse?>(null, source, reacts, clock, lifecycle) {
        if (source == null || !reacts) {
            value = null
            return@produceState
        }
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val now = clock?.instant() ?: Instant.now()
                value = source.phoneUse(CalmWorld.queryFrom(now, clock?.zone ?: ZoneId.systemDefault()), now)
                delay(CalmWorld.REFRESH.toMillis())
            }
        }
    }
}

/**
 * The calm world on home (#101), the one state the sky and the pet (#94) read; null while it doesn't react to
 * the day. It is judged at the last minute [tick], but not before the read of the [use], which would then lie ahead,
 * and not more than [CalmWorld.REFRESH] after it, when the next read is due: a read from before home was hidden lacks
 * the time in apps since, and judged later its half hour would look calm until the fresh read is there. An app let go
 * at the pause ([mindfulAt]) after that time counts as let go at it, so it clears the sky at once. [dots] are the
 * notifications with a dot, counted only if the world counts them and the dots are on. The pet starts to get dizzy
 * from [dizzyAfter] in apps in the half hour, as chosen for it.
 */
internal fun homeWorld(
    world: WorldSettings?,
    use: PhoneUse?,
    tick: Instant,
    focus: Boolean,
    limitNear: Boolean,
    mindfulAt: Instant?,
    dots: Int?,
    zone: ZoneId,
    dizzyAfter: Duration = CalmWorld.DIZZY_AFTER,
): WorldState? {
    if (world == null || !world.reacts) return null
    val now = use?.let { tick.coerceIn(it.to, it.to.plus(CalmWorld.REFRESH)) } ?: tick
    val mindful = mindfulAt?.coerceAtMost(now)
    val counted = dots?.takeIf { world.notifications }
    return CalmWorld.state(WorldSignals(use, focus, limitNear, mindful, counted), world.goal, now, zone, dizzyAfter)
}

/** The day as the sky draws it (#101); null without the usage, so the sky stays as the moving sky draws it. */
internal fun WorldState.skyHabit(use: PhoneUse?): SkyHabit? = use?.let { SkyHabit(clouds, storm, starry) }
