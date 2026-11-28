package io.github.nobuddyorg.pixelbuddy.core.data.donations

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DonationsTest {
    @Test
    fun `a user gives the Buy Me a Coffee page`() {
        val link = Donations.buyMeACoffee("pixelbuddy")

        assertEquals("https://buymeacoffee.com/pixelbuddy", link?.url)
        assertEquals("buymeacoffee.com/pixelbuddy", link?.label)
    }

    @Test
    fun `spaces around the user are dropped`() {
        assertEquals("https://buymeacoffee.com/pixelbuddy", Donations.buyMeACoffee(" pixelbuddy\n")?.url)
    }

    @Test
    fun `no user, no link`() {
        assertNull(Donations.buyMeACoffee(""))
        assertNull(Donations.buyMeACoffee("  "))
    }
}
