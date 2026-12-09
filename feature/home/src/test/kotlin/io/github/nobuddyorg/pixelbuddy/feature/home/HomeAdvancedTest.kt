package io.github.nobuddyorg.pixelbuddy.feature.home

import android.content.ComponentName
import android.graphics.Rect
import android.os.Bundle
import android.os.UserHandle
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppRepository
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppSorter
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppSource
import io.github.nobuddyorg.pixelbuddy.core.data.apps.HomeApps
import io.github.nobuddyorg.pixelbuddy.core.data.media.NowPlaying
import io.github.nobuddyorg.pixelbuddy.core.data.settings.AdvancedLook
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Appearance
import io.github.nobuddyorg.pixelbuddy.core.data.settings.HomeLook
import io.github.nobuddyorg.pixelbuddy.core.data.settings.MediaLook
import io.github.nobuddyorg.pixelbuddy.core.data.settings.RailSize
import io.github.nobuddyorg.pixelbuddy.core.data.settings.SettingsRepository
import io.github.nobuddyorg.pixelbuddy.core.data.settings.TextColour
import io.github.nobuddyorg.pixelbuddy.core.designsystem.BatteryState
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyStyle
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyTheme
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.IconPreset
import io.github.nobuddyorg.pixelbuddy.core.testing.S24
import io.github.nobuddyorg.pixelbuddy.core.testing.launcherApp
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDateTime
import java.util.Locale
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import androidx.compose.ui.geometry.Rect as BoundsRect

