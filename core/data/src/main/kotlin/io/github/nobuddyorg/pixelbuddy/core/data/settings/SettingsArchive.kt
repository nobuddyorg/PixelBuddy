package io.github.nobuddyorg.pixelbuddy.core.data.settings

import androidx.datastore.core.CorruptionException
import io.github.nobuddyorg.pixelbuddy.core.data.icons.CustomIconStore
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * All settings in one `.zip` (#21), with the pictures the apps' own icons use, to move them to another phone:
 * `pixelbuddy-settings.json` (the settings file as stored) and `icon-images/<sha-256>.png`.
 *
 * Reading trusts nothing: entry count and sizes are limited, entry names with path tricks refuse the whole archive,
 * settings from a newer version are refused, and pictures are decoded again, up to [MAX_IMAGE_SIDE]. Entry names
 * are never used as file paths.
 */
object SettingsArchive {
    const val SETTINGS_ENTRY: String = "pixelbuddy-settings.json"
    private const val IMAGES_DIR = "icon-images/"

    const val MAX_SETTINGS_BYTES: Int = 1024 * 1024
    const val MAX_IMAGE_BYTES: Int = 2 * 1024 * 1024

    /**
     * A stored icon has [CustomIconStore.SIZE] pixels on a side, with room for hand-made files. Far below what a picked
     * photo may have: an interlaced PNG is decoded in full whatever size is asked for, and a small file can hold a huge
     * one.
     */
    const val MAX_IMAGE_SIDE: Int = 4 * CustomIconStore.SIZE
    const val MAX_ENTRIES: Int = 512
    const val MAX_TOTAL_BYTES: Long = 64L * 1024 * 1024

    /** A read archive, not applied yet. [images] are the raw PNGs by their name in the archive. */
    class Archive(
        val settings: Settings,
        val images: Map<String, ByteArray>,
    )

    /** Why an archive was refused. */
    enum class Problem {
        /** Not a `.zip` at all. */
        NotAnArchive,

        /** A `.zip`, but without PixelBuddy's settings. */
        NoSettings,

        /** Made by a newer PixelBuddy; it may hold settings this version would lose. */
        NewerVersion,

        /** Too many entries or an entry too large. */
        TooLarge,

        /** An entry name that tries to leave the archive (`../`, absolute paths). */
        UnsafeEntry,

        /** The settings in it can't be read. */
        Unreadable,
    }

    sealed interface ReadResult {
        data class Read(
            val archive: Archive,
        ) : ReadResult

        data class Refused(
            val problem: Problem,
        ) : ReadResult
    }

    /**
     * Writes [settings] and the pictures they use from [images] to [output] (left open). Blocking. Without the Wi-Fi
     * and the place the phone was last at (#162): they belong to this phone, an import keeps its own, and a shared
     * file mustn't tell where it was. Without the background pictures too, also the cartridges': a photo of your own
     * stays on this phone.
     */
    fun write(
        settings: Settings,
        images: CustomIconStore,
        output: OutputStream,
    ) {
        val exported =
            settings.copy(
                version = SettingsSchema.CURRENT_VERSION,
                cartridges =
                    settings.cartridges.copy(seenWifi = null, seenPlace = null).withoutBackgroundPictures(),
                appearance = settings.appearance.copy(background = settings.appearance.background.copy(image = null)),
            )
        val zip = ZipOutputStream(output)
        zip.putNextEntry(ZipEntry(SETTINGS_ENTRY))
        zip.write(SettingsSerializer.json.encodeToString(Settings.serializer(), exported).encodeToByteArray())
        zip.closeEntry()
        for (name in settings.iconImages.sorted()) {
            val bytes = images.bytes(name) ?: continue
            zip.putNextEntry(ZipEntry("$IMAGES_DIR$name.png"))
            zip.write(bytes)
            zip.closeEntry()
        }
        zip.finish()
    }

    /** Reads an archive from [input] (left open) without changing anything. Blocking. */
    suspend fun read(input: InputStream): ReadResult {
        var settingsBytes: ByteArray? = null
        val images = HashMap<String, ByteArray>()
        var entries = 0
        var total = 0L
        try {
            val zip = ZipInputStream(input)
            while (true) {
                val entry = zip.nextEntry ?: break
                val name = entry.name
                if (!isSafe(name)) return refused(Problem.UnsafeEntry)
                if (++entries > MAX_ENTRIES) return refused(Problem.TooLarge)
                if (entry.isDirectory) continue
                val limit =
                    when {
                        name == SETTINGS_ENTRY -> MAX_SETTINGS_BYTES

                        name.startsWith(IMAGES_DIR) -> MAX_IMAGE_BYTES

                        // Something a newer version added, or junk: skipped, never extracted.
                        else -> continue
                    }
                val bytes = zip.readAtMost(limit) ?: return refused(Problem.TooLarge)
                total += bytes.size
                if (total > MAX_TOTAL_BYTES) return refused(Problem.TooLarge)
                if (name == SETTINGS_ENTRY) {
                    settingsBytes = bytes
                } else {
                    val image = name.removePrefix(IMAGES_DIR).removeSuffix(".png")
                    if (CustomIconStore.isValidName(image)) images[image] = bytes
                }
            }
        } catch (_: IOException) {
            // ZipException for a broken archive, EOFException for a cut-off one.
            return refused(Problem.NotAnArchive)
        } catch (_: IllegalArgumentException) {
            // An entry name that isn't UTF-8, e.g. from an old Windows tool.
            return refused(Problem.NotAnArchive)
        }
        if (entries == 0) return refused(Problem.NotAnArchive)
        val raw = settingsBytes ?: return refused(Problem.NoSettings)
        val version =
            try {
                SettingsSerializer.json
                    .parseToJsonElement(raw.decodeToString())
                    .jsonObject["version"]
                    ?.jsonPrimitive
                    ?.intOrNull ?: 1
            } catch (_: IllegalArgumentException) {
                return refused(Problem.Unreadable)
            }
        if (version > SettingsSchema.CURRENT_VERSION) return refused(Problem.NewerVersion)
        val settings =
            try {
                SettingsSerializer().readFrom(ByteArrayInputStream(raw))
            } catch (_: CorruptionException) {
                return refused(Problem.Unreadable)
            }
        return ReadResult.Read(Archive(settings, images.filterKeys { it in settings.iconImages }))
    }

    /**
     * The settings to store for [archive], replacing [current]: the archive's pictures go into [images] (decoded
     * again, so they get this phone's names), apps it refers to wait for their install, and the setup, a focus that
     * is on and the Wi-Fi and place the cartridges saw stay as they are. Overrides whose picture is missing or broken
     * use the app's icon, and so do all without [images] (null: nowhere to keep pictures). Blocking. The one place
     * that knows what belongs to this phone (#176).
     */
    fun restore(
        archive: Archive,
        current: Settings,
        images: CustomIconStore?,
    ): Settings {
        val renamed =
            if (images == null) {
                emptyMap()
            } else {
                archive.images
                    .mapNotNull { (name, bytes) ->
                        val result = images.import(ByteArrayInputStream(bytes), MAX_IMAGE_SIDE)
                        (result as? CustomIconStore.ImportResult.Imported)?.let { name to it.name }
                    }.toMap()
            }
        val imported = archive.settings
        val restored = fromAnotherPhone(imported)
        // Shortcuts pinned to home only exist on the phone they were pinned on (#265): this phone keeps the ones of its
        // usual setup. While a cartridge brought its apps those are put aside, and home's are the cartridge's: the
        // usual ones go back into the usual setup, not the cartridge's into it.
        val ownShortcuts = current.cartridges.usualShortcuts ?: current.favoriteShortcuts
        val importedApps = restored.cartridges.usual.apps
        val cartridgeApps = CartridgePart.Apps in restored.cartridges.appliedParts && importedApps != null
        // The background's choices (the phone's wallpaper, darker, retro) come from the file, for the same home
        // screen; the picture itself is never in one, so this phone keeps its own, the usual setup's while a cartridge
        // brought the rest. With the file's cartridge bringing the rest, it waits in the usual setup the same way.
        val ownPicture =
            if (CartridgePart.Rest in current.cartridges.appliedParts) {
                current.cartridges.usual.rest
                    ?.background
                    ?.image
            } else {
                current.appearance.background.image
            }
        val cartridgeRest =
            CartridgePart.Rest in restored.cartridges.appliedParts && restored.cartridges.usual.rest != null
        return restored.copy(
            iconOverrides = imported.iconOverrides.map { it.copy(image = it.image?.let(renamed::get)) },
            setup = current.setup,
            // A widget only exists on the phone it was added on: this phone keeps its own, in the imported place.
            widget = current.widget.copy(below = imported.widget.below),
            // Home shows the usual setup's, or, with a cartridge in that brings its apps, none: that cartridge's
            // stayed on the other phone, and the usual ones come back with the usual setup.
            favoriteShortcuts = if (cartridgeApps) emptyList() else ownShortcuts,
            appearance =
                restored.appearance.copy(
                    background = restored.appearance.background.copy(image = ownPicture.takeUnless { cartridgeRest }),
                ),
            // A focus that is on belongs to this phone (#95): an import neither starts nor ends it.
            focus = imported.focus.withRunning(current.focus),
            // So do the Wi-Fi and the place the triggers saw (#102): an import doesn't make one look new.
            cartridges =
                imported.cartridges
                    .copy(seenWifi = current.cartridges.seenWifi, seenPlace = current.cartridges.seenPlace)
                    .withIconImages(renamed::get)
                    .withoutFavoriteShortcuts()
                    .withoutBackgroundPictures()
                    .let { cartridges ->
                        if (!cartridgeApps) return@let cartridges
                        val usualApps = checkNotNull(cartridges.usual.apps).copy(shortcuts = ownShortcuts)
                        cartridges.copy(usual = cartridges.usual.copy(apps = usualApps))
                    }.let { cartridges ->
                        val rest = cartridges.usual.rest
                        if (!cartridgeRest || rest == null) return@let cartridges
                        val usualRest = rest.copy(background = rest.background.copy(image = ownPicture))
                        cartridges.copy(usual = cartridges.usual.copy(rest = usualRest))
                    },
        )
    }

    /**
     * [settings] written on another phone, as this phone takes them: an import ([restore]) and a restore by Android's
     * backup or phone transfer ([RestoredBackup], #224). Every app they refer to waits for its install instead of
     * being forgotten as uninstalled, the widget's id (valid only where it was added), the shortcuts among the
     * favorites (valid only where they were pinned, #265) and the background pictures (never backed up or exported)
     * stay behind.
     */
    fun fromAnotherPhone(settings: Settings): Settings {
        val local =
            settings.withoutFavoriteShortcuts().copy(
                widget = settings.widget.copy(id = null),
                appearance =
                    settings.appearance.copy(background = settings.appearance.background.copy(image = null)),
            )
        val withoutPictures = local.copy(cartridges = local.cartridges.withoutBackgroundPictures())
        return withoutPictures.copy(waitingApps = withoutPictures.appKeys)
    }

    private fun refused(problem: Problem) = ReadResult.Refused(problem)

    /** Plain relative names only: no parent references, absolute paths, drive letters or backslashes. */
    internal fun isSafe(name: String): Boolean =
        name.isNotEmpty() &&
            !name.startsWith("/") &&
            '\\' !in name &&
            ':' !in name &&
            '\u0000' !in name &&
            name.split('/').none { it == ".." || it == "." }
}

/** The rest of the current entry, or null if it is longer than [limit] bytes; also for [CartridgeArchive] (#335). */
internal fun InputStream.readAtMost(limit: Int): ByteArray? {
    val out = ByteArrayOutputStream()
    val buffer = ByteArray(16 * 1024)
    while (true) {
        val read = read(buffer)
        if (read < 0) return out.toByteArray()
        if (out.size() + read > limit) return null
        out.write(buffer, 0, read)
    }
}
