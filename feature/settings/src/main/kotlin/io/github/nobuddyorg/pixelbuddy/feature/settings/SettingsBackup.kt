package io.github.nobuddyorg.pixelbuddy.feature.settings

import android.content.ActivityNotFoundException
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import io.github.nobuddyorg.pixelbuddy.core.data.icons.CustomIconStore
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.SettingsArchive
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * Settings → Back up & move (#180): the export and import, with their own state, apart from the other pages. The
 * file pickers save and open the file; an import replaces the settings only after [ImportConfirmDialog].
 */
@Stable
internal class SettingsBackup(
    private val messageState: MutableState<Int?>,
    private val pendingState: MutableState<SettingsArchive.Archive?>,
    /** The Drive app is there: export and import can open its picker where the last file was. */
    val hasGoogleDrive: Boolean,
    private val pick: (export: Boolean, atDrive: Boolean) -> Unit,
) {
    /** What the last export or import said, for the page; null for nothing. */
    var message by messageState

    /** A read archive waiting for "Replace"; a configuration change forgets it, so it is picked again. */
    var pending by pendingState

    fun export(toDrive: Boolean = false) {
        message = null
        pick(true, toDrive)
    }

    fun import(fromDrive: Boolean = false) {
        message = null
        pick(false, fromDrive)
    }
}

/**
 * The backup of [settings] and the pictures in [customIcons]; files are read and written on [ioDispatcher]. The
 * settings are read when the picked file is written, not when the picker opened: after a recreation the first
 * composition gets the file before it has the settings (#234).
 */
@Composable
internal fun rememberSettingsBackup(
    settings: Flow<Settings>,
    customIcons: CustomIconStore?,
    ioDispatcher: CoroutineDispatcher,
): SettingsBackup {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val message = rememberSaveable { mutableStateOf<Int?>(null) }
    val pending = remember { mutableStateOf<SettingsArchive.Archive?>(null) }
    val hasGoogleDrive = remember(context) { GoogleDrive.isInstalled(context) }
    val driveLocation = remember(context) { DriveLocation(context) }
    val exporter =
        rememberLauncherForActivityResult(SaveSettingsFile()) { uri ->
            if (uri != null) {
                scope.launch {
                    val now = settings.first()
                    val written =
                        customIcons != null && withContext(ioDispatcher) { context.exportTo(uri, now, customIcons) }
                    if (written) driveLocation.remember(uri)
                    message.value = if (written) R.string.backup_exported else R.string.backup_export_failed
                }
            }
        }
    val importer =
        rememberLauncherForActivityResult(OpenSettingsFile()) { uri ->
            if (uri != null) {
                scope.launch {
                    when (val result = withContext(ioDispatcher) { context.readArchive(uri) }) {
                        is SettingsArchive.ReadResult.Read -> {
                            driveLocation.remember(uri)
                            message.value = null
                            pending.value = result.archive
                        }

                        is SettingsArchive.ReadResult.Refused -> {
                            message.value = result.problem.message
                        }
                    }
                }
            }
        }
    return remember(hasGoogleDrive, exporter, importer, driveLocation) {
        SettingsBackup(message, pending, hasGoogleDrive) { export, atDrive ->
            val at = if (atDrive) driveLocation.last else null
            if (export) {
                exporter.launchSafely(SaveSettingsFile.Input(settingsFileName(), at = at))
            } else {
                importer.launchSafely(OpenSettingsFile.Input(at = at))
            }
        }
    }
}

/**
 * "Replace your settings?" for the archive [backup] read, over [current]; on yes the archive is restored with
 * [customIcons] (see [SettingsArchive.restore]) and handed to [onUpdate].
 */
@Composable
internal fun ImportConfirmDialog(
    backup: SettingsBackup,
    current: Settings,
    customIcons: CustomIconStore?,
    ioDispatcher: CoroutineDispatcher,
    onUpdate: ((Settings) -> Settings) -> Unit,
    onIconsChanged: () -> Unit,
) {
    // Before the early return: the restore below runs on after the question is gone, and a scope remembered after it
    // would be cancelled with the next frame, the restore with it (#223).
    val scope = rememberCoroutineScope()
    val archive = backup.pending ?: return
    val imported = archive.settings
    ConfirmDialog(
        title = stringResource(R.string.backup_confirm_title),
        text =
            stringResource(
                R.string.backup_confirm_text,
                imported.favorites.size,
                imported.hidden.size,
                imported.iconOverrides.size,
                imported.groups.groups.size,
            ),
        confirm = stringResource(R.string.backup_replace),
        cancel = stringResource(R.string.backup_cancel),
        onConfirm = {
            backup.pending = null
            scope.launch {
                // To the end, also when a rotation or Back takes the screen away meanwhile: the answer was yes.
                withContext(NonCancellable) {
                    val restored = withContext(ioDispatcher) { SettingsArchive.restore(archive, current, customIcons) }
                    onUpdate { now -> restored.copy(setup = now.setup) }
                    onIconsChanged()
                    backup.message = R.string.backup_imported
                }
            }
        },
        onCancel = { backup.pending = null },
    )
}

private val SettingsArchive.Problem.message: Int
    get() =
        when (this) {
            SettingsArchive.Problem.NotAnArchive,
            SettingsArchive.Problem.NoSettings,
            -> R.string.backup_problem_not_archive

            SettingsArchive.Problem.NewerVersion -> R.string.backup_problem_newer

            SettingsArchive.Problem.TooLarge -> R.string.backup_problem_too_large

            SettingsArchive.Problem.UnsafeEntry -> R.string.backup_problem_unsafe

            SettingsArchive.Problem.Unreadable -> R.string.backup_problem_unreadable
        }

/** Starts a document picker; phones without one get nothing instead of a crash. */
internal fun <I> ActivityResultLauncher<I>.launchSafely(input: I) {
    try {
        launch(input)
    } catch (_: ActivityNotFoundException) {
        // No document picker on this phone.
    }
}

/** Writes the archive to [uri]; false if that failed. */
private fun Context.exportTo(
    uri: Uri,
    settings: Settings,
    images: CustomIconStore,
): Boolean =
    try {
        contentResolver.openForeignOutput(uri, "wt")?.use { SettingsArchive.write(settings, images, it) } != null
    } catch (_: IOException) {
        false
    }

/** Reads the archive at [uri]; a file that can't be opened counts as no archive. */
private suspend fun Context.readArchive(uri: Uri): SettingsArchive.ReadResult =
    try {
        contentResolver.openForeignInput(uri)?.use { SettingsArchive.read(it) }
            ?: SettingsArchive.ReadResult.Refused(SettingsArchive.Problem.NotAnArchive)
    } catch (_: IOException) {
        SettingsArchive.ReadResult.Refused(SettingsArchive.Problem.NotAnArchive)
    }
