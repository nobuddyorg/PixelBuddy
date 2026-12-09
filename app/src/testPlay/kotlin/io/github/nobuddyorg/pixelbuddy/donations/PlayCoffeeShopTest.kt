package io.github.nobuddyorg.pixelbuddy.donations

import android.app.Activity
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.nobuddyorg.pixelbuddy.core.data.donations.Coffee
import io.github.nobuddyorg.pixelbuddy.core.data.donations.CoffeeShop
import io.github.nobuddyorg.pixelbuddy.core.data.donations.CoffeeStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
class PlayCoffeeShopTest {
    private val small = Coffee("coffee_small", "Small coffee", "€1.99")
    private val large = Coffee("coffee_large", "Large coffee", "€4.99")
    private val activity = Robolectric.buildActivity(Activity::class.java).get()

    /** Google Play without Google Play: answers as set up, and records what it was asked. */
    private class FakeBilling(
        val onUpdate: (PurchaseUpdate) -> Unit,
    ) : CoffeeBilling {
        var connects = true
        var coffees: List<Coffee>? = emptyList()
        var unconsumed: List<CoffeePurchase>? = emptyList()
        var consumes = true
        var launches = Launch.Shown
        val consumed = mutableListOf<String>()
        val launched = mutableListOf<String>()
        var connectCalls = 0
        var closed = false

        override suspend fun connect(): Boolean {
            connectCalls++
            return connects
        }

        override suspend fun coffees(ids: List<String>) = coffees?.filter { it.id in ids }

        override suspend fun unconsumed() = unconsumed

        override suspend fun consume(purchase: CoffeePurchase): Boolean {
            if (consumes) {
                consumed += purchase.token
                unconsumed = unconsumed?.filterNot { it.token == purchase.token }
            }
            return consumes
        }

        override fun launch(
            activity: Activity,
            coffee: Coffee,
        ): Launch {
            launched += coffee.id
            return launches
        }

        override fun close() {
            closed = true
        }
    }

    private lateinit var billing: FakeBilling

    @get:Rule
    val folder = TemporaryFolder()

    private val open by lazy { OpenCoffees(File(folder.root, OpenCoffees.FILE_NAME)) }

    /** The fake never suspends, so with an unconfined scope everything has happened when a call returns. */
    private fun shop(setUp: FakeBilling.() -> Unit = {}): PlayCoffeeShop =
        PlayCoffeeShop(
            makeBilling = { onUpdate -> FakeBilling(onUpdate).apply(setUp).also { billing = it } },
            scope = CoroutineScope(Dispatchers.Unconfined),
            openCoffees = open,
        )

    @Test
    fun `Google Play Billing isn't set up before the coffee page opens`() {
        val shop = shop()

        assertEquals(CoffeeShop(), shop.state.value)
        assertFalse(::billing.isInitialized)
        shop.close()
        assertFalse(::billing.isInitialized)
    }

    @Test
    fun `opening shows the coffees, smallest first`() {
        val shop = shop { coffees = listOf(large, small) }

        shop.open()

        assertEquals(CoffeeShop(listOf(small, large), CoffeeStatus.Ready), shop.state.value)
    }

    @Test
    fun `without Google Play there are no coffees, and opening again tries again`() {
        val shop = shop { connects = false }

        shop.open()
        assertEquals(CoffeeStatus.Unavailable, shop.state.value.status)

        billing.connects = true
        billing.coffees = listOf(small)
        shop.open()
        assertEquals(CoffeeShop(listOf(small), CoffeeStatus.Ready), shop.state.value)
        assertEquals(2, billing.connectCalls)
    }

    @Test
    fun `no coffees in Play Console means unavailable`() {
        val shop = shop { coffees = null }

        shop.open()

        assertEquals(CoffeeShop(emptyList(), CoffeeStatus.Unavailable), shop.state.value)
    }

    @Test
    fun `a ready shop isn't asked again`() {
        val shop = shop { coffees = listOf(small) }
        shop.open()

        shop.open()

        assertEquals(1, billing.connectCalls)
    }

    @Test
    fun `a bought coffee is consumed and thanked for`() {
        val shop = shop { coffees = listOf(small) }
        shop.open()

        shop.buy(activity, small)
        billing.onUpdate(PurchaseUpdate.Bought(listOf(CoffeePurchase("token-1", pending = false))))

        assertEquals(listOf("coffee_small"), billing.launched)
        assertEquals(listOf("token-1"), billing.consumed)
        assertEquals(CoffeeShop(listOf(small), CoffeeStatus.Thanks), shop.state.value)
    }

    @Test
    fun `the same coffee can be bought again`() {
        val shop = shop { coffees = listOf(small) }
        shop.open()

        repeat(2) { i ->
            shop.buy(activity, small)
            billing.onUpdate(PurchaseUpdate.Bought(listOf(CoffeePurchase("token-$i", pending = false))))
        }

        assertEquals(listOf("token-0", "token-1"), billing.consumed)
        assertEquals(CoffeeStatus.Thanks, shop.state.value.status)
    }

