package io.github.nobuddyorg.pixelbuddy.core.data.icons

import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.drawable.Drawable
import android.util.Xml
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.toDrawable
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserException
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.roundToInt

/** An installed icon pack (#267): an app that answers one of [IconPackSource.THEME_ACTIONS]. */
data class IconPack(
    val packageName: String,
    val label: String,
)

/**
 * Android's side of the icon packs (#267): finding them and reading their resources. A seam, so parsing and picking
 * are tested with a fake pack.
 */
interface IconPackHost {
    /** The installed icon packs, by label. */
    fun packs(): List<IconPack>

    /** The version code of [pack], or null if it isn't installed. */
    fun version(pack: String): Long?

    /** [read] on [pack]'s XML resource [name] (`appfilter`, `drawable`), or null if it has none or is gone. */
    fun <T> readXml(
        pack: String,
        name: String,
        read: (XmlPullParser) -> T,
    ): T?

    /** [pack]'s drawable [name] for [densityDpi], or null if it has none or is gone. */
    fun drawable(
        pack: String,
        name: String,
        densityDpi: Int,
    ): Drawable?
}

/**
 * What an icon pack's `appfilter.xml` says (#267): the drawable for each app's component, and for the apps the pack
 * doesn't draw, the [backs] to put their own icon on, the [mask] that cuts it, the [upon] drawn over it and the
 * [scale] it is drawn at. Android documents no such file: it is a convention of launchers and packs, the one ADW
 * Launcher started and Nova and others read.
 */
data class AppFilter(
    /** Drawable by component, `package/class`. */
    val components: Map<String, String> = emptyMap(),
    val backs: List<String> = emptyList(),
    val mask: String? = null,
    val upon: String? = null,
    val scale: Float = 1f,
) {
    /** Whether the pack changes the apps it doesn't draw: puts them on a back, cuts them or draws over them. */
    val decorates: Boolean get() = backs.isNotEmpty() || mask != null || upon != null

    /**
     * The drawable for [component]: the one for this exact activity, else one for another activity of its app, as
     * apps rename their main activity now and then and packs lag behind.
     */
    fun drawableFor(component: ComponentName): String? = components[component.key] ?: byPackage[component.packageName]

    /** The first drawable for each app, for [drawableFor]. */
    private val byPackage: Map<String, String> by lazy {
        val packages = HashMap<String, String>()
        components.forEach { (key, drawable) -> packages.putIfAbsent(key.substringBefore('/'), drawable) }
        packages
    }

    /** The back for [component]: one of [backs], always the same one for an app. */
    fun backFor(component: ComponentName): String? =
        backs.takeIf { it.isNotEmpty() }?.let { it[abs(component.key.hashCode() % it.size)] }

    companion object {
        /** Reads an `appfilter.xml`; what it doesn't understand is skipped. */
        fun parse(parser: XmlPullParser): AppFilter {
            val components = LinkedHashMap<String, String>()
            val backs = mutableListOf<String>()
            var mask: String? = null
            var upon: String? = null
            var scale = 1f
            parser.forEachStartTag { tag ->
                when (tag) {
                    "item" -> {
                        val component = componentKey(parser.attribute("component"))
                        val drawable = parser.attribute("drawable")?.takeIf(String::isNotBlank)
                        // The first one wins, like in other launchers: later lines are often older duplicates.
                        if (component != null && drawable != null) components.putIfAbsent(component, drawable)
                    }

                    "iconback" -> {
                        backs += parser.images()
                    }

                    "iconmask" -> {
                        mask = parser.images().firstOrNull() ?: mask
                    }

                    "iconupon" -> {
                        upon = parser.images().firstOrNull() ?: upon
                    }

                    "scale" -> {
                        scale = parser.attribute("factor")?.toFloatOrNull()?.takeIf { it.isFinite() } ?: scale
                    }
                }
            }
            return AppFilter(components, backs, mask, upon, scale.coerceIn(MIN_SCALE, MAX_SCALE))
        }

        /** `ComponentInfo{package/class}` as `package/class`, a class starting with a dot in its package; or null. */
        internal fun componentKey(value: String?): String? {
            val inner = value?.trim()?.removePrefix("ComponentInfo{")?.removeSuffix("}") ?: return null
            val pkg = inner.substringBefore('/', "").trim()
            val cls = inner.substringAfter('/', "").trim()
            if (pkg.isEmpty() || cls.isEmpty()) return null
            return "$pkg/" + if (cls.startsWith('.')) pkg + cls else cls
        }

        private const val MIN_SCALE = 0.2f
        private const val MAX_SCALE = 1f
    }
}

