package io.github.nobuddyorg.pixelbuddy.core.data.world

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
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.coroutines.CoroutineContext

/**
 * One day of the week in skies (#199), as home saw it: how many of its reads found each cloud level ([reads], from
 * clear to overcast), and whether the last read of its evening was starry. [date] is the local day, as ISO text.
 * Nothing else: no times in apps, no unlocks, no app names.
 */
@Serializable
data class SkyDayReads(
    val date: String,
    val reads: List<Int> = List(LEVELS) { 0 },
    val starry: Boolean = false,
) {
    /** The day's sky: the cloud level most of its reads found (the calmer one of a tie), stars after a calm evening. */
    val sky: DaySky?
        get() {
            val day = runCatching { LocalDate.parse(date) }.getOrNull() ?: return null
            val counts = List(LEVELS) { reads.getOrElse(it) { 0 }.coerceAtLeast(0) }
            val most = counts.max()
            if (most == 0) return null
            return DaySky(day, counts.indexOf(most), starry)
        }

    companion object {
        /** The cloud levels of [WorldState.clouds]: clear, a few clouds, cloudy and overcast. */
        const val LEVELS: Int = 4
    }
}

/** A day's small sky (#199): its [clouds] from 0 (clear) to 3 (overcast), and [starry] after a calm evening. */
data class DaySky(
    val date: LocalDate,
    val clouds: Int,
    val starry: Boolean,
)

/** One place in the week (#199): its [date] and its [sky]; null on a day home was never looked at. */
data class WeekDay(
    val date: LocalDate,
    val sky: DaySky?,
)

/**
 * The days the week in skies is drawn from (#199): at most [DAYS], one small entry each. No numbers, no totals and
 * nothing added up over the days; a day only counts its own reads, so that its sky is the one it mostly had.
 */
@Serializable
data class SkyDays(
    val days: List<SkyDayReads> = emptyList(),
) {
    /**
     * One more read of the world: [state] at [at] in [zone] counts for its day. A read from [EVENING] on also says
     * whether that day's evening ended calm, so the last one counts. Only the [DAYS] latest days are kept.
     */
    fun read(
        state: WorldState,
        at: Instant,
        zone: ZoneId,
    ): SkyDays {
        val local = at.atZone(zone)
        val date = local.toLocalDate().toString()
        val before = days.firstOrNull { it.date == date } ?: SkyDayReads(date)
        val level = state.clouds.coerceIn(0, SkyDayReads.LEVELS - 1)
        val reads = List(SkyDayReads.LEVELS) { before.reads.getOrElse(it) { 0 } + if (it == level) 1 else 0 }
        val evening = !local.toLocalTime().isBefore(EVENING)
        val day = before.copy(reads = reads, starry = if (evening) state.starry else before.starry)
        val kept = (days.filterNot { it.date == date } + day).sortedBy { it.date }.takeLast(DAYS)
        return SkyDays(kept)
    }

    /** The seven days up to [today], the oldest first; a day without reads has no sky. */
    fun week(today: LocalDate): List<WeekDay> {
        val skies = days.mapNotNull { it.sky }.associateBy { it.date }
        return (DAYS - 1 downTo 0).map { back ->
            val date = today.minusDays(back.toLong())
            WeekDay(date, skies[date])
        }
    }

    companion object {
        /** Days kept, and shown: a week. */
        const val DAYS: Int = 7

        /** From this time on, a read says whether the evening was calm: the stars come out after it. */
        val EVENING: LocalTime = LocalTime.of(18, 0)
    }
}

/**
 * The [SkyDays] behind the week in skies (#199), in a small file of their own: not with the settings, so they aren't
 * exported (#21), put in a cartridge (#102) or backed up, and stay on this phone. Home adds a read while it shows and
 * the sky reacts to the day, every few minutes; nothing is read for it in the background.
 */
class SkyWeek(
    private val store: DataStore<SkyDays>,
) {
    val days: Flow<SkyDays> = store.data.distinctUntilChanged()

    /** [state] was read at [at], in [zone]. */
    suspend fun record(
        state: WorldState,
        at: Instant,
        zone: ZoneId,
    ) {
        store.updateOrSkip { it.read(state, at, zone) }
    }

    /** Deletes every day. */
    suspend fun clear() {
        if (days.first().days.isEmpty()) return
        store.updateOrSkip { SkyDays() }
    }

    /**
     * Deletes every day whenever [enabled] says the week in skies is off, so turning it off, the sky's reaction or the
     * pixel world deletes it at once, however that happens (the settings, an import). Runs as long as [enabled] does.
     *
     * A cartridge (#102) never changes the week's own switch (its Rest part keeps it, #228), so putting one in or
     * taking it out keeps the days. One that turns the pixel world or the sky's reaction off still deletes them, like
     * doing so in the settings: the days are what the sky read, and while it reads nothing none are kept.
     */
    suspend fun clearWhileOff(enabled: Flow<Boolean>) {
        enabled.distinctUntilChanged().collect { on -> if (!on) clear() }
    }

    companion object {
        /** File name inside the no-backup files directory. */
        const val FILE_NAME: String = "sky-week.json"

        /**
         * Opens the store at [file]. [context] must be application-wide and contain a Job (e.g.
         * `Dispatchers.IO + SupervisorJob()`); only one store per file may exist in a process. A file that can't be
         * read starts over empty: it is only a week of small skies.
         */
        fun create(
            file: File,
            context: CoroutineContext,
        ): SkyWeek =
            SkyWeek(
                DataStore
                    .Builder(FileStorage(SkyDaysSerializer) { file }, context)
                    .setCorruptionHandler(ReplaceFileCorruptionHandler { SkyDays() })
                    .build(),
            )
    }
}

/** [SkyDays] as JSON; properties from a newer version are ignored. */
internal object SkyDaysSerializer : Serializer<SkyDays> {
    private val json = Json { ignoreUnknownKeys = true }

    override val defaultValue: SkyDays = SkyDays()

    override suspend fun readFrom(input: InputStream): SkyDays =
        try {
            json.decodeFromString(SkyDays.serializer(), input.readBytes().decodeToString())
        } catch (e: IllegalArgumentException) {
            // SerializationException is an IllegalArgumentException.
            throw CorruptionException("Unreadable sky days", e)
        }

    override suspend fun writeTo(
        t: SkyDays,
        output: OutputStream,
    ) {
        output.write(json.encodeToString(SkyDays.serializer(), t).encodeToByteArray())
    }
}
