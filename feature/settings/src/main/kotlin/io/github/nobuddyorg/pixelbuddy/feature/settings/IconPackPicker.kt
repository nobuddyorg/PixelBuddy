package io.github.nobuddyorg.pixelbuddy.feature.settings

import android.content.ComponentName
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.nobuddyorg.pixelbuddy.core.data.icons.IconPack
import io.github.nobuddyorg.pixelbuddy.core.data.icons.IconPackSource
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * Picking one icon of an installed icon pack as an app's own (#267): the [packs] to choose from, starting at [pack],
 * and the chosen one's icons, the one it has for [component] first. [onPick] gets the pack and the drawable's name;
 * [onPack] switches packs, [onBack] leaves without one. Icons are read from [source] on [ioDispatcher].
 */
@Composable
internal fun IconPackPicker(
    appLabel: String,
    component: ComponentName,
    packs: List<IconPack>,
    pack: String,
    source: IconPackSource,
    onPack: (String) -> Unit,
    onPick: (pack: String, drawable: String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    // Per pack, as produceState keeps its last value: until another pack's icons are read, the one before would show
    // its own, and a tap would look for them in the new pack.
    val names by key(pack) {
        produceState<List<String>?>(null, source, pack, component) {
            value =
                withContext(ioDispatcher) {
                    source.version(pack)?.let { version -> source.drawables(pack, version, component) }.orEmpty()
                }
        }
    }
    SettingsFrame(modifier) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 64.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column {
                    TextButton(stringResource(R.string.action_back), onBack, color = TextColor, pointer = "◄")
                    Title(stringResource(R.string.icons_for_app, appLabel))
                    SectionHeader(stringResource(R.string.icons_pick_from_pack))
                    if (packs.size > 1) {
                        ChoiceRow(
                            label = stringResource(R.string.icons_pack),
                            options = packs.map { it.packageName },
                            selected = pack,
                            text = { name -> packs.firstOrNull { it.packageName == name }?.label ?: name },
                            onSelect = onPack,
                        )
                    }
                    val hint =
                        if (names?.isEmpty() ==
                            true
                        ) {
                            R.string.icons_pack_empty
                        } else {
                            R.string.icons_pack_picker_hint
                        }
                    BasicText(stringResource(hint), style = MutedStyle, modifier = Modifier.padding(bottom = 8.dp))
                }
            }
            // With the pack: an icon of the same name in another one is another picture.
            items(names.orEmpty(), key = { "$pack/$it" }) { name ->
                PackIcon(source, pack, name, ioDispatcher, onClick = { onPick(pack, name) })
            }
        }
    }
}

/** One icon of [pack] to pick; TalkBack reads its name, as packs name them after the app they are for. */
@Composable
private fun PackIcon(
    source: IconPackSource,
    pack: String,
    name: String,
    ioDispatcher: CoroutineDispatcher,
    onClick: () -> Unit,
) {
    val densityDpi = LocalConfiguration.current.densityDpi
    val sizePx = with(LocalDensity.current) { ICON_SIZE.toPx() }.roundToInt().coerceAtLeast(1)
    val bitmap by produceState<ImageBitmap?>(null, source, pack, name, densityDpi, sizePx) {
        value = withContext(ioDispatcher) { source.picture(pack, name, densityDpi, sizePx) }?.asImageBitmap()
    }
    val label = name.replace('_', ' ')
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            Modifier
                .fillMaxWidth()
                .size(64.dp)
                .clickable(role = Role.Button, onClick = onClick)
                .semantics(mergeDescendants = true) { contentDescription = label },
    ) {
        bitmap?.let {
            Image(it, contentDescription = null, filterQuality = FilterQuality.Low, modifier = Modifier.size(ICON_SIZE))
        }
    }
}

private val ICON_SIZE = 48.dp
