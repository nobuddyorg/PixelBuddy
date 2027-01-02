package io.github.nobuddyorg.pixelbuddy.feature.home

import io.github.nobuddyorg.pixelbuddy.core.rail.Rail
import org.junit.Test
import kotlin.test.assertEquals

class RailHostTest {
    @Test
    fun `each view selects its rail entry, the search none (#254)`() {
        assertEquals(Rail.FAVORITES, HomeView.Favorites.railSelection { error("not read on the favorites") })
        assertEquals("M", HomeView.AllApps.railSelection { "M" })
        assertEquals("", HomeView.Search.railSelection { error("not read in the search") })
    }
}
