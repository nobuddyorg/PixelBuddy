package io.github.nobuddyorg.pixelbuddy.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import io.github.nobuddyorg.pixelbuddy.core.data.settings.PetKind
import io.github.nobuddyorg.pixelbuddy.core.data.settings.PetSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.PetSide
import io.github.nobuddyorg.pixelbuddy.core.data.settings.PetSkin
import io.github.nobuddyorg.pixelbuddy.core.data.world.Finds
import io.github.nobuddyorg.pixelbuddy.core.data.world.WorldMood
import io.github.nobuddyorg.pixelbuddy.core.designsystem.FindLook
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PetAnimation
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PetCare
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PetColors
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PetFindAt
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PetFrame
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PetLook
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PetMood
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PetPlays
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PetPropAt
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PetSize
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PetSprites
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyColors
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyTheme
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelPet
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelShapes
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelText
import io.github.nobuddyorg.pixelbuddy.core.designsystem.hardShadow
import io.github.nobuddyorg.pixelbuddy.core.designsystem.petPixel
import io.github.nobuddyorg.pixelbuddy.core.designsystem.pixelPanel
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
    lane: (Int) -> PetLane.Span = { PetLane.Span(0, 0) },
    paused: Boolean = false,
    /**
     * How dizzy it is after a busy half hour, where it may be (opt-in, [PetSettings.dizzyIn]): 0 not at all to
     * [PetAnimation.MAX_DIZZINESS].
     */
    dizziness: Int = 0,
    /** What it has found (#200), while it finds things ([PetSettings.findsIn]); null otherwise. */
    finds: Finds? = null,
    /** About one idle moment in this many is a play with a find from its shelf ([PetPlays]); tests play at once. */
    playChance: Int = PetPlays.CHANCE,
    /** Changes whenever Home is pressed: that closes its menu, like any other view. */
    resetKey: Int = 0,
) {
    val time by now
    val battery by rememberBatteryState()
    // Only while it can show: the motion sensor isn't read behind something on home.
    val shakes by rememberShakes(enabled = pet.angryWhenShaken && !paused)
    HomePet(
        mood = PetMoods.of(time.toLocalTime(), battery, world, dizzy = dizziness > 0),
        colors = pet.skin.petColors(),
        look = pet.kind.look,
        name = pet.displayName,
        still = !rememberMotionAllowed(),
        modifier = modifier,
        lane = lane,
        fromEnd = pet.side == PetSide.End,
        size = pet.size.dp.dp,
        spot = PetSpot.pixels,
        paused = paused,
        shakes = shakes,
        dizziness = dizziness,
        resetKey = resetKey,
        // Only with finds on: turned off, the shelf only hides, and so do its plays.
        shelf = if (pet.finds) finds?.shelf.orEmpty().map { it.look } else emptyList(),
        findWaiting = finds?.waitingKind != null,
        dark = PetMoods.dark(time.toLocalTime()),
        playChance = playChance,
    )
}

/**
 * Where the pet on home stands, in its own pixels from its side of its lane (#94): in memory while PixelBuddy runs,
 * so it walks on from there after Home or an app, never stored.
 */
internal object PetSpot {
    val pixels: MutableIntState = mutableIntStateOf(0)
}

/** The pet's colours in [this] skin. */
internal fun PetSkin.petColors(): PetColors = PetColors(body, shade)

/** How [this] kind of pet is drawn (#323): the design system's look of the same name. */
internal val PetKind.look: PetLook get() = PetLook.valueOf(name)

