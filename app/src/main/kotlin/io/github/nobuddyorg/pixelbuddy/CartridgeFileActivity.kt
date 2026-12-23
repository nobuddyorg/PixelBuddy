package io.github.nobuddyorg.pixelbuddy

import android.app.Activity
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.os.Bundle
import io.github.nobuddyorg.pixelbuddy.core.designsystem.startFirstAvailable
import io.github.nobuddyorg.pixelbuddy.feature.settings.SettingsPage

/**
 * A cartridge someone shared (#336) opened with PixelBuddy, e.g. from a chat, a mail or the files app. It has no screen
 * of its own and is gone at once: it hands the file on to the settings, whose cartridges page shows its preview, where
 * it is added only on "Add". The settings stay closed to other apps; this one only passes on a file to read, nothing
 * else of the intent, and only one another app gave PixelBuddy to read (a `content:` address with its permission).
 */
class CartridgeFileActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        settingsFor(this, intent)?.let { settings ->
            // Android refuses to pass on a permission the other app didn't give. Without it the settings still open and
            // say that the file can't be read.
            val withoutPermission = Intent(settings).apply { removeFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            startFirstAvailable(settings, withoutPermission)
        }
        finish()
    }

    companion object {
        /** The settings with the preview of the file [intent] opens; null for an intent without one. */
        internal fun settingsFor(
            context: Context,
            intent: Intent,
        ): Intent? {
            if (intent.action != Intent.ACTION_VIEW) return null
            val file = intent.data?.takeIf { it.scheme == ContentResolver.SCHEME_CONTENT } ?: return null
            return Intent(context, SettingsActivity::class.java)
                .setData(file)
                // The permission to read it goes along, from this activity to the settings.
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                .putExtra(SettingsActivity.EXTRA_PAGE, SettingsPage.Cartridges.name)
        }
    }
}
