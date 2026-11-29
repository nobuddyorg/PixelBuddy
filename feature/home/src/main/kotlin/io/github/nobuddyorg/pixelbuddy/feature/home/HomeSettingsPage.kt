package io.github.nobuddyorg.pixelbuddy.feature.home

/**
 * Settings pages home opens directly (#105): a long press on what they set, and the notification access hint
 * (#100). The app knows which settings page each one is; a long press on empty space opens the settings as always.
 */
enum class HomeSettingsPage {
    /** Clock & typography, from the clock. */
    Clock,

    /** From the weather. */
    Weather,

    /** From the next event under the date. */
    NextEvent,

    /** Notifications & media, from the media controls or the access hint. */
    Notifications,
}
