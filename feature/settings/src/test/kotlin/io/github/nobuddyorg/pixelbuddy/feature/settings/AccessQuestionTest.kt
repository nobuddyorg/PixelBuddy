package io.github.nobuddyorg.pixelbuddy.feature.settings

import androidx.compose.runtime.saveable.SaverScope
import io.github.nobuddyorg.pixelbuddy.core.data.settings.NotificationSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The question before an access without Compose (#255): a no turns the switch that asked off again (#240). */
class AccessQuestionTest {
    private var settings = Settings(notifications = NotificationSettings(dots = true))
    private val update: ((Settings) -> Settings) -> Unit = { settings = it(settings) }

    @Test
    fun `a no turns the switch that asked off again`() {
        val access = AccessQuestion(update)
        access.ask(Disclosure.NotificationAccess, by = AccessSwitch.NotificationDots)
        assertEquals(Disclosure.NotificationAccess, access.disclosure)

        access.answer(agreed = false)

        assertNull(access.disclosure)
        assertNull(access.askedBy)
        assertFalse(settings.notifications.dots)
    }

    @Test
    fun `a yes keeps the switch on`() {
        val access = AccessQuestion(update)
        access.ask(Disclosure.NotificationAccess, by = AccessSwitch.NotificationDots)

        access.answer(agreed = true)

        assertNull(access.disclosure)
        assertTrue(settings.notifications.dots)
    }

    @Test
    fun `asked from a button, a no changes nothing`() {
        val access = AccessQuestion(update)
        access.ask(Disclosure.NotificationAccess)

        access.answer(agreed = false)

        assertNull(access.disclosure)
        assertTrue(settings.notifications.dots)
    }

    @Test
    fun `a recreation keeps the question and the switch that asked`() {
        val access = AccessQuestion(update)
        access.ask(Disclosure.UsageAccess, by = AccessSwitch.TimeLimits)

        val saver = AccessQuestion.saver(update)
        val saved = assertNotNull(with(saver) { SaverScope { true }.save(access) })
        val restored = assertNotNull(saver.restore(saved))

        assertEquals(Disclosure.UsageAccess, restored.disclosure)
        assertEquals(AccessSwitch.TimeLimits, restored.askedBy)
        // Nothing asked: nothing to keep.
        val none = assertNotNull(with(saver) { SaverScope { true }.save(AccessQuestion(update)) })
        assertNull(saver.restore(none)?.disclosure)
    }
}
