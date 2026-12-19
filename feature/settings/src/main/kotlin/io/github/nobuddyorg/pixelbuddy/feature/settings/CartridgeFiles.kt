package io.github.nobuddyorg.pixelbuddy.feature.settings

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import io.github.nobuddyorg.pixelbuddy.core.data.background.BackgroundStore
import io.github.nobuddyorg.pixelbuddy.core.data.icons.CustomIconStore
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Cartridge
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeArchive
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.time.LocalDate

/**
 * What the last cartridge export or import said (#335): the string [text], or with [plural] the plural [text] for
 * [count]. [count] also fills a string's number.
 */
@Immutable
data class CartridgeFileMessage(
    val text: Int,
    val plural: Boolean = false,
    val count: Int = 0,
) {
    @Composable
    internal fun resolve(): String =
        if (plural) pluralStringResource(text, count, count) else stringResource(text, count)

    internal companion object {
        /** Kept as three numbers; nothing for no message, which starts as none again. */
        val saver: Saver<CartridgeFileMessage?, ArrayList<Int>> =
            Saver(
                save = { message -> message?.let { arrayListOf(it.text, if (it.plural) 1 else 0, it.count) } },
                restore = { saved -> CartridgeFileMessage(saved[0], saved[1] == 1, saved[2]) },
            )
    }
}

/**
 * Cartridges as files (#335): one exported from its page, all from the cartridges page, and an import that adds the
 * cartridges of a file next to the ones there are. The file pickers save and open the files; nothing asks first, as
 * an import never replaces anything.
 */
@Stable
internal class CartridgeFiles(
    private val messageState: MutableState<CartridgeFileMessage?>,
    private val pick: (export: String?, fileName: String) -> Unit,
) {
    /** What the last export or import said, for the page it was done on; null for nothing. */
    var message by messageState

    /** Saves [cartridge], or all cartridges for null, as a file where the user picks. */
    fun export(cartridge: Cartridge?) {
        message = null
        pick(cartridge?.id ?: ALL, cartridgeFileName(cartridge?.label))
    }

    /** Adds the cartridges of a file the user picks. */
    fun import() {
        message = null
        pick(null, "")
    }

    internal companion object {
        /** What [export] saves for all cartridges: no cartridge's id looks like it. */
        const val ALL = "all"
    }
}

/**
 * Cartridges as files for [settings], with the pictures in [customIcons] and [backgrounds]; files are read and written
 * on [ioDispatcher], and an import's cartridges go in with [onUpdate]. The settings are read when the picked file is
 * written, as for the settings' export (#234).
 */
@Composable
internal fun rememberCartridgeFiles(
    settings: Flow<Settings>,
    customIcons: CustomIconStore?,
    backgrounds: BackgroundStore?,
    ioDispatcher: CoroutineDispatcher,
    onUpdate: ((Settings) -> Settings) -> Unit,
): CartridgeFiles {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val message =
        rememberSaveable(stateSaver = CartridgeFileMessage.saver) { mutableStateOf<CartridgeFileMessage?>(null) }
    // Which cartridge the picker saves, while it is open: a recreation meanwhile mustn't forget it.
    val exporting = rememberSaveable { mutableStateOf<String?>(null) }
    val exporter =
        rememberLauncherForActivityResult(SaveSettingsFile()) { uri ->
            val which = exporting.value
            exporting.value = null
            if (uri != null && which != null) {
                scope.launch {
                    val now = settings.first()
                    val ids = if (which == CartridgeFiles.ALL) null else setOf(which)
                    val written =
                        withContext(ioDispatcher) { context.writeCartridges(uri, now, ids, customIcons, backgrounds) }
                    message.value =
                        if (written > 0) {
                            CartridgeFileMessage(R.plurals.cartridges_exported, plural = true, count = written)
                        } else {
                            CartridgeFileMessage(R.string.backup_export_failed)
                        }
                }
            }
        }
    val importer =
        rememberLauncherForActivityResult(OpenSettingsFile()) { uri ->
            if (uri != null) {
                scope.launch {
                    message.value =
                        importCartridges(context, uri, settings, customIcons, backgrounds, ioDispatcher, onUpdate)
                }
            }
        }
    return remember(exporter, importer) {
        CartridgeFiles(message) { export, fileName ->
            if (export == null) {
                importer.launchSafely(OpenSettingsFile.Input())
            } else {
                exporting.value = export
                exporter.launchSafely(SaveSettingsFile.Input(fileName))
            }
        }
    }
}