/** The names in a pack's `drawable.xml` (#267): every icon it has, for picking one by hand. */
internal fun parseDrawableList(parser: XmlPullParser): List<String> {
    val names = LinkedHashSet<String>()
    parser.forEachStartTag { tag ->
        if (tag == "item") parser.attribute("drawable")?.takeIf(String::isNotBlank)?.let(names::add)
    }
    return names.toList()
}

private val ComponentName.key: String get() = "$packageName/$className"

private fun XmlPullParser.attribute(name: String): String? = getAttributeValue(null, name)

/** The `img1`, `img2`, … attributes of a tag, in their order. */
private fun XmlPullParser.images(): List<String> =
    (0 until attributeCount)
        .filter { getAttributeName(it).startsWith("img") }
        .sortedBy { getAttributeName(it).removePrefix("img").toIntOrNull() ?: Int.MAX_VALUE }
        .map { getAttributeValue(it) }
        .filter(String::isNotBlank)

private inline fun XmlPullParser.forEachStartTag(block: (String) -> Unit) {
    var event = eventType
    while (event != XmlPullParser.END_DOCUMENT) {
        if (event == XmlPullParser.START_TAG) block(name)
        event = next()
    }
}

/**
 * Icon packs (#267): the installed ones, and an app's icon from one. A pack's `appfilter.xml` is read once per pack
 * version, so an updated pack is read again. Parsing is forgiving: lines it doesn't understand are skipped, and a
 * broken file is like none, so the apps keep their own icons.
 */
class IconPackSource(
    private val host: IconPackHost,
) {
    /** The parsed `appfilter.xml` by `package@version`. */
    private val filters = ConcurrentHashMap<String, AppFilter>()

    /** The installed icon packs, by label. Asks the package manager: call it off the main thread. */
    fun installed(): List<IconPack> = host.packs()

    /** The version of [pack], or null if it isn't installed. */
    fun version(pack: String): Long? = host.version(pack)

    /** [pack]'s `appfilter.xml` at [version]; empty if it has none or it can't be read. */
    fun filter(
        pack: String,
        version: Long,
    ): AppFilter {
        val key = "$pack@$version"
        filters[key]?.let { return it }
        val filter = readOrNull { host.readXml(pack, APP_FILTER, AppFilter::parse) } ?: AppFilter()
        // Only one version of a pack is installed at a time.
        filters.keys.removeIf { it.startsWith("$pack@") }
        filters[key] = filter
        return filter
    }

    /**
     * [component]'s icon from [pack] at [version]: the pack's drawable for it, else its [own] icon on the pack's back,
     * cut by its mask, under its front. Null if the pack has neither, so the app keeps its own icon as it is.
     */
    fun icon(
        pack: String,
        version: Long,
        component: ComponentName,
        densityDpi: Int,
        own: () -> Drawable?,
    ): Drawable? {
        val filter = filter(pack, version)
        filter.drawableFor(component)?.let { name -> host.drawable(pack, name, densityDpi)?.let { return it } }
        if (!filter.decorates) return null
        val icon = own() ?: return null
        val bitmap =
            decorate(
                own = icon,
                back = filter.backFor(component)?.let { host.drawable(pack, it, densityDpi) },
                mask = filter.mask?.let { host.drawable(pack, it, densityDpi) },
                upon = filter.upon?.let { host.drawable(pack, it, densityDpi) },
                scale = filter.scale,
                size = DECORATED_SIZE,
            )
        return bitmap.toDrawable(Resources.getSystem())
    }

    /**
     * Every drawable of [pack] at [version] to pick one by hand (#267), those it has for [component] first: its
     * `drawable.xml` where it has one, else the ones in its `appfilter.xml`.
     */
    fun drawables(
        pack: String,
        version: Long,
        component: ComponentName? = null,
    ): List<String> {
        val filter = filter(pack, version)
        val listed = readOrNull { host.readXml(pack, DRAWABLE_LIST, ::parseDrawableList) }.orEmpty()
        val all =
            listed.ifEmpty {
                filter.components.values
                    .distinct()
                    .sorted()
            }
        val first = component?.let(filter::drawableFor)
        return if (first == null) all else listOf(first) + (all - first)
    }

    /** [pack]'s drawable [name] as a [size] × [size] picture, e.g. to keep as an app's own icon; null if gone. */
    fun picture(
        pack: String,
        name: String,
        densityDpi: Int,
        size: Int,
    ): Bitmap? {
        val drawable = host.drawable(pack, name, densityDpi) ?: return null
        return createBitmap(size, size).also { drawable.drawInto(Canvas(it), 0, size) }
    }

    companion object {
        /** The intents icon packs answer: ADW Launcher's, which most packs declare, and Nova's. */
        val THEME_ACTIONS: List<String> = listOf("org.adw.launcher.THEMES", "com.novalauncher.THEME")

        private const val APP_FILTER = "appfilter"
        private const val DRAWABLE_LIST = "drawable"

        /** Side of an app's own icon dressed in a pack's back, mask and front: big enough for every icon style. */
        internal const val DECORATED_SIZE: Int = 192

        /**
         * [own] at [scale] on [back], cut by [mask] (where the mask is opaque, the icon is cut away, as other
         * launchers read it) and under [upon], as a [size] × [size] picture. The mask cuts only the app's icon, so the
         * back stays whole.
         */
        internal fun decorate(
            own: Drawable,
            back: Drawable?,
            mask: Drawable?,
            upon: Drawable?,
            scale: Float,
            size: Int,
        ): Bitmap {
            val result = createBitmap(size, size)
            val canvas = Canvas(result)
            back?.drawInto(canvas, 0, size)
            val icon = createBitmap(size, size)
            val inset = ((1f - scale) * size / 2f).roundToInt()
            own.drawInto(Canvas(icon), inset, size - inset)
            if (mask != null) {
                val cut = createBitmap(size, size).also { mask.drawInto(Canvas(it), 0, size) }
                val paint = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT) }
                Canvas(icon).drawBitmap(cut, 0f, 0f, paint)
                cut.recycle()
            }
            canvas.drawBitmap(icon, 0f, 0f, null)
            icon.recycle()
            upon?.drawInto(canvas, 0, size)
            return result
        }

        /** A pack's file that can't be read is like none: the apps keep their own icons. */
        private inline fun <T> readOrNull(read: () -> T?): T? =
            try {
                read()
            } catch (_: XmlPullParserException) {
                null
            } catch (_: IOException) {
                null
            } catch (_: Resources.NotFoundException) {
                null
            }
    }
}

