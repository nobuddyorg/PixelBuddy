package io.github.nobuddyorg.pixelbuddy.core.rail

import androidx.compose.runtime.Immutable
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Appearance
import io.github.nobuddyorg.pixelbuddy.core.data.settings.HomeLook
import io.github.nobuddyorg.pixelbuddy.core.data.settings.RailCurve

/**
 * The alphabet rail's options (#179): its [letterSp], whether its letters show only while it is touched
 * ([onlyWhileTouched]), whether it leaves out letters without apps instead of fading them ([onlyLettersWithApps]), how
 * the letters bow out around the finger ([curve]) and how far they keep from it ([distanceDp], #386).
 */
@Immutable
data class RailOptions(
    val letterSp: Float = DEFAULT_LETTER_SP,
    val onlyWhileTouched: Boolean = false,
    val onlyLettersWithApps: Boolean = false,
    val curve: RailCurve = RailCurve.Medium,
    val distanceDp: Int = HomeLook.RAIL_DISTANCE_DP,
)

/** The rail as the settings have it, on home and beside their own lists (#385). */
val Appearance.railOptions: RailOptions
    get() {
        val look = look
        return RailOptions(
            letterSp = look.railSp,
            onlyWhileTouched = railOnlyWhileTouched,
            onlyLettersWithApps = railOnlyLettersWithApps,
            curve = railCurve,
            distanceDp = look.railDistanceDp,
        )
    }
