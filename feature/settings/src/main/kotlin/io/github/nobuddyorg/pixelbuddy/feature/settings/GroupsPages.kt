package io.github.nobuddyorg.pixelbuddy.feature.settings

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.maxLengthTrim
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppCategory
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppGroup
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppSorter
import io.github.nobuddyorg.pixelbuddy.core.data.apps.GroupIcon
import io.github.nobuddyorg.pixelbuddy.core.data.apps.GroupOpening
import io.github.nobuddyorg.pixelbuddy.core.data.apps.GroupOrder
import io.github.nobuddyorg.pixelbuddy.core.data.apps.GroupPlacement
import io.github.nobuddyorg.pixelbuddy.core.data.apps.GroupSettings
import io.github.nobuddyorg.pixelbuddy.core.data.apps.GroupSuggestion
import io.github.nobuddyorg.pixelbuddy.core.data.apps.GroupSuggestions
import io.github.nobuddyorg.pixelbuddy.core.data.apps.LauncherApp
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyTheme
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelFieldFrame
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelShapes
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelSymbol
import kotlinx.coroutines.flow.drop

private typealias GroupsUpdate = ((GroupSettings) -> GroupSettings) -> Unit

/** Changes only the groups (#91). */
internal fun (((Settings) -> Settings) -> Unit).groups(): GroupsUpdate = { change -> this { it.withGroups(change) } }

/** The main page's summary of the groups (#91). */
@Composable
internal fun groupsSummary(groups: GroupSettings): String {
    val count = groups.groups.size
    return if (count == 0) {
        stringResource(R.string.settings_groups_none)
    } else {
        pluralStringResource(R.plurals.settings_groups_count, count, count)
    }
}

/** The main page's row for this page, and what the settings search finds on it (#105, #257). */
internal val groupsEntry: SettingsEntry =
    SettingsEntry(
        page = SettingsPage.Groups,
        section = SettingsSection.Home,
        keywords = R.string.keywords_groups,
        settings =
            listOf(
                R.string.groups_order,
                R.string.groups_app_order,
                R.string.groups_placement,
                R.string.groups_opening,
                R.string.groups_apps_in_list,
                R.string.groups_all_favorite,
                // In each group's editor, which opens from this page.
                R.string.group_favorite,
                R.string.group_app_order,
            ),
    ) { state -> groupsSummary(state.settings.groups) }

/**
 * App groups (#91): what they are, every group with how many of [apps] it holds (a tap opens its editor), with ▲ and ▼
 * in the user's own order, a new one and the [suggestions] from the apps' categories, each added with a tap, never on
 * their own. Then how the groups are sorted, and the apps in those that don't choose for themselves. Then where the
 * groups show in the list of all apps, how a tap opens them and whether their apps stay among the letters too. Those
 * are the same for every group, so there is one place to look. Last, one entry with all groups among the favorites
 * ([allFavorite]). They show without groups too: the search finds them here.
 */
