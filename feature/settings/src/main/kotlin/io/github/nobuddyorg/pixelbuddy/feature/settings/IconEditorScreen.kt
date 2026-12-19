package io.github.nobuddyorg.pixelbuddy.feature.settings

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.nobuddyorg.pixelbuddy.core.data.apps.LauncherApp
import io.github.nobuddyorg.pixelbuddy.core.data.icons.CustomIconStore
import io.github.nobuddyorg.pixelbuddy.core.data.icons.IconLayer
import io.github.nobuddyorg.pixelbuddy.core.data.icons.IconPack
import io.github.nobuddyorg.pixelbuddy.core.data.icons.IconPackSource
import io.github.nobuddyorg.pixelbuddy.core.data.icons.IconRepository
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CustomIconStyle
import io.github.nobuddyorg.pixelbuddy.core.data.settings.IconChoice
import io.github.nobuddyorg.pixelbuddy.core.data.settings.IconLook
import io.github.nobuddyorg.pixelbuddy.core.data.settings.NeonColours
import io.github.nobuddyorg.pixelbuddy.core.data.settings.NeonSetting
import io.github.nobuddyorg.pixelbuddy.core.data.settings.OriginalIconShape
import io.github.nobuddyorg.pixelbuddy.core.data.settings.PaletteChoice
import io.github.nobuddyorg.pixelbuddy.core.designsystem.BackgroundVeil
import io.github.nobuddyorg.pixelbuddy.core.designsystem.HomeBackground
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyColors
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyTheme
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelShapes
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.IconPreset
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.IconStyle
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/** Editing one app's icon (#14) instead of all icons. */
internal class AppIconContext(
    val app: LauncherApp,
    /** The style of all other icons, to compare with. */
    val global: IconStyle,
    /** The app has its own icon, so it can go back to the global style. */
    val hasOverride: Boolean,
    /** Imports the picture the user picked (blocking work off the main thread is up to the caller). */
    val importImage: suspend (Uri) -> CustomIconStore.ImportResult,
    val onResetToGlobal: () -> Unit,
    /** The icon pack of all other icons (#267), to compare with. */
    val globalPack: String? = null,
    /** Imports a pack's drawable (#267) like a picked picture: the pack and the drawable's name. */
    val importPackIcon: suspend (String, String) -> CustomIconStore.ImportResult = { _, _ ->
        CustomIconStore.ImportResult.Unreadable
    },
)

/**
 * The icon style editor (#13) with its state: [saved] is the stored icon, [onApply] stores a new one. Leaving with
 * unsaved changes asks first; [onLeave] goes back. Previews of [apps] come from [icons] (none without it). With
 * [forApp] it edits that app's own icon (#14): its source can be another layer or a picture from the photo picker, or
 * one picked from an icon pack. The installed icon [packs] (#267) are offered for the icons; none without it.
 */
