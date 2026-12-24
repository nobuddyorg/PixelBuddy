package io.github.nobuddyorg.pixelbuddy.core.designsystem

import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.SnapshotMutationPolicy
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.CoroutineContext
import kotlin.math.ceil

/**
 * A retro world behind home (#303): a place as the levels of a classic game genre have it, drawn over the sky. Each is
 * an original design in a few colours; none copies a game's characters, places or art.
 */
enum class BackdropWorld {
    /** A bay at night as in a point-and-click adventure: palms, a tavern, a jetty with lanterns and a ship (#304). */
    PirateIsland,

    /** A crooked cartoon land at dusk: a low sun, streaky clouds, houses on a knoll; a tentacle peeks out (#305). */
    TentacleCartoon,

    /** Rooftops on a rainy night as in a detective adventure: an office window with blinds, a lamp, a neon sign (#306). */
    NoirCity,

    /** A mansion on a hill as in a horror adventure: bare trees, a crooked fence, gravestones and fog (#307). */
    HauntedMansion,

    /** Layers of trees as in a jump-and-run's first level: vines, a big moon or the sun through the leaves (#308). */
    Forest,

    /** A rock face as in a cave level: a gate, rails with a mine cart, lanterns on posts and a forge (#309). */
    Mine,

    /** A castle ruin as in a last level: jagged peaks over a glowing lava lake, embers and a far dragon (#310). */
    LavaCastle,

    /** A sunken city as in an underwater level: pillars, arches, seaweed, light shafts, bubbles and fish (#311). */
    SunkenCity,

    /** Dunes as in a desert level: curved crests, three pyramids, a camp fire, heat haze, blowing sand and a sandworm (#312). */
    Desert,

    /** A road to the horizon as in a retro racer: a glowing grid, a striped sun, palms and mountains, tail lights (#313). */
    SynthwaveHighway,

    /** Deep space as in a space shooter: layers of stars, a ringed planet, asteroids, a nebula and a passing saucer (#314). */
    Space,

    /** A walled city of the old tales: houses, a palace with onion domes, lanterns and a genie's lamp (#328). */
    ArabianNights,

    /** A mushroom land as in a bright platformer: round hills, giant spotted toadstools, a golden block (#327). */
    MushroomLand,
}

/** How much moves in a world (#303): the moving sky's setting (#81) decides it, so one choice rules both. */
enum class BackdropMotion {
    /** One picture: no frame loop. */
    Still,

    /** The world's own small motions. */
    Calm,

    /** Its extras too, and its sky layers, such as clouds and stars, drift. */
    Lively,
}

/**
 * What [Backdrop] draws: the [world], how much of it moves and whether at half the speed ([slow]), like the moving
 * sky. It changes only with the settings, never per step.
 */
@Immutable
data class BackdropScene(
    val world: BackdropWorld,
    val motion: BackdropMotion = BackdropMotion.Still,
    val slow: Boolean = false,
) {
    /** How long one step takes: the moving sky's steps, so both move together. */
    val stepMillis: Long get() = if (slow) SkyScene.SLOW_STEP_MILLIS else SkyScene.STEP_MILLIS
}

/**
 * Where a [Backdrop] is: its [step], which counts only while the world moves, and the surprise it plays on demand
 * (#332). Hoisted, so home can ask for a surprise from a gesture with [surprise]; read while drawing only, so a new step
 * redraws at most the world's own layer and recomposes nothing.
 */
