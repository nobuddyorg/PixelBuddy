package io.github.nobuddyorg.pixelbuddy.feature.home

/**
 * Settings pages home opens directly (#105): a long press on what they set, the access hints (#100, #97) and "Your
 * day" (#101). The app knows which settings page each one is; a long press on empty space opens the settings as always.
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

    /** Time limits, from the hint that their usage access is missing (#97). */
    TimeLimits,

    /** Focus mode (#95), from its countdown under the date. */
    Focus,

    /** Cartridges (#102), from the slot under the date. */
    Cartridges,

    /** The pixel world (#101), from "Your day". */
    World,

    /** App groups (#91), from the menu of the favorite with all groups. */
    Groups,
}
