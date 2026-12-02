package io.github.nobuddyorg.pixelbuddy.feature.home

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Where on home's bottom row the pixel pet may walk (#94): its lane, from its usual spot at the side margin towards
 * the other side. With "▲ Search" it walks in the free stretch before the label, which stays centred in the row, and
 * keeps [GAP] from it; without the button the row is free up to the other side margin, which keeps it off the
 * alphabet rail's touch area, as the row already ends at the letters. All in pixels, from the row's start: right to
 * left the lane is mirrored with the row.
 */
internal object PetLane {
    /** The pet keeps this far from the label. */
    val GAP: Dp = 8.dp

    /**
     * How wide the lane is: from the side [margin] to [GAP] ([gap] in pixels) before the [label] centred in a [row]
     * that wide, or to the other side margin without a label. Never less than nothing.
     */
    fun width(
        row: Int,
        margin: Int,
        label: Int?,
        gap: Int,
    ): Int {
        val end = if (label == null) row - margin else (row - label) / 2 - gap
        return (end - margin).coerceAtLeast(0)
    }

    /**
     * How far the pet, [pet] pixels wide, may stand from the lane's start, in its own pixels of [pixel] screen
     * pixels: so all of it stays in a [lane] that wide. Where it may stand, and walk only if [walks].
     */
    fun room(
        lane: Int,
        pet: Int,
        pixel: Int,
    ): Int = ((lane - pet) / pixel.coerceAtLeast(1)).coerceAtLeast(0)

    /** A lane narrower than about two pets (small screens, large fonts) is no room for a walk: it stays put. */
    fun walks(
        lane: Int,
        pet: Int,
    ): Boolean = pet > 0 && lane >= 2 * pet
}