/**
 * The pet in its [mood]: a short script plays when home is resumed, when the mood changes and after a tap; then, while
 * home stays resumed, it rests on its mood's still frame for 2 to 5 seconds and plays a little idle script, again and
 * again ([PetAnimation.idle]), so it never stands still for long. The rests are a delay: nothing is drawn in them. A
 * tap says hello at once, also in a rest: two hops and happy eyes, only the happy eyes while it rests or is tired, a
 * peek with one eye while it sleeps; a bubble above it holds a heart while it is awake and its [name], if it has one.
 * A long press opens a little menu to give it a treat, pet it, play ball, wash it, tuck it in or brush its teeth
 * ([PetCare]): that plays at once like a hello, a little scene with a drumstick, a brush, a ball, water and shampoo, a
 * blanket or a toothbrush, ending on a heart, and is counted or kept nowhere. [still] plays no script: a tap or a care shows only its last picture. TalkBack reads the pet with its name and mood, can say hello and has the cares as actions of their
 * own. [onFrame] tells tests each frame as it shows, [onPause] each rest as it starts.
 *
 * In its script it may walk along its [lane]: given the row it is placed in, where in it the lane is, read while
 * laying out (none by default); see [PetAnimation.walk] and [PetLane]. It stands at the lane's start, or at its end
 * [fromEnd], facing the middle, and walks from there. It faces the way it walks and moves a whole pixel of its own a
 * step; its [spot] is read while placing it only, so a step moves it and recomposes nothing, nor does a dizzy wobble.
 * It is [size] wide and high, in whole pixels of its own. A hello's bubble grows towards the middle of the row, so it
 * stays on screen wherever it stands.
 */
