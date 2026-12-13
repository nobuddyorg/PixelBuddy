package io.github.nobuddyorg.pixelbuddy.feature.settings

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.maxLengthTrim
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import io.github.nobuddyorg.pixelbuddy.core.data.settings.PetKind
import io.github.nobuddyorg.pixelbuddy.core.data.settings.PetSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.PetSkin
import io.github.nobuddyorg.pixelbuddy.core.data.world.FindKind
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PetAnimation
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PetColors
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PetFrame
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PetLook
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PetMood
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyTheme
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelFieldFrame
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelPet
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelShapes
import io.github.nobuddyorg.pixelbuddy.core.designsystem.shortDuration
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

/**
 * The pixel pet (#94), a section of the pixel world's page, after the moving sky: off until chosen, then its moods as
 * a picture, its kind (#323), its colour and its name, and what it does and never does. While the sky can react to
 * the day ([dayOffered]), it says that the pet follows the day too. [change] edits the stored pet.
 */
@Composable
internal fun PetSection(
    pet: PetSettings,
    dayOffered: Boolean,
    /** Whether the sky reacts to the day, which tells a calm night for the pet's finds (#200). */
    reacts: Boolean = false,
    /** What the pet found and was picked up (#200), while finds are on and read; null otherwise. */
    shelf: List<FindKind>? = null,
    /** Opens where it stands and how big it is ([PetPlacePage]). */
    onOpenPlace: () -> Unit = {},
    change: ((PetSettings) -> PetSettings) -> Unit,
) {
    Column {
        SectionHeader(stringResource(R.string.pet_title))
        ToggleRow(
            title = stringResource(R.string.pet_show),
            subtitle = stringResource(R.string.pet_show_summary),
            checked = pet.enabled,
            onChange = { on -> change { it.copy(enabled = on) } },
        )
        if (!pet.enabled) return@Column
        val colors = PetColors(pet.skin.body, pet.skin.shade)
        PetMoodPreview(colors, pet.kind.look)
        // Each kind in the colour chosen, each colour on the kind chosen (#323).
        BasicText(stringResource(R.string.pet_kind), style = BodyStyle, modifier = Modifier.padding(top = 8.dp))
        SwatchRow(
            options = PetKind.entries,
            selected = pet.kind,
            color = { Color(pet.skin.body) },
            label = { stringResource(it.label) },
            onSelect = { kind -> change { it.copy(kind = kind) } },
            swatch = { kind ->
                PixelPet(frame = { PetFrame.Rest }, colors = colors, size = SwatchSize, look = kind.look)
            },
        )
        BasicText(stringResource(R.string.pet_colour), style = BodyStyle, modifier = Modifier.padding(top = 8.dp))
        SwatchRow(
            options = PetSkin.entries,
            selected = pet.skin,
            color = { Color(it.body) },
            label = { stringResource(it.label) },
            onSelect = { skin -> change { it.copy(skin = skin) } },
            swatch = { skin ->
                PixelPet(
                    frame = { PetFrame.Rest },
                    colors = PetColors(skin.body, skin.shade),
                    size = SwatchSize,
                    look = pet.kind.look,
                )
            },
        )
        BasicText(stringResource(R.string.pet_name), style = BodyStyle, modifier = Modifier.padding(top = 8.dp))
        PetNameField(pet.name, change, Modifier.padding(top = 4.dp))
        BasicText(
            stringResource(R.string.pet_name_summary),
            style = MutedStyle,
            modifier = Modifier.padding(top = 4.dp),
        )
        ListRow(
            onClickLabel = openLabel(),
            title = stringResource(R.string.pet_place),
            subtitle = petPlaceSummary(pet),
            onClick = onOpenPlace,
            modifier = Modifier.padding(top = 8.dp),
        )
        ToggleRow(
            title = stringResource(R.string.pet_shake),
            subtitle = stringResource(R.string.pet_shake_summary),
            checked = pet.angryWhenShaken,
            onChange = { on -> change { it.copy(angryWhenShaken = on) } },
        )
        // Small finds after a calm night (#200): only where the day can be told, kept on the phone only.
        if (dayOffered) {
            ToggleRow(
                title = stringResource(R.string.pet_finds),
                subtitle = stringResource(R.string.pet_finds_summary),
                checked = pet.finds,
                onChange = { on -> change { it.copy(finds = on) } },
            )
            if (pet.finds && !reacts) BasicText(stringResource(R.string.pet_finds_needs), style = MutedStyle)
            if (pet.finds && shelf != null) {
                PetShelf(shelf)
                BasicText(stringResource(R.string.pet_finds_kept), style = MutedStyle)
            }
            // Dizzy after a busy half hour (#94): it gets better by itself, as the sky clears.
            ToggleRow(
                title = stringResource(R.string.pet_dizzy),
                subtitle = stringResource(R.string.pet_dizzy_summary),
                checked = pet.dizzy,
                onChange = { on -> change { it.copy(dizzy = on) } },
            )
            if (pet.dizzy && !reacts) BasicText(stringResource(R.string.pet_dizzy_needs), style = MutedStyle)
            // How soon: in five minutes' steps, from the time as home uses it, also one out of range from a file.
            if (pet.dizzy) {
                val step = PetSettings.DIZZY_AFTER_STEP
                PixelSlider(
                    label = stringResource(R.string.pet_dizzy_after),
                    value = pet.dizzyAfter.toMinutes().toInt() / step,
                    range = PetSettings.MIN_DIZZY_AFTER / step..PetSettings.MAX_DIZZY_AFTER / step,
                    valueText = shortDuration(pet.dizzyAfter),
                    onChange = { steps -> change { it.copy(dizzyAfterMinutes = steps * step) } },
                )
                BasicText(stringResource(R.string.pet_dizzy_after_summary), style = MutedStyle)
            }
        }
        Spacer(Modifier.height(8.dp))
        if (dayOffered) BasicText(stringResource(R.string.pet_world), style = MutedStyle)
        BasicText(stringResource(R.string.pet_still), style = MutedStyle, modifier = Modifier.padding(top = 8.dp))
        BasicText(stringResource(R.string.pet_calm), style = MutedStyle, modifier = Modifier.padding(top = 8.dp))
    }
}

