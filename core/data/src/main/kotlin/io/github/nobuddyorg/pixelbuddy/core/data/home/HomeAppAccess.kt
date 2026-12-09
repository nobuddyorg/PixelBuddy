package io.github.nobuddyorg.pixelbuddy.core.data.home

import android.content.Intent

/**
 * Whether PixelBuddy is the phone's home app, and the screens to make it one: for the setup (#20), and for home and the
 * settings while it isn't (opened from the phone's app list, or after "Not now"). Implemented by the app.
 */
interface HomeAppAccess {
    fun isDefault(): Boolean

    /** Screens that let the user pick the home app, best first: the system's role dialog, then settings. */
    fun requestIntents(): List<Intent>

    /** Screens to choose another home app while PixelBuddy is it (#276), best first; none where Android has none. */
    fun changeIntents(): List<Intent> = emptyList()
}

/**
 * The screens to try for the next request, best first. Once the best one came back without PixelBuddy being the home
 * app ([refused]), from the next one on: Android stops showing its role dialog after "Don't ask again", so a button that
 * only ever opened the dialog would seem to do nothing, while the settings can always change the home app.
 */
fun HomeAppAccess.nextRequests(refused: Boolean): List<Intent> {
    val intents = requestIntents()
    return if (refused && intents.size > 1) intents.drop(1) else intents
}
