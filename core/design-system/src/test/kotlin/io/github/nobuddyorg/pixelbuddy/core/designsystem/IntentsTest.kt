package io.github.nobuddyorg.pixelbuddy.core.designsystem

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
class IntentsTest {
    /** Refuses the actions in [refusals] the way Android does, and writes down what it started. */
    private class Phone(
        private val refusals: Map<String, RuntimeException>,
    ) : ContextWrapper(ApplicationProvider.getApplicationContext<Context>()) {
        val started = mutableListOf<Intent>()

        override fun startActivity(intent: Intent) {
            refusals[intent.action]?.let { throw it }
            started += intent
        }
    }

    @Test
    fun `a page guarded with a permission is skipped like one nothing opens (#181)`() {
        val phone = Phone(mapOf("guarded" to SecurityException("not exported"), "none" to ActivityNotFoundException()))

        assertTrue(phone.startFirstAvailable(Intent("guarded"), Intent("none"), Intent("open")))

        assertEquals(listOf("open"), phone.started.map { it.action })
        assertEquals(0, phone.started.single().flags and Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    @Test
    fun `in a task of its own if asked, and false when nothing opens`() {
        val phone = Phone(mapOf("none" to ActivityNotFoundException()))

        assertTrue(phone.startFirstAvailable(Intent("open"), newTask = true))
        assertEquals(Intent.FLAG_ACTIVITY_NEW_TASK, phone.started.single().flags and Intent.FLAG_ACTIVITY_NEW_TASK)
        assertFalse(phone.startFirstAvailable(Intent("none")))
    }
}
