package io.github.nobuddyorg.pixelbuddy

import android.app.Activity
import android.os.Bundle
import android.widget.Toast
import io.github.nobuddyorg.pixelbuddy.core.data.cartridges.CartridgeTag
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeCause
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * One of a cartridge's NFC tags was held to the phone (#102). Android starts this for PixelBuddy's own tags only, also
 * while another app is in front. It puts that cartridge in through the slot, like a tap on home's slot (a focus that is
 * on stays as it is), and says so in a toast. Holding the phone to a tag is as deliberate as that tap, so the cartridge
 * goes in as picked by hand ([CartridgeCause.Manual]): leaving a Wi-Fi doesn't take it out. It has no screen and is
 * gone at once; the switch finishes in the process's scope, nothing stays running. A tag of a cartridge that isn't on
 * this phone (deleted, or written on another one: its id is random) changes nothing and says so.
 */
class CartridgeTagActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // No screen (Theme.NoDisplay): it must be finishing before it would show.
        finish()
        val id = CartridgeTag.idFrom(intent) ?: return
        val context = applicationContext
        val container = appContainer
        container.appScope.launch {
            val cartridge = container.cartridgeSlot.insert(id, CartridgeCause.Manual)
            val text =
                if (cartridge != null) {
                    context.getString(R.string.cartridge_nfc_in, cartridge.label)
                } else {
                    context.getString(R.string.cartridge_nfc_unknown)
                }
            withContext(Dispatchers.Main) { Toast.makeText(context, text, Toast.LENGTH_SHORT).show() }
        }
    }
}
