package io.github.nobuddyorg.pixelbuddy.feature.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.edit
import androidx.core.net.toUri
import java.time.LocalDate

/**
 * Settings export and import with Google Drive (#80), through the system file picker: no Drive SDK, no account
 * access, no permission. With the Drive app installed, Drive is one of the picker's places. Android offers no way
 * for an app to open the picker in "My Drive" itself, so the first time the user picks Drive in the picker's menu;
 * after that the picker opens where the last settings file in Drive is ([DriveLocation]).
 */
internal object GoogleDrive {
    /** Google Drive's documents provider, which the picker shows when the Drive app is installed. */
    const val AUTHORITY = "com.google.android.apps.docs.storage"

    /** Whether the Drive app is installed (it's listed in the manifest's queries, so this sees it). */
    fun isInstalled(context: Context): Boolean = context.packageManager.resolveContentProvider(AUTHORITY, 0) != null
}

/** The settings file's name for an export on [date]. */
internal fun settingsFileName(date: LocalDate = LocalDate.now()): String = "PixelBuddy-settings-$date.zip"

/**
 * The last settings file saved to or read from Google Drive, so the next Drive export or import opens the picker in
 * its folder. Kept on this phone only: not part of the settings, their export or Android's backup.
 */
internal class DriveLocation(
    context: Context,
) {
    private val prefs = context.getSharedPreferences("drive_backup", Context.MODE_PRIVATE)

    val last: Uri? get() = prefs.getString(KEY, null)?.toUri()

    /** Remembers [uri] if it is a file in Google Drive; files elsewhere don't change where Drive opens. */
    fun remember(uri: Uri) {
        if (uri.authority == GoogleDrive.AUTHORITY) prefs.edit { putString(KEY, uri.toString()) }
    }

    private companion object {
        const val KEY = "last"
    }
}

/** Where the file picker should open; the picker opens a file's folder. Null leaves it to the picker. */
private fun Intent.openingAt(location: Uri?): Intent =
    apply { if (location != null) putExtra(DocumentsContract.EXTRA_INITIAL_URI, location) }

/** The system file picker to save the settings file as [Input.name], opened at [Input.at] if given. */
internal class SaveSettingsFile : ActivityResultContract<SaveSettingsFile.Input, Uri?>() {
    data class Input(
        val name: String,
        val at: Uri? = null,
    )

    private val create = ActivityResultContracts.CreateDocument(SETTINGS_FILE_TYPE)

    override fun createIntent(
        context: Context,
        input: Input,
    ): Intent = create.createIntent(context, input.name).openingAt(input.at)

    override fun parseResult(
        resultCode: Int,
        intent: Intent?,
    ): Uri? = create.parseResult(resultCode, intent)
}

/**
 * The system file picker to choose a settings file, opened at [Input.at] if given; also files of the [extraTypes], e.g.
 * a cartridge someone shared (#336), which a chat app may have kept with its own type.
 */
internal class OpenSettingsFile(
    private val extraTypes: List<String> = emptyList(),
) : ActivityResultContract<OpenSettingsFile.Input, Uri?>() {
    data class Input(
        val at: Uri? = null,
    )

    private val open = ActivityResultContracts.OpenDocument()

    override fun createIntent(
        context: Context,
        input: Input,
    ): Intent =
        open
            .createIntent(context, (listOf(SETTINGS_FILE_TYPE, "application/octet-stream") + extraTypes).toTypedArray())
            .openingAt(input.at)

    override fun parseResult(
        resultCode: Int,
        intent: Intent?,
    ): Uri? = open.parseResult(resultCode, intent)
}

internal const val SETTINGS_FILE_TYPE = "application/zip"