@Stable
class BackdropState(
    initialStep: Long = 0,
) {
    var step: Long by mutableLongStateOf(initialStep)
        internal set

    /** The surprise asked for with [surprise], while it plays; null else. */
    internal var surprise: BackdropSurprise? by mutableStateOf(null)

    /** Whether a surprise asked for plays now: from [surprise] until it is over. */
    val surprising: Boolean get() = surprise != null

    /**
     * The world as last drawn, and whether Android's animations are on: set by [Backdrop], never read while composing.
     * Null while no world is drawn, as before its pictures are ready and once it leaves home.
     */
    internal var art: WorldArt? = null
    internal var animationsOn: Boolean = true

    /** How many surprises were asked for: the next plays the world's next one, in turn. */
    private var asked = 0

    /**
     * Plays one of the world's rare surprises at once (#332), whatever its motion, even while it stands still: the
     * monkey, the genie, the flying car. Each call plays the next one in turn. True if one plays; false, and nothing
     * happens, without a world drawn, with one that has no surprise on this screen, or while Android's animations are
     * off. A surprise asked for while one plays starts over with the next.
     */
    fun surprise(): Boolean {
        val art = art ?: return false
        if (!animationsOn || art.surprises == 0) return false
        surprise = BackdropSurprise(asked++ % art.surprises, step)
        return true
    }

    /** At [step]: counts it, and ends the surprise asked for once it is over. */
    internal fun stepTo(step: Long) {
        this.step = step
        val playing = surprise ?: return
        val art = art
        if (art == null || step - playing.start >= art.surpriseSteps(playing.index)) surprise = null
    }
}

@Composable
fun rememberBackdropState(): BackdropState = remember { BackdropState() }

/**
 * The [scene]'s world over the sky (#303), in whole sky pixels like [DitheredSky], tinted by the sky's [colors]: a
 * dusk sky makes it warm, a night sky dark, and its windows and lanterns light up at night. It lies over the moving
 * sky (#81) and below home's text, so every colour in it is [SkySprites.textSafe].
 *
 * It moves as [MovingSky] does: only while the screen is resumed, its window has the focus and nothing covers home
 * ([paused]), with Android's animations on and the battery saver off; else the last frame stays, or without motion
 * the still picture. A step redraws its own layer only, and only if it looks different. Decorative: TalkBack doesn't
 * see it, and it takes no touches. A surprise asked for through its [state] (#332) moves whatever the motion, also
 * with the battery saver on, but not while Android's animations are off.
 *
 * Its pictures are built off the main thread, as [LocalBackdropBuilds] has it: until they are ready only the sky
 * shows, then the world fades in. A new size builds it again from nothing; new colours keep the old pictures until
 * the new ones are ready.
 */
@Composable
fun Backdrop(
    scene: BackdropScene,
    modifier: Modifier = Modifier,
    paused: Boolean = false,
    colors: List<Color> = PixelBuddyTheme.style.sky,
    scanlines: Boolean = PixelBuddyTheme.style.scanlines,
    dithering: Boolean = PixelBuddyTheme.style.dithering,
    pixelSize: Dp = SkyImage.PixelSize,
    /** Its step and the surprise it plays; a preview or a test can start it at a moment of its own. */
    state: BackdropState = rememberBackdropState(),
) {
    val animationsOn = !rememberReducedMotion()
    SideEffect { state.animationsOn = animationsOn }
    // Gone from home, or another world: no surprise for the one it drew last.
    DisposableEffect(state, scene.world) {
        onDispose {
            state.art = null
            state.surprise = null
        }
    }
    val moving = scene.motion != BackdropMotion.Still && rememberMotionAllowed()
    val surprising = state.surprise != null && animationsOn
    val running = (moving || surprising) && !paused && LocalWindowInfo.current.isWindowFocused
    val stepMillis = scene.stepMillis
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(running, stepMillis, lifecycle, state) {
        if (running) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { countSteps(state.step, stepMillis, state::stepTo) }
        }
    }
    val motion = if (moving) scene.motion else BackdropMotion.Still
    val scanline = if (scanlines) SkyImage.Scanline.toArgb() else null
    val builds = if (LocalInspectionMode.current) BackdropBuilds.Now else LocalBackdropBuilds.current
    if (builds.context == null) {
        Spacer(
            modifier =
                modifier.graphicsLayer { clip = true }.drawWithCache {
                    val block = SkyImage.blockPx(pixelSize.toPx())
                    val key = BackdropKey.of(scene.world, size.width, size.height, block, colors, dithering, scanline)
                    val world = builds.build(key)
                    val frame by world.frames(state, motion, animationsOn)
                    onDrawBehind { world.draw(this, state, frame) }
                },
        )
        return
    }
    // The size comes from the layout and only starts a build, so the first frame has no world yet, never a stale one.
    var size by remember { mutableStateOf(IntSize.Zero) }
    val block = SkyImage.blockPx(with(LocalDensity.current) { pixelSize.toPx() })
    val key =
        if (size.width > 0 && size.height > 0) {
            BackdropKey.of(scene.world, size.width.toFloat(), size.height.toFloat(), block, colors, dithering, scanline)
        } else {
            null
        }
    val built by rememberBuiltWorld(key, motion, builds) { state.step }
    // Pictures of another size don't fit: nothing until this size's are ready.
    val shown = built?.takeIf { key != null && it.key.fits(key) }
    val frames = remember(shown, state, motion, animationsOn) { shown?.frames(state, motion, animationsOn) }
    val fade = remember { Animatable(0f) }
    val reducedMotion = !animationsOn
    LaunchedEffect(shown != null) {
        when {
            shown == null -> fade.snapTo(0f)
            reducedMotion -> fade.snapTo(1f)
            else -> fade.animateTo(1f, tween(FADE_MILLIS))
        }
    }
    Spacer(
        modifier =
            modifier
                .onSizeChanged { size = it }
                .graphicsLayer {
                    clip = true
                    alpha = fade.value
                }.drawBehind {
                    if (shown == null || frames == null) state.art = null else shown.draw(this, state, frames.value)
                },
    )
}