@Composable
internal fun GroupsPage(
    groups: GroupSettings,
    apps: List<LauncherApp>,
    update: GroupsUpdate,
    onAction: (SettingsAction) -> Unit,
    suggestions: List<GroupSuggestion> = emptyList(),
    allFavorite: Boolean = false,
    onAllFavorite: (Boolean) -> Unit = {},
) {
    Column {
        Spacer(Modifier.height(16.dp))
        BasicText(stringResource(R.string.groups_text), style = MutedStyle)
        SectionHeader(stringResource(R.string.groups_yours))
        if (groups.groups.isEmpty()) BasicText(stringResource(R.string.groups_empty), style = BodyStyle)
        val installed = remember(apps) { apps.mapTo(HashSet()) { it.key } }
        val locale = LocalConfiguration.current.locales[0]
        // As home lists them.
        val sorted = remember(groups.groups, groups.order, locale) { groups.sortedGroups(AppSorter(locale)) }
        sorted.forEachIndexed { index, group ->
            val count = group.apps.count { it in installed }
            Row(verticalAlignment = Alignment.CenterVertically) {
                GroupListRow(
                    group = group,
                    subtitle = pluralStringResource(R.plurals.groups_app_count, count, count),
                    onClick = { onAction(SettingsAction.OpenGroup(group.id)) },
                    modifier = Modifier.weight(1f),
                )
                if (groups.order == GroupOrder.Custom) {
                    MoveButtons(group.shownName, index, sorted.size) { offset ->
                        update { it.withGroupMoved(group.id, offset, sorted.map { shown -> shown.id }) }
                    }
                }
            }
        }
        TextButton(stringResource(R.string.groups_new), { onAction(SettingsAction.NewGroup) })
        if (suggestions.isNotEmpty()) {
            SectionHeader(stringResource(R.string.groups_suggestions))
            BasicText(stringResource(R.string.groups_suggestions_text), style = MutedStyle)
            val byKey = remember(apps) { apps.associateBy { it.key } }
            suggestions.forEach { suggestion ->
                key(suggestion.category) {
                    SuggestionRow(
                        suggestion = suggestion,
                        apps = suggestion.apps.mapNotNull { byKey[it]?.displayLabel() },
                        onAdd = { update { GroupSuggestions.add(listOf(suggestion), it) } },
                    )
                }
            }
            if (suggestions.size > 1) {
                TextButton(
                    stringResource(R.string.groups_suggestions_add_all),
                    { update { GroupSuggestions.add(suggestions, it) } },
                )
            }
        }
        SectionHeader(stringResource(R.string.groups_order_title))
        OrderChoice(
            title = stringResource(R.string.groups_order),
            selected = groups.order,
            onSelect = { order -> update { it.copy(order = order) } },
            customHint = stringResource(R.string.groups_order_custom_hint),
        )
        OrderChoice(
            title = stringResource(R.string.groups_app_order),
            selected = groups.appOrder,
            onSelect = { order -> update { it.copy(appOrder = order) } },
            customHint = stringResource(R.string.groups_app_order_custom_hint),
        )
        SectionHeader(stringResource(R.string.groups_in_list))
        // One per row: "A–Z with the apps" doesn't fit next to the others, in German even less.
        BasicText(stringResource(R.string.groups_placement), style = BodyStyle)
        Column(Modifier.selectableGroup()) {
            GroupPlacement.entries.forEach { placement ->
                OptionRow(
                    title = stringResource(placement.label),
                    selected = groups.placement == placement,
                    onClick = { update { it.copy(placement = placement) } },
                )
            }
        }
        BasicText(stringResource(R.string.groups_opening), style = BodyStyle)
        Column(Modifier.selectableGroup()) {
            GroupOpening.entries.forEach { opening ->
                OptionRow(
                    title = stringResource(opening.label),
                    selected = groups.opening == opening,
                    onClick = { update { it.copy(opening = opening) } },
                )
            }
        }
        ToggleRow(
            title = stringResource(R.string.groups_apps_in_list),
            checked = groups.appsInList,
            onChange = { on -> update { it.copy(appsInList = on) } },
            subtitle = stringResource(R.string.groups_apps_in_list_summary),
        )
        SectionHeader(stringResource(R.string.favorites_title))
        ToggleRow(
            title = stringResource(R.string.groups_all_favorite),
            checked = allFavorite,
            onChange = onAllFavorite,
            subtitle = stringResource(R.string.groups_all_favorite_summary),
        )
    }
}

/** [GroupOrder] as a choice under its [title]; [customHint] says where the user's own order is made. */
@Composable
private fun OrderChoice(
    title: String,
    selected: GroupOrder,
    onSelect: (GroupOrder) -> Unit,
    customHint: String,
) {
    BasicText(title, style = BodyStyle)
    Column(Modifier.selectableGroup()) {
        GroupOrder.entries.forEach { order ->
            OptionRow(
                title = stringResource(order.label),
                selected = selected == order,
                onClick = { onSelect(order) },
                subtitle = if (order == GroupOrder.Custom) customHint else "",
            )
        }
    }
}

/** A group in the list of groups: its symbol, name and [subtitle]. */
@Composable
private fun GroupListRow(
    group: AppGroup,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable(onClick = onClick)
                .padding(vertical = 8.dp),
    ) {
        PixelSymbol(group.icon.pixels, SymbolSize)
        Column {
            BasicText(group.shownName, style = BodyStyle, maxLines = 1)
            BasicText(subtitle, style = MutedStyle)
        }
    }
}

/**
 * A suggested group (#91): its symbol, name, how many apps it would hold and their names, [apps]. A tap adds it
 * ([onAdd]), as the "+" at its end shows.
 */
