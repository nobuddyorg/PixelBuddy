package io.github.nobuddyorg.pixelbuddy.feature.settings

import io.github.nobuddyorg.pixelbuddy.core.data.cartridges.NfcState
import io.github.nobuddyorg.pixelbuddy.core.data.cartridges.TagWriteResult
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Cartridge
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Writing a cartridge onto an NFC tag (#102) without Compose (#255). */
class CartridgeTagWritingTest {
    private val work = Cartridge(id = "0123456789abcdef", name = "Work")
    private var settings = Settings(cartridges = CartridgeSettings(listOf(work)))
    private val update: ((Settings) -> Settings) -> Unit = { settings = it(settings) }

    @Test
    fun `only the write page of a stored cartridge writes, and only while NFC can`() {
        val writing = CartridgeTagWriting(update, NfcState.On)

        assertEquals(work.id, writing.writing(work.id, onTagPage = true))
        assertNull(writing.writing(work.id, onTagPage = false))
        assertNull(writing.writing(null, onTagPage = true))

        writing.nfcChanged(NfcState.Off)
        assertNull(writing.writing(work.id, onTagPage = true))
        assertEquals(CartridgeNfcUi(NfcState.Off), writing.ui)
    }

    @Test
    fun `without NFC nothing is written and nothing shows`() {
        val writing = CartridgeTagWriting(update, nfc = null)

        assertNull(writing.writing(work.id, onTagPage = true))
        assertNull(writing.ui)
    }

    @Test
    fun `a tag written is noted on its cartridge, one that failed is only said`() {
        val writing = CartridgeTagWriting(update, NfcState.On)

        writing.tagHeld(work.id, TagWriteResult.ReadOnly)
        assertEquals(TagWriteResult.ReadOnly, writing.ui?.written)
        assertFalse(settings.cartridges.cartridge(work.id)!!.nfcTag)

        writing.tagHeld(work.id, TagWriteResult.Written)
        assertTrue(settings.cartridges.cartridge(work.id)!!.nfcTag)
        assertEquals(TagWriteResult.Written, writing.written)
    }

    @Test
    fun `each visit waits for a tag again`() {
        val writing = CartridgeTagWriting(update, NfcState.On)
        writing.tagHeld(work.id, TagWriteResult.Written)

        writing.newVisit()

        assertNull(writing.written)
        assertEquals(CartridgeNfcUi(NfcState.On), writing.ui)
    }
}