    @Test
    fun `a pending payment is neither consumed nor thanked for yet`() {
        val shop = shop { coffees = listOf(small) }
        shop.open()

        billing.onUpdate(PurchaseUpdate.Bought(listOf(CoffeePurchase("token-1", pending = true))))

        assertTrue(billing.consumed.isEmpty())
        assertEquals(CoffeeStatus.Pending, shop.state.value.status)
    }

    @Test
    fun `a pending coffee paid since is consumed when the page opens again`() {
        val shop = shop { coffees = listOf(small) }
        shop.open()
        billing.onUpdate(PurchaseUpdate.Bought(listOf(CoffeePurchase("token-1", pending = true))))

        billing.unconsumed = listOf(CoffeePurchase("token-1", pending = false))
        shop.open()

        assertEquals(listOf("token-1"), billing.consumed)
        assertEquals(CoffeeStatus.Thanks, shop.state.value.status)
    }

    @Test
    fun `a coffee paid while the app was closed is thanked for on opening`() {
        val shop =
            shop {
                coffees = listOf(small)
                unconsumed = listOf(CoffeePurchase("old", pending = false))
            }

        shop.open()

        assertEquals(listOf("old"), billing.consumed)
        assertEquals(CoffeeShop(listOf(small), CoffeeStatus.Thanks), shop.state.value)
    }

    @Test
    fun `a consume Google Play refuses is paid but unconfirmed, and the next open consumes it (#241)`() {
        val shop =
            shop {
                coffees = listOf(small)
                consumes = false
            }
        shop.open()

        val paid = CoffeePurchase("token-1", pending = false)
        billing.onUpdate(PurchaseUpdate.Bought(listOf(paid)))

        assertEquals(CoffeeStatus.Unconfirmed, shop.state.value.status)
        assertTrue(open.isSet)
        billing.consumes = true
        billing.unconsumed = listOf(paid)
        shop.open()
        assertEquals(listOf("token-1"), billing.consumed)
        assertEquals(CoffeeStatus.Thanks, shop.state.value.status)
        assertFalse(open.isSet)
    }

    @Test
    fun `a coffee bought and not consumed yet is consumed instead of failing the purchase (#241)`() {
        val shop =
            shop {
                coffees = listOf(small)
                unconsumed = null
            }
        shop.open()
        billing.unconsumed = listOf(CoffeePurchase("earlier", pending = false))

        // From the purchase screen, and from Google Play's listener.
        billing.launches = Launch.AlreadyOwned
        shop.buy(activity, small)
        assertEquals(listOf("earlier"), billing.consumed)
        assertEquals(CoffeeStatus.Thanks, shop.state.value.status)

        billing.unconsumed = listOf(CoffeePurchase("later", pending = false))
        billing.onUpdate(PurchaseUpdate.AlreadyOwned)
        assertEquals(listOf("earlier", "later"), billing.consumed)
        assertEquals(CoffeeStatus.Thanks, shop.state.value.status)
    }

    @Test
    fun `a pending coffee is left open, and settled without the page once paid (#241)`() {
        val shop = shop { coffees = listOf(small) }
        shop.open()
        billing.onUpdate(PurchaseUpdate.Bought(listOf(CoffeePurchase("token-1", pending = true))))
        assertTrue(open.isSet)

        // Paid while the settings were closed; home comes to the front.
        val home = FakeBilling {}.apply { unconsumed = listOf(CoffeePurchase("token-1", pending = false)) }
        runBlocking { home.settleAll(open) }

        assertEquals(listOf("token-1"), home.consumed)
        assertFalse(open.isSet)
    }

    @Test
    fun `nothing open, nothing settled, so a coffee page without purchases leaves no mark (#241)`() {
        val shop = shop { coffees = listOf(small) }

        shop.open()

        assertFalse(open.isSet)
        assertEquals(CoffeeStatus.Ready, shop.state.value.status)
    }

    @Test
    fun `canceling keeps the page as it was`() {
        val shop = shop { coffees = listOf(small) }
        shop.open()

        shop.buy(activity, small)
        billing.onUpdate(PurchaseUpdate.Canceled)

        assertEquals(CoffeeShop(listOf(small), CoffeeStatus.Ready), shop.state.value)
    }

    @Test
    fun `a failed purchase or purchase screen says so`() {
        val shop = shop { coffees = listOf(small) }
        shop.open()

        billing.onUpdate(PurchaseUpdate.Failed)
        assertEquals(CoffeeStatus.Failed, shop.state.value.status)

        billing.launches = Launch.Failed
        shop.open()
        assertEquals(CoffeeStatus.Ready, shop.state.value.status)
        shop.buy(activity, small)
        assertEquals(CoffeeStatus.Failed, shop.state.value.status)
    }

    @Test
    fun `nothing is bought while Google Play is asked`() {
        val shop = shop { coffees = listOf(small) }

        shop.buy(activity, small)

        assertFalse(::billing.isInitialized)
    }

    @Test
    fun `closing ends the connection`() {
        val shop = shop()
        shop.open()

        shop.close()

        assertTrue(billing.closed)
    }
}