@Composable
internal fun HomePet(
    mood: PetMood,
    colors: PetColors,
    name: String?,
    still: Boolean,
    modifier: Modifier = Modifier,
    /** Which kind of pet it is (#323). */
    look: PetLook = PetLook.Critter,
    lane: (Int) -> PetLane.Span = { PetLane.Span(0, 0) },
    fromEnd: Boolean = false,
    size: Dp = PetSize,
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
    /** While it is dizzy ([PetMood.Dizzy]), how much: 1 a little to [PetAnimation.MAX_DIZZINESS]. */
    dizziness: Int = 1,
    /**
     * The finds on its shelf (#200): now and then, about one idle moment in [playChance], it takes one and plays with
     * it ([PetPlays]), never the same twice in a row; not while a find waits to be picked up ([findWaiting]). [dark],
     * the moonstone glows brighter. Read as each idle moment starts.
     */
    shelf: List<FindLook> = emptyList(),
    findWaiting: Boolean = false,
    dark: Boolean = false,
    playChance: Int = PetPlays.CHANCE,
    onFrame: (PetFrame) -> Unit = {},
    onPause: () -> Unit = {},
    /** Changes whenever Home is pressed: that closes the menu, like any other view. */
    resetKey: Int = 0,
) {
    // Read while drawing only: a new frame redraws the pet's own layer, nothing recomposes.
    var frame by remember { mutableStateOf(PetAnimation.rest(mood)) }
    // Facing the middle of the row at rest.
    var mirrored by remember { mutableStateOf(fromEnd) }
    // A dizzy wobble's lean, in its own pixels; read while placing only.
    var shift by remember { mutableIntStateOf(0) }
    // What a care brings, a ball or a brush, where each is by now; read while drawing only.
    var props by remember { mutableStateOf(emptyList<PetPropAt>()) }
    // The find it plays with, where it is by now; read while drawing only. Which find it plays with, for TalkBack, and
    // the last one, so the next is another: in memory only, nothing about plays is kept.
    var find by remember { mutableStateOf<PetFindAt?>(null) }
    var playing by remember { mutableStateOf<FindLook?>(null) }
    val played = remember { mutableStateOf<FindLook?>(null) }
    val shelfNow by rememberUpdatedState(shelf)
    val waitingNow by rememberUpdatedState(findWaiting)
    val darkNow by rememberUpdatedState(dark)
    var hello by remember { mutableStateOf(false) }
    var shout by remember { mutableStateOf(false) }
    var heart by remember { mutableStateOf(false) }
    var taps by remember { mutableIntStateOf(0) }
    // Each care picked, and the last one: like a tap's hello, it plays once, also after the menu covered home.
    var cares by remember { mutableIntStateOf(0) }
    var chosen by remember { mutableStateOf<PetCare?>(null) }
    val cared = remember { mutableIntStateOf(0) }
    // Like any other view on home, the menu closes with Home and as home goes out of sight.
    var menu by remember(resetKey) { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { menu = false }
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
    val pixel = LocalDensity.current.petPixel(size)
    // What the last layout found room for; not state, the script reads it as it starts.
    val room = remember { PetRoom() }
    val running = !paused && LocalWindowInfo.current.isWindowFocused
    LaunchedEffect(mood, dizziness, still, taps, cares, shakes, lifecycle, running, fromEnd) {
        frame = PetAnimation.rest(mood)
        mirrored = fromEnd
        shift = 0
        props = emptyList()
        find = null
        playing = null
        hello = false
        shout = false
        heart = false
        // Covered: nothing plays, and no rest wakes it up; a tap's hello waits until home shows again.
        if (!running) return@LaunchedEffect
        var greet = taps != greeted.intValue
        greeted.intValue = taps
        var angry = shakes != angered.intValue
        angered.intValue = shakes
        var caring = if (cares != cared.intValue) chosen else null
        cared.intValue = cares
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
                    bubbleBack = room.pastMiddle(room.at(from, fromEnd) * pixel)
                    val reach = if (room.walks) room.pixels else 0
                    val care = caring
                    val steps =
                        when {
                            angry -> {
                                PetAnimation.angry(motion = !still, from = from, reach = reach)
                            }

                            care != null -> {
                                PetAnimation.care(
                                    care,
                                    mood,
                                    motion = !still,
                                    from = from,
                                    // It cares where it stands: a lane too short to walk in can still have room for
                                    // the ball by its side (#347).
                                    reach = room.pixels,
                                    beyond = room.beyond(room.at(from, fromEnd) * pixel, fromEnd) / pixel,
                                    before = room.before(room.at(from, fromEnd) * pixel, fromEnd) / pixel,
                                )
                            }

                            first -> {
                                PetAnimation.script(
                                    mood,
                                    greet,
                                    motion = !still,
                                    from = from,
                                    reach = reach,
                                    dizziness = dizziness,
                                )
                            }

                            else -> {
                                // Now and then a find from its shelf instead (#200), where it may play.
                                val shelfThen = shelfNow
                                val toy =
                                    if (PetPlays.allowed(mood, still, busy = false, waitingNow, shelfThen) &&
                                        PetPlays.due(chance = playChance)
                                    ) {
                                        PetPlays.pick(shelfThen, played.value)
                                    } else {
                                        null
                                    }
                                val at = room.at(from, fromEnd) * pixel
                                val play =
                                    toy?.let {
                                        PetPlays.play(
                                            it,
                                            mood,
                                            from = from,
                                            reach = room.pixels,
                                            beyond = room.beyond(at, fromEnd) / pixel,
                                            before = room.before(at, fromEnd) / pixel,
                                            walks = room.walks,
                                            dark = darkNow,
                                        )
                                    }
                                if (play != null) {
                                    played.value = toy
                                    playing = toy
                                }
                                play ?: PetAnimation.idle(mood, from, reach, dizziness = dizziness)
                            }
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
                        // The picture looks right; walking left on screen, or standing to face that way, it is turned
                        // around. From the end, its steps and the way it looks are the other way round.
                        val way = if (step.move != 0) step.move else step.face
                        mirrored = if (way != 0) (way < 0) != (rtl != fromEnd) else step.turned != fromEnd
                        shift = step.shift
                        props = step.props
                        find = step.find
                        frame = step.frame
                        hello = step.hello
                        shout = step.shout
                        heart = step.heart
                        report(step.frame)
                        delay(step.millis)
                    }
                    frame = PetAnimation.rest(mood)
                    mirrored = fromEnd
                    shift = 0
                    props = emptyList()
                    find = null
                    playing = null
                    hello = false
                    shout = false
                    heart = false
                    // Angry first: a tap's hello or a care still comes after it.
                    if (angry) {
                        angry = false
                        continue
                    }
                    // A care stands for the script and the hello it came with; then it rests and goes on in its mood.
                    caring = null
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
                mirrored = fromEnd
                shift = 0
                props = emptyList()
                find = null
                playing = null
                hello = false
                shout = false
                heart = false
            }
        }
    }
    val description =
        if (name == null) stringResource(R.string.home_pet_unnamed) else stringResource(R.string.home_pet_named, name)
    val toy = playing
    val moodText =
        when {
            shout -> stringResource(R.string.home_pet_angry)
            toy != null -> stringResource(toy.description)
            mood == PetMood.Dizzy -> stringResource(dizzyDescription(dizziness))
            else -> stringResource(mood.description)
        }
    val careLabel = stringResource(R.string.home_pet_care)
    val careActions =
        PetCare.entries.map { care ->
            CustomAccessibilityAction(stringResource(care.label)) {
                chosen = care
                cares++
                true
            }
        }
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            modifier
                .layout { measurable, constraints ->
                    val pet = measurable.measure(constraints)
                    // The row: where the pet may stand goes in its lane, at the lane's start or its end.
                    val row = if (constraints.hasBoundedWidth) constraints.maxWidth else 0
                    val span = if (row > 0) lane(row) else PetLane.Span(0, 0)
                    room.pixels = PetLane.room(span.width, pet.width, pixel)
                    room.walks = PetLane.walks(span.width, pet.width)
                    room.pet = pet.width
                    room.row = row
                    val stand = pet.width + room.pixels * pixel
                    room.offset =
                        (if (fromEnd) span.end - stand else span.start).coerceAtMost(row - stand).coerceAtLeast(0)
                    // The middle of the row it stands in, about.
                    room.middle = if (span.width > 0) row / 2 else Int.MAX_VALUE
                    // Up to the end of where it may stand, so the pet is always inside and gets its taps; nothing in it
                    // but the pet takes them.
                    val width = if (row > 0) (room.offset + stand).coerceAtMost(row) else pet.width
                    layout(width, pet.height) {
                        val at = room.at(spot.intValue.coerceIn(0, room.pixels), fromEnd)
                        pet.placeRelative(room.offset + (at + shift) * pixel, 0)
                    }
                }.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                .combinedClickable(
                    role = Role.Button,
                    onClickLabel = stringResource(R.string.home_pet_hello),
                    onLongClickLabel = careLabel,
                    onLongClick = { menu = true },
                    onClick = { taps++ },
                ).semantics {
                    contentDescription = description
                    stateDescription = moodText
                    customActions = careActions
                },
    ) {
        PixelPet(
            frame = { frame },
            colors = colors,
            mirrored = { mirrored },
            size = size,
            props = { props },
            look = look,
            find = { find },
        )
        // Asleep a hello has no heart; a care always does.
        val moodHeart = mood != PetMood.Sleepy
        if (shout || heart || (hello && (moodHeart || name != null))) {
            // Towards the middle of home, so it stays on screen: from the pet's start, or past the middle from its end.
            val growsLeft = rtl != bubbleBack
            PetBubble(
                heart = !shout && (heart || moodHeart),
                name =
                    when {
                        shout -> word
                        heart -> null
                        else -> name
                    },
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
        if (menu) {
            PetMenu(
                title = name ?: stringResource(R.string.home_pet_unnamed),
                onCare = { care ->
                    chosen = care
                    cares++
                },
                onDismiss = { menu = false },
            )
        }
    }
}

/**
 * What a long press on the pet offers ([PetCare]), in the look of an app's menu, above the pet or below it. Picking
 * one closes it and the pet plays it; so do Back and a tap outside ([onDismiss]).
 */
@Composable
private fun PetMenu(
    title: String,
    onCare: (PetCare) -> Unit,
    onDismiss: () -> Unit,
) {
    Popup(
        popupPositionProvider = BelowOrAboveAnchor,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true),
    ) {
        PetMenuContent(
            title = title,
            onCare = { care ->
                onDismiss()
                onCare(care)
            },
        )
    }
}

