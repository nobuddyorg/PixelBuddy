package io.github.nobuddyorg.pixelbuddy.core.data.donations

import android.app.Activity
import kotlinx.coroutines.flow.StateFlow

/**
 * "Buy me a coffee" (#77): a small donation to the developer. It unlocks nothing; every feature stays free.
 * The GitHub build opens a page in the browser ([Link]); the Play build sells coffees through Google Play
 * ([Shop]), because Play's payments policy doesn't allow sending people to another way of paying.
 */
sealed interface Donations {
    /** A donation page, opened in the browser. Nothing is sent from the app. */
    data class Link(
        val url: String,
    ) : Donations {
        /** The address without the scheme, as the settings show it. */
        val label: String get() = url.removePrefix("https://")
    }

    /** Coffees bought through Google Play Billing, as often as someone likes. */
    interface Shop : Donations {
        val state: StateFlow<CoffeeShop>

        /** Connects to Google Play and loads the coffees; tries again after [CoffeeStatus.Unavailable]. */
        fun open()

        /** Shows Google Play's purchase screen for [coffee] over [activity]. */
        fun buy(
            activity: Activity,
            coffee: Coffee,
        )

        /** Ends the connection to Google Play. */
        fun close()
    }

    companion object {
        /** The Buy Me a Coffee page of [user]; null while there is no user, so the settings leave the row out. */
        fun buyMeACoffee(user: String): Link? =
            user.trim().takeIf { it.isNotEmpty() }?.let { Link("https://buymeacoffee.com/$it") }
    }
}

/** A coffee on sale: Google Play's product [id], its [name] and its [price] in the user's currency. */
data class Coffee(
    val id: String,
    val name: String,
    val price: String,
)

/** What the coffee page shows. */
data class CoffeeShop(
    val coffees: List<Coffee> = emptyList(),
    val status: CoffeeStatus = CoffeeStatus.Loading,
)

enum class CoffeeStatus {
    /** Connecting to Google Play. */
    Loading,

    /** The coffees are on sale. */
    Ready,

    /** Google Play isn't there or has no coffees to sell. */
    Unavailable,

    /** Bought, but Google Play waits for the payment (e.g. cash at a shop); thanks once it is paid. */
    Pending,

    /** A coffee was bought: thank you. */
    Thanks,

    /**
     * Paid, but Google Play hasn't confirmed it yet: consuming it failed, e.g. without network (#241). Tried again
     * when home comes to the front and when the page opens.
     */
    Unconfirmed,

    /** The purchase didn't go through. */
    Failed,
}
