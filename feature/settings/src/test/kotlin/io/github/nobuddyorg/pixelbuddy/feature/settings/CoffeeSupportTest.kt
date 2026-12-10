package io.github.nobuddyorg.pixelbuddy.feature.settings

import android.app.Activity
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.nobuddyorg.pixelbuddy.core.data.donations.Coffee
import io.github.nobuddyorg.pixelbuddy.core.data.donations.CoffeeShop
import io.github.nobuddyorg.pixelbuddy.core.data.donations.CoffeeStatus
import io.github.nobuddyorg.pixelbuddy.core.data.donations.Donations
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** "Buy me a coffee" (#77) without Compose (#255): a link opens in the browser, a shop on a page of its own. */
@RunWith(AndroidJUnit4::class)
class CoffeeSupportTest {
    private class Shop : Donations.Shop {
        override val state = MutableStateFlow(CoffeeShop(status = CoffeeStatus.Ready))
        var opened = 0
        val bought = mutableListOf<Coffee>()

        override fun open() {
            opened++
        }

        override fun buy(
            activity: Activity,
            coffee: Coffee,
        ) {
            bought += coffee
        }

        override fun close() {}
    }

    private val pages = mutableListOf<String>()
    private var shopPages = 0

    private fun CoffeeSupport.tap() = open(openPage = { pages += it }, showShop = { shopPages++ })

    @Test
    fun `a link opens its page in the browser`() {
        val link = Donations.Link("https://buymeacoffee.com/someone")
        val coffee = CoffeeSupport(link)

        coffee.tap()

        assertEquals(listOf(link.url), pages)
        assertEquals(0, shopPages)
        assertEquals(CoffeeUi.Link("buymeacoffee.com/someone"), coffee.ui(coffee.shopState.value))
    }

    @Test
    fun `a shop shows its page, asks Google Play only once it shows, and sells over the activity`() {
        val shop = Shop()
        val coffee = CoffeeSupport(shop)

        coffee.tap()
        assertEquals(1, shopPages)
        assertEquals(0, shop.opened)
        coffee.shopShown()
        assertEquals(1, shop.opened)

        val espresso = Coffee("espresso", "Espresso", "1,00 €")
        coffee.buy(activity = null, espresso)
        assertEquals(emptyList(), shop.bought)
        coffee.buy(Robolectric.buildActivity(Activity::class.java).get(), espresso)
        assertEquals(listOf(espresso), shop.bought)
        assertEquals(CoffeeUi.Shop(shop.state.value), coffee.ui(coffee.shopState.value))
    }

    @Test
    fun `without donations there is no row and nothing to open`() {
        val coffee = CoffeeSupport(null)

        coffee.tap()
        coffee.shopShown()

        assertNull(coffee.ui(coffee.shopState.value))
        assertEquals(emptyList(), pages)
        assertEquals(0, shopPages)
    }
}
