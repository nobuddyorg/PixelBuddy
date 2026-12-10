package io.github.nobuddyorg.pixelbuddy.feature.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.setValue
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Cartridge
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeSettings

/**
 * A cartridge's editor (#102), out of the settings route (#255): which cartridge is open ([cartridgeId]), whether its
 * name takes the keyboard ([focusName], a new one's), the one whose deletion asks ([deleting]) and the one made here
 * ([madeCartridge]): until it is stored, its editor waits for it instead of leaving. Making, switching and deleting
 * cartridges stay the route's, as one change of the settings each; so does which page shows. The route creates it
 * with [saver]: all but the cartridge made here survive a recreation (by then it is stored).
 */
internal class CartridgeEditing(
    cartridgeId: String? = null,
    focusName: Boolean = false,
    deleting: String? = null,
) {
    /** The cartridge whose editor or tag page is open. */
    var cartridgeId by mutableStateOf(cartridgeId)
        private set

    /** Whether the editor's name takes the keyboard: only a new cartridge's, and only once. */
    var focusName by mutableStateOf(focusName)
        private set

    /** The cartridge whose deletion asks first. */
    var deleting by mutableStateOf(deleting)
        private set

    /** The cartridge made here, until it is stored. Not saved: by a recreation it is. */
    var madeCartridge by mutableStateOf<String?>(null)
        private set

    /** The open cartridge in [cartridges]; null while none is open or it is gone (or not stored yet). */
    fun openCartridge(cartridges: CartridgeSettings): Cartridge? = cartridgeId?.let(cartridges::cartridge)

    /** Whether the editor waits for its cartridge instead of leaving: the one made here, not stored yet. */
    val waiting: Boolean
        get() = cartridgeId == madeCartridge

    /** The cartridge [id] was just made: its editor opens, its name to type. */
    fun made(id: String) {
        madeCartridge = id
        cartridgeId = id
        focusName = true
    }

    /** The one made here is stored now. */
    fun stored() {
        madeCartridge = null
    }

    /** Opens the cartridge [id]'s editor. */
    fun open(id: String) {
        cartridgeId = id
        focusName = false
    }

    /** The editor is left: a new cartridge's name takes the keyboard only once, not again back from its tag's page. */
    fun leaveEditor() {
        focusName = false
    }

    /** Asks before deleting the cartridge [id]. */
    fun askDelete(id: String) {
        deleting = id
    }

    /** "Keep", or Back, at the question; also once it was answered with "Delete". */
    fun keep() {
        deleting = null
    }

    companion object {
        /**
         * The name of a new cartridge: [name] of 1, or of the first number no cartridge in [cartridges] is called by
         * yet ("Cartridge 1", "Cartridge 2", …).
         */
        fun newName(
            cartridges: CartridgeSettings,
            name: (Int) -> String,
        ): String {
            val names = cartridges.cartridges.mapTo(HashSet()) { it.label }
            return (1..CartridgeSettings.MAX_CARTRIDGES + 1).map(name).first { it !in names }
        }

        /** Keeps everything but the cartridge made here, which is stored by then. */
        val saver: Saver<CartridgeEditing, Any> =
            listSaver(
                save = { listOf(it.cartridgeId, it.focusName, it.deleting) },
                restore = { saved ->
                    CartridgeEditing(
                        cartridgeId = saved[0] as String?,
                        focusName = saved[1] as Boolean,
                        deleting = saved[2] as String?,
                    )
                },
            )
    }
}
