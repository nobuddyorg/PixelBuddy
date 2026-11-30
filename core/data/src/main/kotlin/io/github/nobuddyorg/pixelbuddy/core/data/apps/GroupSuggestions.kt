package io.github.nobuddyorg.pixelbuddy.core.data.apps

import android.content.pm.ApplicationInfo

/**
 * What an app says it is (#91): its [ApplicationInfo.category], from its manifest or a hint of the app that installed
 * it. Read with the app on the phone, never stored; it only suggests a group, with this [icon]. Many apps name none.
 */
enum class AppCategory(
    val icon: GroupIcon,
) {
    /** None given, or one without a group to suggest: never suggested. */
    None(GroupIcon.Folder),
    Games(GroupIcon.Games),
    Audio(GroupIcon.Music),
    Video(GroupIcon.Media),
    Images(GroupIcon.Photos),

    /** Messages, mail and social networks: Android has one category for all of them. */
    Social(GroupIcon.Chat),
    News(GroupIcon.News),
    Maps(GroupIcon.Travel),
    Productivity(GroupIcon.Work),
    ;

    companion object {
        /** The category of the app with [info]; accessibility apps (API 31) suggest none, like those without one. */
        fun of(info: ApplicationInfo): AppCategory =
            when (info.category) {
                ApplicationInfo.CATEGORY_GAME -> Games
                ApplicationInfo.CATEGORY_AUDIO -> Audio
                ApplicationInfo.CATEGORY_VIDEO -> Video
                ApplicationInfo.CATEGORY_IMAGE -> Images
                ApplicationInfo.CATEGORY_SOCIAL -> Social
                ApplicationInfo.CATEGORY_NEWS -> News
                ApplicationInfo.CATEGORY_MAPS -> Maps
                ApplicationInfo.CATEGORY_PRODUCTIVITY -> Productivity
                else -> if (info.saysItIsAGame()) Games else None
            }

        /**
         * Older games may only declare `android:isGame`. Its flag is deprecated in favour of the category, but it is
         * all such a game says, so reading it is the one way to suggest it with the others.
         */
        @Suppress("DEPRECATION")
        private fun ApplicationInfo.saysItIsAGame(): Boolean = flags and ApplicationInfo.FLAG_IS_GAME != 0
    }
}

/** A group PixelBuddy suggests (#91): [apps] of one [category], none of them in a group yet, called [name]. */
data class GroupSuggestion(
    val category: AppCategory,
    val name: String,
    val apps: List<AppKey>,
) {
    val icon: GroupIcon get() = category.icon

    /** The group it suggests, with an id of its own; only made when the user picks it. */
    fun toGroup(): AppGroup = AppGroup(AppGroup.newId(), name, icon, apps)
}

/**
 * Groups to suggest from the categories apps name (#91): shown on the groups' page only, one tap each, never made on
 * their own.
 */
object GroupSuggestions {
    /** One app alone is no group. */
    const val MIN_APPS: Int = 2

    /**
     * Each category with at least [MIN_APPS] of [apps] in no group, in their order, unless a group is called its
     * [name] already (whatever the case): the user made that one, maybe with other apps. Most apps first.
     */
    fun of(
        apps: List<LauncherApp>,
        groups: GroupSettings,
        name: (AppCategory) -> String,
    ): List<GroupSuggestion> {
        val grouped = groups.groupOf.keys
        return apps
            .filter { it.category != AppCategory.None && it.key !in grouped }
            .groupBy { it.category }
            .filterValues { it.size >= MIN_APPS }
            .map { (category, members) -> GroupSuggestion(category, name(category), members.map { it.key }) }
            .filterNot { groups.hasName(it.name) }
            .sortedWith(compareByDescending<GroupSuggestion> { it.apps.size }.thenBy { it.category })
    }

    /**
     * [groups] with each of [picked] made a group. One that a group has the name or an app of by now is left out:
     * a second tap before the first was stored adds nothing.
     */
    fun add(
        picked: List<GroupSuggestion>,
        groups: GroupSettings,
    ): GroupSettings =
        picked.fold(groups) { settings, suggestion ->
            val taken = settings.groupOf.keys
            if (settings.hasName(suggestion.name) || suggestion.apps.any { it in taken }) {
                settings
            } else {
                settings.withGroup(suggestion.toGroup())
            }
        }

    /** Whether a group shown is called [name], whatever the case. */
    private fun GroupSettings.hasName(name: String): Boolean =
        groups.any { it.id.isNotBlank() && it.shownName.equals(name, ignoreCase = true) }
}
