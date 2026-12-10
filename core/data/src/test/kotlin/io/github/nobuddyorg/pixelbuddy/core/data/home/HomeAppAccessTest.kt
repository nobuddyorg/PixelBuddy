package io.github.nobuddyorg.pixelbuddy.core.data.home

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.nobuddyorg.pixelbuddy.core.testing.FakeHomeAppAccess
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.assertEquals

@RunWith(AndroidJUnit4::class)
class HomeAppAccessTest {
    private val access = FakeHomeAppAccess()
    private val dialog = access.dialog
    private val settings = access.settings

    @Test
    fun `the first request asks with the best screen first`() {
        assertEquals(listOf(dialog, settings), access.nextRequests(refused = false))
    }

    @Test
    fun `once the dialog came back without the role, the settings come first`() {
        assertEquals(listOf(settings), access.nextRequests(refused = true))
    }

    @Test
    fun `a single screen stays, also after a refusal`() {
        access.requests = listOf(settings)
        assertEquals(listOf(settings), access.nextRequests(refused = true))

        access.requests = emptyList()
        assertEquals(emptyList(), access.nextRequests(refused = true))
    }
}