/** Exact sizes, spacing and colours on home (#110). */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-420dpi")
class HomeAdvancedTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val folder = TemporaryFolder()

    private val icons by lazy { FakeIcons.repository(folder.root) }

    private val apps =
        AppSorter(
            Locale.GERMANY,
        ).sort(
            listOf(
                launcherApp("Maps"),
                launcherApp("Signal"),
                launcherApp("Firefox"),
                launcherApp("Bahn"),
                launcherApp("Mail"),
            ),
        )
    private val favorites =
        listOf("Maps", "Signal", "Firefox").map { label ->
            apps.first { it.app.label == label }.app
        }
    private val now = LocalDateTime.of(2026, 11, 6, 21, 45)

    /** Margins and gaps that differ from every default. */
    private val layout =
        HomeLayout(sideMargin = 12.dp, rowGap = 20.dp, iconGap = 4.dp, headerTop = 64.dp, headerBottom = 0.dp)

    private fun show(
        layout: HomeLayout = HomeLayout(),
        style: PixelBuddyStyle = PixelBuddyStyle(),
        iconSize: Dp = 48.dp,
        clockHeight: Dp = 72.dp,
        is24Hour: Boolean = true,
        nowPlaying: NowPlaying? = null,
        mediaLook: MediaLook = MediaLook(),
        clockGap: Dp? = null,
    ) = compose.setContent {
        PixelBuddyTheme(style) {
            HomeScreen(
                home = HomeApps(favorites, apps),
                onAppClick = { _, _ -> },
                onAppAction = {},
                onOpenSettings = {},
                header = {
                    HeaderLines {
                        HomeHeader(
                            now,
                            is24Hour,
                            BatteryState(58, charging = false),
                            {},
                            {},
                            clockHeight = clockHeight,
                            clockGap = clockGap,
                        )
                        nowPlaying?.let {
                            MediaRow(it, cover, {}, {}, look = mediaLook, below = layout.aboveFirstIcon(iconSize))
                        }
                    }
                },
                icon = { app -> AppIcon(app, icons, IconPreset.Default.style, size = iconSize) },
                layout = layout,
            )
        }
    }

    private fun bounds(node: SemanticsNodeInteraction): BoundsRect = node.fetchSemanticsNode().boundsInRoot

    private fun row(label: String) = bounds(compose.onAllNodesWithContentDescription(label)[0])

    private fun name(label: String) = bounds(compose.onNodeWithText(label, useUnmergedTree = true))

    private fun clock() = bounds(compose.onNodeWithContentDescription("21:45", useUnmergedTree = true))

    private val locale: Locale get() = compose.activity.resources.configuration.locales[0]

    /** The date's 48 dp touch target, the last line of the header. */
    private fun date() = bounds(compose.onNodeWithText(HeaderFormat.date(now.toLocalDate(), locale)))

    /** How big a pixel icon of [size] really is: a whole number of screen pixels per icon pixel. */
    private fun icon(size: Dp = 48.dp): Dp {
        val density = compose.density.density
        return (iconSidePx(size.value * density, IconPreset.Default.style) / density).dp
    }

    private fun assertDp(
        expected: Dp,
        actualPx: Float,
        what: String,
    ) {
        val px = expected.value * compose.density.density
        assertTrue(abs(px - actualPx) <= 1.5f, "$what: ${actualPx / compose.density.density} dp, not $expected")
    }

    @Test
    fun `without exact values home keeps its margins and gaps`() {
        assertEquals(HomeLayout(), HomeLook().layout())
        show()

        assertDp(32.dp, clock().left, "clock left")
        assertDp(32.dp, clock().top, "clock top")
        assertDp(32.dp, row("Maps").left, "row left")
        // 48 dp icons, 8 dp between them.
        assertDp(icon() + 8.dp, row("Signal").top - row("Maps").top, "row step")
        assertDp(icon() + 16.dp, name("Maps").left - row("Maps").left, "name left")
    }

    @Test
    fun `margins and gaps follow the layout on the favorites`() {
        show(layout)

        assertDp(12.dp, clock().left, "clock left")
        assertDp(64.dp, clock().top, "clock top")
        assertDp(12.dp, row("Maps").left, "row left")
        assertDp(icon() + 20.dp, row("Signal").top - row("Maps").top, "row step")
        assertDp(icon() + 20.dp, row("Maps").height, "row height")
        assertDp(icon() + 4.dp, name("Maps").left - row("Maps").left, "name left")
        // No space below the header: the list's own 8 dp, then half the row gap above the first icon.
        assertDp(8.dp, row("Maps").top - date().bottom, "below the header")
    }

    @Test
    fun `the list of all apps and the search line up with the favorites`() {
        show(layout)

        compose.onNodeWithContentDescription("Alphabet").performTouchInput {
            click(Offset(centerX, (Rail.KEYS.indexOf("B") + 0.5f) * height / Rail.KEYS.size))
        }
        compose.onNodeWithText("◄ BACK").assertIsDisplayed()
        assertDp(12.dp, row("Bahn").left, "all apps left")
        assertDp(icon() + 4.dp, name("Bahn").left - row("Bahn").left, "all apps name")
        compose.onNodeWithText("◄ BACK").performClick()

        compose.onNodeWithText("▲ SEARCH").performClick()
        assertDp(12.dp, bounds(compose.onNode(hasSetTextAction())).left, "search field left")
        assertDp(12.dp, row("Bahn").left, "search result left")
        // In the same section, one under the other.
        assertDp(icon() + 20.dp, row("Maps").top - row("Mail").top, "search row step")
    }

    @Test
    fun `small icons without a gap keep a 48 dp touch target`() {
        show(HomeLayout(rowGap = 0.dp, iconGap = 4.dp), iconSize = 24.dp)

        compose.onAllNodesWithContentDescription("Maps")[0].assertHeightIsAtLeast(48.dp)
        assertDp(48.dp, row("Signal").top - row("Maps").top, "row step")
    }

    @Test
    fun `text and the clock take the theme's colours`() {
        val yellow = Color(TextColour.Yellow.argb)
        val pink = Color(TextColour.Pink.argb)
        show(style = PixelBuddyStyle(text = yellow, textMuted = pink, clock = Color.Cyan), is24Hour = false)

        assertEquals(yellow, colorOf("Maps"))
        assertEquals(yellow, colorOf(HeaderFormat.date(now.toLocalDate(), locale)))
        assertEquals(yellow, colorOf("▲ SEARCH"))
        assertEquals(pink, colorOf(HeaderFormat.amPm(now.toLocalTime(), locale)))
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp-320dpi")
    fun `the biggest clock stays on a narrow screen, AM and PM next to it`() {
        show(clockHeight = 128.dp, is24Hour = false)

        val screen = compose.onRoot().fetchSemanticsNode().boundsInRoot
        val clock = bounds(compose.onNodeWithContentDescription("9:45", useUnmergedTree = true))
        val amPm = name(HeaderFormat.amPm(now.toLocalTime(), locale))
        assertTrue(clock.left >= 32 * compose.density.density - 1, "clock starts at ${clock.left}")
        assertTrue(amPm.left >= clock.right, "AM/PM at ${amPm.left}, clock ends at ${clock.right}")
        assertTrue(amPm.right <= screen.right - 32 * compose.density.density + 1, "AM/PM ends at ${amPm.right}")
        // Smaller than asked for, so it fits.
        assertTrue(clock.height < 128 * compose.density.density)
    }

    private fun colorOf(text: String): Color {
        val results = mutableListOf<TextLayoutResult>()
        compose
            .onNodeWithText(text, useUnmergedTree = true)
            .fetchSemanticsNode()
            .config[SemanticsActions.GetTextLayoutResult]
            .action
            ?.invoke(results)
        return results
            .single()
            .layoutInput.style.color
    }

    // The route takes the exact values from the settings' appearance.

    private val storeJob = Job()

    @After
    fun closeSettings() = storeJob.cancel()

    private object Apps : AppSource {
        override fun loadApps() = listOf(launcherApp("Maps"), launcherApp("Signal"))

        override fun changes() = emptyFlow<Unit>()

        override fun start(
            component: ComponentName,
            user: UserHandle,
            sourceBounds: Rect?,
            options: Bundle?,
        ) = Unit

        override fun showDetails(
            component: ComponentName,
            user: UserHandle,
            sourceBounds: Rect?,
        ) = Unit

        override fun uninstall(
            packageName: String,
            user: UserHandle,
        ) = Unit

        override fun isRemoved(key: AppKey) = false
    }

    @Test
    fun `the route draws home with the exact values`() {
        val settings = SettingsRepository.create(File(folder.root, "settings.json"), TestIo + storeJob)
        runBlocking {
            settings.update {
                it.copy(
                    favorites = listOf(launcherApp("Maps").key, launcherApp("Signal").key),
                )
            }
        }
        val appearance =
            Appearance(
                advanced =
                    AdvancedLook(
                        iconDp = 64,
                        rowGapDp = 0,
                        sideMarginDp = 16,
                        clockHeightDp = 40,
                        headerTopDp = 24,
                    ),
            )
        compose.setContent {
            HomeRoute(AppRepository(Apps, settings, dispatcher = TestIo), settings, icons, onOpenSettings = {
            }, appearance = appearance)
        }
        compose.waitUntil { compose.onAllNodesWithContentDescription("Signal").fetchSemanticsNodes().isNotEmpty() }

        assertDp(icon(64.dp), row("Maps").height, "row with a 64 dp icon")
        assertDp(icon(64.dp), row("Signal").top - row("Maps").top, "row step")
        assertDp(16.dp, row("Maps").left, "row left")
        val clock = bounds(compose.onNode(isClock, useUnmergedTree = true))
        assertTrue(clock.height <= 40 * compose.density.density, "clock ${clock.height} px high")
        assertDp(16.dp, clock.left, "clock left")
        assertDp(24.dp, clock.top, "clock top")
    }

    @Test
    fun `the route sizes the alphabet and leaves out letters without apps as set`() {
        val settings = SettingsRepository.create(File(folder.root, "settings.json"), TestIo + storeJob)
        val appearance = Appearance(railSize = RailSize.Small, railOnlyLettersWithApps = true)
        compose.setContent {
            HomeRoute(AppRepository(Apps, settings, dispatcher = TestIo), settings, icons, onOpenSettings = {
            }, appearance = appearance)
        }

        fun rail() = compose.onNodeWithContentDescription("Alphabet").fetchSemanticsNode()

        fun actions() = rail().config[SemanticsActions.CustomActions].map { it.label }
        // Once the apps are there.
        compose.waitUntil { actions().size > 1 }

        // Maps and Signal: only ★, M and S.
        assertEquals(listOf("Favorites", "Apps with M", "Apps with S"), actions())
        // Small: 12 sp, 33 px on the S24, and as far apart.
        assertEquals(3 * 33f, rail().boundsInRoot.height, 1f)
    }

    /** The big clock: its description is the time. */
    private val isClock =
        SemanticsMatcher("is the clock") { node ->
            node.config.getOrElse(SemanticsProperties.ContentDescription) { emptyList() }.any {
                it.matches(Regex("\\d{1,2}:\\d{2}"))
            }
        }

    @Test
    fun `at 0 above and below the media controls touch the date's letters and the first favorite's icon`() {
        show(nowPlaying = playing, mediaLook = MediaLook(gapTopDp = 0, gapBottomDp = 0))

        val cover = bounds(compose.onNodeWithTag(MEDIA_ART_TAG))
        assertDp(0.dp, cover.top - dateBaseline(), "above the media controls")
        // The first row's touch target starts half the row gap above its icon.
        assertDp(0.dp, row("Maps").top + 4 * compose.density.density - cover.bottom, "below the media controls")
        compose.onRoot().captureRoboImage("HomeScreen_media_no_space.png")
    }

    @Test
    fun `the spaces around the media controls are as set, whatever the space above the favorites`() {
        show(layout, nowPlaying = playing, mediaLook = MediaLook(gapTopDp = 8, gapBottomDp = 16))

        val cover = bounds(compose.onNodeWithTag(MEDIA_ART_TAG))
        assertDp(8.dp, cover.top - dateBaseline(), "above the media controls")
        // This layout's row gap is 20 dp: 10 above the icon.
        assertDp(16.dp, row("Maps").top + 10 * compose.density.density - cover.bottom, "below the media controls")
    }

    @Test
    fun `at 0 below the clock the date's letters touch it`() {
        show(clockGap = 0.dp)
        assertDp(0.dp, dateCapTop() - clock().bottom, "below the clock")
    }

    @Test
    fun `the space below the clock counts from the clock to the top of the date's letters`() {
        show(clockGap = 20.dp)
        assertDp(20.dp, dateCapTop() - clock().bottom, "below the clock")
        // The date's touch target stays whole.
        assertDp(48.dp, date().height, "date touch target")
    }

    @Test
    fun `without a space below the clock the date's touch target is right under it, as before`() {
        show()
        assertDp(0.dp, date().top - clock().bottom, "below the clock")
    }

    /** The top of the date's first letter, px in the root. */
    private fun dateCapTop(): Float {
        val date = compose.onNodeWithText(HeaderFormat.date(now.toLocalDate(), locale), useUnmergedTree = true)
        val results = mutableListOf<TextLayoutResult>()
        date
            .fetchSemanticsNode()
            .config[SemanticsActions.GetTextLayoutResult]
            .action
            ?.invoke(results)
        return bounds(date).top +
            results
                .single()
                .getPathForRange(0, 1)
                .getBounds()
                .top
    }

    /** Where the date's letters stand, px in the root. */
    private fun dateBaseline(): Float {
        val date = compose.onNodeWithText(HeaderFormat.date(now.toLocalDate(), locale), useUnmergedTree = true)
        val results = mutableListOf<TextLayoutResult>()
        date
            .fetchSemanticsNode()
            .config[SemanticsActions.GetTextLayoutResult]
            .action
            ?.invoke(results)
        return bounds(date).top + results.single().lastBaseline
    }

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

    /** A plain cover, so the controls have one. */
    private val cover: ImageBitmap =
        ImageBitmap(8, 8).also { bitmap ->
            Canvas(bitmap).drawRect(0f, 0f, 8f, 8f, Paint().apply { color = Color(0xFFB0457A) })
        }

    // Screenshots

    @Test
    fun `screenshot home with the date right under the clock`() {
        show(clockGap = 0.dp, nowPlaying = playing, mediaLook = MediaLook(gapTopDp = 8, gapBottomDp = 8))
        compose.onRoot().captureRoboImage("HomeScreen_tight_header.png")
    }

    private fun showAdvanced() {
        show(
            layout =
                HomeLayout(
                    sideMargin = 20.dp,
                    rowGap = 16.dp,
                    iconGap = 24.dp,
                    headerTop = 48.dp,
                    headerBottom = 8.dp,
                ),
            style =
                PixelBuddyStyle(
                    textScale = 1.25f,
                    text = Color(TextColour.Cream.argb),
                    textMuted = Color(TextColour.Pink.argb),
                    clock = Color(TextColour.Cyan.argb),
                ),
            iconSize = 56.dp,
            clockHeight = 88.dp,
            is24Hour = false,
            nowPlaying = playing,
        )
    }

    @Test
    fun `screenshot home with exact values`() {
        showAdvanced()
        compose.onRoot().captureRoboImage("HomeScreen_advanced.png")
    }

    @Test
    @Config(qualifiers = "+de")
    fun `screenshot home with exact values in German`() {
        showAdvanced()
        compose.onRoot().captureRoboImage("HomeScreen_advanced_de.png")
    }

    @Test
    fun `screenshot the search with exact values`() {
        showAdvanced()
        compose.onNodeWithText("▲ SEARCH").performClick()
        compose.onRoot().captureRoboImage("HomeScreen_advanced_search.png")
    }
}
