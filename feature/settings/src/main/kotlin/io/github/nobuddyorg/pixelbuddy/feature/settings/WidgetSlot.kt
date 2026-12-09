package io.github.nobuddyorg.pixelbuddy.feature.settings

import android.app.Activity
import android.content.ActivityNotFoundException
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import io.github.nobuddyorg.pixelbuddy.core.data.widgets.HomeWidgets
import io.github.nobuddyorg.pixelbuddy.core.data.widgets.WidgetBinding
import io.github.nobuddyorg.pixelbuddy.core.data.widgets.WidgetProvider
import kotlinx.coroutines.flow.MutableStateFlow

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
    private val again: () -> Unit,
) {
    fun add(provider: WidgetProvider) {
        messageState.value = null
        start(provider)
    }

    /** Opens the placed widget's setup again (#269); cancelling it keeps the widget as it was. */
    fun setUpAgain() {
        messageState.value = null
        again()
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
    // Setting up again (#269) keeps the widget whatever the answer; a first setup cancelled drops it.
    val settingUpAgain = rememberSaveable { mutableStateOf(false) }
    val onSetup: (Int) -> Unit = { resultCode ->
        val id = pending.value
        if (id != null) {
            pending.value = null
            when {
                settingUpAgain.value -> generation.intValue++
                resultCode == Activity.RESULT_OK -> place(id)
                else -> drop(id, R.string.widget_setup_cancelled)
            }
        }
    }
    val configure =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            onSetup(result.resultCode)
        }
    // The answer to a setup started through the widget host comes back through the activity (#269).
    val hostAnswer by WidgetSetupResults.answer.collectAsState()
    LaunchedEffect(hostAnswer) {
        val code = hostAnswer ?: return@LaunchedEffect
        WidgetSetupResults.answer.value = null
        onSetup(code)
    }
    val activity = LocalActivity.current
    val setUp: (Int, Boolean) -> Unit = { id, again ->
        pending.value = id
        settingUpAgain.value = again
        // Through the widget host first: it also opens a setup in the work profile or one its app doesn't export. A
        // plain intent is the fallback, e.g. when the host has nothing to start.
        val viaHost =
            activity != null &&
                try {
                    widgets.startSetup(activity, id, WidgetSetupResults.REQUEST_CODE)
                    true
                } catch (_: ActivityNotFoundException) {
                    false
                } catch (_: SecurityException) {
                    false
                }
        if (!viaHost) {
            val intent = if (again) widgets.setupAgainIntent(id) else widgets.configureIntent(id)
            val unavailable = {
                pending.value = null
                if (again) message.value = R.string.widget_setup_again_unavailable
                if (!again) drop(id, R.string.widget_setup_unavailable)
            }
            try {
                if (intent == null) unavailable() else configure.launch(intent)
            } catch (_: ActivityNotFoundException) {
                unavailable()
            } catch (_: SecurityException) {
                unavailable()
            }
        }
    }
    val afterBind: (Int) -> Unit = { id ->
        if (widgets.configureIntent(id) == null) place(id) else setUp(id, false)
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
                canSetUpAgain = placed?.let(widgets::canSetUpAgain) ?: false,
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
        again = { placed?.let { setUp(it, true) } },
        clear = {
            placed?.let(widgets::remove)
            onUpdate { it.copy(widget = it.widget.copy(id = null, heightDp = null)) }
        },
    )
}

/**
 * Where [android.app.Activity.onActivityResult] hands the answer of a widget's setup started through the widget host
 * (#269): that start doesn't go through the activity result registry. The settings activity passes on [REQUEST_CODE].
 */
object WidgetSetupResults {
    /** Below 0x10000, so it can't clash with the activity result registry's codes. */
    const val REQUEST_CODE: Int = 0x0269

    /** The result code waiting for the widget slot; null once it has read it. */
    internal val answer = MutableStateFlow<Int?>(null)

    fun deliver(resultCode: Int) {
        answer.value = resultCode
    }
}
