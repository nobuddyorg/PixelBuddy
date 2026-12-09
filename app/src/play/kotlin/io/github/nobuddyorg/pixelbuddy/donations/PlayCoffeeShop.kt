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
 * set up until the coffee page opens ([open]), or until home settles a coffee left [open] (#241). [makeBilling] gets
 * the listener for Google Play's [PurchaseUpdate]s.
 */
internal class PlayCoffeeShop(
    private val makeBilling: (onUpdate: (PurchaseUpdate) -> Unit) -> CoffeeBilling,
    private val scope: CoroutineScope,
    private val ids: List<String> = COFFEE_IDS,
    private val openCoffees: OpenCoffees? = null,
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
                val thanked = billing.settleAll(openCoffees)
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
        when (billing.launch(activity, coffee)) {
            Launch.Shown -> {}

            Launch.Failed -> {
                shop.update { it.copy(status = CoffeeStatus.Failed) }
            }

            Launch.AlreadyOwned -> {
                onUpdate(PurchaseUpdate.AlreadyOwned)
            }
        }
    }

    override fun close() {
        if (billingSetUp.isInitialized()) billing.close()
    }

    private fun onUpdate(update: PurchaseUpdate) {
        when (update) {
            is PurchaseUpdate.Bought -> {
                scope.launch {
                    val status = billing.settle(update.purchases, openCoffees, all = false) ?: CoffeeStatus.Failed
                    shop.update { it.copy(status = status) }
                }
            }

            // The last one of that coffee is still to be consumed: that is done now, then it can be bought again.
            PurchaseUpdate.AlreadyOwned -> {
                scope.launch {
                    val status =
                        billing.settleAll(openCoffees) ?: CoffeeStatus.Unconfirmed.also { openCoffees?.set() }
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

    companion object {
        /** The coffees' product ids in Play Console (one-time products, consumable), smallest first. */
        val COFFEE_IDS = listOf("coffee_small", "coffee_large")

        /** Statuses after which opening the page asks Google Play again. */
        private val REOPEN =
            setOf(
                CoffeeStatus.Loading,
                CoffeeStatus.Unavailable,
                CoffeeStatus.Failed,
                CoffeeStatus.Pending,
                CoffeeStatus.Unconfirmed,
            )
    }
}
