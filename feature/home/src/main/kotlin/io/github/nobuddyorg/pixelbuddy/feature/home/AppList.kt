package io.github.nobuddyorg.pixelbuddy.feature.home

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import io.github.nobuddyorg.pixelbuddy.core.data.apps.HomeGroup
import io.github.nobuddyorg.pixelbuddy.core.data.apps.LauncherApp
import io.github.nobuddyorg.pixelbuddy.core.data.apps.ListItem
import io.github.nobuddyorg.pixelbuddy.core.data.apps.ListSection
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyTheme
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelText

/**
 * One row of the list of all apps: a section's label, an app, a group's header (#91) or an app in an open group.
 * [key] is the row's key in the lazy list and, for apps, the row id of its menu: unique also while an app shows in
 * its group and among the letters.
 */
internal sealed interface ListRow {
    val key: String

    data class Label(
        val section: String,
    ) : ListRow {
        override val key: String get() = "section/$section"
    }

    data class App(
        val app: LauncherApp,
    ) : ListRow {
        override val key: String get() = "app/" + app.key.id
    }

    data class Group(
        val group: HomeGroup,
        val open: Boolean,
    ) : ListRow {
        override val key: String get() = "group/" + group.id
    }

    /** An app inside its [group], shown while the group is open. */
    data class GroupApp(
        val group: HomeGroup,
        val app: LauncherApp,
    ) : ListRow {
        override val key: String get() = "groupapp/" + group.id + "/" + app.key.id
    }
}

/** The rows of [sections]: each section's label, then its apps and groups; the groups in [open] with their apps. */
internal fun listRows(
    sections: List<ListSection>,
    open: Set<String>,
): List<ListRow> =
    buildList {
        sections.forEach { section ->
            add(ListRow.Label(section.key))
            section.items.forEach { item ->
                when (item) {
                    is ListItem.App -> {
                        add(ListRow.App(item.entry.app))
                    }

                    is ListItem.Group -> {
                        val isOpen = item.group.id in open
                        add(ListRow.Group(item.group, isOpen))
                        if (isOpen) item.group.apps.forEach { add(ListRow.GroupApp(item.group, it)) }
                    }
                }
            }
        }
    }

/** Where each section's label is in [rows], in their order: where the rail jumps to. */
internal fun sectionStarts(rows: List<ListRow>): Map<String, Int> =
    buildMap {
        rows.forEachIndexed { index, row -> if (row is ListRow.Label) put(row.section, index) }
    }

/**
 * [rows] into a lazy list: labels as section tabs (the groups' own section as "GROUPS"), apps by [entry] with their
 * row id, group headers by [group]. An open group's apps are indented under its header.
 */
internal fun LazyListScope.appList(
    rows: List<ListRow>,
    entry: @Composable (rowId: String, app: LauncherApp) -> Unit,
    group: @Composable (ListRow.Group) -> Unit,
) {
    items(rows, key = { it.key }, contentType = { it::class }) { row ->
        when (row) {
            is ListRow.Label -> {
                SectionLabel(
                    if (row.section == ListSection.GROUPS) {
                        stringResource(R.string.home_groups).uppercase()
                    } else {
                        row.section
                    },
                )
            }

            is ListRow.App -> {
                entry(row.key, row.app)
            }

            is ListRow.Group -> {
                group(row)
            }

            is ListRow.GroupApp -> {
                Box(Modifier.padding(start = GroupIndent)) { entry(row.key, row.app) }
            }
        }
    }
}

/** How far an open group's apps sit in from its header (#91). */
internal val GroupIndent = 24.dp

/**
 * The groups open in the list (#91), by id, or among the favorites, by row, through a rotation or the process being
 * recreated; never stored.
 */
internal val OpenGroupsSaver: Saver<Set<String>, Any> = listSaver({ it.toList() }, { it.toSet() })

/**
 * A group's header in the list of all apps (#91) and among the favorites, lined up with the app rows: its [icon], [name]
 * and [count], how many apps it shows, then ► while it is closed or ▼ while [open]; only the icon without [showLabel],
 * like the favorites' names. A tap opens or closes it ([onToggle]; one that pops up over home is never [open] here), a
 * long press does what [longClickLabel] says ([onLongClick]). TalkBack reads [summary], e.g. "Games, group, 4 apps", and
 * whether it is open. With [notifications] its icon has a dot like an app's (#92), which TalkBack reads as the count
 * after the rest. The entry with all groups is one too: it counts groups.
 */
@Composable
internal fun GroupRow(
    name: String,
    count: Int,
    summary: String,
    open: Boolean,
    icon: @Composable () -> Unit,
    onToggle: () -> Unit,
    longClickLabel: String,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    layout: HomeLayout = HomeLayout(),
    showLabel: Boolean = true,
    /** How many notifications its apps have; 0 while the dots are off or it is open, where the apps show theirs. */
    notifications: Int = 0,
) {
    val description =
        if (notifications > 0) {
            pluralStringResource(R.plurals.home_app_notifications, notifications, summary, notifications)
        } else {
            summary
        }
    val state = stringResource(if (open) R.string.home_group_open else R.string.home_group_closed)
    val accent = PixelBuddyTheme.style.accent
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(layout.iconGap),
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .combinedClickable(
                    role = Role.Button,
                    onLongClickLabel = longClickLabel,
                    onLongClick = onLongClick,
                    onClick = onToggle,
                ).semantics(mergeDescendants = true) {
                    contentDescription = description
                    stateDescription = state
                }.padding(vertical = layout.rowGap / 2),
    ) {
        // Only drawn, on the icon's corner like an app's (#92).
        Box {
            icon()
            if (notifications > 0) NotificationDot(Modifier.align(Alignment.TopEnd).offset(x = 2.dp, y = (-2).dp))
        }
        if (!showLabel) return@Row
        // Like an app's marks: the count and the arrow always show, a long name ends in "…" before them.
        NameWithBadges(
            name = AnnotatedString(name),
            badges =
                buildAnnotatedString {
                    withStyle(SpanStyle(color = accent, fontSize = PixelText.small.fontSize)) { append("  $count") }
                    withStyle(SpanStyle(color = accent)) { append(if (open) "  ▼" else "  ►") }
                },
            modifier = Modifier.weight(1f, fill = false),
        )
    }
}
