package io.github.nobuddyorg.pixelbuddy.feature.settings

import androidx.compose.runtime.saveable.SaverScope
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppGroup
import io.github.nobuddyorg.pixelbuddy.core.data.apps.GroupSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import io.github.nobuddyorg.pixelbuddy.core.testing.launcherApp
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A group's editor without Compose (#255): making, naming, opening and deleting groups. */
@RunWith(AndroidJUnit4::class)
class GroupEditingTest {
    private val maps = launcherApp("Maps")
    private val work = AppGroup("work", "Work")
    private var settings = Settings(groups = GroupSettings(listOf(work)))
    private val update: ((Settings) -> Settings) -> Unit = { settings = it(settings) }

    @Test
    fun `a new group is stored with its apps, opens and takes the keyboard for its name`() {
        val editing = GroupEditing(update)

        editing.make(listOf(maps), "New group")

        val id = assertNotNull(editing.groupId)
        assertEquals(id, editing.madeGroup)
        assertTrue(editing.focusName)
        val stored = assertNotNull(settings.groups.group(id))
        assertEquals("New group", stored.name)
        assertEquals(listOf(maps.key), stored.apps)
        assertEquals(stored, editing.openGroup(settings.groups))
    }

    @Test
    fun `until it is stored, the group made here shows as made and the editor waits for it`() {
        val editing = GroupEditing(onUpdate = {})

        editing.make(emptyList(), "New group")

        val id = assertNotNull(editing.groupId)
        assertEquals(id, editing.openGroup(GroupSettings())?.id)
        assertTrue(editing.waiting(newGroupWith = null))
        // One opened that is gone isn't waited for.
        editing.open("gone")
        assertNull(editing.openGroup(GroupSettings()))
        assertFalse(editing.waiting(newGroupWith = null))
    }

    @Test
    fun `from an app's menu on home the editor waits for the group still to make`() {
        val editing = GroupEditing(update)

        assertTrue(editing.waiting(newGroupWith = maps.key.id))
        assertFalse(editing.waiting(newGroupWith = null))
    }

    @Test
    fun `a name typed is stored when saved, only for the open group`() {
        val editing = GroupEditing(update, groupId = work.id)

        editing.type("other", "Ignored")
        assertNull(editing.name)
        editing.type(work.id, "Office")
        assertEquals("Work", settings.groups.group(work.id)?.name)

        editing.saveName()
        assertEquals("Office", settings.groups.group(work.id)?.name)
        assertNull(editing.name)
    }

    @Test
    fun `opening another group or leaving the editor stores the name typed last`() {
        val editing = GroupEditing(update, groupId = work.id, focusName = true)
        editing.type(work.id, "Office")

        editing.leaveEditor()
        assertEquals("Office", settings.groups.group(work.id)?.name)
        assertFalse(editing.focusName)

        editing.type(work.id, "Desk")
        editing.open("other")
        assertEquals("Desk", settings.groups.group(work.id)?.name)
        assertEquals("other", editing.groupId)
    }

    @Test
    fun `deleting asks first, Keep keeps it, Delete drops it and the name typed in it`() {
        val editing = GroupEditing(update, groupId = work.id)
        editing.askDelete(work.id)
        assertEquals(work.id, editing.deleting)

        editing.keep()
        assertNull(editing.deleting)
        assertNotNull(settings.groups.group(work.id))

        editing.askDelete(work.id)
        editing.type(work.id, "Typed")
        editing.delete(work)
        assertNull(editing.deleting)
        assertNull(editing.name)
        assertNull(settings.groups.group(work.id))
    }

    @Test
    fun `a recreation keeps the open group, the question and the name typed`() {
        val editing = GroupEditing(update, groupId = work.id, focusName = true)
        editing.type(work.id, "Office")
        editing.askDelete(work.id)

        val saver = GroupEditing.saver(update)
        val saved = assertNotNull(with(saver) { SaverScope { true }.save(editing) })
        val restored = assertNotNull(saver.restore(saved))

        assertEquals(work.id, restored.groupId)
        assertTrue(restored.focusName)
        assertEquals("Office", restored.name)
        assertEquals(work.id, restored.deleting)
        // It still writes through the route's change.
        restored.saveName()
        assertEquals("Office", settings.groups.group(work.id)?.name)
    }
}
