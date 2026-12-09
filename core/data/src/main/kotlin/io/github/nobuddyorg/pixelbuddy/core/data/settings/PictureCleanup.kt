package io.github.nobuddyorg.pixelbuddy.core.data.settings

import io.github.nobuddyorg.pixelbuddy.core.data.background.BackgroundStore
import io.github.nobuddyorg.pixelbuddy.core.data.icons.CustomIconStore
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * Deletes the pictures no setting names any more: the apps' own icons (#14) and the background pictures (#102). Not in
 * a process whose settings file was unreadable and replaced with defaults ([SettingsRepository.replacedUnreadable],
 * #228): defaults name no pictures, and the `.corrupt` copy would name files that are gone. The next start cleans up.
 */
class PictureCleanup(
    private val settings: SettingsRepository,
    private val icons: CustomIconStore,
    private val backgrounds: BackgroundStore,
) {
    /** Keeps only the icon pictures the settings name now: overrides that are gone (reset, uninstalled, an import). */
    suspend fun icons() {
        val names = settings.settings.first().iconImages
        if (!settings.replacedUnreadable) icons.retain(names)
    }

    /**
     * Keeps only the background pictures in use, home's and the cartridges': another one chosen, or the sky again,
     * deletes the one before. Runs as long as the settings do.
     */
    suspend fun backgroundsWhileRunning() {
        settings.settings
            .map { it.appearance.background.image to it.cartridges.backgroundImages }
            .distinctUntilChanged()
            .collect { (image, kept) -> if (!settings.replacedUnreadable) backgrounds.retain(image, kept) }
    }
}
