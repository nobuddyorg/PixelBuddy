package io.github.nobuddyorg.pixelbuddy

import androidx.activity.ComponentActivity
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.nobuddyorg.pixelbuddy.core.data.donations.Donations
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import kotlin.test.assertEquals

@RunWith(AndroidJUnit4::class)
class StoreDonationsTest {
    @Test
    fun `the GitHub build opens the Buy Me a Coffee page`() {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).get()

        assertEquals(Donations.Link("https://buymeacoffee.com/nobuddy"), storeDonations(activity))
    }
}
