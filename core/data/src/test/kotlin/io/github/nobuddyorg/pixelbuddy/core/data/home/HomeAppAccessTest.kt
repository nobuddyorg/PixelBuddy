package io.github.nobuddyorg.pixelbuddy.core.data.home

import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.assertEquals

@RunWith(AndroidJUnit4::class)
class HomeAppAccessTest {
    private class FakeHomeApp(
        private val intents: List<Intent>,
    ) : HomeAppAccess {
        override fun isDefault() = false

        override fun requestIntents() = intents
    }

    private val dialog = Intent("test.ROLE_DIALOG")
    private val settings = Intent("test.DEFAULT_APPS")

    @Test
    fun `the first request asks with the best screen first`() {
        val access = FakeHomeApp(listOf(dialog, settings))

        assertEquals(listOf(dialog, settings), access.nextRequests(refused = false))
    }

    @Test
    fun `once the dialog came back without the role, the settings come first`() {
        val access = FakeHomeApp(listOf(dialog, settings))

        assertEquals(listOf(settings), access.nextRequests(refused = true))
    }

    @Test
    fun `a single screen stays, also after a refusal`() {
        val access = FakeHomeApp(listOf(settings))

        assertEquals(listOf(settings), access.nextRequests(refused = true))
        assertEquals(emptyList(), FakeHomeApp(emptyList()).nextRequests(refused = true))
    }
}
