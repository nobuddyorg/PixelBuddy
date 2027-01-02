package io.github.nobuddyorg.pixelbuddy.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppShortcut
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppShortcuts
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppState
import io.github.nobuddyorg.pixelbuddy.core.data.apps.HomeGroup
import io.github.nobuddyorg.pixelbuddy.core.data.apps.LauncherApp
import io.github.nobuddyorg.pixelbuddy.core.data.apps.Profile
import io.github.nobuddyorg.pixelbuddy.core.data.notifications.AppNotification
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyColors
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyTheme
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelShapes
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelText
import io.github.nobuddyorg.pixelbuddy.core.designsystem.hardShadow
import io.github.nobuddyorg.pixelbuddy.core.designsystem.pixelPanel

/** Something the user picked in an app's long-press menu. */
sealed interface AppAction {
    val app: LauncherApp

    data class AddFavorite(
        override val app: LauncherApp,
    ) : AppAction

    data class RemoveFavorite(
        override val app: LauncherApp,
    ) : AppAction

    /** Moves a favorite by [offset] places; negative is up. */
    data class MoveFavorite(
        override val app: LauncherApp,
        val offset: Int,
    ) : AppAction

    data class Hide(
        override val app: LauncherApp,
    ) : AppAction

    /** Switches home to reordering the favorites by dragging (#69). */
    data class ReorderFavorites(
        override val app: LauncherApp,
    ) : AppAction

    /** Shows a hidden app (found by the search) on home again. */
    data class Unhide(
        override val app: LauncherApp,
    ) : AppAction

    /** Opens the editor for this app's own icon (#14). */
    data class EditIcon(
        override val app: LauncherApp,
    ) : AppAction

    /** Asks for a name of the app's own (#99); home shows the [RenameDialog], which sends [SetLabel]. */
    data class Rename(
        override val app: LauncherApp,
    ) : AppAction

    /** Gives the app the name [label] (#99); null goes back to its own. */
    data class SetLabel(
        override val app: LauncherApp,
        val label: String?,
    ) : AppAction

    /** Puts the app into the group [groupId] (#91), out of any other; null takes it out of its group. */
    data class SetGroup(
        override val app: LauncherApp,
        val groupId: String?,
    ) : AppAction

    /** Starts a new group holding the app, in the settings, where it gets its name (#91). */
    data class NewGroup(
        override val app: LauncherApp,
    ) : AppAction

    /** [app] opens from home only after a short pause from now on (#98), or again at once if not [on]. */
    data class SetLaunchPause(
        override val app: LauncherApp,
        val on: Boolean,
    ) : AppAction

    data class AppInfo(
        override val app: LauncherApp,
    ) : AppAction

    data class Uninstall(
        override val app: LauncherApp,
    ) : AppAction

    /** Starts one of the app's shortcuts (#17). */
    data class OpenShortcut(
        val shortcut: AppShortcut,
    ) : AppAction {
        override val app: LauncherApp get() = shortcut.app
    }

    /**
     * Removes a shortcut the app pinned to home (#265), also from the favorites if it is one; the app's other pins
     * stay.
     */
    data class RemoveShortcut(
        val shortcut: AppShortcut,
    ) : AppAction {
        override val app: LauncherApp get() = shortcut.app
    }

    /** Puts a shortcut pinned to home among the favorites, at their end (#265). */
    data class AddFavoriteShortcut(
        val shortcut: AppShortcut,
    ) : AppAction {
        override val app: LauncherApp get() = shortcut.app
    }

    /** Takes a shortcut off the favorites (#265); it stays pinned, in its app's menu and in the search. */
    data class RemoveFavoriteShortcut(
        val shortcut: AppShortcut,
    ) : AppAction {
        override val app: LauncherApp get() = shortcut.app
    }

    /** Moves a favorite shortcut by [offset] places among the favorites (#265); negative is up. */
    data class MoveFavoriteShortcut(
        val shortcut: AppShortcut,
        val offset: Int,
    ) : AppAction {
        override val app: LauncherApp get() = shortcut.app
    }

    /** Turns the apps of [app]'s work profile off ([paused]) or on again (#268). */
    data class SetWorkAppsPaused(
        override val app: LauncherApp,
        val paused: Boolean,
    ) : AppAction
}

/** Where [app] stands in the favorites, for the menu entries. */
internal data class FavoritePosition(
    val index: Int,
    val count: Int,
) {
    val isFirst: Boolean get() = index == 0
    val isLast: Boolean get() = index == count - 1
}