@Composable
internal fun IconEditorRoute(
    saved: IconChoice,
    icons: IconRepository?,
    apps: List<LauncherApp>,
    onApply: (IconChoice) -> Unit,
    onLeave: () -> Unit,
    modifier: Modifier = Modifier,
    forApp: AppIconContext? = null,
    packs: IconPackSource? = null,
    ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    val apply by rememberUpdatedState(onApply)
    val editor =
        rememberSaveable(saver = IconStyleEditor.saver { apply(it) }) {
            IconStyleEditor(IconEditorState(saved)) { apply(it) }
        }
    val state by editor.state.collectAsStateWithLifecycle()
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }
    var importProblem by rememberSaveable { mutableStateOf<Int?>(null) }
    // The icon pack an app's icon is being picked from (#267), or null.
    var pickingFrom by rememberSaveable { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    DisposableEffect(icons) { onDispose { icons?.endPreview() } }
    val installed by produceState(emptyList<IconPack>(), packs) {
        value = packs?.let { withContext(ioDispatcher) { it.installed() } }.orEmpty()
    }
    val leave = { if (state.dirty) confirmDiscard = true else onLeave() }

    fun imported(result: CustomIconStore.ImportResult) {
        importProblem =
            when (result) {
                is CustomIconStore.ImportResult.Imported -> {
                    editor.useImage(result.name)
                    null
                }

                CustomIconStore.ImportResult.TooLarge -> {
                    R.string.icons_image_too_large
                }

                CustomIconStore.ImportResult.Unreadable -> {
                    R.string.icons_image_unreadable
                }

                CustomIconStore.ImportResult.Empty -> {
                    R.string.icons_image_empty
                }
            }
    }
    // The system photo picker: no permission, only the picked picture, read once.
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null && forApp != null) scope.launch { imported(forApp.importImage(uri)) }
        }

    BackHandler(
        onBack = {
            when {
                confirmDiscard -> confirmDiscard = false
                pickingFrom != null -> pickingFrom = null
                else -> leave()
            }
        },
    )
    val pack = pickingFrom
    if (forApp != null && packs != null && pack != null) {
        IconPackPicker(
            appLabel = forApp.app.label,
            component = forApp.app.component,
            packs = installed,
            pack = pack,
            source = packs,
            onPack = { pickingFrom = it },
            onPick = { from, drawable ->
                pickingFrom = null
                scope.launch { imported(forApp.importPackIcon(from, drawable)) }
            },
            onBack = { pickingFrom = null },
            modifier = modifier,
            ioDispatcher = ioDispatcher,
        )
        return
    }
    Box(modifier) {
        IconEditorScreen(
            state = state,
            apps = apps,
            icons = icons,
            forApp =
                forApp?.let {
                    AppIconUi(it.app, it.global, it.hasOverride, importProblem, it.globalPack)
                },
            packs = installed,
            onAction = { action ->
                when (action) {
                    is IconEditorAction.Choose -> {
                        editor.choose(action.preset)
                    }

                    is IconEditorAction.UsePack -> {
                        editor.usePack(action.pack)
                    }

                    IconEditorAction.PickFromPack -> {
                        importProblem = null
                        // The pack the icon comes from now, else the first one.
                        val current = state.draft.style.iconPack ?: forApp?.globalPack
                        pickingFrom = installed.firstOrNull { it.packageName == current }?.packageName
                            ?: installed.firstOrNull()?.packageName
                    }

                    is IconEditorAction.Edit -> {
                        editor.edit(action.change)
                    }

                    is IconEditorAction.UseLayer -> {
                        importProblem = null
                        editor.useLayer(action.layer)
                    }

                    IconEditorAction.PickImage -> {
                        importProblem = null
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }

                    IconEditorAction.Apply -> {
                        editor.apply()
                    }

                    IconEditorAction.Reset -> {
                        importProblem = null
                        editor.reset()
                    }

                    IconEditorAction.ResetToGlobal -> {
                        forApp?.onResetToGlobal?.invoke()
                        onLeave()
                    }

                    IconEditorAction.Back -> {
                        leave()
                    }
                }
            },
            // Behind the question, only its backdrop for TalkBack (#277).
            modifier = if (confirmDiscard) Modifier.clearAndSetSemantics {} else Modifier,
        )
        if (confirmDiscard) {
            DiscardDialog(
                onDiscard = {
                    confirmDiscard = false
                    onLeave()
                },
                onKeep = { confirmDiscard = false },
            )
        }
    }
}

/** Something the user did in the icon editor. */
sealed interface IconEditorAction {
    data class Choose(
        val preset: IconPreset,
    ) : IconEditorAction

    class Edit(
        val change: (CustomIconStyle) -> CustomIconStyle,
    ) : IconEditorAction

    data class UseLayer(
        val layer: IconLayer,
    ) : IconEditorAction

    /** Opens the photo picker for a picture of the app's own. */
    data object PickImage : IconEditorAction

    /** Draws the icons from this icon pack (#267), or the apps' own ones for null. */
    data class UsePack(
        val pack: String?,
    ) : IconEditorAction

    /** Opens the icons of the installed icon packs, to pick one as the app's own (#267). */
    data object PickFromPack : IconEditorAction

    data object Apply : IconEditorAction

    data object Reset : IconEditorAction

    /** Removes the app's own icon. */
    data object ResetToGlobal : IconEditorAction

    data object Back : IconEditorAction
}

/** How many of the user's apps the preview shows (favorites first), and the preset cards. */
internal const val PREVIEW_APPS = 8
private const val CARD_APPS = 3

