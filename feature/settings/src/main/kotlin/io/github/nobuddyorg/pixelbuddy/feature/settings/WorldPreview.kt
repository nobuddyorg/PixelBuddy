package io.github.nobuddyorg.pixelbuddy.feature.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Backdrop
import io.github.nobuddyorg.pixelbuddy.core.data.settings.MovingSkyMode
import io.github.nobuddyorg.pixelbuddy.core.data.settings.MovingSkySpeed
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import io.github.nobuddyorg.pixelbuddy.core.data.sky.SkyPhase
import io.github.nobuddyorg.pixelbuddy.core.designsystem.BackdropState
import io.github.nobuddyorg.pixelbuddy.core.designsystem.BackgroundVeil
import io.github.nobuddyorg.pixelbuddy.core.designsystem.DitheredSky
import io.github.nobuddyorg.pixelbuddy.core.designsystem.MovingSky
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyColors
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelText
import io.github.nobuddyorg.pixelbuddy.core.designsystem.SkyScene
import io.github.nobuddyorg.pixelbuddy.core.designsystem.SkyTime
import io.github.nobuddyorg.pixelbuddy.core.designsystem.Veil
import io.github.nobuddyorg.pixelbuddy.core.designsystem.Backdrop as BackdropView

/** The times of day a world's full preview shows it at (#337). */
internal enum class WorldTime(
    val phase: SkyPhase,
    val sky: SkyTime,
    val label: Int,
) {
    Day(SkyPhase.Day, SkyTime.Day, R.string.world_preview_day),
    Dusk(SkyPhase.Dusk, SkyTime.Dusk, R.string.world_preview_dusk),
    Night(SkyPhase.Night, SkyTime.Night, R.string.world_preview_night),
}

/**
 * [backdrop]'s world full size over the sky (#337), as home would show it with these [settings]: the sky of the time of
 * day chosen here, the moving sky over it while that is on (with the moon at night), the world moving as the moving sky
 * does, home's background strength, and a few app names faded over it to show how home reads. Above it the world's
 * name, Back, the time of day, "Show a surprise", which plays one of the world's rare surprises at once, and "Choose",
 * which makes it home's world and goes back to the cards. Back leaves it without choosing.
 */
@Composable
internal fun WorldPreview(
    backdrop: Backdrop,
    settings: Settings,
    onAction: (SettingsAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val world = backdrop.world ?: return
    val appearance = settings.appearance
    val close = { onAction(SettingsAction.PreviewWorld(null)) }
    BackHandler(onBack = close)
    var time by rememberSaveable { mutableStateOf(WorldTime.Day) }
    // Each time of day starts its world anew, so a surprise asked for doesn't carry over.
    val state = remember(time) { BackdropState() }
    var noSurprise by remember(time) { mutableStateOf(false) }
    val colors = time.phase.stops(appearance.darkNights).map { Color(it) }
    val worldOn = settings.world.enabled
    val name = stringResource(backdrop.label)
    var controlsHeight by remember { mutableStateOf(0) }
    val density = LocalDensity.current
    Box(modifier.fillMaxSize().background(PixelBuddyColors.Navy).semantics { paneTitle = name }) {
        DitheredSky(
            Modifier.fillMaxSize(),
            colors = colors,
            scanlines = appearance.scanlines,
            dithering = appearance.dithering,
        )
        val movingSky = appearance.movingSky
        if (worldOn && movingSky.mode != MovingSkyMode.Off) {
            val scene =
                remember(movingSky, time) {
                    SkyScene(
                        time = time.sky,
                        lively = movingSky.mode == MovingSkyMode.Lively,
                        slow = movingSky.speed == MovingSkySpeed.Slow,
                        clouds = movingSky.clouds,
                        nightSky = movingSky.nightSky,
                        birds = movingSky.birds,
                        ufo = movingSky.ufo,
                        // No weather of its own: the preview isn't today's sky.
                        weatherEffects = false,
                        seasons = movingSky.seasons,
                    )
                }
            MovingSky(
                scene = scene,
                modifier = Modifier.fillMaxSize(),
                // The moon below the controls.
                topInset = with(density) { controlsHeight.toDp() },
                colors = colors,
                scanlines = appearance.scanlines,
            )
        }
        BackdropView(
            appearance.sceneOf(world, worldOn),
            Modifier.fillMaxSize(),
            colors = colors,
            scanlines = appearance.scanlines,
            dithering = appearance.dithering,
            state = state,
        )
        BackgroundVeil(Modifier.fillMaxSize(), appearance.backgroundShare, Veil.colorOf(colors))
        AppNames()
        Column(
            Modifier
                .fillMaxWidth()
                .onSizeChanged { controlsHeight = it.height }
                .background(PixelBuddyColors.Navy.copy(alpha = CONTROLS_ALPHA))
                .safeDrawingPadding()
                .padding(horizontal = 24.dp, vertical = 8.dp),
        ) {
            TextButton(stringResource(R.string.action_back), close, color = TextColor, pointer = "◄")
            Title(name)
            ChoiceRow(
                label = stringResource(R.string.world_preview_time),
                options = WorldTime.entries,
                selected = time,
                text = { stringResource(it.label) },
                onSelect = { time = it },
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(stringResource(R.string.gesture_surprise), { noSurprise = !state.surprise() })
                if (backdrop == appearance.backdrop && !appearance.backdropOfTheDay) {
                    TextButton(stringResource(R.string.world_card_chosen), {}, enabled = false)
                } else {
                    TextButton(
                        stringResource(R.string.world_card_choose),
                        {
                            onAction(
                                SettingsAction.Update { it.copy(appearance = it.appearance.copy(backdrop = backdrop)) },
                            )
                            close()
                        },
                    )
                }
            }
            if (noSurprise) {
                BasicText(
                    stringResource(R.string.world_preview_no_surprise),
                    style = MutedStyle,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        }
    }
}

/**
 * A few app names on the left, faded, where home lists them: to show how home's text reads over the world. Only a
 * picture: TalkBack doesn't read them.
 */
@Composable
private fun AppNames() {
    val names = stringArrayResource(R.array.world_preview_apps)
    Column(
        verticalArrangement = Arrangement.spacedBy(APP_GAP),
        modifier =
            Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 24.dp, vertical = 32.dp)
                .clearAndSetSemantics {},
    ) {
        Spacer(Modifier.weight(1f))
        names.forEach { name ->
            BasicText(name, style = PixelText.body.copy(color = PixelText.body.color.copy(alpha = APP_ALPHA)))
        }
    }
}

/** How see-through the controls are over the sky: enough to read, little enough to see the sky behind. */
private const val CONTROLS_ALPHA = 0.82f

/** How faded the app names are: they only stand for home's. */
private const val APP_ALPHA = 0.7f
private val APP_GAP = 28.dp
