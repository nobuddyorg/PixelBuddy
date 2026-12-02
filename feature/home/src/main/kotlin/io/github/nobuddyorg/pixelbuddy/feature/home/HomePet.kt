package io.github.nobuddyorg.pixelbuddy.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import io.github.nobuddyorg.pixelbuddy.core.data.settings.PetSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.PetSkin
import io.github.nobuddyorg.pixelbuddy.core.data.world.WorldMood
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PetAnimation
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PetColors
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PetFrame
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PetMood
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PetSize
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PetSprites
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyColors
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyTheme
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelPet
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelText
import io.github.nobuddyorg.pixelbuddy.core.designsystem.petPixel
import io.github.nobuddyorg.pixelbuddy.core.designsystem.rememberMotionAllowed
import kotlinx.coroutines.delay
import java.time.ZonedDateTime
import kotlin.math.max

/**
 * The pixel pet on home (#94) as [pet] has it, reading what it needs itself, like the header: the minute ([now]) and
 * the battery, only while home is visible, so a new minute recomposes the pet and nothing else. [world] is the pixel
 * world's mood while it reacts to the day (#101), null otherwise. It does a little something every few seconds while
 * home is on screen, and holds still without Android's animations or in the battery saver, like the moving sky.
 */
@Composable
internal fun LivePixelPet(
    pet: PetSettings,
    now: State<ZonedDateTime>,
    world: WorldMood?,
    modifier: Modifier = Modifier,
    lane: (Int) -> Int = { 0 },
    paused: Boolean = false,
) {
    val time by now
    val battery by rememberBatteryState()
    // Only while it can show: the motion sensor isn't read behind something on home.
    val shakes by rememberShakes(enabled = pet.angryWhenShaken && !paused)
    HomePet(
        mood = PetMoods.of(time.toLocalTime(), battery, world),
        colors = pet.skin.petColors(),
        name = pet.displayName,
        still = !rememberMotionAllowed(),
        modifier = modifier,
        lane = lane,
        spot = PetSpot.pixels,
        paused = paused,
        shakes = shakes,
    )
}

/**
 * Where the pet on home stands, in its own pixels from the start of its lane (#94): in memory while PixelBuddy runs,
 * so it walks on from there after Home or an app, never stored.
 */
internal object PetSpot {
    val pixels: MutableIntState = mutableIntStateOf(0)
}

/** The pet's colours in [this] skin. */
internal fun PetSkin.petColors(): PetColors = PetColors(body, shade)

/**
 * The pet in its [mood]: a short script plays when home is resumed, when the mood changes and after a tap; then, while
 * home stays resumed, it rests on its mood's still frame for 2 to 5 seconds and plays a little idle script, again and
 * again ([PetAnimation.idle]), so it never stands still for long. The rests are a delay: nothing is drawn in them. A
 * tap says hello at once, also in a rest: two hops and happy eyes, only the happy eyes while it rests or is tired, a
 * peek with one eye while it sleeps; a bubble above it holds a heart while it is awake and its [name], if it has one.
 * [still] plays no script: a tap shows only the hello's last picture. TalkBack reads the pet with its name and mood,
 * and can say hello. [onFrame] tells tests each frame as it shows, [onPause] each rest as it starts.
 *
 * In its script it may walk along its [lane]: given the room it has from where it is placed, how many pixels of it the
 * lane takes, read while laying out (none by default); see [PetAnimation.walk] and [PetLane]. It faces the way it
 * walks and moves a whole pixel of its own a step; its [spot] is read while placing it only, so a step moves it and
 * recomposes nothing. A hello's bubble grows towards the middle of the row, so it stays on screen wherever it stands.
 */
