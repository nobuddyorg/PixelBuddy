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
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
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
import io.github.nobuddyorg.pixelbuddy.core.designsystem.rememberMotionAllowed
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import kotlin.math.max

/**
 * The pixel pet on home (#94) as [pet] has it, reading what it needs itself, like the header: the minute ([now]) and
 * the battery, only while home is visible, so a new minute recomposes the pet and nothing else. [world] is the pixel
 * world's mood while it reacts to the day (#101), null otherwise. It holds still without Android's animations or in
 * the battery saver, like the moving sky.
 */
@Composable
internal fun LivePixelPet(
    pet: PetSettings,
    now: State<LocalDateTime>,
    world: WorldMood?,
    modifier: Modifier = Modifier,
) {
    val time by now
    val battery by rememberBatteryState()
    HomePet(
        mood = PetMoods.of(time.toLocalTime(), battery, world),
        colors = pet.skin.petColors(),
        name = pet.displayName,
        still = !rememberMotionAllowed(),
        modifier = modifier,
    )
}

/** The pet's colours in [this] skin. */
internal fun PetSkin.petColors(): PetColors = PetColors(Color(body), Color(shade))

/**
 * The pet in its [mood]: a short script plays when home is resumed, when the mood changes and after a tap, then it
 * holds its mood's still frame, so nothing is drawn while home just sits there. A tap says hello first: two hops and
 * happy eyes, only the happy eyes while it rests or is tired, a peek with one eye while it sleeps; a bubble above it
 * holds a heart while it is awake and its [name], if it has one. [still] plays no script: a tap shows only the hello's
 * last picture. TalkBack reads the pet with its name and mood, and can say hello. [onFrame] tells tests each frame as
 * it shows.
 */
@Composable
internal fun HomePet(
    mood: PetMood,
    colors: PetColors,
    name: String?,
    still: Boolean,
    modifier: Modifier = Modifier,
    onFrame: (PetFrame) -> Unit = {},
) {
    // Read while drawing only: a new frame redraws the pet's own layer, nothing recomposes.
    var frame by remember { mutableStateOf(PetAnimation.rest(mood)) }
    var hello by remember { mutableStateOf(false) }
    var taps by remember { mutableIntStateOf(0) }
    // The tap the last hello was for: a new mood or coming back to home replays its script, not the hello.
    val greeted = remember { mutableIntStateOf(0) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val report by rememberUpdatedState(onFrame)
    LaunchedEffect(mood, still, taps, lifecycle) {
        frame = PetAnimation.rest(mood)
        hello = false
        var greet = taps != greeted.intValue
        greeted.intValue = taps
        // Each time home is resumed, and never while it isn't: nothing plays behind an app or the search.
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            try {
                for (step in PetAnimation.script(mood, greet, motion = !still)) {
                    frame = step.frame
                    hello = step.hello
                    report(step.frame)
                    delay(step.millis)
                }
            } finally {
                frame = PetAnimation.rest(mood)
                hello = false
            }
            greet = false
        }
    }
    val description =
        if (name == null) stringResource(R.string.home_pet_unnamed) else stringResource(R.string.home_pet_named, name)
    val moodText = stringResource(mood.description)
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            modifier
                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                .clickable(role = Role.Button, onClickLabel = stringResource(R.string.home_pet_hello)) { taps++ }
                .semantics {
                    contentDescription = description
                    stateDescription = moodText
                },
    ) {
        PixelPet(frame = { frame }, colors = colors)
        val heart = mood != PetMood.Sleepy
        if (hello && (heart || name != null)) {
            PetBubble(
                heart = heart,
                name = name,
                // Above the pet, without taking room: it may cover the last favorite for a moment. From the pet's
                // start towards the middle of home, so right to left it grows to the left and stays on screen; by
                // hand, as placeRelative doesn't mirror in a layout without width.
                modifier =
                    Modifier.align(Alignment.TopStart).layout { measurable, _ ->
                        val bubble = measurable.measure(Constraints())
                        val x = if (layoutDirection == LayoutDirection.Rtl) -bubble.width else 0
                        layout(0, 0) { bubble.place(x, -bubble.height - BubbleGap.roundToPx()) }
                    },
            )
        }
    }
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
 * to the pet; a [heart] in the accent colour and the [name] in it.
 */
@Composable
private fun PetBubble(
    heart: Boolean,
    name: String?,
    modifier: Modifier = Modifier,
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
                    // A stepped point down towards the pet's head, mirrored with the bubble right to left.
                    val rtl = layoutDirection == LayoutDirection.Rtl
                    val x = if (rtl) size.width - BubblePoint.toPx() - 2 * step else BubblePoint.toPx()
                    val tip = if (rtl) x + step else x
                    drawRect(PixelBuddyColors.Text, Offset(x, size.height), Size(2 * step, step))
                    drawRect(PixelBuddyColors.Text, Offset(tip, size.height + step), Size(step, step))
                }.background(PixelBuddyColors.Navy)
                .border(BubbleStep, PixelBuddyColors.Text)
                .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        if (heart) PixelHeart(PixelBuddyTheme.style.accent)
        if (name != null) BasicText(name, style = PixelText.style(BUBBLE_SP), maxLines = 1)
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