@Composable
private fun SuggestionRow(
    suggestion: GroupSuggestion,
    apps: List<String>,
    onAdd: () -> Unit,
) {
    val count = suggestion.apps.size
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable(
                    onClickLabel = stringResource(R.string.groups_suggestion_add),
                    role = Role.Button,
                    onClick = onAdd,
                ).padding(vertical = 8.dp),
    ) {
        PixelSymbol(suggestion.icon.pixels, SymbolSize)
        Column(Modifier.weight(1f)) {
            BasicText(suggestion.name, style = BodyStyle, maxLines = 1, overflow = TextOverflow.Ellipsis)
            BasicText(
                pluralStringResource(R.plurals.groups_suggestion_apps, count, count, apps.joinToString(", ")),
                style = MutedStyle,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        // TalkBack says "Add as a group" for the tap instead of reading "plus".
        BasicText(
            "+",
            style = BodyStyle.copy(color = PixelBuddyTheme.style.accent),
            modifier = Modifier.clearAndSetSemantics {},
        )
    }
}

/**
 * One group's editor (#91): its name, its symbol, whether it is a [favorite] on home and its apps among [apps], sorted
 * as it chooses for itself or as all [groups] are, each with ✕ to take it out and, in the user's own order, ▲ and ▼ to
 * move it, the page to add or remove more, and deleting it, which asks first. The name goes to the settings as it is typed
 * ([SettingsAction.GroupName]), which store it once typing pauses; a blank one keeps the name it has. A new group's
 * name ([focusName]) takes the keyboard at once, selected, so typing replaces it.
 */
@Composable
internal fun GroupEditorPage(
    group: AppGroup,
    groups: GroupSettings,
    focusName: Boolean,
    apps: List<LauncherApp>,
    update: GroupsUpdate,
    onAction: (SettingsAction) -> Unit,
    favorite: Boolean = false,
    onFavorite: (Boolean) -> Unit = {},
) {
    Column {
        SectionHeader(stringResource(R.string.group_name))
        // A new state per group, so the field starts with its name.
        key(group.id) { GroupNameField(group, focusName, onAction) }
        SectionHeader(stringResource(R.string.group_icon))
        val accent = PixelBuddyTheme.style.accent
        SwatchRow(
            options = GroupIcon.entries,
            selected = group.icon,
            color = { accent },
            label = { stringResource(it.label) },
            onSelect = { icon -> update { it.withIcon(group.id, icon) } },
            swatch = { PixelSymbol(it.pixels, SymbolSize) },
        )
        ToggleRow(
            title = stringResource(R.string.group_favorite),
            checked = favorite,
            onChange = onFavorite,
            subtitle = stringResource(R.string.group_favorite_summary),
        )
        SectionHeader(stringResource(R.string.group_apps))
        val locale = LocalConfiguration.current.locales[0]
        val members =
            remember(group, groups.appOrder, apps, locale) {
                val inGroup = group.apps.toSet()
                groups.sortedApps(group, AppSorter(locale).sort(apps.filter { it.key in inGroup }).map { it.app })
            }
        BasicText(stringResource(R.string.group_app_order), style = BodyStyle)
        Column(Modifier.selectableGroup()) {
            (listOf(null) + GroupOrder.entries).forEach { order ->
                OptionRow(
                    title =
                        if (order == null) {
                            stringResource(R.string.group_app_order_default, stringResource(groups.appOrder.label))
                        } else {
                            stringResource(order.label)
                        },
                    selected = group.appOrder == order,
                    onClick = { update { it.withAppOrder(group.id, order) } },
                )
            }
        }
        if (members.isEmpty()) BasicText(stringResource(R.string.group_apps_empty), style = BodyStyle)
        members.forEachIndexed { index, app ->
            val label = app.displayLabel()
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = 56.dp)) {
                BasicText(label, style = BodyStyle, maxLines = 1, modifier = Modifier.weight(1f))
                if (groups.appOrderOf(group) == GroupOrder.Custom) {
                    MoveButtons(label, index, members.size) { offset ->
                        update { it.withAppMoved(group.id, app.key, offset, members.map { shown -> shown.key }) }
                    }
                }
                IconButton("✕", stringResource(R.string.group_app_remove, label)) {
                    update { it.withApp(app.key, null) }
                }
            }
        }
        TextButton(
            stringResource(R.string.group_apps_choose),
            { onAction(SettingsAction.Navigate(SettingsPage.GroupApps)) },
        )
        Spacer(Modifier.height(16.dp))
        TextButton(stringResource(R.string.group_delete), { onAction(SettingsAction.DeleteGroup(group.id)) })
    }
}

/** The group's name as a field; each change goes to [onAction], the first text is the name it has. */
@Composable
private fun GroupNameField(
    group: AppGroup,
    focus: Boolean,
    onAction: (SettingsAction) -> Unit,
) {
    val name = AppGroup.clean(group.name).orEmpty()
    val state = rememberTextFieldState(name, if (focus) TextRange(0, name.length) else TextRange(name.length))
    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }.drop(1).collect { onAction(SettingsAction.GroupName(group.id, it)) }
    }
    val focusRequester = remember { FocusRequester() }
    if (focus) LaunchedEffect(focusRequester) { focusRequester.requestFocus() }
    val hint = stringResource(R.string.group_name_hint)
    BasicTextField(
        state = state,
        inputTransformation = InputTransformation.maxLengthTrim(AppGroup.MAX_NAME),
        textStyle = BodyStyle,
        cursorBrush = SolidColor(PixelBuddyTheme.style.accent),
        lineLimits = TextFieldLineLimits.SingleLine,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
        modifier =
            Modifier
                .fillMaxWidth()
                .focusRequester(focusRequester)
                .semantics { contentDescription = hint },
        decorator = { field ->
            PixelFieldFrame(field) { if (state.text.isEmpty()) BasicText(hint, style = MutedStyle) }
        },
    )
}

