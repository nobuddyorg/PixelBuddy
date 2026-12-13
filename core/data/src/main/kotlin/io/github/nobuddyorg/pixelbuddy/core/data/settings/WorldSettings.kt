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

// The pixel world (#101) and its pet (#257).

/**
 * The calm pixel world on home (#101). [enabled] is the one switch for all that lives there: off hides the moving sky
 * (#81) and the sky's reaction to the day at once and stops every read for them, while each part keeps its own
 * settings. It is on by default because it only gates: every part is off until chosen. Focus mode, time limits and
 * the pause before opening are tools, not part of the world: they keep working.
 */
@Serializable
data class WorldSettings(
    val enabled: Boolean = true,
    /** The sky follows how much apps were used lately; needs the usage access (#97). Off until chosen. */
    val habits: Boolean = false,
    /** A daily goal for the time in apps, in minutes: past it one light cloud stays until midnight. */
    val goalMinutes: Int = DEFAULT_GOAL,
    /** Notifications with a dot bring clouds too; counted only while the dots are on (#24). Off until chosen. */
    val notifications: Boolean = false,
    /**
     * A tap on empty sky on home shows "Your day": the numbers the sky is drawn from. Off until chosen: by default the
     * sky is the only feedback, no numbers.
     */
    val details: Boolean = false,
    /**
     * The week in skies (#199): seven small skies, one per day, kept on the phone for a week (outside exports, cartridges
     * and backups) and shared only by hand, as a picture. Off until chosen.
     */
    val week: Boolean = false,
) {
    /** The goal, brought into [MIN_GOAL] to [MAX_GOAL] minutes, so a damaged file can't break home. */
    val goal: Duration get() = Duration.ofMinutes(goalMinutes.coerceIn(MIN_GOAL, MAX_GOAL).toLong())

    /** The sky reacts to the day right now: the world is on and so is its reaction. */
    val reacts: Boolean get() = enabled && habits

    /** A tap on empty sky shows "Your day" right now: only while the sky reacts, since it shows what that reads. */
    val showsDetails: Boolean get() = reacts && details

    /** The days of the week in skies are kept right now: only while the sky reacts, since they are what it read. */
    val keepsWeek: Boolean get() = reacts && week

    companion object {
        const val DEFAULT_GOAL: Int = 120
        const val MIN_GOAL: Int = 30
        const val MAX_GOAL: Int = 8 * 60
        const val GOAL_STEP: Int = 30
    }
}

/**
 * The pixel pet on home (#94): a small critter next to the search, part of the pixel world (#101), so its one switch
 * hides it too. Off until chosen. Its mood comes from the time, the battery and the world's state, worked out while
 * home shows; nothing of it is kept, only these choices.
 */
