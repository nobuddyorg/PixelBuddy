package io.github.nobuddyorg.pixelbuddy.core.designsystem

/** Placeholder: the art comes in its own pass. */
internal class SynthwaveHighway(
    area: BackdropArea,
    @Suppress("unused") private val tones: BackdropTones,
) : WorldArt(area) {
    override val layers: List<BackdropLayer> = emptyList()

    override fun moving(
        step: Long,
        motion: BackdropMotion,
    ): List<PlacedPicture> = emptyList()
}
