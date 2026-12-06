package io.github.nobuddyorg.pixelbuddy.feature.home

import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.annotation.StringRes
import androidx.core.net.toUri
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppListEntry
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Gestures

/**
 * An app whose own search the search offers below the web search, for what was typed: only while the app is installed
 * and its switch is on. A tap hands the text to that app; nothing goes out from PixelBuddy. The map has no one app
 * ([packageName] null): any maps app that opens `geo:` links will do, the phone's default one.
 */
enum class SearchIn(
    internal val packageName: String?,
    @param:StringRes internal val line: Int,
) {
    Maps(null, R.string.home_search_maps),
    PlayStore("com.android.vending", R.string.home_search_play_store),
    YouTube("com.google.android.youtube", R.string.home_search_youtube),
    Spotify("com.spotify.music", R.string.home_search_spotify),
    ;

    /** Whether its switch in the search settings is on. */
    internal fun isOn(gestures: Gestures): Boolean =
        when (this) {
            Maps -> gestures.searchMaps
            PlayStore -> gestures.searchPlayStore
            YouTube -> gestures.searchYouTube
            Spotify -> gestures.searchSpotify
        }

    /**
     * The intents that search [query] here, the app's own first and then the website, in case the app can't take it
     * (disabled, or an older version).
     */
    internal fun intents(query: String): List<Intent> {
        val q = Uri.encode(query)
        return when (this) {
            // The documented map search (Google Maps Intents), with 0,0 for "anywhere"; no package, so the phone's
            // own maps app takes it. Its fallback is Google's documented Maps URL.
            Maps -> {
                listOf(
                    Intent(Intent.ACTION_VIEW, "geo:0,0?q=$q".toUri()),
                    Intent(Intent.ACTION_VIEW, "https://www.google.com/maps/search/?api=1&query=$q".toUri()),
                )
            }

            // Google's documented search link (Linking to Google Play), which the Play Store opens itself.
            PlayStore -> {
                val web = "https://play.google.com/store/search?q=$q&c=apps".toUri()
                listOf(Intent(Intent.ACTION_VIEW, web).setPackage(packageName), Intent(Intent.ACTION_VIEW, web))
            }

            YouTube -> {
                listOf(
                    Intent(Intent.ACTION_SEARCH).setPackage(packageName).putExtra(SearchManager.QUERY, query),
                    Intent(Intent.ACTION_VIEW, "https://www.youtube.com/results?search_query=$q".toUri()),
                )
            }

            Spotify -> {
                listOf(
                    Intent(Intent.ACTION_VIEW, "spotify:search:$q".toUri()).setPackage(packageName),
                    Intent(Intent.ACTION_VIEW, "https://open.spotify.com/search/$q".toUri()),
                )
            }
        }
    }

    companion object {
        /**
         * Those to offer: switched on in [gestures] and installed in the main profile, as [apps] (home's apps and the
         * hidden ones) show; a launcher sees every app that has an icon, so no extra permission is needed to tell. The
         * map needs a [mapsApp], see [hasMapsApp].
         */
        internal fun offered(
            gestures: Gestures,
            apps: List<AppListEntry>,
            mapsApp: Boolean,
        ): List<SearchIn> {
            val installed = apps.filter { it.app.isMainProfile }.mapTo(HashSet()) { it.app.key.packageName }
            return entries.filter { target ->
                val available = target.packageName?.let { it in installed } ?: mapsApp
                target.isOn(gestures) && available
            }
        }
    }
}

/**
 * Whether an app opens map searches (`geo:` links), for the map line in the search: with several and no default, the
 * system's chooser stands in for them. The manifest's queries let PixelBuddy see those apps on Android 11 and newer.
 */
internal fun Context.hasMapsApp(): Boolean =
    Intent(Intent.ACTION_VIEW, "geo:0,0?q=".toUri()).resolveActivity(packageManager) != null

/** Hands [query] to [target]'s own search, or else to its website. */
internal fun Context.searchIn(
    target: SearchIn,
    query: String,
) {
    startFirstAvailable(*target.intents(query).toTypedArray())
}