@Serializable
data class PetSettings(
    val enabled: Boolean = false,
    val skin: PetSkin = PetSkin.Ember,
    /** What kind of pet it is (#323): the critter as always, or a pup, a bunny, a robot or a slime. */
    val kind: PetKind = PetKind.Critter,
    /** Shown in a bubble when the pet is tapped and read out by TalkBack; empty for none. */
    val name: String = "",
    /**
     * Shaking the phone makes it angry: it stomps around and shouts a word. The accelerometer is read only while home
     * shows the pet; on until chosen otherwise.
     */
    val angryWhenShaken: Boolean = true,
    /**
     * After a calm night it may have found a small thing by morning (#200): a tap on home picks it up for its shelf,
     * kept on the phone only. Needs the sky to react to the day, which tells a calm night. Off until chosen.
     */
    val finds: Boolean = false,
    /**
     * After a busy half hour on the phone it is dizzy for a while, the busier the more, wobbling from side to side, and
     * gets better by itself as the phone rests: nothing to do, nothing that goes down. Needs the sky to react to the
     * day. Off until chosen.
     */
    val dizzy: Boolean = false,
    /**
     * How long in apps, with hardly a break, until it starts to get dizzy, in minutes, [MIN_DIZZY_AFTER] to
     * [MAX_DIZZY_AFTER]: the later, the slower it gets dizzy.
     */
    val dizzyAfterMinutes: Int = DEFAULT_DIZZY_AFTER,
    /** Which side of home's bottom row it stands at, and walks from: the start (left) as always, or the end. */
    val side: PetSide = PetSide.Start,
    /** How big it is on home, in whole pixels of its own. */
    val size: PetScale = PetScale.Normal,
    /** Raised (positive) or lowered (negative) from where it stands, in dp, [MIN_LIFT] to [MAX_LIFT]. */
    val liftDp: Int = 0,
    /**
     * Where its lane on home's bottom row starts and ends, in dp from the row's start and from its end, up to
     * [MAX_EDGE]: it never walks past them. Null for the usual: the side margin at its own side and a little before
     * "▲ Search" at the other.
     */
    val startEdgeDp: Int? = null,
    val endEdgeDp: Int? = null,
) {
    /** Shows on home: on, and the pixel world it lives in too. */
    fun shownIn(world: WorldSettings): Boolean = enabled && world.enabled

    /** Can be dizzy right now: it shows, dizzy is on and the sky reacts to the day, which tells a busy half hour. */
    fun dizzyIn(world: WorldSettings): Boolean = shownIn(world) && dizzy && world.reacts

    /** [dizzyAfterMinutes] as home uses it, also one out of range from a file. */
    val dizzyAfter: Duration
        get() = Duration.ofMinutes(dizzyAfterMinutes.coerceIn(MIN_DIZZY_AFTER, MAX_DIZZY_AFTER).toLong())

    /** Finds things right now: it shows, finds are on and the sky reacts to the day, which tells a calm night. */
    fun findsIn(world: WorldSettings): Boolean = shownIn(world) && finds && world.reacts

    /** The [name] as shown, cleaned like an app's own (#99), also one from a file (#21); null for none. */
    val displayName: String? get() = clean(name)

    /** [liftDp] as home uses it, also one out of range from a file. */
    val lift: Int get() = liftDp.coerceIn(MIN_LIFT, MAX_LIFT)

    /** [startEdgeDp] as home uses it; null for the usual. */
    val startEdge: Int? get() = startEdgeDp?.coerceIn(0, MAX_EDGE)

    /** [endEdgeDp] as home uses it; null for the usual. */
    val endEdge: Int? get() = endEdgeDp?.coerceIn(0, MAX_EDGE)

    /** Whether any of where it stands and how big it is was changed. */
    val placed: Boolean
        get() =
            side != PetSide.Start || size != PetScale.Normal || liftDp != 0 || startEdgeDp != null ||
                endEdgeDp != null

    /** Where it stands and how big it is, back to the usual. */
    fun withUsualPlace(): PetSettings =
        copy(side = PetSide.Start, size = PetScale.Normal, liftDp = 0, startEdgeDp = null, endEdgeDp = null)

    companion object {
        /** Longer names are cut: the bubble shows the name on one line, above the pet. */
        const val MAX_NAME: Int = 12

        /** How far it can be lowered and raised, dp: a little into the bottom margin, or up to about its own height. */
        const val MIN_LIFT: Int = -16
        const val MAX_LIFT: Int = 48

        /** The steps it is raised or lowered in, dp. */
        const val LIFT_STEP: Int = 2

        /** How far in from the row's ends its lane's edges can be set, dp. */
        const val MAX_EDGE: Int = 240

        /** The steps the edges are set in, dp. */
        const val EDGE_STEP: Int = 4

        /** From how many minutes in apps it starts to get dizzy, up to an hour, and the steps it is set in. */
        const val DEFAULT_DIZZY_AFTER: Int = 20
        const val MIN_DIZZY_AFTER: Int = 10
        const val MAX_DIZZY_AFTER: Int = 60
        const val DIZZY_AFTER_STEP: Int = 5

        fun clean(name: String): String? = cleanName(name, MAX_NAME)
    }
}

/** Which side of home's bottom row the pet stands at (#94): its start, left to right, or its end. Stored by name. */
@Serializable
enum class PetSide {
    Start,
    End,
}

/** How big the pet is on home (#94), [dp] wide and high, in whole pixels of its own. Stored by name. */
@Serializable
enum class PetScale(
    val dp: Int,
) {
    Small(36),
    Normal(48),
    Large(72),
}

/**
 * What kind of pet it is (#323, #325), each its own little silhouette with the same face and moods: a fixed choice,
 * the critter until another is chosen. Stored by name.
 */
@Serializable
enum class PetKind {
    Critter,
    Pup,
    Bunny,
    Robot,
    Slime,
    BabyDragon,
    Ghost,
    Owl,
    Frog,
    Penguin,
    Hamster,
    Crab,
    Octopus,
}

/** The pet's colours, ARGB: its [body] and a lighter [shade] for the belly and the ears. Stored by name. */
@Serializable
enum class PetSkin(
    val body: Int,
    val shade: Int,
) {
    Ember(0xFFFF8A3D.toInt(), 0xFFFFC27A.toInt()),
    Mint(0xFF7CE38B.toInt(), 0xFFC4F5C9.toInt()),
    Plum(0xFFB69CFF.toInt(), 0xFFE0D4FF.toInt()),
    Snow(0xFFF2EEFF.toInt(), 0xFFB4ADCF.toInt()),
}