/** How long a world takes to fade in once its pictures are ready. */
private const val FADE_MILLIS = 300

/**
 * The world built for [key], with what [motion] needs prepared; null until the first is ready. A new [key] cancels the
 * build under way and keeps the last world until the new one is ready; a new [motion] alone only prepares it. The
 * world's first frame is made at [step].
 */
@Composable
private fun rememberBuiltWorld(
    key: BackdropKey?,
    motion: BackdropMotion,
    builds: BackdropBuilds,
    step: () -> Long,
): State<BuiltWorld?> =
    produceState<BuiltWorld?>(null, key, motion, builds) {
        val context = builds.context ?: return@produceState
        if (key == null) return@produceState
        val built = value?.takeIf { it.key == key }
        if (built == null) {
            value = builds.build(key, motion, step(), context)
        } else if (motion != BackdropMotion.Still) {
            withContext(context) { built.art.prepare(motion) }
        }
    }

/**
 * How [Backdrop] builds a world's pictures (#303): [Background], the default, on [Dispatchers.Default], fading the
 * world in once they are ready; [Now] in the first frame that draws it, as before a screenshot. Previews build [Now]
 * by themselves; tests provide it with [LocalBackdropBuilds].
 */
@Immutable
class BackdropBuilds internal constructor(
    /** Where it builds; null: at once, while drawing. */
    internal val context: CoroutineContext?,
    private val art: (BackdropWorld, BackdropArea, BackdropTones) -> WorldArt = BackdropWorlds::art,
) {
    /** [key]'s world: its art and the bitmaps of its layers. Blocking. */
    internal fun build(key: BackdropKey): BuiltWorld {
        val art = art(key.world, key.area, BackdropTones(key.colors, key.dithering))
        return BuiltWorld(key, art, BackdropPainter(art, key.block, key.scanline))
    }

    /**
     * [key]'s world built in [context], what [motion] needs prepared and the bitmaps of its frame at [step] made;
     * stopped between those once cancelled.
     */
    internal suspend fun build(
        key: BackdropKey,
        motion: BackdropMotion,
        step: Long,
        context: CoroutineContext,
    ): BuiltWorld =
        withContext(context) {
            val art = art(key.world, key.area, BackdropTones(key.colors, key.dithering))
            if (motion != BackdropMotion.Still) {
                ensureActive()
                art.prepare(motion)
            }
            ensureActive()
            val painter = BackdropPainter(art, key.block, key.scanline)
            ensureActive()
            painter.warm(art.frame(step, motion))
            BuiltWorld(key, art, painter)
        }

    companion object {
        val Background: BackdropBuilds = BackdropBuilds(Dispatchers.Default)
        val Now: BackdropBuilds = BackdropBuilds(null)
    }
}

