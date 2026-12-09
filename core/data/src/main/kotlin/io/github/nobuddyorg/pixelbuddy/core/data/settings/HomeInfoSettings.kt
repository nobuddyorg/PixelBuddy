package io.github.nobuddyorg.pixelbuddy.core.data.settings

import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import io.github.nobuddyorg.pixelbuddy.core.data.apps.GroupSettings
import io.github.nobuddyorg.pixelbuddy.core.data.apps.cleanName
import io.github.nobuddyorg.pixelbuddy.core.data.focus.FocusMode
import io.github.nobuddyorg.pixelbuddy.core.data.icons.CustomIconStore
import io.github.nobuddyorg.pixelbuddy.core.data.icons.IconLayer
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.IconPreset
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.IconShape
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.IconStyle
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.NeonStyle
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.OriginalShape
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.Palette
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.Palettes
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.outline.OutlineColours
import kotlinx.serialization.Serializable
import java.time.Duration
import kotlin.math.roundToInt

// What home shows besides the clock: the next event, notification dots and media controls (#257).

/** The next calendar event on home (#27). */
@Serializable
data class CalendarSettings(
    val enabled: Boolean = false,
    /** Calendar ids to show; null means every calendar Android shows. */
    val calendars: Set<Long>? = null,
    /** Show all-day events too (birthdays, holidays). */
    val allDay: Boolean = false,
)

/**
 * Features that need the notification access (#24, #25). Both are off by default; the access is only asked for
 * when one is turned on, and the listener lets go of it when both are off.
 */
@Serializable
data class NotificationSettings(
    /** A dot on the icon of apps with notifications; the newest shows in the app's long-press menu (#24, #92). */
    val dots: Boolean = false,
    /** Play/pause and track for the playing media on home. */
    val media: Boolean = false,
    /** No dot for notifications Android shows as silent (low or min importance), e.g. a paused player (#92). */
    val ignoreSilent: Boolean = false,
    /** Exact sizes and spacing of the media controls; automatic until set. */
    val mediaLook: MediaLook = MediaLook(),
) {
    val needsAccess: Boolean get() = dots || media
}

/**
 * Exact sizes and spacing of the media controls on home (#25), on Settings → Notifications & media, like the advanced
 * values for the rest of home (#110). Each is automatic until it is set; home reads them through the getters, which
 * keep every value in its range, so a damaged file can't break home. The buttons stay 48 dp touch targets.
 */
@Serializable
data class MediaLook(
    /** The album art, square. */
    val artDp: Int? = null,
    /** The height of the play, pause and skip symbols; their touch targets stay at least 48 dp. */
    val buttonDp: Int? = null,
    /** Title and artist. Null: the size of the lines under the clock. */
    val textSp: Int? = null,
    /**
     * Space between the line above and the media controls as it shows: from the bottom of its text to the top of the
     * cover (or the text or symbols, if taller). 0: they touch; the touch targets may then overlap.
     */
    val gapTopDp: Int? = null,
    /**
     * Space below the media controls as it shows, to what follows: the text of a hint, or the first favorite's icon.
     * 0: they touch; the touch targets may then overlap.
     */
    val gapBottomDp: Int? = null,
) {
    val art: Int get() = artDp.within(ART_DP) ?: DEFAULT_ART_DP
    val button: Int get() = buttonDp.within(BUTTON_DP) ?: DEFAULT_BUTTON_DP
    val text: Int? get() = textSp.within(TEXT_SP)
    val gapTop: Int get() = gapTopDp.within(GAP_TOP_DP) ?: DEFAULT_GAP_TOP_DP
    val gapBottom: Int get() = gapBottomDp.within(GAP_BOTTOM_DP) ?: DEFAULT_GAP_BOTTOM_DP

    /** How many values are set. */
    val count: Int get() = listOf(artDp, buttonDp, textSp, gapTopDp, gapBottomDp).count { it != null }

    companion object {
        val ART_DP: IntRange = 24..96
        const val DEFAULT_ART_DP: Int = 40

        /** The symbols are 9 pixels high: from 1⅓ dp a pixel up to 4, so the widest (skip) still fits 48 dp. */
        val BUTTON_DP: IntRange = 12..36
        const val DEFAULT_BUTTON_DP: Int = 18

        /** Like the lines under the clock (see [AdvancedLook.INFO_SP]). */
        val TEXT_SP: IntRange = AdvancedLook.INFO_SP
        val GAP_TOP_DP: IntRange = 0..64
        const val DEFAULT_GAP_TOP_DP: Int = 24
        val GAP_BOTTOM_DP: IntRange = 0..64
        const val DEFAULT_GAP_BOTTOM_DP: Int = 24
    }
}
