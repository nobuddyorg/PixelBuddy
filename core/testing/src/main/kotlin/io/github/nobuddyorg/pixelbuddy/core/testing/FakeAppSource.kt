package io.github.nobuddyorg.pixelbuddy.core.testing

import android.content.ComponentName
import android.graphics.Rect
import android.os.Bundle
import android.os.UserHandle
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppShortcut
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppShortcuts
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppSource
import io.github.nobuddyorg.pixelbuddy.core.data.apps.LauncherApp
import kotlinx.coroutines.flow.MutableSharedFlow

/**
 * The installed [apps] in memory, for every module's tests (#252): records what is started and asked for, and can fail.
 */
class FakeAppSource(
    /** The launchable apps; [remove] one to uninstall it, or set them and emit [changes]. */
    var apps: List<LauncherApp> = emptyList(),
) : AppSource {
    /** Emitted by [remove] or a test: the apps should be loaded again. */
    val changes = MutableSharedFlow<Unit>(extraBufferCapacity = 8)

    /**
     * Every call that does something, in order: "start", "details" or "uninstall" and the package, "shortcut" or "unpin"
     * and the shortcut's id.
     */
    val calls = mutableListOf<String>()

    /** The labels of the apps started, in order. */
    val started = mutableListOf<String>()

    /** The tapped icon's bounds of each start, in order. */
    val bounds = mutableListOf<Rect?>()

    /** The options of each start, in order, e.g. the opening animation. */
    val options = mutableListOf<Bundle?>()

    /** The labels of the shortcuts started, in order. */
    val startedShortcuts = mutableListOf<String>()

    /** Thrown by every call that does something while set, like for a disabled app or a locked profile. */
    var failure: RuntimeException? = null

    /** Thrown by [start] alone while set, like for an app removed while home shows it. */
    var startFailure: RuntimeException? = null

    /** Apps that are certainly gone ([isRemoved]). */
    val removed = mutableSetOf<AppKey>()

    /** Each app's shortcuts for its menu; none by default. */
    var shortcuts: (LauncherApp) -> AppShortcuts = { AppShortcuts.None }

    /** The shortcuts pinned to home, by package; a package missing can't be read (#265). */
    val pinned = mutableMapOf<String, Set<String>>()

    /** How often the apps were loaded. */
    var loads = 0
        private set

    /** Uninstalls [app]: gone from the list and certainly removed. */
    fun remove(app: LauncherApp) {
        apps = apps - app
        removed += app.key
        changes.tryEmit(Unit)
    }

    override fun loadApps(): List<LauncherApp> = apps.also { loads++ }

    override fun changes() = changes

    override fun start(
        component: ComponentName,
        user: UserHandle,
        sourceBounds: Rect?,
        options: Bundle?,
    ) {
        startFailure?.let { throw it }
        record("start ${component.packageName}")
        started += apps.firstOrNull { it.component == component }?.label ?: component.packageName
        bounds += sourceBounds
        this.options += options
    }

    override fun showDetails(
        component: ComponentName,
        user: UserHandle,
        sourceBounds: Rect?,
    ) = record("details ${component.packageName}")

    override fun uninstall(
        packageName: String,
        user: UserHandle,
    ) = record("uninstall $packageName")

    override fun isRemoved(key: AppKey) = key in removed

    override fun shortcuts(app: LauncherApp) = shortcuts.invoke(app)

    override fun pinnedShortcutIds(app: LauncherApp) = pinned[app.key.packageName]

    override fun startShortcut(
        shortcut: AppShortcut,
        sourceBounds: Rect?,
    ) {
        record("shortcut ${shortcut.id}")
        startedShortcuts += shortcut.label
    }

    override fun unpinShortcut(shortcut: AppShortcut) = record("unpin ${shortcut.id}")

    private fun record(call: String) {
        failure?.let { throw it }
        calls += call
    }
}

/** Shortcuts for the app labelled [label] only, each an id and its label; the other apps have none. */
fun shortcutsOf(
    label: String,
    vararg shortcuts: Pair<String, String>,
): (LauncherApp) -> AppShortcuts =
    { app ->
        if (app.label == label) {
            AppShortcuts.Available(shortcuts.map { (id, name) -> AppShortcut(app, id, name) })
        } else {
            AppShortcuts.None
        }
    }
