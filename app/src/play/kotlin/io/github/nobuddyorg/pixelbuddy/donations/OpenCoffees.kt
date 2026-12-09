package io.github.nobuddyorg.pixelbuddy.donations

import android.content.Context
import io.github.nobuddyorg.pixelbuddy.core.data.donations.CoffeeStatus
import java.io.File
import java.io.IOException

/**
 * Whether a coffee is still open (#241): bought but its payment pending, or paid but not consumed because Google Play
 * refused. Google Play refunds a purchase not consumed within three days, so while this is set home settles it each
 * time it comes to the front ([settle]); someone who never bought a coffee never reaches Google Play. Only a marker
 * file, outside any backup: nothing about the purchase is kept.
 */
internal class OpenCoffees(
    private val marker: File,
) {
    val isSet: Boolean get() = marker.isFile

    fun set() {
        try {
            marker.parentFile?.mkdirs()
            marker.createNewFile()
        } catch (_: IOException) {
            // Then the next visit of the coffee page settles it, as before.
        }
    }

    fun clear() {
        marker.delete()
    }

    companion object {
        const val FILE_NAME = "coffee-to-settle"

        fun of(context: Context) = OpenCoffees(File(context.noBackupFilesDir, FILE_NAME))
    }
}

/**
 * Consumes the paid [purchases]: [CoffeeStatus.Thanks] if one was paid and consumed, [CoffeeStatus.Pending] if one
 * still waits for its payment, [CoffeeStatus.Unconfirmed] if Google Play refused to consume a paid one, null if there
 * was nothing to say. Something left open sets [open]; [all], every unconsumed purchase, settled, clears it.
 */
internal suspend fun CoffeeBilling.settle(
    purchases: List<CoffeePurchase>,
    open: OpenCoffees?,
    all: Boolean,
): CoffeeStatus? {
    val paid = purchases.filterNot { it.pending }
    // Consumed one after the other: each one is a coffee, and Google Play refuses a token at most once.
    val consumed = paid.map { consume(it) }
    if (purchases.any { it.pending } || false in consumed) {
        open?.set()
    } else if (all) {
        open?.clear()
    }
    return when {
        true in consumed -> CoffeeStatus.Thanks
        purchases.any { it.pending } -> CoffeeStatus.Pending
        paid.isNotEmpty() -> CoffeeStatus.Unconfirmed
        else -> null
    }
}

/** Asks Google Play for every unconsumed coffee and settles them; null if Google Play couldn't be asked. */
internal suspend fun CoffeeBilling.settleAll(open: OpenCoffees?): CoffeeStatus? =
    unconsumed()?.let { settle(it, open, all = true) }
