package io.github.nobuddyorg.pixelbuddy.feature.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.setValue
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppGroup
import io.github.nobuddyorg.pixelbuddy.core.data.apps.GroupSettings
import io.github.nobuddyorg.pixelbuddy.core.data.apps.LauncherApp
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings

/**
 * A group's editor and its apps (#91), out of the settings route (#255): which group is open ([groupId]), the one made
 * here ([madeGroup], shown as made until it is stored), whether its name takes the keyboard ([focusName]), the name
 * typed and not stored yet ([name]) and the group whose deletion asks ([deleting]). Changes go to [onUpdate] as
 * changes of the settings; which page shows stays the route's. The route creates it with [saver], so all but the new
 * group itself survive a recreation (by then it is stored).
 */
internal class GroupEditing(
    private val onUpdate: ((Settings) -> Settings) -> Unit,
    groupId: String? = null,
    madeGroup: String? = null,
    focusName: Boolean = false,
    name: String? = null,
    deleting: String? = null,
) {
    /** The group whose editor or apps are open. */
    var groupId by mutableStateOf(groupId)
        private set

    /** The group made here; until it is stored it shows as made. */
    var madeGroup by mutableStateOf(madeGroup)
        private set

    /** The group made here, until it is stored. Not saved: by a recreation it is. */
    var newGroup by mutableStateOf<AppGroup?>(null)
        private set

    /** Whether the editor's name takes the keyboard: a new group's. */
    var focusName by mutableStateOf(focusName)
        private set

    /** The name typed in the editor, stored once typing pauses ([saveName]) or the editor is left. */
    var name by mutableStateOf(name)
        private set

    /** The group whose deletion asks first. */
    var deleting by mutableStateOf(deleting)
        private set

    /** The open group in [groups], or the one made here while it isn't stored yet. */
    fun openGroup(groups: GroupSettings): AppGroup? =
        groupId?.let { id -> groups.group(id) ?: newGroup?.takeIf { it.id == id } }

    /**
     * Whether the editor waits for its group instead of leaving: one made here that isn't stored yet, or one still to
     * make with [newGroupWith] (from an app's menu on home).
     */
    fun waiting(newGroupWith: String?): Boolean = groupId == madeGroup && (groupId != null || newGroupWith != null)

    /** Stores the name typed last, if any. */
    fun saveName() {
        val id = groupId
        val typed = name
        if (id != null && typed != null) onUpdate { it.withGroups { groups -> groups.renamed(id, typed) } }
        name = null
    }

    /** Makes a group called [name] with [apps] and opens it, its name to type. */
    fun make(
        apps: List<LauncherApp>,
        name: String,
    ) {
        saveName()
        val group = AppGroup(AppGroup.newId(), name, apps = apps.map { it.key })
        onUpdate { it.withGroups { groups -> groups.withGroup(group) } }
        newGroup = group
        madeGroup = group.id
        groupId = group.id
        focusName = true
    }

    /** Opens the group [id], storing the name typed in the one before. */
    fun open(id: String) {
        saveName()
        groupId = id
        focusName = false
    }

    /** [typed] in the editor of the group [id]; only the open group's counts. */
    fun type(
        id: String,
        typed: String,
    ) {
        if (id == groupId) name = typed
    }

    /** The editor is left: the name typed last is stored, and it doesn't take the keyboard again. */
    fun leaveEditor() {
        saveName()
        focusName = false
    }

    /** Asks before deleting the group [id]. */
    fun askDelete(id: String) {
        deleting = id
    }

    /** "Keep", or Back, at the question. */
    fun keep() {
        deleting = null
    }

    /** Deletes [group], after the question; the name typed in it is dropped. */
    fun delete(group: AppGroup) {
        deleting = null
        name = null
        newGroup = null
        onUpdate { it.withGroups { groups -> groups.without(group.id) } }
    }

    companion object {
        /** Keeps everything but the new group itself, which is stored by then. */
        fun saver(onUpdate: ((Settings) -> Settings) -> Unit): Saver<GroupEditing, Any> =
            listSaver(
                save = { listOf(it.groupId, it.madeGroup, it.focusName, it.name, it.deleting) },
                restore = { saved ->
                    GroupEditing(
                        onUpdate = onUpdate,
                        groupId = saved[0] as String?,
                        madeGroup = saved[1] as String?,
                        focusName = saved[2] as Boolean,
                        name = saved[3] as String?,
                        deleting = saved[4] as String?,
                    )
                },
            )
    }
}
