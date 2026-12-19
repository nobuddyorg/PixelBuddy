package io.github.nobuddyorg.pixelbuddy.feature.settings

import android.net.Uri
import androidx.core.content.FileProvider
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeArchive

/**
 * The files the settings hand to the share sheet: the week in skies as a picture (#199) and shared cartridges (#336),
 * from the cache's shared folder only (res/xml/share_paths.xml). A cartridge is a `.zip`, but says it is one of
 * PixelBuddy's cartridges ([CartridgeArchive.MIME_TYPE]): a chat or mail app that keeps the type hands it on, so the
 * friend's phone opens it with PixelBuddy, and PixelBuddy isn't offered for every `.zip`.
 */
class ShareFileProvider : FileProvider() {
    override fun getType(uri: Uri): String? = if (isCartridge(uri)) CartridgeArchive.MIME_TYPE else super.getType(uri)

    internal companion object {
        /** Whether [uri] is a shared cartridge: in the shared folder's cartridges folder, as [cartridgeShares]. */
        fun isCartridge(uri: Uri): Boolean = uri.pathSegments.let { it.size == 3 && it[1] == CARTRIDGE_SHARES }
    }
}
