package io.github.nobuddyorg.pixelbuddy.feature.home

/** What a sideways swipe on home does when the finger lifts (#96). */
internal enum class SideSwipe { Left, Right, None }

/** Sideways swipes on the favorites (#96). Pure, so they are tested without drawing. */
internal object SideSwipes {
    /**
     * How a sideways swipe ends, with [distance] and [velocity] right positive (px, px/s): by the same rule as up and
     * down ([SearchTransition.swipeEnd]), past the [threshold] or quicker than [minVelocity] the same way.
     */
    fun end(
        distance: Float,
        velocity: Float,
        threshold: Float,
        minVelocity: Float,
    ): SideSwipe =
        when (SearchTransition.swipeEnd(distance, velocity, threshold, minVelocity)) {
            SwipeEnd.Up -> SideSwipe.Left
            SwipeEnd.Down -> SideSwipe.Right
            SwipeEnd.None -> SideSwipe.None
        }

    /**
     * Whether a swipe that starts at [x] (px from the left of a [width] wide home) starts in a strip by the screen
     * edge where the system's Back starts with gesture navigation: [left] and [right] wide (px). Those are Back's, not
     * home's.
     */
    fun fromEdge(
        x: Float,
        width: Float,
        left: Float,
        right: Float,
    ): Boolean = x < left || x > width - right
}
