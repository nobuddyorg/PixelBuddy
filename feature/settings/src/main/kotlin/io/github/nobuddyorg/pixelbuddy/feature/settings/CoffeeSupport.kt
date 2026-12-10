package io.github.nobuddyorg.pixelbuddy.feature.settings

import android.app.Activity
import io.github.nobuddyorg.pixelbuddy.core.data.donations.Coffee
import io.github.nobuddyorg.pixelbuddy.core.data.donations.CoffeeShop
import io.github.nobuddyorg.pixelbuddy.core.data.donations.Donations
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * "Buy me a coffee" (#77), out of the settings route (#255): a page in the browser for a [Donations.Link], a page of
 * its own with Google Play's coffees for a [Donations.Shop], no row without [donations]. Nothing to keep across a
 * recreation: the shop keeps its own state.
 */
internal class CoffeeSupport(
    private val donations: Donations?,
) {
    private val shop = donations as? Donations.Shop

    /** The shop's coffees and how buying goes; an empty one without a shop. */
    val shopState: StateFlow<CoffeeShop> = shop?.state ?: MutableStateFlow(CoffeeShop())

    /** What the settings show of it, with the shop as [state]; null leaves the row out. */
    fun ui(state: CoffeeShop): CoffeeUi? =
        when (donations) {
            is Donations.Link -> CoffeeUi.Link(donations.label)
            is Donations.Shop -> CoffeeUi.Shop(state)
            null -> null
        }

    /** The row tapped: the link's page opens with [openPage], or the shop's page shows ([showShop]). */
    fun open(
        openPage: (String) -> Unit,
        showShop: () -> Unit,
    ) {
        when (donations) {
            is Donations.Link -> {
                openPage(donations.url)
            }

            is Donations.Shop -> {
                showShop()
            }

            null -> {}
        }
    }

    /** The shop's page shows: only now is Google Play asked. */
    fun shopShown() {
        shop?.open()
    }

    /** Google Play's purchase screen for [coffee], over [activity]. */
    fun buy(
        activity: Activity?,
        coffee: Coffee,
    ) {
        if (activity != null) shop?.buy(activity, coffee)
    }
}