/**
 * Adds the cartridges of the file at [uri] to [settings] with [onUpdate], their pictures into [customIcons] and
 * [backgrounds]; what it says about it.
 */
private suspend fun importCartridges(
    context: Context,
    uri: Uri,
    settings: Flow<Settings>,
    customIcons: CustomIconStore?,
    backgrounds: BackgroundStore?,
    ioDispatcher: CoroutineDispatcher,
    onUpdate: ((Settings) -> Settings) -> Unit,
): CartridgeFileMessage {
    val archive =
        when (val result = withContext(ioDispatcher) { context.readCartridges(uri) }) {
            is CartridgeArchive.ReadResult.Refused -> return CartridgeFileMessage(result.problem.message)
            is CartridgeArchive.ReadResult.Read -> result.archive
        }
    val count = archive.cartridges.size
    // Before the pictures: none is kept for cartridges that don't fit.
    if (!CartridgeArchive.fits(settings.first(), count)) {
        return CartridgeFileMessage(R.string.cartridges_import_full, count = CartridgeSettings.MAX_CARTRIDGES)
    }
    val cartridges = withContext(ioDispatcher) { CartridgeArchive.withPictures(archive, customIcons, backgrounds) }
    onUpdate { CartridgeArchive.added(it, cartridges) }
    return CartridgeFileMessage(R.plurals.cartridges_imported, plural = true, count = count)
}

/**
 * The file's name for the cartridge [name] ("PixelBuddy-cartridge-Work.zip"), or for all of them (null) on [date]. A
 * name of signs only gives the date too.
 */
internal fun cartridgeFileName(
    name: String?,
    date: LocalDate = LocalDate.now(),
): String {
    if (name == null) return "PixelBuddy-cartridges-$date.zip"
    val safe = name.replace(UNSAFE_IN_FILE_NAME, "_").trim('_', ' ')
    return if (safe.isEmpty()) "PixelBuddy-cartridge-$date.zip" else "PixelBuddy-cartridge-$safe.zip"
}

/** What a file name had better not hold: anything but letters, digits, spaces, dashes and underscores. */
private val UNSAFE_IN_FILE_NAME = Regex("[^\\p{L}\\p{N} _-]+")

private val CartridgeArchive.Problem.message: Int
    get() =
        when (this) {
            CartridgeArchive.Problem.NotAnArchive,
            CartridgeArchive.Problem.NotCartridges,
            -> R.string.cartridges_problem_not_cartridges

            CartridgeArchive.Problem.SettingsFile -> R.string.cartridges_problem_settings

            CartridgeArchive.Problem.NewerVersion -> R.string.backup_problem_newer

            CartridgeArchive.Problem.TooLarge -> R.string.cartridges_problem_too_large

            CartridgeArchive.Problem.UnsafeEntry -> R.string.backup_problem_unsafe

            CartridgeArchive.Problem.Unreadable -> R.string.cartridges_problem_unreadable
        }

/** Writes the cartridges [ids] (all for null) to [uri]; how many it wrote, 0 if that failed. */
private fun Context.writeCartridges(
    uri: Uri,
    settings: Settings,
    ids: Set<String>?,
    icons: CustomIconStore?,
    backgrounds: BackgroundStore?,
): Int =
    try {
        contentResolver
            .openForeignOutput(uri, "wt")
            ?.use { CartridgeArchive.write(settings, ids, icons, backgrounds, it) } ?: 0
    } catch (_: IOException) {
        0
    }

/** Reads the cartridges at [uri]; a file that can't be opened counts as no archive. */
private suspend fun Context.readCartridges(uri: Uri): CartridgeArchive.ReadResult =
    try {
        contentResolver.openForeignInput(uri)?.use { CartridgeArchive.read(it) }
            ?: CartridgeArchive.ReadResult.Refused(CartridgeArchive.Problem.NotAnArchive)
    } catch (_: IOException) {
        CartridgeArchive.ReadResult.Refused(CartridgeArchive.Problem.NotAnArchive)
    }
