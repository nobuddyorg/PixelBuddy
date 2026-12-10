package io.github.nobuddyorg.pixelbuddy.feature.settings

import androidx.compose.runtime.saveable.SaverScope
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The calendar and contacts permissions without Compose (#255). */
class CalendarAndContactsTest {
    private var settings = Settings()
    private val update: ((Settings) -> Settings) -> Unit = { settings = it(settings) }

    @Test
    fun `the calendar allowed turns the next event on and reads the calendars again`() {
        val access = CalendarAndContacts(update, calendarAccess = false, contactsAccess = false)
        access.calendarRefused()
        assertTrue(access.calendarDenied)

        access.calendarGranted()

        assertTrue(access.calendarAccess)
        assertFalse(access.calendarDenied)
        assertTrue(settings.calendar.enabled)
        assertEquals(1, access.calendarReads)
        assertFalse(settings.gestures.searchContacts)
    }

    @Test
    fun `the contacts allowed let the search find them`() {
        val access = CalendarAndContacts(update, calendarAccess = false, contactsAccess = false)
        access.contactsRefused()
        assertTrue(access.contactsDenied)

        access.contactsGranted()

        assertTrue(access.contactsAccess)
        assertFalse(access.contactsDenied)
        assertTrue(settings.gestures.searchContacts)
        assertFalse(settings.calendar.enabled)
    }

    @Test
    fun `taken back in Android's settings, both are read anew`() {
        val access = CalendarAndContacts(update, calendarAccess = true, contactsAccess = true)

        access.recheck(calendar = false, contacts = true)

        assertFalse(access.calendarAccess)
        assertTrue(access.contactsAccess)
    }

    @Test
    fun `a recreation keeps the refusals and reads the permissions anew`() {
        val access = CalendarAndContacts(update, calendarAccess = false, contactsAccess = false)
        access.contactsRefused()

        val saver = CalendarAndContacts.saver(update, calendarAccess = { true }, contactsAccess = { false })
        val saved = assertNotNull(with(saver) { SaverScope { true }.save(access) })
        val restored = assertNotNull(saver.restore(saved))

        assertFalse(restored.calendarDenied)
        assertTrue(restored.contactsDenied)
        assertTrue(restored.calendarAccess)
        assertFalse(restored.contactsAccess)
    }
}
