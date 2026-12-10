package io.github.nobuddyorg.pixelbuddy.feature.settings

import androidx.compose.runtime.saveable.SaverScope
import io.github.nobuddyorg.pixelbuddy.core.data.settings.AdvancedLook
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Appearance
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** "Reset all advanced values" asks first (#110), without Compose (#255). */
class AdvancedResetTest {
    private val exact = Settings(appearance = Appearance(advanced = AdvancedLook(textSp = 20, iconDp = 40)))
    private var settings = exact
    private val update: ((Settings) -> Settings) -> Unit = { settings = it(settings) }

    @Test
    fun `cancelled, nothing changes`() {
        val reset = AdvancedReset(update)
        reset.ask()
        assertTrue(reset.asking)

        reset.cancel()

        assertFalse(reset.asking)
        assertEquals(exact, settings)
    }

    @Test
    fun `confirmed, every advanced value is automatic again`() {
        val reset = AdvancedReset(update)
        reset.ask()

        reset.confirm()

        assertFalse(reset.asking)
        assertEquals(AdvancedLook(), settings.appearance.advanced)
    }

    @Test
    fun `a recreation keeps the question`() {
        val reset = AdvancedReset(update)
        reset.ask()

        val saver = AdvancedReset.saver(update)
        val saved = assertNotNull(with(saver) { SaverScope { true }.save(reset) })

        assertTrue(assertNotNull(saver.restore(saved)).asking)
    }
}
