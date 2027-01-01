package io.github.nobuddyorg.pixelbuddy.core.data.apps

/**
 * A group as home shows it (#91): its [apps] in their order, without hidden ones. [name] is ready to show: cleaned up
 * like a stored one, or [ListSection.GROUPS] where a damaged file left none.
 */
data class HomeGroup(
    val id: String,
    val name: String,
    val icon: GroupIcon,
    val apps: List<LauncherApp>,
) {
    /** Without [keys], e.g. the apps a focus hides (#95): they don't show in it, nor count. */
    internal fun without(keys: Set<AppKey>): HomeGroup =
        if (apps.none { it.key in keys }) this else copy(apps = apps.filterNot { it.key in keys })
}

/** One entry of the list of all apps: an app, or a group that opens in place (#91). */
sealed interface ListItem {
    data class App(
        val entry: AppListEntry,
    ) : ListItem

    data class Group(
        val group: HomeGroup,
    ) : ListItem
}

/** A section of the list of all apps: its [key] (`A`–`Z`, [AppSorter.OTHER_SECTION] or [GROUPS]) and its items. */
data class ListSection(
    val key: String,
    val items: List<ListItem>,
) {
    /** Without [keys]; null if nothing is left in it. A group without any of its apps left goes too. */
    internal fun without(keys: Set<AppKey>): ListSection? {
        val kept =
            items.mapNotNull { item ->
                when (item) {
                    is ListItem.App -> {
                        item.takeUnless { it.entry.app.key in keys }
                    }

                    is ListItem.Group -> {
                        item.group
                            .without(keys)
                            .takeIf { it.apps.isNotEmpty() }
                            ?.let(ListItem::Group)
                    }
                }
            }
        return if (kept.isEmpty()) null else copy(items = kept)
    }

    companion object {
        /** The key of the section of groups above or below the letters (#91), and the mark of a group without name. */
        const val GROUPS: String = "■"

        /** [apps] by their section, without groups: the list as it was before #91. */
        fun of(apps: List<AppListEntry>): List<ListSection> =
            apps.groupBy { it.section }.map { (key, entries) -> ListSection(key, entries.map(ListItem::App)) }
    }
}

/** How the list of all apps shows the groups (#91), worked out whenever the apps or the groups change. */
object HomeList {
    /**
     * Every group with an id, in their order, each with its apps among [visible] in its own ([GroupOrder]). Groups
     * without apps are there too, for the long-press menu's group picker.
     */
    fun groups(
        visible: List<AppListEntry>,
        settings: GroupSettings,
        sorter: AppSorter,
    ): List<HomeGroup> {
        val groupOf = settings.groupOf
        val members = visible.groupBy({ groupOf[it.app.key]?.id }, { it.app })
        return settings
            .sortedGroups(sorter)
            .filter { it.id.isNotBlank() }
            .distinctBy { it.id }
            .map { HomeGroup(it.id, it.shownName, it.icon, settings.sortedApps(it, members[it.id].orEmpty())) }
    }

    /**
     * The list of all apps with [groups] (from [HomeList.groups]) as [settings] place them: one section of groups
     * above or below the letters, or each group under its name's letter, before an app of the same name. Groups
     * without apps aren't shown; grouped apps keep their place among the letters only with [GroupSettings.appsInList].
     */
    fun arrange(
        visible: List<AppListEntry>,
        groups: List<HomeGroup>,
        settings: GroupSettings,
        sorter: AppSorter,
    ): List<ListSection> {
        val shown = groups.filter { it.apps.isNotEmpty() }
        val grouped = if (settings.appsInList) emptySet() else shown.flatMapTo(HashSet()) { g -> g.apps.map { it.key } }
        val apps = if (grouped.isEmpty()) visible else visible.filterNot { it.app.key in grouped }
        // Above or below the letters, all in one section.
        val together = listOf(ListSection(ListSection.GROUPS, shown.map(ListItem::Group))).filter { it.items.any() }
        return when (settings.placement) {
            GroupPlacement.Top -> together + ListSection.of(apps)

            GroupPlacement.Bottom -> ListSection.of(apps) + together

            // By name there, whatever their order: each is under its letter.
            GroupPlacement.Sorted -> amongApps(apps, shown.sortedWith(compareBy(sorter.labelOrder) { it.name }), sorter)
        }
    }

    /** [groups] merged into [apps], both by name, each under its name's section. */
    private fun amongApps(
        apps: List<AppListEntry>,
        groups: List<HomeGroup>,
        sorter: AppSorter,
    ): List<ListSection> {
        val merged = ArrayList<Pair<String, ListItem>>(apps.size + groups.size)
        var next = 0

        fun addGroupsUpTo(label: String?) {
            while (next < groups.size && (label == null || sorter.labelOrder.compare(groups[next].name, label) <= 0)) {
                merged += sorter.sectionOf(groups[next].name) to ListItem.Group(groups[next])
                next++
            }
        }
        apps.forEach { entry ->
            addGroupsUpTo(entry.app.label)
            merged += entry.section to ListItem.App(entry)
        }
        addGroupsUpTo(null)
        return merged.groupBy({ it.first }, { it.second }).map { (key, items) -> ListSection(key, items) }
    }
}
