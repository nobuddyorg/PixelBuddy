package io.github.nobuddyorg.pixelbuddy.core.weather

import io.github.nobuddyorg.pixelbuddy.core.data.settings.WeatherSettings
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.Clock
import java.time.Duration
import java.time.Instant

/** How current a report is: shown, dimmed after 3 h, hidden after 12 h. */
enum class Freshness {
    Fresh,
    Dimmed,
    Hidden,
    ;

    companion object {
        val DIM_AFTER: Duration = Duration.ofHours(3)
        val HIDE_AFTER: Duration = Duration.ofHours(12)

        fun of(
            report: WeatherReport,
            now: Instant,
        ): Freshness {
            val age = Duration.between(report.fetchedAt, now)
            return when {
                age >= HIDE_AFTER -> Hidden
                age >= DIM_AFTER -> Dimmed
                else -> Fresh
            }
        }
    }
}

/** What a refresh did. */
sealed interface RefreshResult {
    /** Weather is off: nothing was sent. */
    data object Off : RefreshResult

    /** No place chosen, or the approximate location isn't available (no permission, no fix). */
    data object NoLocation : RefreshResult

    /** The last report is recent enough. */
    data object UpToDate : RefreshResult

    data class Updated(
        val report: WeatherReport,
    ) : RefreshResult

    /** The request failed; the last report stays. */
    data class Failed(
        val error: WeatherError,
    ) : RefreshResult
}

/**
 * Weather for the home header. Nothing happens in the background: home calls [refreshIfStale] when it becomes
 * visible, and only then, if weather is on and the last report is older than 30 minutes (or for another place), is
 * a request sent. The last report is kept across restarts and while offline, but only while weather is on and for
 * the place it is for: turned off, or for another place, its file is deleted (#159), and it leaves the screen too
 * unless the new place gets a report (#239). After a failed request home waits [FAILURE_PAUSE] before it asks for
 * the same place again by itself.
 */