/** Draws this drawable into [from]..[to] on both axes of [canvas], leaving its bounds as they were. */
private fun Drawable.drawInto(
    canvas: Canvas,
    from: Int,
    to: Int,
) {
    val before = copyBounds()
    setBounds(from, from, to, to)
    draw(canvas)
    bounds = before
}

/** The icon packs on this phone, from the package manager. Packs are visible through the `<queries>` in the manifest. */
class PlatformIconPackHost(
    context: Context,
) : IconPackHost {
    private val packageManager = context.packageManager

    /** Each pack's resources, by `package@version`: reading them again for every icon would be slow. */
    private val resources = ConcurrentHashMap<String, Resources>()

    // The app's manifest declares both theme actions in its <queries>; this library has no manifest entry of its own.
    @SuppressLint("QueryPermissionsNeeded")
    override fun packs(): List<IconPack> =
        IconPackSource.THEME_ACTIONS
            .flatMap { action -> packageManager.queryIntentActivities(Intent(action), 0) }
            .distinctBy { it.activityInfo.packageName }
            .map { IconPack(it.activityInfo.packageName, it.loadLabel(packageManager).toString()) }
            .sortedBy { it.label.lowercase() }

    override fun version(pack: String): Long? =
        try {
            packageManager.getPackageInfo(pack, 0).longVersionCode
        } catch (_: PackageManager.NameNotFoundException) {
            null
        }

    // A pack's files are named in its own appfilter.xml, so they can only be looked up by name.
    @SuppressLint("DiscouragedApi")
    override fun <T> readXml(
        pack: String,
        name: String,
        read: (XmlPullParser) -> T,
    ): T? {
        val res = resourcesOf(pack) ?: return null
        val id = res.getIdentifier(name, "xml", pack)
        if (id != 0) return res.getXml(id).use(read)
        // Some packs keep the file in their assets instead.
        return try {
            res.assets.open("$name.xml").use { stream ->
                read(Xml.newPullParser().apply { setInput(stream, null) })
            }
        } catch (_: IOException) {
            null
        }
    }

    @SuppressLint("DiscouragedApi") // As in readXml: the names come from the pack.
    override fun drawable(
        pack: String,
        name: String,
        densityDpi: Int,
    ): Drawable? {
        val res = resourcesOf(pack) ?: return null
        val id = res.getIdentifier(name, "drawable", pack).takeIf { it != 0 } ?: res.getIdentifier(name, "mipmap", pack)
        if (id == 0) return null
        return try {
            res.getDrawableForDensity(id, densityDpi, null)
        } catch (_: Resources.NotFoundException) {
            null
        }
    }

    private fun resourcesOf(pack: String): Resources? {
        val version = version(pack) ?: return null
        val key = "$pack@$version"
        resources[key]?.let { return it }
        return try {
            packageManager.getResourcesForApplication(pack).also {
                resources.keys.removeIf { old -> old.startsWith("$pack@") }
                resources[key] = it
            }
        } catch (_: PackageManager.NameNotFoundException) {
            null
        }
    }
}
