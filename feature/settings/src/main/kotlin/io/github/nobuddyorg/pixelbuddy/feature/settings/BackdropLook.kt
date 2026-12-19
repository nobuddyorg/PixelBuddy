package io.github.nobuddyorg.pixelbuddy.feature.settings

import io.github.nobuddyorg.pixelbuddy.core.data.settings.Appearance
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Backdrop
import io.github.nobuddyorg.pixelbuddy.core.data.settings.MovingSkyMode
import io.github.nobuddyorg.pixelbuddy.core.data.settings.MovingSkySpeed
import io.github.nobuddyorg.pixelbuddy.core.designsystem.BackdropMotion
import io.github.nobuddyorg.pixelbuddy.core.designsystem.BackdropScene
import io.github.nobuddyorg.pixelbuddy.core.designsystem.BackdropWorld
import java.time.LocalDate

/** The world [Backdrop] draws in the design system (#303); null for none. */
val Backdrop.world: BackdropWorld?
    get() =
        when (this) {
            Backdrop.None -> null
            Backdrop.PirateIsland -> BackdropWorld.PirateIsland
            Backdrop.TentacleCartoon -> BackdropWorld.TentacleCartoon
            Backdrop.NoirCity -> BackdropWorld.NoirCity
            Backdrop.HauntedMansion -> BackdropWorld.HauntedMansion
            Backdrop.Forest -> BackdropWorld.Forest
            Backdrop.Mine -> BackdropWorld.Mine
            Backdrop.LavaCastle -> BackdropWorld.LavaCastle
            Backdrop.SunkenCity -> BackdropWorld.SunkenCity
            Backdrop.Desert -> BackdropWorld.Desert
            Backdrop.SynthwaveHighway -> BackdropWorld.SynthwaveHighway
            Backdrop.Space -> BackdropWorld.Space
            Backdrop.ArabianNights -> BackdropWorld.ArabianNights
            Backdrop.MushroomLand -> BackdropWorld.MushroomLand
        }

/**
 * The world over the sky as home draws it (#303), or null without one: with the world of the day (#329) [today]'s,
 * the phone's date without one. It moves as the moving sky does (#81): still while that is off or the pixel world
 * ([worldOn], #101) that holds it is, else calm or lively at its speed.
 */
fun Appearance.backdropScene(
    worldOn: Boolean,
    today: LocalDate? = null,
): BackdropScene? = backdropOn(today ?: LocalDate.now()).world?.let { world -> sceneOf(world, worldOn) }

/** [world] as home would draw it with these settings (#337): moving as the moving sky does, as [backdropScene] has it. */
internal fun Appearance.sceneOf(
    world: BackdropWorld,
    worldOn: Boolean,
): BackdropScene =
    BackdropScene(
        world = world,
        motion =
            when {
                !worldOn -> BackdropMotion.Still
                movingSky.mode == MovingSkyMode.Off -> BackdropMotion.Still
                movingSky.mode == MovingSkyMode.Calm -> BackdropMotion.Calm
                else -> BackdropMotion.Lively
            },
        slow = movingSky.speed == MovingSkySpeed.Slow,
    )
