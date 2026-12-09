package io.github.nobuddyorg.pixelbuddy.donations

import android.app.Activity
import io.github.nobuddyorg.pixelbuddy.core.data.donations.Coffee

/**
 * The part of Google Play Billing the coffees need (#77), so [PlayCoffeeShop] is tested without Google Play.
 * [BillingClientCoffees] is the real one.
 */
internal interface CoffeeBilling {
    /** Connects to Google Play; false if it isn't there or refused. */
    suspend fun connect(): Boolean

    /** The coffees among [ids] that Google Play sells; null if it couldn't be asked. */
    suspend fun coffees(ids: List<String>): List<Coffee>?

    /** Coffees bought but not consumed yet, e.g. paid while the app was closed; null if it couldn't be asked. */
    suspend fun unconsumed(): List<CoffeePurchase>?

    /** Uses up a bought coffee, so it can be bought again; false if Google Play refused. */
    suspend fun consume(purchase: CoffeePurchase): Boolean

    /** Shows Google Play's purchase screen for one of the coffees from [coffees]. */
    fun launch(
        activity: Activity,
        coffee: Coffee,
    ): Launch

    fun close()
}

/** A coffee purchase: its Google Play [token], and whether the payment is still [pending]. */
internal data class CoffeePurchase(
    val token: String,
    val pending: Boolean,
)

/** What became of [CoffeeBilling.launch]. */
internal enum class Launch {
    Shown,

    /** The purchase screen couldn't be shown. */
    Failed,

    /** That coffee is bought and not consumed yet: it has to be consumed before it can be bought again (#241). */
    AlreadyOwned,
}

/** What Google Play reports after its purchase screen. */
internal sealed interface PurchaseUpdate {
    data class Bought(
        val purchases: List<CoffeePurchase>,
    ) : PurchaseUpdate

    data object Canceled : PurchaseUpdate

    /** Bought before and not consumed yet (#241). */
    data object AlreadyOwned : PurchaseUpdate

    data object Failed : PurchaseUpdate
}
