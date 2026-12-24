package io.github.nobuddyorg.pixelbuddy.core.data.icons

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import java.io.File
import java.io.IOException
import java.security.MessageDigest

/**
 * Two-level cache for rendered icons: memory (bounded by bytes) and PNG files in the cache directory, which Android
 * may clear at any time. Files live in one folder per app and are named after the app's base (the renderer's version,
 * the app's update time, icon fingerprint, density) and the style, so a changed base replaces all old files of that app.
 */
class IconCache(
    private val directory: File,
    memoryBytes: Int = DEFAULT_MEMORY_BYTES,
) {
    private val memory =
        object : LruCache<String, Bitmap>(memoryBytes) {
            override fun sizeOf(
                key: String,
                value: Bitmap,
            ): Int = value.allocationByteCount
        }

    fun get(
        app: String,
        base: String,
        style: String,
    ): Bitmap? {
        val key = memoryKey(app, base, style)
        memory.get(key)?.let { return it }
        val file = file(app, base, style)
        if (!file.isFile) return null
        val bitmap = BitmapFactory.decodeFile(file.path) ?: return null.also { file.delete() }
        memory.put(key, bitmap)
        return bitmap
    }

    fun put(
        app: String,
        base: String,
        style: String,
        bitmap: Bitmap,
    ) {
        // An older base's icon (app updated, icon theme changed) must not be found by [getAny] any more. Only in this
        // style: another icon pack's icon has its own style and base, and stays (#267).
        val key = memoryKey(app, base, style)
        memory
            .snapshot()
            .keys
            .filter { it != key && it.startsWith("$app|") && it.endsWith("|$style") }
            .forEach(memory::remove)
        memory.put(key, bitmap)
        try {
            write(file(app, base, style), hash(base) + "_", bitmap)
        } catch (_: IOException) {
            // Storage full, or Android cleared the cache meanwhile: the icon stays in memory and is drawn again later.
        }
    }

    /** Writes [bitmap] to [file] and deletes the files next to it whose names don't start with [current]. */
    private fun write(
        file: File,
        current: String,
        bitmap: Bitmap,
    ) {
        val folder = file.parentFile ?: return
        folder.mkdirs()
        folder
            .listFiles()
            .orEmpty()
            .filterNot { it.name.startsWith(current) }
            .forEach { it.delete() }
        // A name of its own: home and the background may draw the same icon at once.
        val temp = File.createTempFile(file.name, ".tmp", folder)
        var written = false
        try {
            // On a full disk, compress answers false instead of throwing.
            written = temp.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        } finally {
            if (!written || !temp.renameTo(file)) temp.delete()
        }
    }

    /** The icon of [app] in [style] in memory only, for a first frame that can't wait (#260). */
    fun peek(
        app: String,
        base: String,
        style: String,
    ): Bitmap? = memory.get(memoryKey(app, base, style))

    /**
     * The icon of [app] in [style] for whatever base is cached (#260): [put] keeps one base per app on disk, and per
     * app and style in memory, so there is at most one. For showing at once while the app's icon is checked again;
     * null if there is none.
     */
    fun getAny(
        app: String,
        style: String,
    ): Bitmap? {
        val prefix = "$app|"
        val suffix = "|$style"
        memory
            .snapshot()
            .entries
            .firstOrNull { (key, _) -> key.startsWith(prefix) && key.endsWith(suffix) }
            ?.let { return it.value }
        val name = "_" + hash(style) + ".png"
        val file =
            File(directory, hash(app)).listFiles().orEmpty().firstOrNull { it.name.endsWith(name) } ?: return null
        return BitmapFactory.decodeFile(file.path)
    }

    /** Drops every cached icon of [app], in memory and on disk. */
    fun invalidate(app: String) {
        val prefix = "$app|"
        memory
            .snapshot()
            .keys
            .filter { it.startsWith(prefix) }
            .forEach(memory::remove)
        File(directory, hash(app)).deleteRecursively()
    }

    /** Removes cached icons of every style but [styles], in memory and on disk (e.g. after a style change). */
    fun retainStyles(styles: Set<String>) {
        val keep = styles.mapTo(HashSet()) { "_" + hash(it) + ".png" }
        memory
            .snapshot()
            .keys
            .filter { key -> styles.none { key.endsWith("|$it") } }
            .forEach(memory::remove)
        directory
            .listFiles()
            .orEmpty()
            .flatMap { it.listFiles().orEmpty().asList() }
            .filter { file -> keep.none { file.name.endsWith(it) } }
            .forEach { it.delete() }
    }

    /**
     * Removes cached icons of every app but [apps] (key ids), in memory and on disk, so uninstalled apps leave
     * nothing behind (#56).
     */
    fun retainApps(apps: Set<String>) {
        memory
            .snapshot()
            .keys
            .filter { key -> key.substringBefore('|') !in apps }
            .forEach(memory::remove)
        val keep = apps.mapTo(HashSet(), ::hash)
        directory
            .listFiles()
            .orEmpty()
            .filter { it.isDirectory && it.name !in keep }
            .forEach { it.deleteRecursively() }
    }

    fun clearMemory() = memory.evictAll()

    /** Android asks for memory back: keep only the most recently used quarter of the icons in memory. */
    fun trimMemory() = memory.trimToSize(memory.maxSize() / 4)

    /** Bytes of icons in memory, for tests. */
    internal val memoryBytes: Int get() = memory.size()

    /** Number of icons in memory, for tests. */
    internal val memoryCount: Int get() = memory.snapshot().size

    internal fun file(
        app: String,
        base: String,
        style: String,
    ) = File(File(directory, hash(app)), hash(base) + "_" + hash(style) + ".png")

    private fun memoryKey(
        app: String,
        base: String,
        style: String,
    ) = "$app|$base|$style"

    companion object {
        const val DEFAULT_MEMORY_BYTES = 8 * 1024 * 1024

        internal fun hash(value: String): String =
            MessageDigest
                .getInstance("SHA-256")
                .digest(value.toByteArray())
                .take(16)
                .joinToString("") { "%02x".format(it) }
    }
}