/** What [PetMenu] shows: the pet's name, or what it is, then its cares. With the largest font it scrolls. */
@Composable
internal fun PetMenuContent(
    title: String,
    onCare: (PetCare) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .pixelPanel(PixelShapes.large)
            .semantics { paneTitle = title }
            .widthIn(min = 220.dp)
            .width(IntrinsicSize.Max)
            .verticalScroll(rememberScrollState())
            .padding(vertical = 8.dp),
    ) {
        BasicText(
            title,
            style = PixelText.small,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
        PetCare.entries.forEach { care -> MenuItem(stringResource(care.label)) { onCare(care) } }
    }
}

/** What the menu and TalkBack call a care. */
private val PetCare.label: Int
    get() =
        when (this) {
            PetCare.Feed -> R.string.home_pet_feed
            PetCare.Pet -> R.string.home_pet_pet
            PetCare.Play -> R.string.home_pet_play
            PetCare.Wash -> R.string.home_pet_wash
            PetCare.TuckIn -> R.string.home_pet_tuck_in
            PetCare.Teeth -> R.string.home_pet_teeth
        }

/**
 * What the pet's last layout found room for: how far it may stand, in its own pixels, whether it may walk, and how far
 * into the row where it may stand starts.
 */
private class PetRoom {
    var pixels = 0
    var walks = false
    var pet = 0
    var offset = 0
    var row = 0
    var middle = Int.MAX_VALUE