/**
 * The pet in each of its moods, still, with what each is; in more lines where they don't fit in one, e.g. with a large
 * font. Only a picture for TalkBack: the toggle's text says what it does.
 */
@Composable
private fun PetMoodPreview(
    colors: PetColors,
    look: PetLook,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp).clearAndSetSemantics {},
    ) {
        listOf(
            PetMood.Happy to R.string.pet_mood_awake,
            PetMood.Sleepy to R.string.pet_mood_asleep,
            PetMood.Resting to R.string.pet_mood_resting,
            PetMood.Tired to R.string.pet_mood_tired,
            PetMood.Charging to R.string.pet_mood_charging,
        ).forEach { (mood, label) ->
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.widthIn(min = MoodWidth)) {
                val frame = PetAnimation.rest(mood)
                PixelPet(frame = { frame }, colors = colors, look = look)
                BasicText(stringResource(label), style = MutedStyle, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
}

/**
 * The pet's name as a field, at most [PetSettings.MAX_NAME] characters; what is typed is stored once typing pauses, on
 * Done and when it goes, also an empty one. Home shows it cleaned up ([PetSettings.displayName]).
 */
@Composable
private fun PetNameField(
    name: String,
    change: ((PetSettings) -> PetSettings) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state = rememberTextFieldState(name)
    val stored by rememberUpdatedState(name)
    val store by rememberUpdatedState(change)
    // Only a name that differs: no write while nothing was typed.
    val save: (String) -> Unit = { text -> if (text != stored) store { it.copy(name = text) } }
    LaunchedEffect(state) {
        // Once typing pauses: not a write per letter.
        snapshotFlow { state.text.toString() }.collectLatest { text ->
            delay(PET_NAME_DELAY_MILLIS)
            save(text)
        }
    }
    DisposableEffect(state) { onDispose { save(state.text.toString()) } }
    val hint = stringResource(R.string.pet_name_hint)
    BasicTextField(
        state = state,
        inputTransformation = InputTransformation.maxLengthTrim(PetSettings.MAX_NAME),
        textStyle = BodyStyle,
        cursorBrush = SolidColor(PixelBuddyTheme.style.accent),
        lineLimits = TextFieldLineLimits.SingleLine,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
        onKeyboardAction = { done ->
            save(state.text.toString())
            done()
        },
        modifier = modifier.fillMaxWidth().semantics { contentDescription = hint },
        decorator = { field ->
            PixelFieldFrame(field) { if (state.text.isEmpty()) BasicText(hint, style = MutedStyle) }
        },
    )
}

private val PetKind.label: Int
    get() =
        when (this) {
            PetKind.Critter -> R.string.pet_kind_critter
            PetKind.Pup -> R.string.pet_kind_pup
            PetKind.Bunny -> R.string.pet_kind_bunny
            PetKind.Robot -> R.string.pet_kind_robot
            PetKind.Slime -> R.string.pet_kind_slime
            PetKind.BabyDragon -> R.string.pet_kind_baby_dragon
            PetKind.Ghost -> R.string.pet_kind_ghost
            PetKind.Owl -> R.string.pet_kind_owl
            PetKind.Frog -> R.string.pet_kind_frog
            PetKind.Penguin -> R.string.pet_kind_penguin
            PetKind.Hamster -> R.string.pet_kind_hamster
            PetKind.Crab -> R.string.pet_kind_crab
            PetKind.Octopus -> R.string.pet_kind_octopus
        }

/** How [this] kind is drawn (#323): the design system's look of the same name. */
internal val PetKind.look: PetLook get() = PetLook.valueOf(name)

private val PetSkin.label: Int
    get() =
        when (this) {
            PetSkin.Ember -> R.string.pet_skin_ember
            PetSkin.Mint -> R.string.pet_skin_mint
            PetSkin.Plum -> R.string.pet_skin_plum
            PetSkin.Snow -> R.string.pet_skin_snow
        }

/** Each mood's room in the preview: five side by side on a phone. */
private val MoodWidth = 64.dp

/** As big as the accent swatches, with the pet's whole pixels. */
private val SwatchSize = 32.dp

private const val PET_NAME_DELAY_MILLIS = 400L
