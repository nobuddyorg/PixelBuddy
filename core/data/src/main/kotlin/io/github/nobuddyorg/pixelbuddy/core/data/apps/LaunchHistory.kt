package io.github.nobuddyorg.pixelbuddy.core.data.apps

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The last app started from home (#69), for showing it on home. Only this one app is kept. */
interface LaunchHistory {
    val last: StateFlow<AppKey?>

    fun record(app: AppKey)

    /** Forgets the last app, e.g. once it isn't shown any more (#160). */
    fun clear()
}

/** Kept while the app runs only, e.g. for tests. */
class InMemoryLaunchHistory(
    initial: AppKey? = null,
) : LaunchHistory {
    private val state = MutableStateFlow(initial)
    override val last: StateFlow<AppKey?> = state.asStateFlow()

    override fun record(app: AppKey) {
        state.value = app
    }

    override fun clear() {
        state.value = null
    }
}

/**
 * Kept on the phone, outside backups and the settings export, so starting an app doesn't rewrite the settings.
 */
class StoredLaunchHistory(
    context: Context,
) : LaunchHistory {
    private val preferences = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
    private val state = MutableStateFlow(read())
    override val last: StateFlow<AppKey?> = state.asStateFlow()

    override fun record(app: AppKey) {
        if (state.value == app) return
        state.value = app
        preferences.edit {
            putString(PACKAGE, app.packageName)
            putString(ACTIVITY, app.activityName)
            putLong(USER, app.userSerial)
        }
    }

    override fun clear() {
        state.value = null
        preferences.edit { clear() }
    }

    private fun read(): AppKey? {
        val packageName = preferences.getString(PACKAGE, null) ?: return null
        val activity = preferences.getString(ACTIVITY, null) ?: return null
        return AppKey(packageName, activity, preferences.getLong(USER, 0))
    }

    private companion object {
        const val FILE = "launch-history"
        const val PACKAGE = "package"
        const val ACTIVITY = "activity"
        const val USER = "user"
    }
}
