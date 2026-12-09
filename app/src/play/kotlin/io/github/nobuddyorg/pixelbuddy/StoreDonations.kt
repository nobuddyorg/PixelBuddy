package io.github.nobuddyorg.pixelbuddy

import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import io.github.nobuddyorg.pixelbuddy.core.data.donations.Donations
import io.github.nobuddyorg.pixelbuddy.donations.BillingClientCoffees
import io.github.nobuddyorg.pixelbuddy.donations.OpenCoffees
import io.github.nobuddyorg.pixelbuddy.donations.PlayCoffeeShop
import io.github.nobuddyorg.pixelbuddy.donations.settleAll
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Play build (#77): coffees through Google Play Billing, because Play's payments policy doesn't allow a link to
 * another way of paying. Lives as long as [activity]; close it when the activity ends.
 */
internal fun storeDonations(activity: ComponentActivity): Donations =
    PlayCoffeeShop(
        makeBilling = { onUpdate -> BillingClientCoffees(activity.applicationContext, onUpdate) },
        scope = activity.lifecycleScope,
        openCoffees = OpenCoffees.of(activity),
    )

/** Home has a settle running already: a quick return doesn't start another. */
private val settling = AtomicBoolean(false)

/**
 * Home came to the front (#241): a coffee left open, its payment pending or its consume refused, is consumed now,
 * without the coffee page, before Google Play's three days run out. Nothing happens when none is open.
 */
internal fun settleDonations(activity: ComponentActivity) {
    val open = OpenCoffees.of(activity)
    if (!open.isSet || !settling.compareAndSet(false, true)) return
    activity.lifecycleScope.launch {
        // No purchase screen is shown from here, so no update comes to the listener.
        val billing = BillingClientCoffees(activity.applicationContext) {}
        try {
            if (billing.connect()) billing.settleAll(open)
        } finally {
            billing.close()
            settling.set(false)
        }
    }
}
