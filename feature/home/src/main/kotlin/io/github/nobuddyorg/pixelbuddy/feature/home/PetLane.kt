package io.github.nobuddyorg.pixelbuddy.feature.home

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.nobuddyorg.pixelbuddy.core.data.settings.PetSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.PetSide

/**
 * Where on home's bottom row the pixel pet may walk (#94): its lane, from its usual spot at the side margin towards
 * the other side. With "▲ Search" it walks in the free stretch before the label, which stays centred in the row, and
 * keeps [GAP] from it; without the button the row is free up to the other side margin, which keeps it off the
 * alphabet rail's touch area, as the row already ends at the letters. All in pixels, from the row's start: right to
 * left the lane is mirrored with the row.
 */
object PetLane {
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

    /** A lane: [start] pixels from the row's start, [width] pixels wide. */
    data class Span(
        val start: Int,
        val width: Int,
    ) {
        val end: Int get() = start + width
    }

    /**
     * The lane in a [row] that wide with the pet at its [fromEnd] side or the start: from its side [margin] towards
     * the other side, up to [gap] before the [label] centred in the row, or to the other side margin without one (see
     * [width]). Where it should start and end instead, in pixels from the row's start ([startEdge]) and its end
     * ([endEdge]), replace that; null for the usual. Never less than nothing wide.
     */
    fun span(
        row: Int,
        margin: Int,
        label: Int?,
        gap: Int,
        fromEnd: Boolean = false,
        startEdge: Int? = null,
        endEdge: Int? = null,
    ): Span {
        // How far the usual lane's other end is from the row's edge: the same from either side, the label centred.
        val beyondLabel = row - margin - width(row, margin, label, gap)
        val start = startEdge ?: if (fromEnd) beyondLabel else margin
        val end = row - (endEdge ?: if (fromEnd) margin else beyondLabel)
        return Span(start, (end - start).coerceAtLeast(0))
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

/**
 * Where the user wants the pet on home (#94): at the row's end instead of its start ([fromEnd]), its lane starting
 * and ending elsewhere ([startEdge] from the row's start, [endEdge] from its end; null for the usual, see
 * [PetLane.span]), and raised a little ([lift]; lowered if negative).
 */
data class PetPlace(
    val fromEnd: Boolean = false,
    val startEdge: Dp? = null,
    val endEdge: Dp? = null,
    val lift: Dp = 0.dp,
) {
    companion object {
        /** Where [pet] wants to be. */
        fun of(pet: PetSettings): PetPlace =
            PetPlace(
                fromEnd = pet.side == PetSide.End,
                startEdge = pet.startEdge?.dp,
                endEdge = pet.endEdge?.dp,
                lift = pet.lift.dp,
            )
    }
}