class WeatherRepository(
    private val settings: Flow<WeatherSettings>,
    private val client: OpenMeteoClient,
    private val cache: WeatherCache,
    private val location: LocationSource,
    private val clock: Clock = Clock.systemUTC(),
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    private val mutex = Mutex()

    /** Whether the cached report was read in this process; read without the [mutex] by [lastReport]. */
    @Volatile
    private var loaded = false
    private val current = MutableStateFlow<WeatherReport?>(null)
    private val previous = MutableStateFlow<WeatherReport?>(null)

    /** Whether the [report] was fetched for the approximate location, in this process; only touched under [mutex]. */
    private var lastForApproximate = false

    /**
     * The last automatic request that failed, in memory only (#239): the same place isn't asked again for
     * [FAILURE_PAUSE] on each return to home. A tap on the weather and another place ask at once.
     */
    private var lastFailure: Failure? = null

    private class Failure(
        val target: Coordinates,
        val at: Instant,
        val error: WeatherError,
    )

    /** The last report, or null before the first one. */
    val report: StateFlow<WeatherReport?> = current.asStateFlow()

    /**
     * The report before [report], for the moving sky's rainbow (#81): whether the rain just stopped. Kept in memory
     * for as long as the app's process lives, so home and the settings see the same one, also after an activity is
     * recreated; after a restart there is none until the next new report.
     */
    val earlier: StateFlow<WeatherReport?> = previous.asStateFlow()

    /**
     * The last [report] without asking the network: the one on the disk if this process hasn't read it yet. For the
     * wallpaper kept in sync while home is out of sight, whose sky follows the sun where the last report was for. Waits
     * for no request: once the report was read, a refresh under way is left to finish by itself.
     */
    suspend fun lastReport(): WeatherReport? {
        if (!loaded) mutex.withLock { loadCached() }
        return current.value
    }

    /** Shows the cached report once per process; only under [mutex]. */
    private suspend fun loadCached() {
        if (loaded) return
        show(withContext(io) { cache.read() })
        loaded = true
    }

    suspend fun refreshIfStale(force: Boolean = false): RefreshResult =
        mutex.withLock {
            loadCached()
            val weather = settings.first()
            if (!weather.enabled) {
                // Off: the last report and where it was for go too (#159).
                forget()
                return RefreshResult.Off
            }
            val last = current.value
            val now = clock.instant()
            // A report from the future (the clock was put back) is stale, not fresh for good (#239).
            val fresh = !force && last != null && Duration.between(last.fetchedAt, now).within(REFRESH_AFTER)
            // A fresh report for the approximate location needs no new fix (#165): where the phone is known to be,
            // or else where the report is for, will do.
            val known = fresh && (!weather.approximateLocation || lastForApproximate)
            val target = coordinates(weather, mayAskForFix = !known, fallback = last?.takeIf { known })?.rounded()
            // For another place, or none: the stored location goes before anything is asked for (#159). It stays on
            // screen only until a report for the new place comes (#239).
            val forAnotherPlace = last != null && last.coordinates != target
            if (forAnotherPlace) withContext(io) { cache.clear() }
            if (target == null) {
                if (forAnotherPlace) forget()
                return RefreshResult.NoLocation
            }
            if (fresh && last.coordinates == target) return RefreshResult.UpToDate
            val failed =
                lastFailure?.takeIf {
                    !force && it.target == target &&
                        Duration.between(it.at, now).within(FAILURE_PAUSE)
                }
            if (failed != null) {
                if (forAnotherPlace) forget()
                return RefreshResult.Failed(failed.error)
            }
            // A request that went out is finished and kept even if home closes meanwhile (bounded by timeouts).
            withContext(NonCancellable + io) {
                try {
                    val weatherNow = client.current(target)
                    val report =
                        WeatherReport(
                            weatherNow.temperatureCelsius,
                            weatherNow.weatherCode,
                            weatherNow.isDay,
                            target,
                            now,
                        )
                    cache.write(report)
                    show(report)
                    lastForApproximate = weather.approximateLocation
                    lastFailure = null
                    RefreshResult.Updated(report)
                } catch (e: WeatherError) {
                    lastFailure = Failure(target, now, e)
                    // The last report is for another place: it isn't today's weather here (#239).
                    if (forAnotherPlace) forget()
                    RefreshResult.Failed(e)
                }
            }
        }

    /**
     * Shows [next] as the [report], the one it replaces as the [earlier] one. That one goes first, so a reader never
     * sees the new report with the one before the last.
     */
    private fun show(next: WeatherReport?) {
        if (next == current.value) return
        previous.value = current.value
        current.value = next
    }

    /** The last report gone, from the screen and from the disk. */
    private suspend fun forget() {
        show(null)
        previous.value = null
        withContext(io) { cache.clear() }
    }

    /** Places for the settings' name search: only called when the user searches. */
    suspend fun searchPlaces(
        name: String,
        language: String,
    ): List<Place> = withContext(io) { client.searchPlaces(name, language) }

    /**
     * The chosen place, or the approximate location; for that a new fix only if [mayAskForFix], else the [fallback]
     * report's place when no recent location is known.
     */
    private suspend fun coordinates(
        weather: WeatherSettings,
        mayAskForFix: Boolean,
        fallback: WeatherReport?,
    ): Coordinates? =
        if (weather.approximateLocation) {
            location.approximate(mayAskForFix) ?: fallback?.coordinates
        } else {
            weather.place?.let { Coordinates(it.latitude, it.longitude) }
        }

    companion object {
        val REFRESH_AFTER: Duration = Duration.ofMinutes(30)

        /** How long an automatic refresh waits after a failed one for the same place (#239). */
        val FAILURE_PAUSE: Duration = Duration.ofMinutes(5)

        /** At least zero and less than [limit]. */
        private fun Duration.within(limit: Duration) = !isNegative && this < limit
    }
}
