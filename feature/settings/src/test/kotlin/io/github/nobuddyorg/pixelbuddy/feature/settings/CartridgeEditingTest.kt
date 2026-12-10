package io.github.nobuddyorg.pixelbuddy.feature.settings

import androidx.compose.runtime.saveable.SaverScope
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Cartridge
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeSettings
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A cartridge's editor without Compose (#255): the open one, the new one's name and the question before deleting. */
class CartridgeEditingTest {
    private val work = Cartridge(id = "a1", name = "Work")
    private val cartridges = CartridgeSettings(list = listOf(work))

    @Test
    fun `a new cartridge opens with its name to type, and the editor waits for it until it is stored`() {
        val editing = CartridgeEditing()

        editing.made("b2")
        assertEquals("b2", editing.cartridgeId)
        assertTrue(editing.focusName)
        assertTrue(editing.waiting)
        assertNull(editing.openCartridge(cartridges))

        editing.stored()
        assertNull(editing.madeCartridge)
        assertFalse(editing.waiting)
    }

    @Test
    fun `an existing one opens without the keyboard, and the name takes it only once`() {
        val editing = CartridgeEditing()
        editing.open(work.id)
        assertEquals(work, editing.openCartridge(cartridges))
        assertFalse(editing.focusName)

        editing.made("b2")
        editing.leaveEditor()
        assertFalse(editing.focusName)
    }

    @Test
    fun `deleting asks first, and Keep or the answer ends the question`() {
        val editing = CartridgeEditing()
        editing.askDelete(work.id)
        assertEquals(work.id, editing.deleting)

        editing.keep()
        assertNull(editing.deleting)
    }

    @Test
    fun `a new cartridge gets the first number no cartridge is called by`() {
        val name: (Int) -> String = { "Cartridge $it" }
        assertEquals("Cartridge 1", CartridgeEditing.newName(CartridgeSettings(), name))
        val taken =
            CartridgeSettings(
                list = listOf(Cartridge(id = "a", name = "Cartridge 1"), Cartridge(id = "b", name = "Cartridge 3")),
            )
        assertEquals("Cartridge 2", CartridgeEditing.newName(taken, name))
    }

    @Test
    fun `a recreation keeps the open cartridge, the keyboard and the question`() {
        val editing = CartridgeEditing()
        editing.made("b2")
        editing.askDelete(work.id)

        val saver = CartridgeEditing.saver
        val saved = assertNotNull(with(saver) { SaverScope { true }.save(editing) })
        val restored = assertNotNull(saver.restore(saved))

        assertEquals("b2", restored.cartridgeId)
        assertTrue(restored.focusName)
        assertEquals(work.id, restored.deleting)
        // Stored by then.
        assertNull(restored.madeCartridge)
    }
}
