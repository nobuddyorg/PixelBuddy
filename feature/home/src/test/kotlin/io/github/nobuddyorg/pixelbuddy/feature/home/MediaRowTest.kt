package io.github.nobuddyorg.pixelbuddy.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.swipeWithVelocity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.nobuddyorg.pixelbuddy.core.data.media.MediaAction
import io.github.nobuddyorg.pixelbuddy.core.data.media.NowPlaying
import io.github.nobuddyorg.pixelbuddy.core.data.settings.MediaLook
import io.github.nobuddyorg.pixelbuddy.core.designsystem.BatteryState
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyColors
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.IconPreset
import io.github.nobuddyorg.pixelbuddy.core.testing.assertAccessible
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Locale
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-420dpi")
class MediaRowTest {
    @get:Rule
    val compose = createComposeRule()

    @get:Rule
    val folder = TemporaryFolder()

    private val playing =
        NowPlaying(
            packageName = "org.example.music",
            title = "Chiptune Sunrise",
            artist = "The Pixels",
            playing = true,
            canSkipPrevious = true,
            canSkipNext = true,
            art = null,
        )

    /** What TalkBack reads for [playing]. */
    private val track = "Chiptune Sunrise, The Pixels"

    /** Synthetic album art (no real covers in tests), pixelated like on home. */
    private fun art(): ImageBitmap {
        val cover = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888)
        Canvas(cover).drawPaint(
            Paint().apply {
                shader =
                    LinearGradient(
                        0f,
                        0f,
                        256f,
                        256f,
                        Color.rgb(255, 111, 174),
                        Color.rgb(79, 214, 232),
                        Shader.TileMode.CLAMP,
                    )
            },
        )
        return runBlocking {
            FakeIcons
                .repository(
                    folder.root,
                ).pixelate(cover, IconPreset.Default.style)
                .asImageBitmap()
        }
    }

    private fun show(
        nowPlaying: NowPlaying = playing,
        art: ImageBitmap? = null,
        onAction: (MediaAction) -> Unit = {},
        onHide: () -> Unit = {},
        look: MediaLook = MediaLook(),
        below: Dp? = null,
    ) = compose.setContent {
        Column(Modifier.background(PixelBuddyColors.Navy).padding(32.dp)) {
            HomeHeader(LocalDateTime.of(2026, 11, 6, 21, 45), true, BatteryState(58, charging = false), {}, {})
            MediaRow(nowPlaying, art, onAction, onHide, Modifier.testTag(ROW), look = look, below = below)
        }
    }

    @Test
    fun `shows the track and controls it`() {
        val actions = mutableListOf<MediaAction>()
        show(onAction = { actions += it })

        compose.onNodeWithContentDescription("Chiptune Sunrise, The Pixels").assertIsDisplayed()
        compose.onNodeWithContentDescription("Pause").performClick()
        compose.onNodeWithContentDescription("Next").performClick()
        compose.onNodeWithContentDescription("Previous").performClick()

        assertEquals(listOf(MediaAction.PlayPause, MediaAction.Next, MediaAction.Previous), actions)
    }

    @Test
    fun `paused shows play, and skips only when the player offers them`() {
        show(playing.copy(playing = false, canSkipPrevious = false, canSkipNext = false))

        compose.onNodeWithContentDescription("Play").assertIsDisplayed()
        compose.onNodeWithContentDescription("Next").assertDoesNotExist()
        compose.onNodeWithContentDescription("Previous").assertDoesNotExist()
    }

    /** Drags the row sideways by [dx] px from the title's far side, so the finger stays on the screen. */
    private fun drag(
        dx: Float,
        description: String = track,
    ) = compose.onNodeWithContentDescription(description).performTouchInput {
        val start = Offset(if (dx < 0) right else left, centerY)
        swipe(start, start + Offset(dx, 0f), durationMillis = 300)
    }

    @Test
    fun `swiped aside either way, the row goes at once without touching the music, and something new shows again`() {
        val actions = mutableListOf<MediaAction>()
        var hidden = 0
        var nowPlaying by mutableStateOf(playing)
        compose.setContent { MediaRow(nowPlaying, null, onAction = { actions += it }, onHide = { hidden++ }) }

        drag(-500f)

        assertEquals(1, hidden)
        compose.onNodeWithContentDescription(track).assertDoesNotExist()
        compose.onNodeWithContentDescription("Pause").assertDoesNotExist()

        nowPlaying = playing.copy(title = "Next Level")
        compose.onNodeWithContentDescription("Next Level, The Pixels").assertIsDisplayed()
        drag(500f, "Next Level, The Pixels")

        assertEquals(2, hidden)
        compose.onNodeWithContentDescription("Next Level, The Pixels").assertDoesNotExist()
        assertEquals(emptyList<MediaAction>(), actions)
    }

    @Test
    fun `a quick flick hides it too`() {
        var hidden = 0
        show(onHide = { hidden++ })

        compose.onNodeWithContentDescription(track).performTouchInput {
            swipeWithVelocity(center, center - Offset(100f, 0f), endVelocity = 4000f)
        }

        assertEquals(1, hidden)
    }

    @Test
    fun `the row follows the finger and springs back when let go too early`() {
        val actions = mutableListOf<MediaAction>()
        var hidden = 0
        show(onAction = { actions += it }, onHide = { hidden++ })
        val rest = compose.onNodeWithContentDescription(track).getBoundsInRoot().left

        compose.onNodeWithContentDescription(track).performTouchInput {
            down(center)
            repeat(3) { moveBy(Offset(-60f, 0f), delayMillis = 100) }
        }
        // Past the touch slop it follows the finger, short of a third of its width.
        val held = compose.onNodeWithContentDescription(track).getBoundsInRoot().left
        assertTrue(held < rest - 40.dp, "the row moves with the finger: $held, at rest $rest")

        // The finger rests, then lifts: no flick.
        compose.onNodeWithContentDescription(track).performTouchInput {
            moveBy(Offset.Zero, delayMillis = 200)
            up()
        }

        assertEquals(0, hidden)
        assertEquals(rest, compose.onNodeWithContentDescription(track).getBoundsInRoot().left)
        compose.onNodeWithContentDescription("Pause").performClick()
        assertEquals(listOf(MediaAction.PlayPause), actions)
    }

    @Test
    fun `dragged far out and flicked back, it stays`() {
        var hidden = 0
        show(onHide = { hidden++ })
        val rest = compose.onNodeWithContentDescription(track).getBoundsInRoot().left

        compose.onNodeWithContentDescription(track).performTouchInput {
            down(Offset(right, centerY))
            // Well past a third of the width, slowly.
            repeat(3) { moveBy(Offset(-200f, 0f), delayMillis = 100) }
            // A quick flick back, let go while still past it.
            repeat(3) { moveBy(Offset(50f, 0f), delayMillis = 10) }
            up()
        }

        assertEquals(0, hidden)
        assertEquals(rest, compose.onNodeWithContentDescription(track).getBoundsInRoot().left)
    }

    @Test
    fun `swipes up and down are left to home`() {
        val actions = mutableListOf<MediaAction>()
        var hidden = 0
        show(onAction = { actions += it }, onHide = { hidden++ })

        compose.onNodeWithContentDescription(track).performTouchInput { swipeUp() }
        compose.onNodeWithContentDescription(track).performTouchInput { swipeDown() }

        assertEquals(emptyList<MediaAction>(), actions)
        assertEquals(0, hidden)
        compose.onNodeWithContentDescription(track).assertIsDisplayed()
    }

    @Test
    fun `a long press beside the buttons opens its settings, not home's, and also for TalkBack`() {
        val actions = mutableListOf<MediaAction>()
        var settings = 0
        var home = 0
        compose.setContent {
            // Home's own long press opens the settings' main page.
            Column(
                Modifier
                    .background(PixelBuddyColors.Navy)
                    .padding(32.dp)
                    .pointerInput(Unit) { detectTapGestures(onLongPress = { home++ }) },
            ) {
                HomeHeader(LocalDateTime.of(2026, 11, 6, 21, 45), true, BatteryState(58, charging = false), {}, {})
                MediaRow(playing, null, { actions += it }, {}, onLongClick = { settings++ })
            }
        }

        compose.onNodeWithContentDescription(track).performTouchInput { longClick() }
        assertEquals(1, settings)
        assertEquals(0, home)

        // The buttons keep their touches: held, the button still plays or pauses as before.
        compose.onNodeWithContentDescription("Pause").performTouchInput { longClick() }
        assertEquals(1, settings)
        assertEquals(0, home)
        assertEquals(listOf<MediaAction>(MediaAction.PlayPause), actions)

        val action =
            compose
                .onNodeWithContentDescription(
                    track,
                ).fetchSemanticsNode()
                .config[SemanticsActions.OnLongClick]
        assertEquals("Open its settings", action.label)
        compose.runOnUiThread { action.action?.invoke() }
        assertEquals(2, settings)
    }

    @Test
    fun `its long press is felt like the clock's above it`() {
        val felt = mutableListOf<HapticFeedbackType>()
        val haptics =
            object : HapticFeedback {
                override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
                    felt += hapticFeedbackType
                }
            }
        compose.setContent {
            CompositionLocalProvider(LocalHapticFeedback provides haptics) {
                Column(Modifier.background(PixelBuddyColors.Navy).padding(32.dp)) {
                    HomeHeader(
                        LocalDateTime.of(2026, 11, 6, 21, 45),
                        true,
                        BatteryState(58, charging = false),
                        {},
                        {},
                        onClockLongClick = {},
                    )
                    MediaRow(playing, null, {}, {}, onLongClick = {})
                }
            }
        }

        compose.onNodeWithContentDescription("21:45").performTouchInput { longClick() }
        compose.onNodeWithContentDescription(track).performTouchInput { longClick() }

        assertEquals(listOf(HapticFeedbackType.LongPress, HapticFeedbackType.LongPress), felt)
    }

    @Test
    fun `with a long press, swipes still hide it or reach home`() {
        var hidden = 0
        var settings = 0
        var homeDrags = 0
        compose.setContent {
            // Home's swipes up and down, which don't wait for a press nobody took.
            Column(
                Modifier
                    .background(PixelBuddyColors.Navy)
                    .padding(32.dp)
                    .pointerInput(Unit) { detectVerticalDragGestures(onDragEnd = { homeDrags++ }) { _, _ -> } },
            ) {
                MediaRow(playing, null, {}, { hidden++ }, onLongClick = { settings++ })
            }
        }

        compose.onNodeWithContentDescription(track).performTouchInput { swipeUp() }
        assertEquals(1, homeDrags)
        compose.onNodeWithContentDescription(track).assertIsDisplayed()
        drag(-500f)

        assertEquals(1, hidden)
        assertEquals(0, settings)
    }

    @Test
    fun `TalkBack can hide it`() {
        val actions = mutableListOf<MediaAction>()
        var hidden = 0
        show(onAction = { actions += it }, onHide = { hidden++ })

        val hide =
            compose
                .onNodeWithContentDescription(track)
                .fetchSemanticsNode()
                .config[SemanticsActions.CustomActions]
                .single()
        assertEquals("Hide", hide.label)
        compose.runOnUiThread { hide.action() }

        assertEquals(1, hidden)
        assertEquals(emptyList<MediaAction>(), actions)
        compose.onNodeWithContentDescription(track).assertDoesNotExist()
    }

    @Test
    fun `screenshot media row swiped aside`() {
        show(art = art())

        compose.onNodeWithContentDescription(track).performTouchInput {
            down(center)
            // Short of the threshold, so it doesn't hide on the way; the cover half off the left edge.
            repeat(2) { moveBy(Offset(-90f, 0f), delayMillis = 100) }
        }

        compose.onRoot().captureRoboImage("HomeHeader_media_swiping.png")
        compose.onNodeWithContentDescription(track).performTouchInput { cancel() }
    }

    @Test
    fun `the player is accessible`() {
        show(art = art())

        compose.assertAccessible(48 * compose.density.density)
    }

    @Test
    fun `screenshot media row`() {
        show(art = art())

        compose.onRoot().captureRoboImage("HomeHeader_media.png")
    }

    @Test
    fun `the art, the buttons and the space above and below follow the look, the spaces as they show`() {
        show(art = art(), look = MediaLook(artDp = 64, buttonDp = 36, gapTopDp = 20, gapBottomDp = 10), below = 0.dp)

        val cover = compose.onNodeWithTag(MEDIA_ART_TAG).getBoundsInRoot()
        assertAbout(64.dp, cover.right - cover.left)
        assertAbout(64.dp, cover.bottom - cover.top)
        // A symbol 36 dp high gets a touch target 12 dp larger than itself.
        val pause = compose.onNodeWithContentDescription("Pause").getBoundsInRoot()
        assertAbout(48.dp, pause.right - pause.left)
        assertAbout(48.dp, pause.bottom - pause.top)
        // From the date's letters to the cover, and from the cover to the row's end: nothing else follows here.
        assertAbout(20.dp, cover.top - dateBaseline())
        assertAbout(10.dp, compose.onNodeWithTag(ROW).getBoundsInRoot().bottom - cover.bottom)
    }

    @Test
    fun `at 0 the cover touches the date's letters, and the buttons keep their touch targets past the row`() {
        val actions = mutableListOf<MediaAction>()
        show(art = art(), onAction = { actions += it }, look = MediaLook(gapTopDp = 0, gapBottomDp = 0), below = 0.dp)

        val cover = compose.onNodeWithTag(MEDIA_ART_TAG).getBoundsInRoot()
        assertAbout(0.dp, cover.top - dateBaseline())
        // The row ends where the cover does; the 48 dp button reaches 4 dp past it, and is tapped there.
        val row = compose.onNodeWithTag(ROW).getBoundsInRoot()
        assertAbout(0.dp, row.bottom - cover.bottom)
        val pause = compose.onNodeWithContentDescription("Pause")
        assertAbout(48.dp, pause.getBoundsInRoot().bottom - pause.getBoundsInRoot().top)
        pause.performTouchInput { click(Offset(centerX, height - 2f)) }
        assertEquals(listOf(MediaAction.PlayPause), actions)
    }

    /** Where the date's letters stand, in the root. */
    private fun dateBaseline(): Dp {
        val date =
            compose.onNodeWithText(
                HeaderFormat.date(LocalDate.of(2026, 11, 6), Locale.US),
                useUnmergedTree = true,
            )
        val results = mutableListOf<TextLayoutResult>()
        date
            .fetchSemanticsNode()
            .config[SemanticsActions.GetTextLayoutResult]
            .action
            ?.invoke(results)
        return date.getBoundsInRoot().top + with(compose.density) { results.single().lastBaseline.toDp() }
    }

    /** Within a screen pixel: bounds are whole pixels. */
    private fun assertAbout(
        expected: Dp,
        actual: Dp,
    ) = assertTrue(abs((expected - actual).value) < 1f, "$actual instead of $expected")

    @Test
    fun `screenshot media row with its own sizes`() {
        show(art = art(), look = MediaLook(artDp = 56, buttonDp = 27, textSp = 17, gapTopDp = 24))

        compose.onRoot().captureRoboImage("HomeHeader_media_look.png")
    }

    private companion object {
        const val ROW = "media-row"
    }
}