    /** Where standing [spot] pixels from its side is, in its own pixels from the start of where it may stand. */
    fun at(
        spot: Int,
        fromEnd: Boolean,
    ): Int = if (fromEnd) pixels - spot else spot

    /**
     * Standing [x] pixels into where it may stand, how much of the row lies past the pet the way its steps go: up to
     * the row's end, or [fromEnd] up to its start. What it kicks away flies off there. 0 without a row.
     */
    fun beyond(
        x: Int,
        fromEnd: Boolean,
    ): Int = (if (fromEnd) offset + x else row - offset - x - pet).coerceAtLeast(0)

    /** Likewise the other way: how much of the row lies behind it. */
    fun before(
        x: Int,
        fromEnd: Boolean,
    ): Int = (if (fromEnd) row - offset - x - pet else offset + x).coerceAtLeast(0)

    /** Standing [x] pixels into where it may stand, the pet's middle is past the row's. */
    fun pastMiddle(x: Int): Boolean = offset + x + pet / 2 > middle
}

/** What TalkBack says the pet is doing while it plays with [this] find (#200). */
private val FindLook.description: Int
    get() =
        when (this) {
            FindLook.Shell -> R.string.home_pet_plays_shell
            FindLook.Leaf -> R.string.home_pet_plays_leaf
            FindLook.StarPiece -> R.string.home_pet_plays_star_piece
            FindLook.Cartridge -> R.string.home_pet_plays_cartridge
            FindLook.Pebble -> R.string.home_pet_plays_pebble
            FindLook.Feather -> R.string.home_pet_plays_feather
            FindLook.Acorn -> R.string.home_pet_plays_acorn
            FindLook.Key -> R.string.home_pet_plays_key
            FindLook.MoonStone -> R.string.home_pet_plays_moon_stone
            FindLook.SnowCrystal -> R.string.home_pet_plays_snow_crystal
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
            PetMood.Dizzy -> R.string.home_pet_dizzy
        }

/** What TalkBack says the dizzy pet is, by how dizzy it is. */
private fun dizzyDescription(dizziness: Int): Int =
    when {
        dizziness <= 1 -> R.string.home_pet_dizzy_little
        dizziness >= PetAnimation.MAX_DIZZINESS -> R.string.home_pet_dizzy_very
        else -> R.string.home_pet_dizzy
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
    val shape = PixelShapes.small
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier =
            modifier
                // Only for tests to find; TalkBack reads the pet itself.
                .clearAndSetSemantics { testTag = PET_BUBBLE }
                .hardShadow(shape, PixelBuddyColors.Shadow, BubbleStep)
                .drawBehind {
                    val step = BubbleStep.toPx()
                    // A stepped point down towards the pet's head, mirrored with the bubble.
                    val x = if (pointRight) size.width - BubblePoint.toPx() - 2 * step else BubblePoint.toPx()
                    val tip = if (pointRight) x + step else x
                    drawRect(PixelBuddyColors.Text, Offset(x, size.height), Size(2 * step, step))
                    drawRect(PixelBuddyColors.Text, Offset(tip, size.height + step), Size(step, step))
                }.background(PixelBuddyColors.Navy, shape)
                .border(BubbleStep, PixelBuddyColors.Text, shape)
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
