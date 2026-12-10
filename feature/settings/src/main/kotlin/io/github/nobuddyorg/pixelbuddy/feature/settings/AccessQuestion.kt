package io.github.nobuddyorg.pixelbuddy.feature.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.setValue
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings

/**
 * The question before an access Android gives in its own settings (#75), out of the settings route (#255): which
 * [disclosure] shows, and the switch that asked it ([askedBy], #240), null when a button did. A no turns that switch
 * off again through [onUpdate]; what "Agree" opens stays the route's. The route creates it with [saver], so the
 * question outlives a recreation.
 */
internal class AccessQuestion(
    private val onUpdate: ((Settings) -> Settings) -> Unit,
    disclosure: Disclosure? = null,
    askedBy: AccessSwitch? = null,
) {
    /** The question showing; null for none. */
    var disclosure by mutableStateOf(disclosure)
        private set

    /** The switch whose question it is, off again on a no; null when a button asked. */
    var askedBy by mutableStateOf(askedBy)
        private set

    /** Asks [question], for the switch [by] or a button (null). */
    fun ask(
        question: Disclosure,
        by: AccessSwitch? = null,
    ) {
        disclosure = question
        askedBy = by
    }

    /** The question was answered: on a no ("No, thanks", Back), the switch that asked is off again. */
    fun answer(agreed: Boolean) {
        if (!agreed) askedBy?.let { switch -> onUpdate(switch.off) }
        disclosure = null
        askedBy = null
    }

    companion object {
        /** Keeps the question and the switch by name. */
        fun saver(onUpdate: ((Settings) -> Settings) -> Unit): Saver<AccessQuestion, Any> =
            listSaver(
                save = { listOf(it.disclosure?.name, it.askedBy?.name) },
                restore = { saved ->
                    AccessQuestion(
                        onUpdate = onUpdate,
                        disclosure = saved[0]?.let { name -> Disclosure.entries.firstOrNull { it.name == name } },
                        askedBy = saved[1]?.let { name -> AccessSwitch.entries.firstOrNull { it.name == name } },
                    )
                },
            )
    }
}
