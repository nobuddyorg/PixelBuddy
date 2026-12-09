package io.github.nobuddyorg.pixelbuddy.core.data.world

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.FileStorage
import androidx.datastore.core.Serializer
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import io.github.nobuddyorg.pixelbuddy.core.data.sky.MoonPhase
import io.github.nobuddyorg.pixelbuddy.core.data.store.updateOrSkip
import io.github.nobuddyorg.pixelbuddy.core.data.usage.PhoneUse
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
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.coroutines.CoroutineContext
import kotlin.math.abs

/** The small things the pixel pet can find after a calm night (#200). Stored by name. */
@Serializable
enum class FindKind {
    Shell,
    Leaf,
    StarPiece,
    Cartridge,
    Pebble,
    Feather,
    Acorn,
    Key,

    /** Rare: after a night of the full moon. */
    MoonStone,

    /** Rare: while it snows. */
    SnowCrystal,
    ;

    val rare: Boolean get() = this == MoonStone || this == SnowCrystal

    companion object {
        val COMMON: List<FindKind> = entries.filterNot { it.rare }

        /** The kind stored as [name]; null for one this version doesn't know. */
        fun of(name: String): FindKind? = entries.firstOrNull { it.name == name }
    }
}

/**
 * What the pixel pet has found (#200): every kind it [found], once each, in the order it first found them, and the one
 * [waiting] next to it on home until it is picked up, by their names, so kinds of a newer version are kept, not lost.
 * [decided] is the last morning whose night was looked at (ISO date), so each morning is looked at once. Only ever
 * gains: nothing is taken away, a busy night finds nothing and that is all. No dates of finds, no counts, nothing
 * about the apps.
 */
@Serializable
data class Finds(
    val found: List<String> = emptyList(),
    val waiting: String? = null,
    val decided: String? = null,
) {
    /** The kinds on the shelf that this version knows, in the order they were first found. */
    val shelf: List<FindKind> get() = found.mapNotNull(FindKind::of)

    /** The find next to the pet, if this version knows it. */
    val waitingKind: FindKind? get() = waiting?.let(FindKind::of)

    /** The [waiting] find, picked up: on the shelf from now on, once. */
    fun pickedUp(): Finds {
        val find = waiting ?: return this
        return copy(found = if (find in found) found else found + find, waiting = null)
    }

    /**
     * Whether the night before [now] is still to be looked at: from [MORNING] on, once a day, and not while a find is
     * waiting (at most one at a time).
     */
    fun due(now: ZonedDateTime): Boolean =
        waitingKind == null && !now.toLocalTime().isBefore(MORNING) && decided != now.toLocalDate().toString()

    /**
     * The morning of [today]: the night before ([night], the use of the phone from [NIGHT_START] until [MORNING], in
     * [zone]) was calm with less than [CALM] in apps. Then, on most mornings but not every one ([findsOn]), the pet has
     * found something: a rare thing on a night of the full moon, or while it [snows], once each; else one of the common
     * ones it hasn't found yet, or any of them once it has found them all. Without the night's use (no usage access,
     * or not reaching back to its start), nothing is found. The morning counts as looked at either way. A find still
     * waiting stays the only one.
     */
    fun morning(
        today: LocalDate,
        zone: ZoneId,
        night: PhoneUse?,
        snows: Boolean,
    ): Finds {
        // One from a newer version can't show here: it goes on the shelf, kept, and this morning looks on.
        val known = if (waiting != null && waitingKind == null) pickedUp() else this
        val decidedNow = known.copy(decided = today.toString())
        if (known.waiting != null) return decidedNow
        val (start, end) = nightBefore(today, zone)
        val calm = night != null && !night.from.isAfter(start) && night.inApps(start, end) < CALM
        if (!calm || !findsOn(today)) return decidedNow
        val moon = abs(MoonPhase.at(start.plus(Duration.between(start, end).dividedBy(2))) - FULL) < FULL_WIDTH
        val rare =
            listOfNotNull(
                FindKind.MoonStone.takeIf { moon },
                FindKind.SnowCrystal.takeIf { snows },
            ).firstOrNull { it.name !in found }
        val unfound = FindKind.COMMON.filterNot { it.name in found }
        val pick = (today.toEpochDay() * PICK_STEP).mod(Long.MAX_VALUE)
        val common = unfound.ifEmpty { FindKind.COMMON }.let { it[(pick % it.size).toInt()] }
        return decidedNow.copy(waiting = (rare ?: common).name)
    }

    companion object {
        /** The night looked at runs from this time the evening before until [MORNING]. */
        val NIGHT_START: LocalTime = LocalTime.of(22, 0)

        /** From this time on, the night before is looked at, as home shows. */
        val MORNING: LocalTime = LocalTime.of(6, 0)

        /** A night is calm with less than this in apps. */
        val CALM: Duration = Duration.ofMinutes(20)

        /** The night before [today], in [zone]: from [NIGHT_START] the evening before until [MORNING]. */
        fun nightBefore(
            today: LocalDate,
            zone: ZoneId,
        ): Pair<Instant, Instant> =
            today
                .minusDays(1)
                .atTime(NIGHT_START)
                .atZone(zone)
                .toInstant() to
                today.atTime(MORNING).atZone(zone).toInstant()

        /** Not every calm night finds something: about two mornings of three, the same on every phone. */
        fun findsOn(today: LocalDate): Boolean = (today.toEpochDay() * FINDS_STEP).mod(FINDS_OF) != 0L

        private const val FULL = 0.5

        /** About a day either side of the full moon: the moon goes round in about 29.5 days. */
        private const val FULL_WIDTH = 1.0 / 29.5

        private const val FINDS_STEP = 7L
        private const val FINDS_OF = 3L
        private const val PICK_STEP = 5L
    }
}

