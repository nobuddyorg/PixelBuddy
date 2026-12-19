package io.github.nobuddyorg.pixelbuddy.feature.home

import io.github.nobuddyorg.pixelbuddy.core.data.world.WorldMood
import io.github.nobuddyorg.pixelbuddy.core.designsystem.BatteryState
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PetMood
import java.time.LocalTime

/**
 * The pixel pet's mood (#94), from what home knows anyway; the one place it is decided, so the pet and the sky never
 * disagree about your day (#101). In this order: asleep from [BEDTIME] to [WAKE_UP] by the clock, also under a moving
 * sky. The sky's night comes from the sun: in a Berlin winter it would put the pet to bed soon after five, and the
 * world's mood would never show in the evening; in a northern summer it would never sleep. Then tired on a low battery,
 * the same rule that turns the HP bar red, and snacking while charging. Then, while the pixel world reacts to the day,
 * its [world] mood: asleep after a calm half hour, resting under a few clouds, lively when the phone was busy. Else
 * awake, also without a battery reading. Never sad.
 *
 * Where it may be dizzy (opt-in, [dizzy] under the overcast sky of a busy half hour), it is, right after the night,
 * which still wins, and before the battery: a picture of your day, never ill, and better by itself as the sky clears.
 */
internal object PetMoods {
    val BEDTIME: LocalTime = LocalTime.of(22, 0)
    val WAKE_UP: LocalTime = LocalTime.of(7, 0)

    /** From this time of the evening on it is dark enough for the moonstone to glow brighter in a play (#200). */
    val DUSK: LocalTime = LocalTime.of(18, 0)

    /** Whether it is dark by the clock at [time]: in the evening from [DUSK] and through the night until [WAKE_UP]. */
    fun dark(time: LocalTime): Boolean = time >= DUSK || time < WAKE_UP

    fun of(
        time: LocalTime,
        battery: BatteryState?,
        world: WorldMood? = null,
        dizzy: Boolean = false,
    ): PetMood =
        when {
            time >= BEDTIME || time < WAKE_UP -> PetMood.Sleepy
            dizzy -> PetMood.Dizzy
            battery?.isLow == true -> PetMood.Tired
            battery?.charging == true -> PetMood.Charging
            world == WorldMood.Sleeping -> PetMood.Sleepy
            world == WorldMood.Resting -> PetMood.Resting
            else -> PetMood.Happy
        }
}