/** How the [Backdrop]s in it build their worlds: [BackdropBuilds.Background] but in tests that look at them. */
val LocalBackdropBuilds: ProvidableCompositionLocal<BackdropBuilds> =
    staticCompositionLocalOf { BackdropBuilds.Background }

/** All a world's pictures depend on: the [world], its [area] and [block], the sky's [colors], [dithering], [scanline]. */
internal data class BackdropKey(
    val world: BackdropWorld,
    val area: BackdropArea,
    val block: Int,
    val colors: List<Color>,
    val dithering: Boolean,
    val scanline: Int?,
) {
    /** Whether a world built for [other] covers this one's place: its colours may differ, not its size. */
    fun fits(other: BackdropKey): Boolean = area == other.area && block == other.block

    companion object {
        /** The key for [width] × [height] screen pixels, each sky pixel [block] across. */
        fun of(
            world: BackdropWorld,
            width: Float,
            height: Float,
            block: Int,
            colors: List<Color>,
            dithering: Boolean,
            scanline: Int?,
        ): BackdropKey =
            BackdropKey(
                world,
                BackdropArea.of(ceil(width / block).toInt(), ceil(height / block).toInt()),
                block,
                colors,
                dithering,
                scanline,
            )
    }
}

/** A world built for [key]: its [art] and the bitmaps that draw it. */
internal class BuiltWorld(
    val key: BackdropKey,
    val art: WorldArt,
    private val painter: BackdropPainter,
) {
    /**
     * Its frame at [state]'s step with [motion], and with [animationsOn] the surprise asked for while it plays. A step
     * whose frame looks like the last one ([SameLook]) doesn't change it, so what draws it isn't drawn again.
     */
    fun frames(
        state: BackdropState,
        motion: BackdropMotion,
        animationsOn: Boolean,
    ): State<BackdropFrame> =
        derivedStateOf(SameLook) { art.frame(state.step, motion, state.surprise.takeIf { animationsOn }) }

    /** Draws [frame], one of its [frames]; [state] then has this world. */
    fun draw(
        scope: DrawScope,
        state: BackdropState,
        frame: BackdropFrame,
    ) {
        state.art = art
        painter.draw(scope, frame)
    }
}

/** Two frames of a world that look the same: the same pictures in the same places, its layers drifted as far. */
internal object SameLook : SnapshotMutationPolicy<BackdropFrame> {
    override fun equivalent(
        a: BackdropFrame,
        b: BackdropFrame,
    ): Boolean =
        a.shifts.contentEquals(b.shifts) &&
            a.pictures.size == b.pictures.size &&
            a.pictures.indices.all { i ->
                val one = a.pictures[i]
                val other = b.pictures[i]
                one.picture === other.picture && one.x == other.x && one.y == other.y && one.after == other.after
            }
}

/**
 * Draws a [WorldArt]'s frames, each of its pixels [BackdropArea.SCALE] sky pixels across and each sky pixel [block]
 * screen pixels. The layers are bitmaps made once in sky pixels, so the [scanline] darkens every other row of sky
 * pixels as [DitheredSky] does; the moving pictures once per picture (and row parity, with scanlines), keeping only
 * the [MAX_IMAGES] used last: a world with many poses doesn't hold a bitmap of each. Made where the world is built,
 * then used on the main thread only.
 */
