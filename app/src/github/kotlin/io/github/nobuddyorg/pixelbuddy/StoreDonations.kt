package io.github.nobuddyorg.pixelbuddy

import androidx.activity.ComponentActivity
import io.github.nobuddyorg.pixelbuddy.core.data.donations.Donations

/** The Buy Me a Coffee user (#77), as in the organization's `FUNDING.yml`. Empty leaves the row out. */
internal const val BUY_ME_A_COFFEE_USER = "nobuddy"

/** GitHub build (#77): the Buy Me a Coffee page in the browser. No Google Play code, no permission. */
@Suppress("UNUSED_PARAMETER")
internal fun storeDonations(activity: ComponentActivity): Donations? = Donations.buyMeACoffee(BUY_ME_A_COFFEE_USER)

/** GitHub build: nothing is bought in the app, so nothing is left to settle (#241). */
@Suppress("UNUSED_PARAMETER")
internal fun settleDonations(activity: ComponentActivity) = Unit
