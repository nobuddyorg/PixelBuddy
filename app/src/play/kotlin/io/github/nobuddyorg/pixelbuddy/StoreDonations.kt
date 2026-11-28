package io.github.nobuddyorg.pixelbuddy

import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import io.github.nobuddyorg.pixelbuddy.core.data.donations.Donations
import io.github.nobuddyorg.pixelbuddy.donations.BillingClientCoffees
import io.github.nobuddyorg.pixelbuddy.donations.PlayCoffeeShop

/**
 * Play build (#77): coffees through Google Play Billing, because Play's payments policy doesn't allow a link to
 * another way of paying. Lives as long as [activity]; close it when the activity ends.
 */
internal fun storeDonations(activity: ComponentActivity): Donations =
    PlayCoffeeShop(
        makeBilling = { onUpdate -> BillingClientCoffees(activity.applicationContext, onUpdate) },
        scope = activity.lifecycleScope,
    )
