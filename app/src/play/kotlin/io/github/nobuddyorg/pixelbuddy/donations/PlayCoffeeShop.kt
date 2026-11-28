package io.github.nobuddyorg.pixelbuddy.donations

import android.app.Activity
import io.github.nobuddyorg.pixelbuddy.core.data.donations.Coffee
import io.github.nobuddyorg.pixelbuddy.core.data.donations.CoffeeShop
import io.github.nobuddyorg.pixelbuddy.core.data.donations.CoffeeStatus
import io.github.nobuddyorg.pixelbuddy.core.data.donations.Donations
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Coffees through Google Play Billing (#77): consumable products, bought as often as someone likes. Nothing is
 * unlocked; PixelBuddy only learns that a purchase went through, to say thank you. Google Play Billing isn't even
 * set up until the coffee page opens ([open]). [makeBilling] gets the listener for Google Play's [PurchaseUpdate]s.
 */
internal class PlayCoffeeShop(
    private val makeBilling: (onUpdate: (PurchaseUpdate) -> Unit) -> CoffeeBilling,
    private val scope: CoroutineScope,
    private val ids: List<String> = COFFEE_IDS,
) : Donations.Shop {
    private val billingSetUp = lazy { makeBilling(::onUpdate) }
    private val billing by billingSetUp
    private val shop = MutableStateFlow(CoffeeShop())
    private var opening: Job? = null
    private var connected = false

    override val state: StateFlow<CoffeeShop> = shop.asStateFlow()

    override fun open() {
        if (opening?.isActive == true || shop.value.status !in REOPEN) return
        opening =
            scope.launch {
                shop.update { it.copy(status = CoffeeStatus.Loading) }
                connected = connected || billing.connect()
                if (!connected) {
                    shop.update { it.copy(status = CoffeeStatus.Unavailable) }
                    return@launch
                }
                // Bought while the app was closed, or the consume didn't get through last time.
                val thanked = billing.unconsumed().orEmpty().let { settle(it) }
                val coffees = billing.coffees(ids).orEmpty().sortedBy { ids.indexOf(it.id) }
                shop.value =
                    CoffeeShop(
                        coffees = coffees,
                        status =
                            when {
                                coffees.isEmpty() -> CoffeeStatus.Unavailable
                                thanked != null -> thanked
                                else -> CoffeeStatus.Ready
                            },
                    )
            }
    }

    override fun buy(
        activity: Activity,
        coffee: Coffee,
    ) {
        if (shop.value.status == CoffeeStatus.Loading) return
        if (!billing.launch(activity, coffee)) shop.update { it.copy(status = CoffeeStatus.Failed) }
    }

    override fun close() {
        if (billingSetUp.isInitialized()) billing.close()
    }

    private fun onUpdate(update: PurchaseUpdate) {
        when (update) {
            is PurchaseUpdate.Bought -> {
                scope.launch {
                    val status = settle(update.purchases) ?: CoffeeStatus.Failed
                    shop.update { it.copy(status = status) }
                }
            }

            // Back on the page as it was.
            PurchaseUpdate.Canceled -> {}

            PurchaseUpdate.Failed -> {
                shop.update { it.copy(status = CoffeeStatus.Failed) }
            }
        }
    }

    /**
     * Consumes the paid [purchases]: [CoffeeStatus.Thanks] if one was paid and consumed, [CoffeeStatus.Pending] if
     * one still waits for its payment, null if there was nothing to say.
     */
    private suspend fun settle(purchases: List<CoffeePurchase>): CoffeeStatus? {
        val paid = purchases.filterNot { it.pending }
        // Consumed one after the other: each one is a coffee, and Google Play refuses a token at most once.
        val consumed = paid.map { billing.consume(it) }
        return when {
            consumed.any { it } -> CoffeeStatus.Thanks
            purchases.any { it.pending } -> CoffeeStatus.Pending
            paid.isNotEmpty() -> CoffeeStatus.Failed
            else -> null
        }
    }

    companion object {
        /** The coffees' product ids in Play Console (one-time products, consumable), smallest first. */
        val COFFEE_IDS = listOf("coffee_small", "coffee_large")

        /** Statuses after which opening the page asks Google Play again. */
        private val REOPEN =
            setOf(CoffeeStatus.Loading, CoffeeStatus.Unavailable, CoffeeStatus.Failed, CoffeeStatus.Pending)
    }
}