@Composable
internal fun HomePet(
    mood: PetMood,
    colors: PetColors,
    name: String?,
    still: Boolean,
    modifier: Modifier = Modifier,
    lane: (Int) -> Int = { 0 },
    spot: MutableIntState = remember { mutableIntStateOf(0) },
    /**
     * Something covers home (#166): the search's pull, a menu, a dialog, the pause before an app. Like the sky, it rests
     * then on its still frame, and while home's window isn't focused (the notification shade is down).
     */
    paused: Boolean = false,
    /**
     * How often the phone was shaken: each new one makes it angry at once, also asleep or in a rest. It stomps around
     * shouting a few comic words, one after the other ([PetAnimation.angry]), then goes on in its mood.
     */
    shakes: Int = 0,
    onFrame: (PetFrame) -> Unit = {},
    onPause: () -> Unit = {},
) {
    // Read while drawing only: a new frame redraws the pet's own layer, nothing recomposes.
    var frame by remember { mutableStateOf(PetAnimation.rest(mood)) }
    var mirrored by remember { mutableStateOf(false) }
    var hello by remember { mutableStateOf(false) }
    var shout by remember { mutableStateOf(false) }
    var taps by remember { mutableIntStateOf(0) }
    // The bubble grows towards the row's start: the pet stands past its middle.
    var bubbleBack by remember { mutableStateOf(false) }
    // The tap the last hello was for: a new mood or coming back to home replays its script, not the hello.
    val greeted = remember { mutableIntStateOf(0) }
    // Likewise the shake it was last angry about; it starts at the shakes there were, so none is old news.
    val angered = remember { mutableIntStateOf(shakes) }
    val shouts = stringArrayResource(R.array.home_pet_shouts)
    // How many words it has shouted: each tantrum shouts a few, one after the other, never the same twice in a row.
    var said by remember { mutableIntStateOf(0) }
    val word = shouts[said.mod(shouts.size)]
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val report by rememberUpdatedState(onFrame)
    val reportPause by rememberUpdatedState(onPause)
    val rtl by rememberUpdatedState(LocalLayoutDirection.current == LayoutDirection.Rtl)
    val pixel = LocalDensity.current.petPixel()
    // What the last layout found room for; not state, the script reads it as it starts.
    val room = remember { PetRoom() }
    val running = !paused && LocalWindowInfo.current.isWindowFocused
    LaunchedEffect(mood, still, taps, shakes, lifecycle, running) {
        frame = PetAnimation.rest(mood)
        mirrored = false
        hello = false
        shout = false
        // Covered: nothing plays, and no rest wakes it up; a tap's hello waits until home shows again.
        if (!running) return@LaunchedEffect
        var greet = taps != greeted.intValue
        greeted.intValue = taps
        var angry = shakes != angered.intValue
        angered.intValue = shakes
        // Each time home is resumed, and never while it isn't: nothing plays behind an app or the search, and the
        // pauses between its scripts stop there too.
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            // Laid out, so the lane is known.
            withFrameNanos {}
            var first = true
            try {
                while (true) {
                    val from = spot.intValue.coerceIn(0, room.pixels)
                    spot.intValue = from
                    bubbleBack = room.pastMiddle(from * pixel)
                    val reach = if (room.walks) room.pixels else 0
                    val steps =
                        when {
                            angry -> PetAnimation.angry(motion = !still, from = from, reach = reach)
                            first -> PetAnimation.script(mood, greet, motion = !still, from = from, reach = reach)
                            else -> PetAnimation.idle(mood, from, reach)
                        }
                    var stomps = 0
                    for (step in steps) {
                        // A new word every other stomp and for the glare at the end.
                        if (step.shout &&
                            (step.frame == PetFrame.Angry || (step.frame == PetFrame.Stomp && stomps++ % 2 == 0))
                        ) {
                            said++
                        }
                        if (step.move != 0) spot.intValue = (spot.intValue + step.move).coerceIn(0, room.pixels)
                        // The picture looks right; walking left on screen, it is turned around.
                        mirrored = if (step.move != 0) (step.move < 0) != rtl else step.turned
                        frame = step.frame
                        hello = step.hello
                        shout = step.shout
                        report(step.frame)
                        delay(step.millis)
                    }
                    frame = PetAnimation.rest(mood)
                    mirrored = false
                    hello = false
                    shout = false
                    // Angry first: a tap's hello still comes after it.
                    if (angry) {
                        angry = false
                        continue
                    }
                    greet = false
                    first = false
                    // Held still without animations or in the battery saver: only a hello's picture, no idle scripts.
                    if (still) break
                    reportPause()
                    // A rest on its still frame, a delay and no frames, then a little something again.
                    delay(PetAnimation.pause())
                }
            } finally {
                frame = PetAnimation.rest(mood)
                mirrored = false
                hello = false
                shout = false
            }
        }
    }
    val description =
        if (name == null) stringResource(R.string.home_pet_unnamed) else stringResource(R.string.home_pet_named, name)
    val moodText = if (shout) stringResource(R.string.home_pet_angry) else stringResource(mood.description)
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            modifier
                .layout { measurable, constraints ->
                    val pet = measurable.measure(constraints)
                    val width = if (constraints.hasBoundedWidth) lane(constraints.maxWidth) else 0
                    room.pixels = PetLane.room(width, pet.width, pixel)
                    room.walks = PetLane.walks(width, pet.width)
                    room.pet = pet.width
                    // The middle of the row it stands in, about.
                    room.middle = if (width > 0) constraints.maxWidth / 2 else Int.MAX_VALUE
                    // As wide as where it may stand, so the pet is always inside and gets its taps.
                    layout((pet.width + room.pixels * pixel).coerceAtMost(constraints.maxWidth), pet.height) {
                        pet.placeRelative(spot.intValue.coerceIn(0, room.pixels) * pixel, 0)
                    }
                }.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                .clickable(role = Role.Button, onClickLabel = stringResource(R.string.home_pet_hello)) { taps++ }
                .semantics {
                    contentDescription = description
                    stateDescription = moodText
                },
    ) {
        PixelPet(frame = { frame }, colors = colors, mirrored = { mirrored })
        val heart = mood != PetMood.Sleepy
        if (shout || (hello && (heart || name != null))) {
            // Towards the middle of home, so it stays on screen: from the pet's start, or past the middle from its end.
            val growsLeft = rtl != bubbleBack
            PetBubble(
                heart = heart && !shout,
                name = if (shout) word else name,
                shout = shout,
                pointRight = growsLeft,
                // Above the pet, without taking room: it may cover the last favorite for a moment. By hand, as
                // placeRelative doesn't mirror in a layout without width.
                modifier =
                    Modifier.align(if (bubbleBack) Alignment.TopEnd else Alignment.TopStart).layout { measurable, _ ->
                        val bubble = measurable.measure(Constraints())
                        val x = if (growsLeft) -bubble.width else 0
                        layout(0, 0) { bubble.place(x, -bubble.height - BubbleGap.roundToPx()) }
                    },
            )
        }
    }
}

