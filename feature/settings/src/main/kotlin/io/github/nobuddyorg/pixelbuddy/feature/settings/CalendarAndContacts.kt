package io.github.nobuddyorg.pixelbuddy.feature.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.setValue
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings

/**
 * The calendar (#27) and contacts (#235) permissions, out of the settings route (#255): whether each is there, asked
 * again whenever the settings show (Android's settings can take them back, #105), and whether it was refused here.
 * A permission granted turns its feature on through [onUpdate]; asking Android stays the route's. The route creates
 * it with [saver], so a refusal is still said after a recreation.
 */
internal class CalendarAndContacts(
    private val onUpdate: ((Settings) -> Settings) -> Unit,
    calendarAccess: Boolean,
    contactsAccess: Boolean,
    calendarDenied: Boolean = false,
    contactsDenied: Boolean = false,
) {
    /** Whether the next event may be read; without it home shows none. */
    var calendarAccess by mutableStateOf(calendarAccess)
        private set

    var calendarDenied by mutableStateOf(calendarDenied)
        private set

    /** Counts the grants, so the list of calendars is read again after each. */
    var calendarReads by mutableIntStateOf(0)
        private set

    /** Whether the search may find contacts; without it home finds none. */
    var contactsAccess by mutableStateOf(contactsAccess)
        private set

    var contactsDenied by mutableStateOf(contactsDenied)
        private set

    /** The calendar is allowed: the next event comes on and the calendars are read again. */
    fun calendarGranted() {
        calendarAccess = true
        calendarDenied = false
        onUpdate { it.copy(calendar = it.calendar.copy(enabled = true)) }
        calendarReads++
    }

    fun calendarRefused() {
        calendarDenied = true
    }

    /** The contacts are allowed: the search finds them. */
    fun contactsGranted() {
        contactsAccess = true
        contactsDenied = false
        onUpdate { it.copy(gestures = it.gestures.copy(searchContacts = true)) }
    }

    fun contactsRefused() {
        contactsDenied = true
    }

    /** Whether each is there now, e.g. back from Android's settings. */
    fun recheck(
        calendar: Boolean,
        contacts: Boolean,
    ) {
        calendarAccess = calendar
        contactsAccess = contacts
    }

    companion object {
        /** Keeps the refusals; whether each permission is there is read anew ([calendarAccess], [contactsAccess]). */
        fun saver(
            onUpdate: ((Settings) -> Settings) -> Unit,
            calendarAccess: () -> Boolean,
            contactsAccess: () -> Boolean,
        ): Saver<CalendarAndContacts, Any> =
            listSaver(
                save = { listOf(it.calendarDenied, it.contactsDenied) },
                restore = { saved ->
                    CalendarAndContacts(onUpdate, calendarAccess(), contactsAccess(), saved[0], saved[1])
                },
            )
    }
}
