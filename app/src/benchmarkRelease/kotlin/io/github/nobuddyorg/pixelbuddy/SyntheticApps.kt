package io.github.nobuddyorg.pixelbuddy

import android.content.ComponentName
import android.graphics.Color
import android.graphics.Rect
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.os.Bundle
import android.os.Process
import android.os.UserHandle
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppShortcut
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppShortcuts
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppSource
import io.github.nobuddyorg.pixelbuddy.core.data.apps.LauncherApp
import io.github.nobuddyorg.pixelbuddy.core.data.icons.IconLoader
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.merge

/**
 * A home with many apps for the benchmarks (#261): [COUNT] apps with made-up names under every letter, a few of them
 * work apps. They can't be opened; their icons are drawn here. Only in the benchmark build.
 */
internal object SyntheticApps {
    const val COUNT = 300

    private const val PACKAGE = "synthetic.app"

    /** Every letter starts some names. */
    private val starts =
        listOf(
            "Al",
            "Be",
            "Ca",
            "Do",
            "El",
            "Fa",
            "Gi",
            "Ho",
            "Il",
            "Ju",
            "Ki",
            "Lu",
            "Ma",
            "No",
            "Om",
            "Pa",
            "Qu",
            "Ri",
            "Sa",
            "Ti",
            "Ul",
            "Ve",
            "Wa",
            "Xe",
            "Yo",
            "Ze",
        )
    private val middles = listOf("bar", "cor", "dex", "fin", "gol", "hap", "kin", "lor", "mex", "nor", "pix", "ros")
    private val ends = listOf("", " Mail", " Maps", " Notes", " Pay", " Chat", " Photos", " Music", " News", " Fit")

    /** One app in 40 is a work app (user serial 10), as on a phone with a work profile. */
    private const val WORK_EVERY = 40

    val apps: List<LauncherApp> =
        List(COUNT) { i ->
            val pkg = "$PACKAGE$i"
            val work = i % WORK_EVERY == WORK_EVERY / 2
            LauncherApp(
                key = AppKey(pkg, "$pkg.Main", if (work) 10 else 0),
                label = starts[i % starts.size] + middles[i / starts.size % middles.size] + ends[i * 7 % ends.size],
                component = ComponentName(pkg, "$pkg.Main"),
                user = Process.myUserHandle(),
                isMainProfile = !work,
            )
        }

    fun isSynthetic(packageName: String) = packageName.startsWith(PACKAGE)

    fun isSynthetic(app: LauncherApp) = isSynthetic(app.component.packageName)

    /** An adaptive icon of its own for each app: a coloured circle on another colour, as many launcher icons are. */
    fun icon(app: LauncherApp): Drawable {
        val hue = (app.component.packageName.hashCode() and Int.MAX_VALUE) % HUES
        val background = ColorDrawable(Color.HSVToColor(floatArrayOf(hue.toFloat(), 0.6f, 0.5f)))
        val circle =
            GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.HSVToColor(floatArrayOf(((hue + HUES / 2) % HUES).toFloat(), 0.4f, 0.95f)))
            }
        // Inside the adaptive icon's safe zone, which every mask leaves visible.
        return AdaptiveIconDrawable(background, InsetDrawable(circle, SAFE_ZONE_INSET))
    }

    private const val HUES = 360
    private const val SAFE_ZONE_INSET = 0.3f
}

/**
 * The phone's apps from [real], or [SyntheticApps] while [show] says so. Synthetic apps open nothing, have no
 * shortcuts and are never removed; the stored real apps stay, as [real] still knows them as installed.
 */
internal class SyntheticAppSource(
    private val real: AppSource,
) : AppSource {
    @Volatile
    private var synthetic = false

    private val switched = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** Lists the [synthetic] apps or the phone's from now on; the apps are loaded again if that changes. */
    fun show(synthetic: Boolean) {
        if (this.synthetic == synthetic) return
        this.synthetic = synthetic
        switched.tryEmit(Unit)
    }

    override fun loadApps(): List<LauncherApp> = if (synthetic) SyntheticApps.apps else real.loadApps()

    override fun changes(): Flow<Unit> = merge(real.changes(), switched)

    override fun start(
        component: ComponentName,
        user: UserHandle,
        sourceBounds: Rect?,
        options: Bundle?,
    ) {
        if (!SyntheticApps.isSynthetic(component.packageName)) real.start(component, user, sourceBounds, options)
    }

    override fun showDetails(
        component: ComponentName,
        user: UserHandle,
        sourceBounds: Rect?,
    ) {
        if (!SyntheticApps.isSynthetic(component.packageName)) real.showDetails(component, user, sourceBounds)
    }

    override fun uninstall(
        packageName: String,
        user: UserHandle,
    ) {
        if (!SyntheticApps.isSynthetic(packageName)) real.uninstall(packageName, user)
    }

    override fun isRemoved(key: AppKey) = !SyntheticApps.isSynthetic(key.packageName) && real.isRemoved(key)

    override fun shortcuts(app: LauncherApp): AppShortcuts =
        if (SyntheticApps.isSynthetic(app)) AppShortcuts.None else real.shortcuts(app)

    override fun allShortcuts(apps: List<LauncherApp>): AppShortcuts =
        real.allShortcuts(apps.filterNot(SyntheticApps::isSynthetic))

    override fun unpinShortcut(shortcut: AppShortcut) = real.unpinShortcut(shortcut)

    override fun pinnedShortcutIds(app: LauncherApp): Set<String>? =
        if (SyntheticApps.isSynthetic(app)) null else real.pinnedShortcutIds(app)

    override fun startShortcut(
        shortcut: AppShortcut,
        sourceBounds: Rect?,
    ) = real.startShortcut(shortcut, sourceBounds)
}

/**
 * [SyntheticApps.icon] for the synthetic apps, [real] for every other. It skips the cost of asking Android for an icon,
 * so the benchmarks measure the list, rail, search and memory at scale, not that.
 */
internal class SyntheticIconLoader(
    private val real: IconLoader,
) : IconLoader {
    override fun load(
        app: LauncherApp,
        densityDpi: Int,
    ): Drawable? = if (SyntheticApps.isSynthetic(app)) SyntheticApps.icon(app) else real.load(app, densityDpi)

    override fun version(app: LauncherApp): Long = if (SyntheticApps.isSynthetic(app)) 1L else real.version(app)

    override fun loadShortcut(
        shortcut: AppShortcut,
        densityDpi: Int,
    ): Drawable? = real.loadShortcut(shortcut, densityDpi)

    override fun packVersion(pack: String): Long? = real.packVersion(pack)

    override fun loadFromPack(
        app: LauncherApp,
        densityDpi: Int,
        pack: String,
        version: Long,
    ): Drawable? = if (SyntheticApps.isSynthetic(app)) null else real.loadFromPack(app, densityDpi, pack, version)
}
