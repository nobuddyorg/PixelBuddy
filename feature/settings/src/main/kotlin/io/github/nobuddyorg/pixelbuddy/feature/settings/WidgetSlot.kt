package io.github.nobuddyorg.pixelbuddy.feature.settings

import android.app.Activity
import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import io.github.nobuddyorg.pixelbuddy.core.data.widgets.HomeWidgets
import io.github.nobuddyorg.pixelbuddy.core.data.widgets.WidgetBinding
import io.github.nobuddyorg.pixelbuddy.core.data.widgets.WidgetProvider

/**
 * The widget slot's settings (#26), with their own state apart from the other pages (#180): adding a widget goes
 * through Android's bind screen if needed, then the widget's own setup, then it goes into the slot.
 */
@Stable
internal class WidgetSlot(
    /** What the widget pages show. */
    val ui: WidgetUi,
    private val messageState: MutableState<Int?>,
    private val generation: MutableIntState,
    private val start: (WidgetProvider) -> Unit,
    private val clear: () -> Unit,
) {
    fun add(provider: WidgetProvider) {
        messageState.value = null
        start(provider)
    }

    fun remove() {
        clear()
        messageState.value = null
        generation.intValue++
    }
}

/**
 * The slot for [widgets] with the [placed] widget's id; the providers are read while the picker is open
 * ([pickerOpen]). A widget placed or refused shows the widget page ([showWidgetPage]).
 */
@Composable
internal fun rememberWidgetBinding(
    widgets: HomeWidgets,
    placed: Int?,
    pickerOpen: Boolean,
    onUpdate: ((Settings) -> Settings) -> Unit,
    showWidgetPage: () -> Unit,
): WidgetSlot {
    val generation = remember { mutableIntStateOf(0) }
    val message = remember { mutableStateOf<Int?>(null) }
    // Kept over a configuration change while Android's screens are open.
    val pending = rememberSaveable { mutableStateOf<Int?>(null) }
    val place: (Int) -> Unit = { id ->
        onUpdate { it.copy(widget = it.widget.copy(id = id, heightDp = null)) }
        if (placed != null && placed != id) widgets.remove(placed)
        generation.intValue++
        showWidgetPage()
    }
    val drop: (Int, Int) -> Unit = { id, why ->
        widgets.remove(id)
        message.value = why
        showWidgetPage()
    }
    val configure =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val id = pending.value ?: return@rememberLauncherForActivityResult
            pending.value = null
            if (result.resultCode == Activity.RESULT_OK) place(id) else drop(id, R.string.widget_setup_cancelled)
        }
    val afterBind: (Int) -> Unit = { id ->
        val setup = widgets.configureIntent(id)
        if (setup == null) {
            place(id)
        } else {
            pending.value = id
            try {
                configure.launch(setup)
            } catch (_: ActivityNotFoundException) {
                pending.value = null
                drop(id, R.string.widget_setup_unavailable)
            } catch (_: SecurityException) {
                pending.value = null
                drop(id, R.string.widget_setup_unavailable)
            }
        }
    }
    val bind =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val id = pending.value ?: return@rememberLauncherForActivityResult
            pending.value = null
            if (result.resultCode == Activity.RESULT_OK) afterBind(id) else drop(id, R.string.widget_not_allowed)
        }
    val providers = remember(widgets, pickerOpen) { if (pickerOpen) widgets.providers() else emptyList() }
    val ui =
        remember(widgets, placed, generation.intValue, providers, message.value) {
            WidgetUi(
                label = placed?.let(widgets::label),
                heights = placed?.let(widgets::heights),
                providers = providers,
                message = message.value,
            )
        }
    return WidgetSlot(
        ui = ui,
        messageState = message,
        generation = generation,
        start = { provider ->
            when (val binding = widgets.add(provider)) {
                is WidgetBinding.Bound -> {
                    afterBind(binding.id)
                }

                is WidgetBinding.NeedsPermission -> {
                    pending.value = binding.id
                    bind.launch(binding.intent)
                }
            }
        },
        clear = {
            placed?.let(widgets::remove)
            onUpdate { it.copy(widget = it.widget.copy(id = null, heightDp = null)) }
        },
    )
}