/** One app's icon in the editor: [problem] says why the last picture couldn't be used. */
internal data class AppIconUi(
    val app: LauncherApp,
    val global: IconStyle,
    val hasOverride: Boolean,
    val problem: Int? = null,
    /** The icon pack of all other icons (#267). */
    val globalPack: String? = null,
)

/** The icon style editor; stateless. The installed icon [packs] (#267) can be chosen. */
@Composable
internal fun IconEditorScreen(
    state: IconEditorState,
    apps: List<LauncherApp>,
    icons: IconRepository?,
    onAction: (IconEditorAction) -> Unit,
    modifier: Modifier = Modifier,
    forApp: AppIconUi? = null,
    packs: List<IconPack> = emptyList(),
) {
    val choice = state.draft
    val draft = choice.style
    val look = IconLook(draft.style, choice.layer, choice.image, draft.iconPack)
    val style = draft.style
    val custom = draft.custom ?: CustomIconStyle.from(style)
    val edit: ((CustomIconStyle) -> CustomIconStyle) -> Unit = { onAction(IconEditorAction.Edit(it)) }
    var originals by rememberSaveable { mutableStateOf(false) }
    var holding by remember { mutableStateOf(false) }

    SettingsFrame(modifier) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            TextButton(
                stringResource(R.string.action_back),
                { onAction(IconEditorAction.Back) },
                color = TextColor,
                pointer = "◄",
            )
            Title(
                if (forApp == null) {
                    stringResource(R.string.settings_icons)
                } else {
                    stringResource(R.string.icons_for_app, forApp.app.label)
                },
            )
            BasicText(
                iconStyleName(draft),
                style = BodyStyle.copy(color = PixelBuddyTheme.style.accent),
                modifier = Modifier.padding(top = 4.dp),
            )

            SectionHeader(stringResource(R.string.preview))
            val previewDescription =
                stringResource(if (originals || holding) R.string.icons_preview_originals else R.string.icons_preview)
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .border(2.dp, PixelBuddyColors.TextMuted, PixelShapes.large)
                        .pointerInput(Unit) {
                            // Touch and hold: the originals, as long as the finger stays down.
                            detectTapGestures(
                                onPress = {
                                    holding = true
                                    tryAwaitRelease()
                                    holding = false
                                },
                            )
                        }.clearAndSetSemantics { contentDescription = previewDescription },
            ) {
                HomeBackground(Modifier.matchParentSize())
                BackgroundVeil(Modifier.matchParentSize())
                if (forApp == null) {
                    IconGrid(apps.take(PREVIEW_APPS), icons, look, originals || holding, Modifier.padding(16.dp))
                } else {
                    Comparison(forApp, icons, look, originals || holding, Modifier.padding(16.dp))
                }
            }
            ToggleRow(
                title = stringResource(R.string.icons_show_originals),
                subtitle = stringResource(R.string.icons_show_originals_summary),
                checked = originals,
                onChange = { originals = it },
            )

            SectionHeader(stringResource(R.string.icons_presets))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(IconPreset.entries) { preset ->
                    PresetCard(
                        preset = preset,
                        selected = draft.custom == null && draft.basePreset == preset,
                        apps = apps.take(CARD_APPS),
                        icons = icons,
                        onClick = { onAction(IconEditorAction.Choose(preset)) },
                        pack = draft.iconPack,
                    )
                }
            }

            if (forApp != null) {
                SectionHeader(stringResource(R.string.icons_source))
                ChoiceRow(
                    label = stringResource(R.string.icons_source_label),
                    options = IconSource.entries,
                    selected = IconSource.of(choice),
                    text = { stringResource(it.label) },
                    onSelect = { source ->
                        onAction(source.layer?.let { IconEditorAction.UseLayer(it) } ?: IconEditorAction.PickImage)
                    },
                )
                forApp.problem?.let {
                    BasicText(
                        stringResource(it),
                        style = MutedStyle,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
                if (choice.image != null) {
                    TextButton(
                        stringResource(R.string.icons_image_choose_other),
                        { onAction(IconEditorAction.PickImage) },
                    )
                }
                if (packs.isNotEmpty()) {
                    TextButton(
                        stringResource(R.string.icons_pick_from_pack),
                        { onAction(IconEditorAction.PickFromPack) },
                    )
                }
            }

            SectionHeader(stringResource(R.string.icons_adjust))
            val kind = IconKind.of(custom)
            ChoiceRow(
                label = stringResource(R.string.icons_kind),
                options = IconKind.entries,
                selected = kind,
                text = { stringResource(it.label) },
                onSelect = { chosen ->
                    when {
                        // The original look has nothing to adjust: it is the preset, and leaving it starts from one.
                        chosen == IconKind.Original -> {
                            onAction(IconEditorAction.Choose(IconPreset.Original))
                        }

                        kind == IconKind.Original && chosen == IconKind.Neon -> {
                            onAction(IconEditorAction.Choose(IconPreset.NeonLines))
                        }

                        kind == IconKind.Original -> {
                            onAction(IconEditorAction.Choose(IconPreset.Default))
                        }

                        else -> {
                            edit { it.copy(neon = if (chosen == IconKind.Neon) it.neon ?: NeonSetting() else null) }
                        }
                    }
                },
            )
            val neon = custom.neon
            if (kind == IconKind.Original) {
                BasicText(stringResource(R.string.icons_kind_original_summary), style = MutedStyle)
                ChoiceRow(
                    label = stringResource(R.string.icons_original_shape),
                    options = OriginalIconShape.entries,
                    selected = custom.originalShape,
                    text = { stringResource(it.label) },
                    onSelect = { shape -> edit { it.copy(originalShape = shape) } },
                )
                ToggleRow(
                    title = stringResource(R.string.icons_themed),
                    subtitle = stringResource(R.string.icons_themed_summary),
                    checked = custom.originalThemed,
                    onChange = { on -> edit { it.copy(originalThemed = on) } },
                )
            } else if (neon == null) {
                ChoiceRow(
                    label = stringResource(R.string.icons_grid),
                    options = IconStyle.GRIDS,
                    selected = style.grid,
                    text = { "$it" },
                    onSelect = { grid -> edit { it.copy(grid = grid) } },
                )
                ChoiceRow(
                    label = stringResource(R.string.icons_palette),
                    options = PaletteChoice.entries,
                    selected = custom.palette,
                    text = { stringResource(it.label) },
                    onSelect = { palette -> edit { it.copy(palette = palette) } },
                )
                custom.palette.colorRange?.let { range ->
                    val colors = custom.colors.coerceIn(range)
                    PixelSlider(
                        label = stringResource(R.string.icons_colors),
                        value = colors,
                        range = range,
                        valueText = "$colors",
                        onChange = { value -> edit { it.copy(colors = value) } },
                    )
                }
                val percent = (style.intensity * 10).roundToInt()
                PixelSlider(
                    label = stringResource(R.string.icons_intensity),
                    value = percent,
                    range = 0..10,
                    valueText = "${percent * 10} %",
                    onChange = { value -> edit { it.copy(intensity = value / 10f) } },
                )
                ToggleRow(
                    title = stringResource(R.string.dithering),
                    subtitle = stringResource(R.string.icons_dithering_summary),
                    checked = style.dithering,
                    onChange = { on -> edit { it.copy(dithering = on) } },
                )
                ToggleRow(
                    title = stringResource(R.string.icons_outline),
                    subtitle = stringResource(R.string.icons_outline_summary),
                    checked = style.outline,
                    onChange = { on -> edit { it.copy(outline = on) } },
                )
                ToggleRow(
                    title = stringResource(R.string.icons_masked),
                    subtitle = stringResource(R.string.icons_masked_summary),
                    checked = custom.masked,
                    onChange = { on -> edit { it.copy(masked = on) } },
                )
            } else {
                NeonControls(neon, style.grid, edit)
            }

            // Last: where the icons come from (#267) matters to few, how they look to all.
            PackSection(draft.iconPack, packs, onSelect = { onAction(IconEditorAction.UsePack(it)) })
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(
                stringResource(R.string.icons_apply),
                { onAction(IconEditorAction.Apply) },
                enabled = state.dirty,
            )
            TextButton(
                stringResource(R.string.icons_reset),
                { onAction(IconEditorAction.Reset) },
                color = TextColor,
                enabled = state.dirty,
            )
        }
        if (forApp?.hasOverride == true) {
            TextButton(stringResource(R.string.icons_reset_global), { onAction(IconEditorAction.ResetToGlobal) })
        }
    }
}