/**
 * Every one of [apps] as a switch: on while it is in [group] (#91). Those in it when the page opens come first, then
 * the others A–Z; a switch doesn't move its row, so the next tap lands where the finger is. An app in another of
 * [groups] says which: switched on, it moves here, as an app is in one group at most.
 */
@Composable
internal fun GroupAppsPage(
    group: AppGroup,
    groups: GroupSettings,
    apps: List<LauncherApp>,
    update: GroupsUpdate,
) {
    Column {
        Spacer(Modifier.height(16.dp))
        BasicText(group.shownName, style = BodyStyle)
        BasicText(stringResource(R.string.group_apps_text), style = MutedStyle)
        Spacer(Modifier.height(8.dp))
        // Fixed once per visit, also across a rotation: chosen apps only move up the next time.
        val chosenFirst = rememberSaveable { ArrayList(group.apps.map { it.id }) }
        val locale = LocalConfiguration.current.locales[0]
        val sorted =
            remember(apps, locale, chosenFirst) {
                val first = chosenFirst.toSet()
                AppSorter(locale).sort(apps).map { it.app }.sortedBy { it.key.id !in first }
            }
        val groupOf = remember(groups) { groups.groupOf }
        sorted.forEach { app ->
            key(app.key) {
                val other = groupOf[app.key]?.takeIf { it.id != group.id }
                ToggleRow(
                    title = app.displayLabel(),
                    checked = groupOf[app.key]?.id == group.id,
                    onChange = { on -> update { it.withApp(app.key, if (on) group.id else null) } },
                    subtitle = other?.let { stringResource(R.string.group_app_in_other, it.shownName) }.orEmpty(),
                )
            }
        }
    }
}

/** The symbols as large as the swatches of the colours, in the list of groups too. */
private val SymbolSize = 32.dp

private val GroupPlacement.label: Int
    get() =
        when (this) {
            GroupPlacement.Top -> R.string.groups_placement_top
            GroupPlacement.Bottom -> R.string.groups_placement_bottom
            GroupPlacement.Sorted -> R.string.groups_placement_sorted
        }

private val GroupOrder.label: Int
    get() =
        when (this) {
            GroupOrder.Name -> R.string.groups_order_name
            GroupOrder.Custom -> R.string.groups_order_custom
        }

private val GroupOpening.label: Int
    get() =
        when (this) {
            GroupOpening.InList -> R.string.groups_opening_in_list
            GroupOpening.PopUp -> R.string.groups_opening_pop_up
        }

/** The name TalkBack reads for a group's symbol (#91). */
internal val GroupIcon.label: Int
    get() =
        when (this) {
            GroupIcon.Folder -> R.string.group_icon_folder
            GroupIcon.Games -> R.string.group_icon_games
            GroupIcon.Chat -> R.string.group_icon_chat
            GroupIcon.Work -> R.string.group_icon_work
            GroupIcon.Media -> R.string.group_icon_media
            GroupIcon.Music -> R.string.group_icon_music
            GroupIcon.Photos -> R.string.group_icon_photos
            GroupIcon.Tools -> R.string.group_icon_tools
            GroupIcon.Social -> R.string.group_icon_social
            GroupIcon.Shopping -> R.string.group_icon_shopping
            GroupIcon.Finance -> R.string.group_icon_finance
            GroupIcon.Travel -> R.string.group_icon_travel
            GroupIcon.News -> R.string.group_icon_news
            GroupIcon.Health -> R.string.group_icon_health
            GroupIcon.Books -> R.string.group_icon_books
            GroupIcon.Learning -> R.string.group_icon_learning
            GroupIcon.Food -> R.string.group_icon_food
            GroupIcon.Sport -> R.string.group_icon_sport
            GroupIcon.Home -> R.string.group_icon_home
            GroupIcon.System -> R.string.group_icon_system
            GroupIcon.Star -> R.string.group_icon_star
        }

/** The name of the group a category suggests (#91). Null for none: it suggests nothing. */
internal val AppCategory.label: Int?
    get() =
        when (this) {
            AppCategory.None -> null
            AppCategory.Games -> R.string.group_category_games
            AppCategory.Audio -> R.string.group_category_audio
            AppCategory.Video -> R.string.group_category_video
            AppCategory.Images -> R.string.group_category_images
            AppCategory.Social -> R.string.group_category_social
            AppCategory.News -> R.string.group_category_news
            AppCategory.Maps -> R.string.group_category_maps
            AppCategory.Productivity -> R.string.group_category_productivity
        }

/** The names of the groups the categories suggest (#91), in the language shown. */
@Composable
internal fun categoryNames(): Map<AppCategory, String> =
    AppCategory.entries.mapNotNull { category -> category.label?.let { category to stringResource(it) } }.toMap()
