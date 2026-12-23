package io.github.nobuddyorg.pixelbuddy.core.data.settings

import androidx.datastore.core.CorruptionException
import io.github.nobuddyorg.pixelbuddy.core.data.background.BackgroundStore
import io.github.nobuddyorg.pixelbuddy.core.data.icons.CustomIconStore
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Cartridges in a file of their own (#335): one, a few or all of them, to keep or to take to another phone without the
 * rest of the settings. A `.zip` like the settings' export ([SettingsArchive]):
 * - `pixelbuddy-cartridges.json`: [TYPE] as its `type`, so no other file passes for one, the file's [CURRENT_VERSION]
 *   as `version`, the settings version its cartridges are written in ([SettingsSchema]) as `settingsVersion`, and the
 *   `cartridges`, each with its `name` and its `content` as the settings store it ([CartridgeContent]).
 * - `icon-images/<sha-256>.png`: the pictures of the apps' own icons the cartridges use, as in the settings' export.
 * - `background-images/<sha-256>.jpg`: the cartridges' background pictures. The settings' export leaves them out; a
 *   cartridge exported on its own takes its own picture along, as it is part of how it looks.
 *
 * Without what belongs to one phone: no id (its NFC tags hold it), no NFC tag, Wi-Fi or place, no shortcuts among the
 * favorites (#265, they open only on the phone they were pinned on) and no weather place saved where the phone was.
 * An import adds the cartridges next to the ones there are ([added]), never in place of one.
 *
 * A cartridge given to someone else (#336, [writeShared]) is the same file with `leftOut`: the [ShareItem]s that stay
 * with the one who shared it. The other phone fills them with its own ([CartridgeSharing.complete]); files without it
 * are someone's own cartridges, moved to another phone. Reading trusts nothing,
 * as [SettingsArchive.read] does: entry count and sizes are limited, entry names with path tricks refuse the whole
 * file, a newer file is refused, and pictures are decoded again by their stores. Entry names are never file paths.
 */
object CartridgeArchive {
    const val ENTRY: String = "pixelbuddy-cartridges.json"

    /** The file's `type`: what tells a cartridge file from any other JSON in a `.zip`. */
    const val TYPE: String = "pixelbuddy-cartridges"

    /**
     * The file's type when a cartridge is shared (#336): PixelBuddy opens files of this type only, so it isn't offered
     * for every `.zip`. The share sheet and the share's file provider give it; an app that types files by their name
     * hands on `application/zip` instead, and those open with "Import cartridges".
     */
    const val MIME_TYPE: String = "application/vnd.pixelbuddy.cartridges+zip"

    /**
     * The file's own version. Up by one when the file changes in a way an older version would read wrongly; a new
     * cartridge part is the settings' version's business ([SettingsSchema]), which the file carries as well. Each new
     * version keeps reading the older files, and adds its fixture next to `cartridges-v1.zip` in the tests.
     */
    const val CURRENT_VERSION: Int = 1

    private const val ICONS_DIR = "icon-images/"
    private const val BACKGROUNDS_DIR = "background-images/"

    const val MAX_JSON_BYTES: Int = 1024 * 1024
    const val MAX_ICON_BYTES: Int = SettingsArchive.MAX_IMAGE_BYTES
    const val MAX_ICON_SIDE: Int = SettingsArchive.MAX_IMAGE_SIDE

    /** A stored background is a JPEG of at most 2400 pixels on its longer side: a few MB at most. */
    const val MAX_BACKGROUND_BYTES: Int = 8 * 1024 * 1024

    /** More than a stored background's [BackgroundStore.MAX_PX], as [SettingsArchive.MAX_IMAGE_SIDE] is for icons. */
    const val MAX_BACKGROUND_SIDE: Int = 4096
    const val MAX_ENTRIES: Int = SettingsArchive.MAX_ENTRIES
    const val MAX_TOTAL_BYTES: Long = SettingsArchive.MAX_TOTAL_BYTES

    /** One cartridge as a file holds it: its name and what it puts in, nothing that puts it in by itself. */
    @Serializable
    data class SharedCartridge(
        val name: String = "",
        val content: CartridgeContent = CartridgeContent(),
    )

    /** The JSON entry as it is written. */
    @Serializable
    private data class Contents(
        val type: String,
        val version: Int,
        val settingsVersion: Int,
        val cartridges: List<SharedCartridge>,
        /** The names of the [ShareItem]s left out of a cartridge given to someone else (#336); null for your own. */
        val leftOut: List<String>? = null,
    )

    /**
     * A read file, nothing added yet. [icons] and [backgrounds] are the raw pictures by their names in the file.
     * [leftOut] are the items someone who gave it to you kept for themselves (#336); null for a file of your own.
     */
    class Archive(
        val cartridges: List<SharedCartridge>,
        val icons: Map<String, ByteArray>,
        val backgrounds: Map<String, ByteArray>,
        val leftOut: Set<ShareItem>? = null,
    ) {
        /** Given by someone else (#336): their apps are matched to this phone's, and what they left out is yours. */
        val fromSomeoneElse: Boolean get() = leftOut != null

        /** With only [cartridges] and the pictures they still use, e.g. once made whole for this phone. */
        fun with(cartridges: List<SharedCartridge>): Archive {
            val rests = cartridges.mapNotNull { it.content.rest }
            val iconNames = rests.flatMapTo(HashSet()) { it.iconImages }
            val backgroundNames = rests.mapNotNullTo(HashSet()) { it.background.image }
            return Archive(
                cartridges,
                icons.filterKeys { it in iconNames },
                backgrounds.filterKeys { it in backgroundNames },
                leftOut,
            )
        }
    }

    /** Why a file was refused. */
    enum class Problem {
        /** Not a `.zip` at all. */
        NotAnArchive,

        /** PixelBuddy's settings, not cartridges: Back up & move imports those. */
        SettingsFile,

        /** A `.zip`, but without cartridges. */
        NotCartridges,

        /** Made by a newer PixelBuddy; it may hold what this version would lose. */
        NewerVersion,

        /** Too many entries or an entry too large. */
        TooLarge,

        /** An entry name that tries to leave the archive (`../`, absolute paths). */
        UnsafeEntry,

        /** The cartridges in it can't be read. */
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
     * The cartridges [ids] of [settings] as a file holds them, in the user's order; all of them for null. The one in
     * the slot as home has its parts now: what changed while it is in is saved into it only as it comes out.
     */
    fun shared(
        settings: Settings,
        ids: Set<String>? = null,
    ): List<SharedCartridge> {
        val slot = settings.cartridges
        return slot.cartridges
            .filter { ids == null || it.id in ids }
            .map { cartridge ->
                val content =
                    if (cartridge.id == slot.loaded) {
                        cartridge.content.with(CartridgeContent.of(settings, slot.appliedParts))
                    } else {
                        cartridge.content
                    }
                SharedCartridge(cartridge.label, content.withoutFavoriteShortcuts().withoutWeatherHere())
            }
    }

    /**
     * Writes the cartridges [ids] of [settings] (all for null, see [shared]) with their pictures from [icons] and
     * [backgrounds] to [output] (left open); a picture without its store stays out, and the app's icon or the sky
     * shows instead after an import. Blocking. Returns how many cartridges it wrote.
     */
    fun write(
        settings: Settings,
        ids: Set<String>?,
        icons: CustomIconStore?,
        backgrounds: BackgroundStore?,
        output: OutputStream,
    ): Int {
        val cartridges = shared(settings, ids)
        writeFile(cartridges, null, icons, backgrounds, output)
        return cartridges.size
    }

    /**
     * Writes the cartridge [id] of [settings] for someone else (#336) to [output] (left open): only the chosen [items]
     * ([CartridgeSharing.only]) and the pictures they use, with the items left out named, so the other phone fills
     * them with its own. Blocking. False if there is no such cartridge.
     */
    fun writeShared(
        settings: Settings,
        id: String,
        items: Set<ShareItem>,
        icons: CustomIconStore?,
        backgrounds: BackgroundStore?,
        output: OutputStream,
    ): Boolean {
        val cartridge = shared(settings, setOf(id)).singleOrNull() ?: return false
        val leftOut = CartridgeSharing.leftOut(cartridge.content, items)
        val content = CartridgeSharing.only(cartridge.content, items)
        writeFile(listOf(cartridge.copy(content = content)), leftOut.map { it.name }, icons, backgrounds, output)
        return true
    }

    private fun writeFile(
        cartridges: List<SharedCartridge>,
        leftOut: List<String>?,
        icons: CustomIconStore?,
        backgrounds: BackgroundStore?,
        output: OutputStream,
    ) {
        val contents = Contents(TYPE, CURRENT_VERSION, SettingsSchema.CURRENT_VERSION, cartridges, leftOut)
        val zip = ZipOutputStream(output)
        zip.putNextEntry(ZipEntry(ENTRY))
        zip.write(SettingsSerializer.json.encodeToString(Contents.serializer(), contents).encodeToByteArray())
        zip.closeEntry()
        val rests = cartridges.mapNotNull { it.content.rest }
        for (name in rests.flatMapTo(sortedSetOf()) { it.iconImages }) {
            val bytes = icons?.bytes(name) ?: continue
            zip.putNextEntry(ZipEntry("$ICONS_DIR$name.png"))
            zip.write(bytes)
            zip.closeEntry()
        }
        for (name in rests.mapNotNullTo(sortedSetOf()) { it.background.image }) {
            val bytes = backgrounds?.bytes(name) ?: continue
            zip.putNextEntry(ZipEntry("$BACKGROUNDS_DIR$name.jpg"))
            zip.write(bytes)
            zip.closeEntry()
        }
        zip.finish()
    }

    /** Reads a file from [input] (left open) without changing anything. Blocking. */
    suspend fun read(input: InputStream): ReadResult {
        var json: ByteArray? = null
        var settingsFile = false
        val icons = HashMap<String, ByteArray>()
        val backgrounds = HashMap<String, ByteArray>()
        var entries = 0
        var total = 0L
        try {
            val zip = ZipInputStream(input)
            while (true) {
                val entry = zip.nextEntry ?: break
                val name = entry.name
                if (!SettingsArchive.isSafe(name)) return refused(Problem.UnsafeEntry)
                if (++entries > MAX_ENTRIES) return refused(Problem.TooLarge)
                if (entry.isDirectory) continue
                if (name == SettingsArchive.SETTINGS_ENTRY) settingsFile = true
                val limit =
                    when {
                        name == ENTRY -> MAX_JSON_BYTES

                        name.startsWith(ICONS_DIR) -> MAX_ICON_BYTES

                        name.startsWith(BACKGROUNDS_DIR) -> MAX_BACKGROUND_BYTES

                        // Something a newer version added, a settings file, or junk: skipped, never extracted.
                        else -> continue
                    }
                val bytes = zip.readAtMost(limit) ?: return refused(Problem.TooLarge)
                total += bytes.size
                if (total > MAX_TOTAL_BYTES) return refused(Problem.TooLarge)
                when {
                    name == ENTRY -> {
                        json = bytes
                    }

                    name.startsWith(ICONS_DIR) -> {
                        val image = name.removePrefix(ICONS_DIR).removeSuffix(".png")
                        if (CustomIconStore.isValidName(image)) icons[image] = bytes
                    }

                    else -> {
                        val image = name.removePrefix(BACKGROUNDS_DIR).removeSuffix(".jpg")
                        if (BackgroundStore.isValidName(image)) backgrounds[image] = bytes
                    }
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
        val raw = json ?: return refused(if (settingsFile) Problem.SettingsFile else Problem.NotCartridges)
        val parsed = cartridges(raw)
        val cartridges = parsed.cartridges ?: return refused(parsed.problem ?: Problem.Unreadable)
        val leftOut = parsed.leftOut
        if (cartridges.isEmpty()) return refused(Problem.NotCartridges)
        val iconNames =
            cartridges.flatMapTo(HashSet()) {
                it.content.rest
                    ?.iconImages
                    .orEmpty()
            }
        val backgroundNames =
            cartridges.mapNotNullTo(HashSet()) {
                it.content.rest
                    ?.background
                    ?.image
            }
        return ReadResult.Read(
            Archive(
                cartridges,
                icons.filterKeys { it in iconNames },
                backgrounds.filterKeys { it in backgroundNames },
                leftOut,
            ),
        )
    }

    /** The cartridges in a JSON entry, or the [problem] with it. */
    private class Parsed(
        val cartridges: List<SharedCartridge>? = null,
        val problem: Problem? = null,
        val leftOut: Set<ShareItem>? = null,
    )

    private fun bad(problem: Problem) = Parsed(problem = problem)

    /** The cartridges in the JSON entry [raw]. */
    private suspend fun cartridges(raw: ByteArray): Parsed {
        val file =
            try {
                SettingsSerializer.json.parseToJsonElement(raw.decodeToString()) as? JsonObject
            } catch (_: IllegalArgumentException) {
                null
            } ?: return bad(Problem.Unreadable)
        val type = (file["type"] as? JsonPrimitive)?.takeIf { it.isString }?.content
        if (type != TYPE) return bad(Problem.NotCartridges)
        val version = file["version"].intOr(1) ?: return bad(Problem.Unreadable)
        val settingsVersion = file["settingsVersion"].intOr(1) ?: return bad(Problem.Unreadable)
        val newer = version > CURRENT_VERSION || settingsVersion > SettingsSchema.CURRENT_VERSION
        if (newer) return bad(Problem.NewerVersion)
        val list = file["cartridges"] as? JsonArray ?: return bad(Problem.Unreadable)
        // Given by someone else (#336): what they kept. Anything but a list of names reads as a file of your own.
        val leftOut =
            (file["leftOut"] as? JsonArray)?.let { names ->
                ShareItem.of(names.mapNotNull { (it as? JsonPrimitive)?.takeIf { name -> name.isString }?.content })
            }
        // Read as the settings are, as their cartridges: what an older version wrote is upgraded by the settings'
        // steps, and what a hand-edited file could break is made whole (#226). Only the name and what it puts in are
        // taken: an id, a Wi-Fi or a place a file might hold anyway stays out.
        val wrapped =
            buildJsonObject {
                put("version", settingsVersion)
                putJsonObject("cartridges") { put("list", list) }
            }
        val settings =
            try {
                SettingsSerializer().readFrom(wrapped.toString().byteInputStream())
            } catch (_: CorruptionException) {
                return bad(Problem.Unreadable)
            }
        return Parsed(
            settings.cartridges.list.map { cartridge ->
                SharedCartridge(
                    Cartridge.clean(cartridge.name) ?: UNNAMED,
                    cartridge.content.withoutFavoriteShortcuts().withoutWeatherHere(),
                )
            },
            leftOut = leftOut,
        )
    }

    /**
     * The cartridges of [archive] with their pictures kept in [icons] and [backgrounds], decoded again, so they get
     * this phone's names. A picture that is missing, broken, too big or has no store to go to leaves the app's icon, or
     * the sky. Blocking.
     */
    fun withPictures(
        archive: Archive,
        icons: CustomIconStore?,
        backgrounds: BackgroundStore?,
    ): List<SharedCartridge> {
        val iconNames =
            if (icons == null) {
                emptyMap()
            } else {
                archive.icons
                    .mapNotNull { (name, bytes) ->
                        val result = icons.import(bytes.inputStream(), MAX_ICON_SIDE)
                        (result as? CustomIconStore.ImportResult.Imported)?.let { name to it.name }
                    }.toMap()
            }
        val backgroundNames =
            if (backgrounds == null) {
                emptyMap()
            } else {
                archive.backgrounds
                    .mapNotNull { (name, bytes) ->
                        val result = backgrounds.import(bytes.inputStream(), MAX_BACKGROUND_SIDE)
                        (result as? BackgroundStore.ImportResult.Imported)?.let { name to it.name }
                    }.toMap()
            }
        return archive.cartridges.map { shared ->
            val content = shared.content.withIconImages(iconNames::get)
            val rest = content.rest ?: return@map shared.copy(content = content)
            val image = rest.background.image?.let(backgroundNames::get)
            shared.copy(content = content.copy(rest = rest.copy(background = rest.background.copy(image = image))))
        }
    }

    /** Whether [count] more cartridges fit next to the ones in [settings] ([CartridgeSettings.MAX_CARTRIDGES]). */
    fun fits(
        settings: Settings,
        count: Int,
    ): Boolean = settings.cartridges.cartridges.size + count <= CartridgeSettings.MAX_CARTRIDGES

    /**
     * [settings] with [cartridges] added after the ones there are, never in place of one: each with a new id from
     * [newId], a name no other cartridge has ([uniqueName]) and no NFC tag, Wi-Fi or place, which stay on the phone
     * they were set up on. The apps they refer to that nothing here does yet wait for their install, as after an
     * import of the settings; not those of cartridges [fromSomeoneElse] (#336), which [CartridgeSharing.complete] made
     * whole for this phone, its own shortcuts among the favorites included. Unchanged if they don't all fit ([fits]).
     */
    fun added(
        settings: Settings,
        cartridges: List<SharedCartridge>,
        newId: () -> String = { Cartridge.newId() },
        fromSomeoneElse: Boolean = false,
    ): Settings {
        if (cartridges.isEmpty() || !fits(settings, cartridges.size)) return settings
        val slot = settings.cartridges
        val names = slot.cartridges.mapTo(ArrayList()) { it.label }
        val ids = slot.list.mapTo(HashSet()) { it.id }
        val added =
            cartridges.map { shared ->
                val name = uniqueName(shared.name, names).also { names += it }
                val id = generateSequence { newId() }.first { Cartridge.isValidId(it) && it !in ids }.also { ids += it }
                Cartridge(id, name, if (fromSomeoneElse) shared.content else shared.content.withoutFavoriteShortcuts())
            }
        if (fromSomeoneElse) return settings.copy(cartridges = slot.copy(list = slot.list + added))
        val newApps = added.flatMapTo(HashSet()) { it.content.appKeys } - settings.appKeys
        return settings.copy(
            cartridges = slot.copy(list = slot.list + added),
            waitingApps = settings.waitingApps + newApps,
        )
    }

    /**
     * [name] as a cartridge's name, cleaned up ([Cartridge.clean]), with the first free number after it if another of
     * [taken] has it already, whatever its case: "Gaming (2)", "Gaming (3)" and so on. A number it had already counts
     * on, so a second "Gaming (2)" becomes "Gaming (3)". Cut to fit [Cartridge.MAX_NAME] with the number.
     */
    fun uniqueName(
        name: String,
        taken: Collection<String>,
    ): String {
        val clean = Cartridge.clean(name) ?: UNNAMED
        val names = taken.mapTo(HashSet()) { it.lowercase() }
        if (clean.lowercase() !in names) return clean
        val base = clean.replace(NUMBERED, "")
        return generateSequence(2) { it + 1 }
            .map { number ->
                val suffix = " ($number)"
                Cartridge.clean(base.take(Cartridge.MAX_NAME - suffix.length).trimEnd() + suffix) ?: suffix.trim()
            }.first { it.lowercase() !in names }
    }

    /** Without a weather place saved where the phone was: that is one phone's place, like a cartridge's. */
    private fun CartridgeContent.withoutWeatherHere(): CartridgeContent {
        val rest = rest ?: return this
        if (rest.weather.place?.fromLocation != true) return this
        return copy(rest = rest.copy(weather = rest.weather.copy(place = null)))
    }

    /** This element's whole number, [default] if there is none, or null if it is something else. */
    private fun JsonElement?.intOr(default: Int): Int? =
        when (this) {
            null -> default
            is JsonPrimitive -> if (isString) null else intOrNull
            else -> null
        }

    private fun refused(problem: Problem) = ReadResult.Refused(problem)

    /** A cartridge without a name, only from a damaged file. */
    private const val UNNAMED = "?"

    /** A number a name ends with, as [uniqueName] adds it. */
    private val NUMBERED = Regex(" \\(\\d+\\)$")
}