private val OriginalIconShape.label: Int
    get() =
        when (this) {
            OriginalIconShape.Phone -> R.string.original_shape_phone
            OriginalIconShape.Circle -> R.string.original_shape_circle
            OriginalIconShape.Squircle -> R.string.original_shape_squircle
            OriginalIconShape.Rounded -> R.string.original_shape_rounded
            OriginalIconShape.Square -> R.string.original_shape_square
        }

/** What the icons are: the apps' own, pixel art or neon outlines. */
private enum class IconKind(
    val label: Int,
) {
    Original(R.string.icons_kind_original),
    Pixels(R.string.icons_kind_pixels),
    Neon(R.string.icons_kind_neon),
    ;

    companion object {
        fun of(style: CustomIconStyle): IconKind =
            when {
                style.original -> Original
                style.neon != null -> Neon
                else -> Pixels
            }
    }
}

/** The neon outline options (#29); the grid only matters when pixelated. */
@Composable
private fun NeonControls(
    neon: NeonSetting,
    grid: Int,
    editStyle: ((CustomIconStyle) -> CustomIconStyle) -> Unit,
) {
    val edit: ((NeonSetting) -> NeonSetting) -> Unit = { change ->
        editStyle { it.copy(neon = change(it.neon ?: neon)) }
    }
    ChoiceRow(
        label = stringResource(R.string.icons_neon_colours),
        options = NeonColours.entries,
        selected = neon.colours,
        text = { stringResource(it.label) },
        onSelect = { colours -> edit { it.copy(colours = colours) } },
    )
    ToggleRow(
        title = stringResource(R.string.icons_neon_pixelated),
        subtitle = stringResource(R.string.icons_neon_pixelated_summary),
        checked = neon.pixelated,
        onChange = { on -> edit { it.copy(pixelated = on) } },
    )
    if (neon.pixelated) {
        ChoiceRow(
            label = stringResource(R.string.icons_grid),
            options = IconStyle.GRIDS,
            selected = grid,
            text = { "$it" },
            onSelect = { size -> editStyle { it.copy(grid = size) } },
        )
    } else {
        ToggleRow(
            title = stringResource(R.string.icons_neon_glow),
            subtitle = stringResource(R.string.icons_neon_glow_summary),
            checked = neon.glow,
            onChange = { on -> edit { it.copy(glow = on) } },
        )
    }
}