/**
 * The [Finds] of the pixel pet (#200), in a small file of their own: not with the settings, so they aren't exported
 * (#21), put in a cartridge (#102) or backed up, and stay on this phone. Home looks at the night before once a morning,
 * while it shows the pet; nothing runs in the background. Kept while finds are off or the pixel world is: they only
 * hide, nothing is taken away. Clearing PixelBuddy's storage deletes them.
 */
class PetFinds(
    private val store: DataStore<Finds>,
) {
    val finds: Flow<Finds> = store.data.distinctUntilChanged()

    /**
     * If the night before [now] is still to be looked at ([Finds.due]), reads it with [readNight] (from, until) and
     * decides the morning ([Finds.morning]); [snows] says whether it snows now.
     */
    suspend fun lookAtNight(
        now: ZonedDateTime,
        snows: Boolean,
        readNight: suspend (Instant, Instant) -> PhoneUse?,
    ) {
        if (!finds.first().due(now)) return
        val today = now.toLocalDate()
        val (start, end) = Finds.nightBefore(today, now.zone)
        val night = readNight(start, end)
        store.updateOrSkip { if (it.due(now)) it.morning(today, now.zone, night, snows) else it }
    }

    /** The waiting find goes on the shelf. */
    suspend fun pickUp() {
        store.updateOrSkip { it.pickedUp() }
    }

    companion object {
        /** File name inside the no-backup files directory. */
        const val FILE_NAME: String = "pet-finds.json"

        /**
         * Opens the store at [file]. [context] must be application-wide and contain a Job (e.g.
         * `Dispatchers.IO + SupervisorJob()`); only one store per file may exist in a process. A file that can't be
         * read starts over empty.
         */
        fun create(
            file: File,
            context: CoroutineContext,
        ): PetFinds =
            PetFinds(
                DataStore
                    .Builder(FileStorage(FindsSerializer) { file }, context)
                    .setCorruptionHandler(ReplaceFileCorruptionHandler { Finds() })
                    .build(),
            )
    }
}

/** [Finds] as JSON; properties from a newer version are ignored. */
internal object FindsSerializer : Serializer<Finds> {
    private val json = Json { ignoreUnknownKeys = true }

    override val defaultValue: Finds = Finds()

    override suspend fun readFrom(input: InputStream): Finds =
        try {
            json.decodeFromString(Finds.serializer(), input.readBytes().decodeToString())
        } catch (e: IllegalArgumentException) {
            // SerializationException is an IllegalArgumentException.
            throw CorruptionException("Unreadable finds", e)
        }

    override suspend fun writeTo(
        t: Finds,
        output: OutputStream,
    ) {
        output.write(json.encodeToString(Finds.serializer(), t).encodeToByteArray())
    }
}
