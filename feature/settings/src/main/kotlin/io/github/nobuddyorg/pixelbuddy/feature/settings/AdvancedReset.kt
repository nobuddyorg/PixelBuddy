package io.github.nobuddyorg.pixelbuddy.feature.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.setValue
import io.github.nobuddyorg.pixelbuddy.core.data.settings.AdvancedLook
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings

/**
 * "Reset all advanced values" (#110), out of the settings route (#255): it asks first ([asking]), since they may have
 * taken a while to get right; confirmed, they go back to automatic through [onUpdate]. The route creates it with
 * [saver], so the question outlives a recreation.
 */
internal class AdvancedReset(
    private val onUpdate: ((Settings) -> Settings) -> Unit,
    asking: Boolean = false,
) {
    /** Whether the question shows. */
    var asking by mutableStateOf(asking)
        private set

    fun ask() {
        asking = true
    }

    /** "Cancel", or Back, at the question: nothing changes. */
    fun cancel() {
        asking = false
    }

    /** "Reset": every advanced value is automatic again. */
    fun confirm() {
        asking = false
        onUpdate { it.copy(appearance = it.appearance.copy(advanced = AdvancedLook())) }
    }

    companion object {
        fun saver(onUpdate: ((Settings) -> Settings) -> Unit): Saver<AdvancedReset, Boolean> =
            Saver(save = { it.asking }, restore = { AdvancedReset(onUpdate, it) })
    }
}