/** [apps] in rows of four, at home's icon size. */
@Composable
private fun IconGrid(
    apps: List<LauncherApp>,
    icons: IconRepository?,
    look: IconLook,
    originals: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp), modifier = modifier) {
        apps.chunked(4).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                row.forEach { app -> PreviewIcon(app, icons, look, originals, size = 48.dp) }
            }
        }
    }
}

/** One app in the style of all icons next to its own one, at home's icon size. */
@Composable
private fun Comparison(
    forApp: AppIconUi,
    icons: IconRepository?,
    look: IconLook,
    originals: Boolean,
    modifier: Modifier = Modifier,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(32.dp), modifier = modifier) {
        listOf(
            R.string.icons_compare_global to IconLook(forApp.global, pack = forApp.globalPack),
            R.string.icons_compare_app to look,
        ).forEach { (label, shown) ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                PreviewIcon(forApp.app, icons, shown, originals, size = 64.dp)
                Spacer(Modifier.height(8.dp))
                BasicText(stringResource(label), style = MutedStyle.copy(color = TextColor))
            }
        }
    }
}

/**
 * The icon pack the icons come from (#267): none (the apps' own icons) or one of the installed [packs]; a [pack] that
 * isn't installed any more stays listed until another is chosen.
 */
@Composable
private fun PackSection(
    pack: String?,
    packs: List<IconPack>,
    onSelect: (String?) -> Unit,
) {
    SectionHeader(stringResource(R.string.icons_pack))
    val names = packs.map { it.packageName }
    val options = listOf(null) + names + listOfNotNull(pack?.takeIf { it !in names })
    if (options.size > 1) {
        ChoiceRow(
            label = stringResource(R.string.icons_pack),
            options = options,
            selected = pack,
            text = { name ->
                when (name) {
                    null -> stringResource(R.string.icons_pack_none)
                    in names -> packs.first { it.packageName == name }.label
                    else -> stringResource(R.string.icons_pack_missing, name)
                }
            },
            onSelect = onSelect,
        )
        BasicText(stringResource(R.string.icons_pack_summary), style = MutedStyle)
    } else {
        BasicText(stringResource(R.string.icons_pack_none_installed), style = MutedStyle)
    }
}