/**
 * The long-press menu of [app], shown below its row (or above, near the bottom of the screen). [favorite] is its
 * place among the favorites, or null if it is none. The app's newest notification comes first (#92), then its
 * [shortcuts] (null while loading), each with its [shortcutIcon]. Back or a tap outside closes it; so does opening
 * the notification, while dismissing it keeps the menu open for the next one. Where it is taller than the screen,
 * e.g. with four shortcuts and the largest font, it scrolls. "Add to group" (#91), or "Change group" with the app's
 * [group] under it, turns the same menu into a choice of the other [groups], taking it out of its own and a new one.
 */
@Composable
internal fun AppMenu(
    app: LauncherApp,
    favorite: FavoritePosition?,
    onAction: (AppAction) -> Unit,
    onDismiss: () -> Unit,
    shortcuts: AppShortcuts? = AppShortcuts.None,
    shortcutIcon: @Composable (AppShortcut) -> Unit = {},
    /** A hidden app, found by the search: it can be shown again, but is no favorite until then. */
    hidden: Boolean = false,
    /** The app opens only after a short pause (#98): the entry takes it away again. */
    pause: Boolean = false,
    /** The app's notifications, newest first, for the dot on its icon (#92); the newest shows here. */
    notifications: List<AppNotification> = emptyList(),
    /** Opening one carries [app]: it opens like the app's shortcuts, after the app's pause if it has one (#98). */
    onNotification: (NotificationAction) -> Unit = {},
    /** Every group (#91), by name, also empty ones, and the one the app is in, if any. */
    groups: List<HomeGroup> = emptyList(),
    group: HomeGroup? = null,
    /** Whether a shortcut pinned to home is among the favorites (#265); one that isn't can be added. */
    isFavorite: (AppShortcut) -> Boolean = { false },
) {
    // Choosing the app's group (#91), in place of the menu's entries.
    var choosingGroup by remember { mutableStateOf(false) }
    MenuPopup(onDismiss) {
        val pick: (AppAction) -> Unit = { action ->
            onDismiss()
            onAction(action)
        }
        Column(
            modifier =
                Modifier
                    .pixelPanel(PixelShapes.large)
                    .semantics { paneTitle = app.label }
                    .widthIn(min = 220.dp)
                    .width(IntrinsicSize.Max)
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 8.dp),
        ) {
            BasicText(
                text = app.label,
                style = PixelText.small,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
            if (choosingGroup) {
                GroupChoice(app, groups, group, pick)
                return@Column
            }
            if (notifications.isNotEmpty()) {
                NotificationPreview(
                    app,
                    notifications,
                    onAction = { action ->
                        if (action is NotificationAction.Open) onDismiss()
                        onNotification(action)
                    },
                    // Wraps within the menu instead of widening it.
                    modifier = Modifier.widthIn(max = 280.dp),
                )
                MenuDivider()
            }
            when (shortcuts) {
                is AppShortcuts.Available -> {
                    if (shortcuts.shortcuts.isNotEmpty()) {
                        shortcuts.shortcuts.forEach { shortcut ->
                            ShortcutItem(
                                shortcut,
                                shortcutIcon,
                                onRemove = { pick(AppAction.RemoveShortcut(shortcut)) },
                                onAddFavorite =
                                    if (shortcut.pinned && !isFavorite(shortcut)) {
                                        { pick(AppAction.AddFavoriteShortcut(shortcut)) }
                                    } else {
                                        null
                                    },
                            ) { pick(AppAction.OpenShortcut(shortcut)) }
                        }
                        MenuDivider()
                    }
                }

                AppShortcuts.NeedsHomeApp -> {
                    BasicText(
                        text = stringResource(R.string.home_menu_shortcuts_need_home),
                        style = PixelText.small.copy(color = PixelBuddyTheme.style.textMuted),
                        // Wraps within the menu instead of widening it.
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp).widthIn(max = 220.dp),
                    )
                    MenuDivider()
                }

                // Still loading: the rest of the menu is there already.
                null -> {}
            }
            if (hidden) {
                MenuItem(stringResource(R.string.home_menu_unhide)) { pick(AppAction.Unhide(app)) }
            } else if (favorite == null) {
                MenuItem(stringResource(R.string.home_menu_add_favorite)) { pick(AppAction.AddFavorite(app)) }
            } else {
                if (!favorite.isFirst) {
                    MenuItem(stringResource(R.string.home_menu_move_up)) { pick(AppAction.MoveFavorite(app, -1)) }
                }
                if (!favorite.isLast) {
                    MenuItem(stringResource(R.string.home_menu_move_down)) { pick(AppAction.MoveFavorite(app, 1)) }
                }
                if (!(favorite.isFirst && favorite.isLast)) {
                    MenuItem(stringResource(R.string.home_menu_reorder)) { pick(AppAction.ReorderFavorites(app)) }
                }
                MenuItem(stringResource(R.string.home_menu_remove_favorite)) { pick(AppAction.RemoveFavorite(app)) }
            }
            // A hidden app keeps its group but shows in none, so its group is chosen once it shows again.
            if (!hidden) {
                val choose = if (group == null) R.string.home_menu_add_to_group else R.string.home_menu_change_group
                MenuItem(stringResource(choose), detail = group?.name) { choosingGroup = true }
            }
            MenuItem(stringResource(R.string.home_menu_edit_icon)) { pick(AppAction.EditIcon(app)) }
            MenuItem(stringResource(R.string.home_menu_rename)) { pick(AppAction.Rename(app)) }
            MenuItem(stringResource(if (pause) R.string.home_menu_no_pause else R.string.home_menu_pause)) {
                pick(AppAction.SetLaunchPause(app, on = !pause))
            }
            if (!hidden) MenuItem(stringResource(R.string.home_menu_hide)) { pick(AppAction.Hide(app)) }
            // Android's own switch for all work apps at once (#268); paused, they show greyed until it is on again.
            if (app.profile == Profile.Work) {
                val paused = app.state == AppState.ProfilePaused
                MenuItem(stringResource(if (paused) R.string.home_menu_work_on else R.string.home_menu_work_off)) {
                    pick(AppAction.SetWorkAppsPaused(app, paused = !paused))
                }
            }
            MenuItem(stringResource(R.string.home_menu_app_info)) { pick(AppAction.AppInfo(app)) }
            if (app.canUninstall) {
                MenuItem(stringResource(R.string.home_menu_uninstall)) { pick(AppAction.Uninstall(app)) }
            }
        }
    }
}

