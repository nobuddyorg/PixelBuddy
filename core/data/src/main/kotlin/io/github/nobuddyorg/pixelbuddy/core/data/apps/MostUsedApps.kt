package io.github.nobuddyorg.pixelbuddy.core.data.apps

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.FileStorage
import androidx.datastore.core.Serializer
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import io.github.nobuddyorg.pixelbuddy.core.data.store.updateOrSkip
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.time.Duration
import java.time.Instant
import kotlin.coroutines.CoroutineContext
import kotlin.math.pow

/**
 * How much [app] was opened from home lately: every launch adds 1 to its [score], and the score halves every
 * [LaunchCounts.HALF_LIFE] after that. So an app opened daily this week ranks above one opened a lot last month, and
 * one opened only now and then fades away by itself. [lastMillis] is the time of the last launch (milliseconds since
 * 1970, UTC), which is also when [score] was worked out.
 */
@Serializable
data class AppLaunches(
    val app: AppKey,
    val score: Double,
    val lastMillis: Long,
) {
    /** The [score] as it is at [now], halved for the time since the last launch. */
    fun scoreAt(now: Instant): Double {
        // A clock set back doesn't make a score grow.
        val since = (now.toEpochMilli() - lastMillis).coerceAtLeast(0)
        return score * 0.5.pow(since.toDouble() / LaunchCounts.HALF_LIFE.toMillis())
    }
}

/**
 * The apps PixelBuddy opened, and how much, for the most used apps in the search. Only launches from home count:
 * PixelBuddy has no usage access for this, so apps opened from a notification in the shade or another launcher don't.
 * At most [MAX_APPS] apps are kept.
 */
@Serializable
data class LaunchCounts(
    val apps: List<AppLaunches> = emptyList(),
) {
    /**
     * [app] was opened at [at]: its score halves for the time since its last launch, then grows by 1. With more than
     * [MAX_APPS] apps the lowest scores go, never [app] itself: a new app has to be able to climb.
     */
    fun opened(
        app: AppKey,
        at: Instant,
    ): LaunchCounts {
        val before = apps.firstOrNull { it.app == app }
        val now = AppLaunches(app, (before?.scoreAt(at) ?: 0.0) + 1, at.toEpochMilli())
        val others = apps.filterNot { it.app == app }
        val kept = if (others.size < MAX_APPS) others else others.sortedWith(ranking(at)).take(MAX_APPS - 1)
        return LaunchCounts(kept + now)
    }

    /**
     * Every app, the most used first: by the score at [now], then by the last launch. All scores halve at the same
     * pace, so the order only changes with a launch, not as time goes by.
     */
    fun ranked(now: Instant): List<AppKey> = apps.sortedWith(ranking(now)).map { it.app }

    /** Without [removed] (they were uninstalled). */
    fun without(removed: Set<AppKey>): LaunchCounts =
        if (apps.none { it.app in removed }) this else LaunchCounts(apps.filterNot { it.app in removed })

    companion object {
        /** Apps kept at most; the search shows far fewer. */
        const val MAX_APPS: Int = 50

        /** A score halves in this time: a launch a week ago counts half as much as one now. */
        val HALF_LIFE: Duration = Duration.ofDays(7)

        private fun ranking(now: Instant) =
            compareByDescending<AppLaunches> { it.scoreAt(now) }.thenByDescending { it.lastMillis }
    }
}

/**
 * The [LaunchCounts] behind the most used apps in the search, in a small file of their own: not with the settings, so
 * they aren't exported (#21) or backed up, stay on this phone, and opening an app doesn't rewrite the settings. Read
 * once when home starts reading [counts]; written off the main thread on each launch.
 */
class MostUsedApps(
    private val store: DataStore<LaunchCounts>,
) : PerAppData {
    val counts: Flow<LaunchCounts> = store.data.distinctUntilChanged()

    /** [app] opened from home at [at]. */
    suspend fun record(
        app: AppKey,
        at: Instant,
    ) {
        store.updateOrSkip { it.opened(app, at) }
    }

    override suspend fun storedApps(): Set<AppKey> = counts.first().apps.mapTo(HashSet()) { it.app }

    override suspend fun forget(apps: Set<AppKey>) {
        if (apps.isEmpty()) return
        store.updateOrSkip { it.without(apps) }
    }

    /** Deletes every count. */
    suspend fun clear() {
        if (counts.first().apps.isEmpty()) return
        store.updateOrSkip { LaunchCounts() }
    }

    /**
     * Deletes every count whenever [enabled] says the most used apps are off, so turning them off deletes them at
     * once, however that happens (the settings, an import). Runs as long as [enabled] does.
     */
    suspend fun clearWhileOff(enabled: Flow<Boolean>) {
        enabled.distinctUntilChanged().collect { on -> if (!on) clear() }
    }

    companion object {
        /** File name inside the no-backup files directory. */
        const val FILE_NAME: String = "most-used.json"

        /**
         * Opens the store at [file]. [context] must be application-wide and contain a Job (e.g.
         * `Dispatchers.IO + SupervisorJob()`); only one store per file may exist in a process. A file that can't be
         * read starts over empty: they are only counts.
         */
        fun create(
            file: File,
            context: CoroutineContext,
        ): MostUsedApps =
            MostUsedApps(
                DataStore
                    .Builder(FileStorage(LaunchCountsSerializer) { file }, context)
                    .setCorruptionHandler(ReplaceFileCorruptionHandler { LaunchCounts() })
                    .build(),
            )
    }
}

/** [LaunchCounts] as JSON; properties from a newer version are ignored. */
internal object LaunchCountsSerializer : Serializer<LaunchCounts> {
    private val json = Json { ignoreUnknownKeys = true }

    override val defaultValue: LaunchCounts = LaunchCounts()

    override suspend fun readFrom(input: InputStream): LaunchCounts =
        try {
            json.decodeFromString(LaunchCounts.serializer(), input.readBytes().decodeToString())
        } catch (e: IllegalArgumentException) {
            // SerializationException is an IllegalArgumentException.
            throw CorruptionException("Unreadable launch counts", e)
        }

    override suspend fun writeTo(
        t: LaunchCounts,
        output: OutputStream,
    ) {
        output.write(json.encodeToString(LaunchCounts.serializer(), t).encodeToByteArray())
    }
}
