package io.github.nobuddyorg.pixelbuddy.core.data.settings

import io.github.nobuddyorg.pixelbuddy.core.data.focus.FocusMode

/**
 * These settings with what a hand-edited or damaged file could break made whole (#226): each favorite once, one own
 * icon, name and time limit per app (the first one, as [Settings.iconOverrideFor] and [Settings.timeLimitFor] read
 * them), each shortcut (#265) and group among the favorites once, and a focus started by hand no longer than
 * [FocusMode.MAX_MINUTES]. While home shows the phone's wallpaper, the sky is never synced onto the home screen
 * ([Appearance.allowedWallpaperSync], #266). The cartridges' contents get the same.
 *
 * [SettingsSerializer.readFrom] runs it, so the stored file, an import and every cartridge pass through it. PixelBuddy
 * itself never writes such a file: a file it wrote comes out unchanged, and the written format stays as it is.
 */
fun Settings.normalized(): Settings =
    copy(
        favorites = favorites.distinct(),
        favoriteShortcuts = favoriteShortcuts.distinctBy { it.ref },
        favoriteGroups = favoriteGroups.distinctBy { it.ref },
        iconOverrides = iconOverrides.distinctBy { it.app },
        labels = labels.distinctBy { it.app },
        timeLimits = timeLimits.normalized(),
        focus = focus.normalized(),
        appearance = appearance.withAllowedSync(),
        cartridges =
            cartridges.copy(
                list = cartridges.list.map { it.copy(content = it.content.normalized()) },
                usual = cartridges.usual.normalized(),
            ),
    )

private fun TimeLimitSettings.normalized(): TimeLimitSettings = copy(limits = limits.distinctBy { it.app })

/** A focus started by hand that ends more than [FocusMode.MAX_MINUTES] after it started ends then. */
private fun FocusSettings.normalized(): FocusSettings {
    val session = session ?: return this
    val latest = session.startedAt + FocusMode.MAX_MINUTES * MINUTE_MILLIS
    return if (session.endsAt <= latest) this else copy(session = session.copy(endsAt = latest))
}

private fun CartridgeContent.normalized(): CartridgeContent =
    copy(
        apps =
            apps?.let { apps ->
                apps.copy(
                    favorites = apps.favorites.distinct(),
                    shortcuts = apps.shortcuts.distinctBy { it.ref },
                    groups = apps.groups.distinctBy { it.ref },
                )
            },
        focus = focus?.normalized(),
        limits = limits?.let { it.copy(timeLimits = it.timeLimits.normalized()) },
        rest =
            rest?.let { rest ->
                rest.copy(
                    iconOverrides = rest.iconOverrides.distinctBy { it.app },
                    labels = rest.labels.distinctBy { it.app },
                    wallpaperSync = rest.wallpaperSync.allowedWith(rest.background),
                )
            },
    )

private const val MINUTE_MILLIS = 60_000L