/** What the pet's last layout found room for: how far it may stand, in its own pixels, and whether it may walk. */
private class PetRoom {
    var pixels = 0
    var walks = false
    var pet = 0
    var middle = Int.MAX_VALUE

    /** Standing [x] pixels into the lane, the pet's middle is past the row's. */
    fun pastMiddle(x: Int): Boolean = x + pet / 2 > middle
}

/** What TalkBack says the pet is doing. */
private val PetMood.description: Int
    get() =
        when (this) {
            PetMood.Happy -> R.string.home_pet_happy
            PetMood.Sleepy -> R.string.home_pet_sleeping
            PetMood.Resting -> R.string.home_pet_resting
            PetMood.Tired -> R.string.home_pet_tired
            PetMood.Charging -> R.string.home_pet_charging
        }

/**
 * The pixel speech bubble of a hello, like the alphabet rail's: dark, a light frame and a hard shadow, its point down
 * to the pet, near its left end or, if [pointRight], its right; a [heart] in the accent colour and the [name] in it.
 */
@Composable
private fun PetBubble(
    heart: Boolean,
    name: String?,
    pointRight: Boolean,
    modifier: Modifier = Modifier,
    /** An angry word instead of a hello: in the HP bar's red, like a comic's shout. */
    shout: Boolean = false,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier =
            modifier
                // Only for tests to find; TalkBack reads the pet itself.
                .clearAndSetSemantics { testTag = PET_BUBBLE }
                .drawBehind {
                    val step = BubbleStep.toPx()
                    drawRect(PixelBuddyColors.Shadow, topLeft = Offset(step, step), size = size)
                    // A stepped point down towards the pet's head, mirrored with the bubble.
                    val x = if (pointRight) size.width - BubblePoint.toPx() - 2 * step else BubblePoint.toPx()
                    val tip = if (pointRight) x + step else x
                    drawRect(PixelBuddyColors.Text, Offset(x, size.height), Size(2 * step, step))
                    drawRect(PixelBuddyColors.Text, Offset(tip, size.height + step), Size(step, step))
                }.background(PixelBuddyColors.Navy)
                .border(BubbleStep, PixelBuddyColors.Text)
                .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        if (heart) PixelHeart(PixelBuddyTheme.style.accent)
        if (name != null) {
            val color = if (shout) PixelBuddyColors.HpLow else PixelBuddyTheme.style.text
            BasicText(name, style = PixelText.style(BUBBLE_SP, color), maxLines = 1)
        }
    }
}

/** [PetSprites.HEART] in [color], in whole physical pixels. */
@Composable
private fun PixelHeart(color: Color) {
    val density = LocalDensity.current
    val cell = max(1, with(density) { HeartPixel.toPx() }.toInt())
    val rows = PetSprites.HEART
    Spacer(
        Modifier
            .size(with(density) { (rows[0].length * cell).toDp() }, with(density) { (rows.size * cell).toDp() })
            .drawBehind {
                val pixel = cell.toFloat()
                rows.forEachIndexed { y, row ->
                    row.forEachIndexed { x, c ->
                        if (c == 'X') drawRect(color, Offset(x * pixel, y * pixel), Size(pixel, pixel))
                    }
                }
            },
    )
}

/** The hello's bubble, for tests. */
internal const val PET_BUBBLE = "pet_bubble"

private const val BUBBLE_SP = 14f
private val BubbleStep = 2.dp
private val BubbleGap = 4.dp
private val HeartPixel = 2.dp

/** Where the bubble's point is, from its start: above the pet's head, which starts a pixel in from its side. */
private val BubblePoint = PetSize / 3