/**
 * The groups [app] can go into (#91), every one but its own [group], by name; then taking it out of its own, and a new
 * group, which opens in the settings for its name.
 */
@Composable
private fun GroupChoice(
    app: LauncherApp,
    groups: List<HomeGroup>,
    group: HomeGroup?,
    pick: (AppAction) -> Unit,
) {
    groups.filter { it.id != group?.id }.forEach { other ->
        MenuItem(other.name) { pick(AppAction.SetGroup(app, other.id)) }
    }
    if (group != null) {
        MenuItem(stringResource(R.string.home_menu_remove_from_group, group.name)) {
            pick(AppAction.SetGroup(app, null))
        }
    }
    MenuItem(stringResource(R.string.home_menu_new_group)) { pick(AppAction.NewGroup(app)) }
}

/**
 * "► [text]" in [color], the accent by default, with a small [detail] under it; also the buttons of the
 * [RenameDialog] and of the question at an app's limit ([LimitDialog]), whose answers may take [maxLines] with the
 * largest font (#97).
 */
@Composable
internal fun MenuItem(
    text: String,
    color: Color = PixelBuddyTheme.style.accent,
    detail: String? = null,
    maxLines: Int = 1,
    onClick: () -> Unit,
) {
    Column(
        verticalArrangement = Arrangement.Center,
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable(role = Role.Button, onClick = onClick)
                // Without the cursor, which TalkBack might read as "black right-pointing pointer" (#157).
                .semantics { contentDescription = listOfNotNull(text, detail).joinToString(", ") }
                .padding(horizontal = 16.dp),
    ) {
        BasicText(
            "► $text",
            style = PixelText.body.copy(color = color),
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
        )
        if (detail != null) {
            // Under the text, past the cursor.
            BasicText(
                detail,
                style = PixelText.small,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 24.dp, bottom = 4.dp),
            )
        }
    }
}

/**
 * A shortcut; one pinned to home (#265) has a "✕" at its end that removes it, and a "+" before it that puts it among
 * the favorites while it isn't ([onAddFavorite]).
 */
@Composable
private fun ShortcutItem(
    shortcut: AppShortcut,
    icon: @Composable (AppShortcut) -> Unit,
    onRemove: () -> Unit,
    onAddFavorite: (() -> Unit)?,
    onClick: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier =
                Modifier
                    .weight(1f, fill = false)
                    .heightIn(min = 48.dp)
                    .clickable(role = Role.Button, onClick = onClick)
                    .semantics(mergeDescendants = true) {}
                    .padding(horizontal = 16.dp),
        ) {
            icon(shortcut)
            BasicText(shortcut.label, style = PixelText.body.copy(color = PixelBuddyTheme.style.text), maxLines = 1)
        }
        if (onAddFavorite != null) {
            ShortcutButton("+", stringResource(R.string.home_menu_shortcut_favorite, shortcut.label), onAddFavorite)
        }
        if (shortcut.pinned) {
            ShortcutButton("✕", stringResource(R.string.home_menu_remove_shortcut, shortcut.label), onRemove)
        }
    }
}

