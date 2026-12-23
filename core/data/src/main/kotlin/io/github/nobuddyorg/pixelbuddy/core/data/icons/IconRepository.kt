package io.github.nobuddyorg.pixelbuddy.core.data.icons

import android.content.Context
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppShortcut
import io.github.nobuddyorg.pixelbuddy.core.data.apps.LauncherApp
import io.github.nobuddyorg.pixelbuddy.core.data.settings.IconLook
import io.github.nobuddyorg.pixelbuddy.core.data.settings.IconStyles
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.IconRenderer
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.IconShape
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.IconStyle
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.PixelImage
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt

/** Loads an app's original icon; a seam for tests. */
interface IconLoader {
    fun load(
        app: LauncherApp,
        densityDpi: Int,
    ): Drawable?

    /** Changes when the app is updated. */
    fun version(app: LauncherApp): Long

    /** A shortcut's icon (#17), or null if it has none or is gone. */
    fun loadShortcut(
        shortcut: AppShortcut,
        densityDpi: Int,
    ): Drawable? = null

    /** The installed version of the icon pack [pack] (#267), or null if it isn't installed. */
    fun packVersion(pack: String): Long? = null

    /**
     * [app]'s icon from the icon pack [pack] at [version] (#267): the pack's own one, or the app's icon dressed in the
     * pack's back and mask; null if the pack has neither for it, so the app's own icon is used.
     */
    fun loadFromPack(
        app: LauncherApp,
        densityDpi: Int,
        pack: String,
        version: Long,
    ): Drawable? = null

    /** [app]'s icon: from the icon [pack] first (#267), where it has one, else the app's own. */
    fun load(
        app: LauncherApp,
        densityDpi: Int,
        pack: IconPackVersion?,
    ): Drawable? = pack?.let { loadFromPack(app, densityDpi, it.pack, it.version) } ?: load(app, densityDpi)
}

/** An installed icon [pack] (#267, its package) at its [version]: part of the cache key of its icons. */
data class IconPackVersion(
    val pack: String,
    val version: Long,
) {
    override fun toString(): String = "$pack@$version"
}

/** App icons from the phone, or from an installed icon pack through [packs] (#267). */
class LauncherIconLoader(
    private val context: Context,
    private val packs: IconPackSource = IconPackSource(PlatformIconPackHost(context)),
) : IconLoader {
    private val launcherApps = context.getSystemService(LauncherApps::class.java)

    override fun packVersion(pack: String): Long? = packs.version(pack)

    override fun loadFromPack(
        app: LauncherApp,
        densityDpi: Int,
        pack: String,
        version: Long,
    ): Drawable? = packs.icon(pack, version, app.component, densityDpi) { load(app, densityDpi) }

    override fun load(
        app: LauncherApp,
        densityDpi: Int,
    ): Drawable? =
        launcherApps
            .getActivityList(app.component.packageName, app.user)
            .firstOrNull { it.componentName == app.component }
            ?.getIcon(densityDpi)

    override fun loadShortcut(
        shortcut: AppShortcut,
        densityDpi: Int,
    ): Drawable? =
        try {
            val query =
                LauncherApps
                    .ShortcutQuery()
                    .setPackage(shortcut.app.component.packageName)
                    .setShortcutIds(listOf(shortcut.id))
                    .setQueryFlags(
                        LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or
                            LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
                            LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED,
                    )
            launcherApps
                .getShortcuts(query, shortcut.app.user)
                ?.firstOrNull()
                ?.let { launcherApps.getShortcutIconDrawable(it, densityDpi) }
        } catch (_: SecurityException) {
            // No longer the default home app.
            null
        } catch (_: IllegalStateException) {
            // The profile got locked.
            null
        }

    /**
     * The package's last update time for the main profile. Other profiles' package info isn't visible, so their
     * install time is used; the icon fingerprint still catches icon changes there.
     */
    override fun version(app: LauncherApp): Long =
        if (app.isMainProfile) {
            runCatching {
                context.packageManager
                    .getPackageInfo(
                        app.component.packageName,
                        0,
                    ).lastUpdateTime
            }.getOrDefault(0L)
        } else {
            launcherApps
                .getActivityList(app.component.packageName, app.user)
                .firstOrNull { it.componentName == app.component }
                ?.firstInstallTime ?: 0L
        }
}

/**
 * Pixelated or neon app icons. Renders the source at [IconStyle.sourceSize], runs the [IconRenderer] and caches the
 * result in memory and on disk. Work runs on [dispatcher] with limited parallelism; the list asks for visible icons first, so they come
 * first.
 */