@Composable
private fun PresetCard(
    preset: IconPreset,
    selected: Boolean,
    apps: List<LauncherApp>,
    icons: IconRepository?,
    onClick: () -> Unit,
    pack: String? = null,
) {
    val name = stringResource(preset.label)
    val color = if (selected) PixelBuddyTheme.style.accent else PixelBuddyColors.TextMuted
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier =
            Modifier
                .width(132.dp)
                .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
                .clearAndSetSemantics { contentDescription = name }
                .border(2.dp, color, PixelShapes.small)
                .padding(bottom = 8.dp),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth().height(56.dp)) {
            HomeBackground(Modifier.matchParentSize())
            BackgroundVeil(Modifier.matchParentSize())
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                apps.forEach { app ->
                    PreviewIcon(app, icons, IconLook(preset.style, pack = pack), original = false, size = 32.dp)
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        BasicText(name, style = BodyStyle.copy(color = if (selected) color else TextColor))
    }
}

/**
 * [app] as [look] says, or its [original] icon, rendered off the main thread. A new look cancels the render still
 * running for the old one; the old picture stays until the new one is ready.
 */
@Composable
internal fun PreviewIcon(
    app: LauncherApp,
    icons: IconRepository?,
    look: IconLook,
    original: Boolean,
    size: Dp,
) {
    val style = look.style
    val density = LocalDensity.current
    val densityDpi = LocalConfiguration.current.densityDpi
    // Whole physical pixels per icon pixel like on home; smooth neon icons at the exact size.
    val targetPx = with(density) { size.toPx() }
    val sidePx =
        if (style.smooth) maxOf(1, targetPx.roundToInt()) else maxOf(1, (targetPx / style.grid).toInt()) * style.grid
    val bitmap by produceState<ImageBitmap?>(null, icons, app.key, look, original, densityDpi, sidePx) {
        value =
            icons
                ?.let {
                    if (original) it.original(app, sidePx, densityDpi) else it.preview(app, look, densityDpi, sidePx)
                }?.asImageBitmap()
    }
    Box(Modifier.size(with(density) { sidePx.toDp() })) {
        bitmap?.let {
            Image(
                bitmap = it,
                contentDescription = null,
                filterQuality = if (original || style.smooth) FilterQuality.Low else FilterQuality.None,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun DiscardDialog(
    onDiscard: () -> Unit,
    onKeep: () -> Unit,
) = ConfirmDialog(
    title = stringResource(R.string.icons_discard_title),
    confirm = stringResource(R.string.icons_discard),
    cancel = stringResource(R.string.icons_keep),
    onConfirm = onDiscard,
    onCancel = onKeep,
)

private val NeonColours.label: Int
    get() =
        when (this) {
            NeonColours.Sampled -> R.string.neon_colours_sampled
            NeonColours.Sweep -> R.string.neon_colours_sweep
            NeonColours.Single -> R.string.neon_colours_single
        }

private val PaletteChoice.label: Int
    get() =
        when (this) {
            PaletteChoice.Adaptive -> R.string.palette_adaptive
            PaletteChoice.Original -> R.string.palette_original
            PaletteChoice.Retro16 -> R.string.palette_retro16
            PaletteChoice.Pocket -> R.string.palette_pocket
            PaletteChoice.Neon -> R.string.palette_neon
            PaletteChoice.Mono -> R.string.palette_mono
        }

/** Where an app's own icon comes from. */
internal enum class IconSource(
    val layer: IconLayer?,
    val label: Int,
) {
    Whole(IconLayer.Full, R.string.icons_source_full),
    Foreground(IconLayer.Foreground, R.string.icons_source_foreground),
    Monochrome(IconLayer.Monochrome, R.string.icons_source_monochrome),
    Picture(null, R.string.icons_source_picture),
    ;

    companion object {
        fun of(choice: IconChoice): IconSource =
            if (choice.image != null) Picture else entries.first { it.layer == choice.layer }
    }
}