/** A [glyph] in a 48 dp touch target at a shortcut's end, read as [label]. */
@Composable
private fun ShortcutButton(
    glyph: String,
    label: String,
    onClick: () -> Unit,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            Modifier
                .size(48.dp)
                .clickable(role = Role.Button, onClick = onClick)
                .semantics { contentDescription = label },
    ) {
        BasicText(glyph, style = PixelText.body.copy(color = PixelBuddyTheme.style.text))
    }
}

/**
 * The long-press menu of a [shortcut] among the favorites (#265), like an app's: it moves among them ([favorite] is its
 * place), leaves them but stays pinned (in its app's menu and in the search, where "+" brings it back), or leaves home
 * altogether.
 */
@Composable
internal fun FavoriteShortcutMenu(
    shortcut: AppShortcut,
    favorite: FavoritePosition,
    onAction: (AppAction) -> Unit,
    onDismiss: () -> Unit,
) {
    FavoriteMenu(
        title = shortcut.label,
        favorite = favorite,
        onMove = { offset -> onAction(AppAction.MoveFavoriteShortcut(shortcut, offset)) },
        onReorder = { onAction(AppAction.ReorderFavorites(shortcut.app)) },
        onDismiss = onDismiss,
    ) { pick ->
        MenuItem(stringResource(R.string.home_menu_remove_favorite)) {
            pick { onAction(AppAction.RemoveFavoriteShortcut(shortcut)) }
        }
        MenuItem(stringResource(R.string.home_menu_remove_from_home)) {
            pick { onAction(AppAction.RemoveShortcut(shortcut)) }
        }
    }
}

/**
 * The long-press menu of a favorite that is no app, called [title]: moving it among the favorites ([favorite] is its
 * place), then its own entries, [more], each of which closes the menu and acts through the function it is given.
 */
@Composable
internal fun FavoriteMenu(
    title: String,
    favorite: FavoritePosition,
    onMove: (Int) -> Unit,
    onReorder: () -> Unit,
    onDismiss: () -> Unit,
    more: @Composable (pick: (() -> Unit) -> Unit) -> Unit,
) {
    MenuPopup(onDismiss) {
        val pick: (() -> Unit) -> Unit = { act ->
            onDismiss()
            act()
        }
        Column(
            modifier =
                Modifier
                    .pixelPanel(PixelShapes.large)
                    .semantics { paneTitle = title }
                    .widthIn(min = 220.dp)
                    .width(IntrinsicSize.Max)
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 8.dp),
        ) {
            BasicText(
                text = title,
                style = PixelText.small,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
            if (!favorite.isFirst) MenuItem(stringResource(R.string.home_menu_move_up)) { pick { onMove(-1) } }
            if (!favorite.isLast) MenuItem(stringResource(R.string.home_menu_move_down)) { pick { onMove(1) } }
            if (!(favorite.isFirst && favorite.isLast)) {
                MenuItem(stringResource(R.string.home_menu_reorder)) { pick(onReorder) }
            }
            more(pick)
        }
    }
}

/** A dotted pixel line between the notification, the shortcuts and the menu's own entries. */
@Composable
internal fun MenuDivider() {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .height(3.dp)
            .drawBehind {
                val dot = 3.dp.toPx()
                var x = 0f
                while (x < size.width) {
                    drawRect(PixelBuddyColors.TextMuted, topLeft = Offset(x, 0f), size = Size(dot, dot))
                    x += dot * 2
                }
            },
    )
}

/**
 * A menu at its anchor, with all the height there is: Compose measures a popup once, against what the keyboard leaves
 * free. As a menu over the search takes the focus, the keyboard goes, so the menu is measured again then; otherwise it
 * would stay as low and scroll with half the screen empty below it.
 */
@Composable
private fun MenuPopup(
    onDismiss: () -> Unit,
    content: @Composable () -> Unit,
) {
    val keyboard = WindowInsets.ime.getBottom(LocalDensity.current)
    Popup(
        popupPositionProvider = BelowOrAboveAnchor,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true),
    ) {
        val popup = LocalView.current
        LaunchedEffect(popup, keyboard) { popup.requestLayout() }
        content()
    }
}

/** Below the anchor if it fits, otherwise above it; always inside the window. */
internal object BelowOrAboveAnchor : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val maxX = maxOf(0, windowSize.width - popupContentSize.width)
        val x =
            if (layoutDirection == LayoutDirection.Ltr) {
                anchorBounds.left
            } else {
                anchorBounds.right - popupContentSize.width
            }
        val fitsBelow = anchorBounds.bottom + popupContentSize.height <= windowSize.height
        val y = if (fitsBelow) anchorBounds.bottom else maxOf(0, anchorBounds.top - popupContentSize.height)
        return IntOffset(x.coerceIn(0, maxX), y)
    }
}