class IconRepository(
    private val loader: IconLoader,
    private val cache: IconCache,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default.limitedParallelism(2),
    /** For [prewarm] and checking cached icons again: one at a time, so icons on screen keep [dispatcher]. */
    private val background: CoroutineDispatcher = Dispatchers.Default.limitedParallelism(1),
    /** Pictures imported as app icons (#14). */
    private val images: CustomIconStore? = null,
) {
    /** Drawn sources for [preview], by app, density, size and shape: drawn once per editor session. */
    private val previewSources = ConcurrentHashMap<String, Source>()

    /** Shortcut icons (#17), only in memory: few, and only while a menu is open. */
    private val shortcutIcons = ConcurrentHashMap<String, Bitmap>()

    /**
     * App id, density and icon pack → verified base (version, icon fingerprint, density, icon pack) for this session.
     * With the pack in both (#267), switching packs never finds the other pack's icon as checked.
     */
    private val verified = ConcurrentHashMap<String, String>()

    /** The installed version of each icon pack asked for (#267), [NOT_INSTALLED] if none, until the next [recheck]. */
    private val packVersions = ConcurrentHashMap<String, Long>()

    /** Where cached icons are checked again (#260): on [background], so icons on screen keep [dispatcher]. */
    private val checks = CoroutineScope(SupervisorJob() + background)

    /** The icons being checked again, so one shown many times is checked once. */
    private val checking: MutableSet<String> = ConcurrentHashMap.newKeySet()

    private val _generation = MutableStateFlow(0)

    /** Increases whenever cached icons may be outdated; icon UIs reload when it changes. */
    val generation: StateFlow<Int> = _generation

    /** How long renders took on this phone (#29), for Settings → About. */
    val timings: RenderTimings = RenderTimings()

    /** Number of icons rendered, for tests and diagnostics. */
    @Volatile
    var renderCount: Int = 0
        private set

    /** The pixelated icon of [app] in [style], or null if the app has no icon (anymore). */
    suspend fun icon(
        app: LauncherApp,
        style: IconStyle,
        densityDpi: Int,
        layer: IconLayer = IconLayer.Full,
    ): Bitmap? = icon(app, IconLook(style, layer), densityDpi)

    /**
     * The icon of [app] as [look] says; an imported picture that is gone falls back to the app's icon. Smooth neon
     * icons are drawn at [sizePx], the size on screen (home's 48 dp by default).
     */
    suspend fun icon(
        app: LauncherApp,
        look: IconLook,
        densityDpi: Int,
        sizePx: Int = iconPx(densityDpi),
    ): Bitmap? = withContext(dispatcher) { cachedIcon(app, look, densityDpi, sizePx) }

    private fun cachedIcon(
        app: LauncherApp,
        wanted: IconLook,
        densityDpi: Int,
        sizePx: Int,
    ): Bitmap? {
        val image = wanted.image
        if (image != null) imageIcon(app, wanted.style, image, densityDpi, sizePx)?.let { return it }
        val pack = installed(wanted.pack)
        val look = IconLook(wanted.style, wanted.layer, pack = pack?.pack)
        val id = app.key.id
        val session = session(id, densityDpi, pack)
        val styleKey = styleKey(look, sizePx)
        verified[session]?.let { base -> cache.get(id, base, styleKey)?.let { return it } }
        // Not checked in this process yet (a restart, a re-check): the icon cached last time shows at once, and the
        // app's icon is loaded and compared in the background; only a changed one is drawn again (#260). The pack is
        // in the style key, so this is never another pack's icon (#267).
        cache.getAny(id, styleKey)?.let { cached ->
            if (checking.add("$session|$styleKey")) {
                checks.launch {
                    try {
                        checkAgain(cached, app, look, pack, densityDpi, sizePx, styleKey)
                    } finally {
                        checking.remove("$session|$styleKey")
                    }
                }
            }
            return cached
        }
        return verifiedIcon(app, look, pack, densityDpi, sizePx, styleKey)
    }

    /** [pack] at its installed version (#267), or null without one or if it isn't installed: the apps' own icons. */
    private fun installed(pack: String?): IconPackVersion? {
        if (pack == null) return null
        val version = packVersions.getOrPut(pack) { loader.packVersion(pack) ?: NOT_INSTALLED }
        return if (version == NOT_INSTALLED) null else IconPackVersion(pack, version)
    }

    /**
     * Loads [app]'s icon, from [pack] where it has one, notes its base as checked and returns the icon cached for it,
     * drawn first if needed.
     */
    private fun verifiedIcon(
        app: LauncherApp,
        look: IconLook,
        pack: IconPackVersion?,
        densityDpi: Int,
        sizePx: Int,
        styleKey: String,
    ): Bitmap? {
        val id = app.key.id
        val drawable = loader.load(app, densityDpi, pack) ?: return null
        val base =
            "$RENDERER|${loader.version(app)}|${IconSourceRenderer.fingerprint(drawable)}|$densityDpi" +
                pack?.let { "|$it" }.orEmpty()
        verified[session(id, densityDpi, pack)] = base
        cache.get(id, base, styleKey)?.let { return it }

        val start = System.nanoTime()
        val bitmap = Source.of(drawable, look.style, look.layer, sizePx).draw(look.style, sizePx)
        timings.record(look.style.neon != null, System.nanoTime() - start)
        renderCount++
        cache.put(id, base, styleKey, bitmap)
        return bitmap
    }

    /**
     * The background half of [cachedIcon]: an icon other than the one [shown] (or one that is gone) makes the icons on
     * screen reload.
     */
    private fun checkAgain(
        shown: Bitmap,
        app: LauncherApp,
        look: IconLook,
        pack: IconPackVersion?,
        densityDpi: Int,
        sizePx: Int,
        styleKey: String,
    ) {
        val bitmap = verifiedIcon(app, look, pack, densityDpi, sizePx, styleKey)
        if (bitmap == null) cache.invalidate(app.key.id)
        if (bitmap == null || !bitmap.sameAs(shown)) _generation.value++
    }

    /**
     * The icon of [app] as [look] says, if it is in memory and checked in this process: for the first frame of an icon
     * on screen, without waiting for [icon] (#260). Null otherwise; [icon] then brings it.
     */
    fun peek(
        app: LauncherApp,
        look: IconLook,
        densityDpi: Int,
        sizePx: Int = iconPx(densityDpi),
    ): Bitmap? {
        val id = app.key.id
        val image = look.image
        if (image != null) {
            cache.peek(id, imageBase(image, densityDpi), styleKey(IconLook(look.style, image = image), sizePx))?.let {
                return it
            }
        }
        // Only a pack whose version is known: this must not wait for the package manager.
        val pack =
            look.pack?.let { name ->
                val version = packVersions[name] ?: return null
                if (version == NOT_INSTALLED) null else IconPackVersion(name, version)
            }
        val base = verified[session(id, densityDpi, pack)] ?: return null
        return cache.peek(id, base, styleKey(IconLook(look.style, look.layer, pack = pack?.pack), sizePx))
    }

    /** [app] drawn from the imported picture [image], or null if the picture is gone. */
    private fun imageIcon(
        app: LauncherApp,
        style: IconStyle,
        image: String,
        densityDpi: Int,
        sizePx: Int,
    ): Bitmap? {
        val base = imageBase(image, densityDpi)
        val styleKey = styleKey(IconLook(style, image = image), sizePx)
        cache.get(app.key.id, base, styleKey)?.let { return it }
        val start = System.nanoTime()
        val source = images?.load(image, style.sourcePx(sizePx)) ?: return null
        val bitmap = Source(style.shape, source).draw(style, sizePx)
        timings.record(style.neon != null, System.nanoTime() - start)
        renderCount++
        cache.put(app.key.id, base, styleKey, bitmap)
        return bitmap
    }

    /**
     * [app] in [style] for the icon editor's live preview. The source is drawn once per session ([endPreview]
     * forgets it) and nothing is cached on disk, so trying styles leaves no files behind. A cancelled preview stops
     * before rendering, so only the latest style costs time.
     */
    suspend fun preview(
        app: LauncherApp,
        style: IconStyle,
        densityDpi: Int,
        sizePx: Int = iconPx(densityDpi),
    ): Bitmap? = preview(app, IconLook(style), densityDpi, sizePx)

    /** Like [preview] for a whole [look]: another layer of the app's icon or an imported picture. */
    suspend fun preview(
        app: LauncherApp,
        look: IconLook,
        densityDpi: Int,
        sizePx: Int = iconPx(densityDpi),
    ): Bitmap? =
        withContext(dispatcher) {
            val style = look.style
            val kind =
                when {
                    style.original -> "original|${style.originalShape}|${style.themed}"
                    style.neon != null -> "neon"
                    else -> "${style.shape}"
                }
            val pack = installed(look.pack)
            val key = "${app.key.id}|$densityDpi|${style.sourcePx(sizePx)}|$kind|${look.layer}|${look.image}|$pack"
            val source =
                previewSources[key] ?: run {
                    val image = look.image?.let { images?.load(it, style.sourcePx(sizePx)) }
                    if (image != null) {
                        Source(style.shape, image)
                    } else {
                        val drawable = loader.load(app, densityDpi, pack) ?: return@withContext null
                        Source.of(drawable, style, look.layer, sizePx)
                    }.also { previewSources[key] = it }
                }
            ensureActive()
            source.draw(style, sizePx)
        }

    /** [shortcut]'s icon pixelated in [style] (#17), or null if it has none. */
    suspend fun shortcutIcon(
        shortcut: AppShortcut,
        style: IconStyle,
        densityDpi: Int,
        sizePx: Int = iconPx(densityDpi) / 2,
    ): Bitmap? =
        withContext(dispatcher) {
            val key = "${shortcut.key}|$style|$densityDpi|$sizePx"
            shortcutIcons[key] ?: run {
                val drawable = loader.loadShortcut(shortcut, densityDpi) ?: return@withContext null
                val source = Source.of(drawable, style, IconLayer.Full, sizePx)
                ensureActive()
                source.draw(style, sizePx).also {
                    renderCount++
                    shortcutIcons[key] = it
                }
            }
        }

    /**
     * [picture] (e.g. album art, #25) pixelated in [style] as it is, never masked to an icon shape. Pictures stay
     * pixel art with a neon style: photos give no useful outlines. Not cached: home asks only when the picture
     * changes.
     */
    suspend fun pixelate(
        picture: Bitmap,
        style: IconStyle,
    ): Bitmap =
        withContext(dispatcher) {
            // The original look keeps the picture as it is, at the size of an imported one.
            if (style.original) return@withContext CustomIconStore.fitted(picture, CustomIconStore.SIZE)
            val pixel = style.copy(neon = null)
            val size = pixel.sourceSize
            val fitted = CustomIconStore.fitted(picture, size)
            val pixels = IntArray(size * size).also { fitted.getPixels(it, 0, size, 0, 0, size, size) }
            fitted.recycle()
            ensureActive()
            IconRenderer
                .render(PixelImage(size, size, pixels), pixel.copy(shape = IconShape.FreeStanding), size)
                .toBitmap()
        }

    /** The app's own icon at [sizePx], to compare with the pixelated one. */
    suspend fun original(
        app: LauncherApp,
        sizePx: Int,
        densityDpi: Int,
    ): Bitmap? =
        withContext(dispatcher) {
            val drawable = loader.load(app, densityDpi) ?: return@withContext null
            IconSourceRenderer.render(drawable, sizePx).toBitmap()
        }

    /** The editor closed: forget its sources. */
    fun endPreview() = previewSources.clear()

    /**
     * After a style change: renders every app in [styles] ahead, one at a time in the background, so icons further
     * down the list are ready too; icons on screen are requested by home itself and come first. Then removes cached
     * icons of styles no longer in use, but not of [keep]: styles a cartridge can bring back (#102), each with its icon
     * size in dp. Those aren't rendered here. The cache holds an app's icons from one source only, so a kept style with
     * another icon pack or picture for the app is still drawn again.
     */
    suspend fun prewarm(
        apps: List<LauncherApp>,
        styles: IconStyles,
        densityDpi: Int,
        iconDp: Int = ICON_DP,
        keep: List<Pair<IconStyles, Int>> = emptyList(),
    ) {
        val sizePx = iconPx(densityDpi, iconDp)
        val kept = keep.map { (keptStyles, dp) -> keptStyles to iconPx(densityDpi, dp) }
        val inUse = HashSet<String>()
        for (app in apps) {
            val look = installedLook(styles, app)
            inUse += styleKeys(look, sizePx)
            kept.forEach { (keptStyles, px) -> inUse += styleKeys(installedLook(keptStyles, app), px) }
            withContext(background) { cachedIcon(app, look, densityDpi, sizePx) }
        }
        withContext(background) { cache.retainStyles(inUse) }
    }

    /** [app]'s look in [styles], without an icon pack that isn't installed. */
    private fun installedLook(
        styles: IconStyles,
        app: LauncherApp,
    ): IconLook = styles.lookFor(app.key).let { it.copy(pack = installed(it.pack)?.pack) }

    /** The cache keys [look] uses: with an imported picture also the app's own icon, in case the picture is gone. */
    private fun styleKeys(
        look: IconLook,
        sizePx: Int,
    ): List<String> =
        listOfNotNull(styleKey(look, sizePx), look.image?.let { styleKey(look.copy(image = null), sizePx) })

    /**
     * The cache key of a look: style and either the layer or the imported picture (#14), and the icon pack (#267);
     * smooth neon icons also depend on the size. Without a pack it is what it was before packs, so cached icons stay.
     */
    private fun styleKey(
        look: IconLook,
        sizePx: Int,
    ): String {
        val key =
            when {
                look.image != null -> "${look.style}|image|${look.image}"
                look.pack != null -> "${look.style}|${look.layer}|pack|${look.pack}"
                else -> "${look.style}|${look.layer}"
            }
        return if (look.style.smooth) "$key|${sizePx}px" else key
    }

    /** The key of [verified]: app, density and the icon pack with its version (#267). */
    private fun session(
        id: String,
        densityDpi: Int,
        pack: IconPackVersion?,
    ): String = "$id|$densityDpi" + pack?.let { "|$it" }.orEmpty()

    /** A drawn icon, ready for the renderer: [shape] for pixel styles, [colours] for neon ones (#29). */
    private class Source(
        val shape: IconShape,
        val image: PixelImage,
        val colours: PixelImage? = null,
    ) {
        fun draw(
            style: IconStyle,
            sizePx: Int,
        ): Bitmap = IconRenderer.render(image, style.copy(shape = shape), sizePx, colours).toBitmap()

        companion object {
            /** [drawable] for [style]; an original icon is drawn at [sizePx] at once, as the phone shows it. */
            fun of(
                drawable: Drawable,
                style: IconStyle,
                layer: IconLayer,
                sizePx: Int,
            ): Source {
                if (style.original) {
                    val shown =
                        IconSourceRenderer.renderShown(drawable, sizePx, layer, style.originalShape, style.themed)
                    return Source(IconShape.FreeStanding, shown)
                }
                if (style.neon != null) {
                    val (shapes, colours) = IconSourceRenderer.neonSources(drawable, style.sourceSize, layer)
                    return Source(style.shape, shapes, colours)
                }
                val shape = IconSourceRenderer.shapeFor(drawable, style.shape)
                return Source(shape, IconSourceRenderer.render(drawable, style.sourceSize, layer, shape))
            }
        }
    }

    /**
     * Apps may have changed (installed, updated, icon theme): re-check fingerprints on the next request. Cheap: an
     * unchanged icon is served from the cache again.
     */
    fun recheck() {
        verified.clear()
        packVersions.clear()
        shortcutIcons.clear()
        _generation.value++
    }

    /** The apps now installed: icons of all others are deleted from the cache (#56). */
    fun retainApps(apps: List<LauncherApp>) = cache.retainApps(apps.mapTo(HashSet()) { it.key.id })

    /** Android asks for memory back (home is in the background): most decoded icons go, the files stay. */
    fun trimMemory() = cache.trimMemory()

    /** Configuration changed (density, theme): also drop decoded icons from memory. */
    fun onConfigurationChanged() {
        cache.clearMemory()
        recheck()
    }

    companion object {
        /** The renderer's version, first in every base: icons drawn by an older one are drawn again. */
        private const val RENDERER = "r${IconRenderer.VERSION}"

        /** The base of an app's icon drawn from the imported picture [image] (#14). */
        private fun imageBase(
            image: String,
            densityDpi: Int,
        ): String = "$RENDERER|image|$image|$densityDpi"

        /** Default icon size on home. */
        const val ICON_DP: Int = 48

        /** Home's icon size ([iconDp]) in pixels at [densityDpi]: the size smooth neon icons are drawn at. */
        fun iconPx(
            densityDpi: Int,
            iconDp: Int = ICON_DP,
        ): Int = (iconDp * densityDpi / BASELINE_DPI).roundToInt()

        private const val BASELINE_DPI = 160f

        /** In [packVersions]: the pack isn't installed. */
        private const val NOT_INSTALLED = Long.MIN_VALUE
    }
}

/** The size a source is drawn at for this style: original icons at the size on screen, the others for the renderer. */
private fun IconStyle.sourcePx(sizePx: Int): Int = if (original) sizePx else sourceSize

private fun PixelImage.toBitmap(): Bitmap = Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