internal class BackdropPainter(
    private val art: WorldArt,
    private val block: Int,
    private val scanline: Int?,
) {
    // Uploaded ahead, from the thread that made them.
    private val layers = art.layers.map { bitmap(it.picture, it.y).apply { prepareToDraw() } }
    private val images =
        object : LinkedHashMap<Pair<Picture, Int>, ImageBitmap>(MAX_IMAGES, LOAD_FACTOR, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Pair<Picture, Int>, ImageBitmap>?) =
                size > MAX_IMAGES
        }

    fun draw(
        scope: DrawScope,
        frame: BackdropFrame,
    ) {
        pictures(scope, frame, BackdropLayer.BEFORE_ALL)
        art.layers.forEachIndexed { index, layer ->
            val image = layers[index]
            val shift = frame.shifts[index]
            image(scope, image, shift, layer.y, layer.picture)
            if (shift != 0) image(scope, image, shift - art.area.width, layer.y, layer.picture)
            pictures(scope, frame, index)
        }
    }

    /** Makes the bitmaps of [frame]'s moving pictures, so its first draw doesn't. */
    fun warm(frame: BackdropFrame) = frame.pictures.forEach { image(it) }

    private fun pictures(
        scope: DrawScope,
        frame: BackdropFrame,
        after: Int,
    ) = frame.pictures.forEach { placed ->
        if (placed.after == after) image(scope, image(placed), placed.x, placed.y, placed.picture)
    }

    // Without scanlines a picture looks the same on every row.
    private fun image(placed: PlacedPicture): ImageBitmap =
        images.getOrPut(placed.picture to if (scanline != null) placed.y and 1 else 0) {
            bitmap(placed.picture, placed.y)
        }

    private val unit = block * BackdropArea.SCALE

    private fun image(
        scope: DrawScope,
        image: ImageBitmap,
        x: Int,
        y: Int,
        picture: Picture,
    ) = scope.drawImage(
        image,
        dstOffset = IntOffset(x * unit, y * unit),
        dstSize = IntSize(picture.width * unit, picture.height * unit),
        filterQuality = FilterQuality.None,
    )

    /** [picture] as a bitmap in sky pixels with its top on the world's row [y], for the scanlines. */
    private fun bitmap(
        picture: Picture,
        y: Int,
    ): ImageBitmap {
        val scale = BackdropArea.SCALE
        val width = picture.width * scale
        val height = picture.height * scale
        val pixels =
            IntArray(width * height) { i ->
                val row = i / width
                lined(picture[i % width / scale, row / scale], y * scale + row, scanline)
            }
        return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888).asImageBitmap()
    }

    private companion object {
        /** Enough for every moving picture of a frame or two, so a step never makes its bitmaps again. */
        const val MAX_IMAGES = 96
        const val LOAD_FACTOR = 0.75f
    }
}

/** [argb] on sky row [y], under the [scanline] on the even rows; clear pixels stay clear. */
private fun lined(
    argb: Int,
    y: Int,
    scanline: Int?,
): Int = if (scanline != null && y % 2 == 0 && argb != 0) Dither.blend(argb, scanline) else argb

/** The worlds as one full-size image over the sky, for the wallpaper: pixel for pixel what home shows still. */
internal object BackdropImage {
    /**
     * Paints [world]'s still picture over [pixels], [width] × [height] screen pixels of the sky [colors] with one sky
     * pixel per [block] × [block], as [Dither.skyPixels] makes them, with the [scanline] on every other row of them.
     */
    fun paint(
        pixels: IntArray,
        width: Int,
        height: Int,
        block: Int,
        world: BackdropWorld,
        colors: List<Color>,
        dithering: Boolean,
        scanline: Int?,
    ) {
        val area = BackdropArea.of((width + block - 1) / block, (height + block - 1) / block)
        val art = BackdropWorlds.art(world, area, BackdropTones(colors, dithering))
        val still = art.compose(art.frame(0, BackdropMotion.Still))
        val unit = block * BackdropArea.SCALE
        for (y in 0 until height) {
            for (x in 0 until width) {
                val argb = still[x / unit, y / unit]
                if (argb != 0) pixels[y * width + x] = lined(argb, y / block, scanline)
            }
        }
    }
}
