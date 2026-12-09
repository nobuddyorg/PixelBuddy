package io.github.nobuddyorg.pixelbuddy.core.data.settings

import java.io.File
import java.io.IOException

/**
 * Settings Android put back from a backup or a phone transfer (#224), before PixelBuddy's first start on the new phone,
 * as the old phone wrote them. They are adopted like an import ([SettingsArchive.fromAnotherPhone]) before the first
 * app list load, which would otherwise forget every app that isn't installed yet, or whose profile doesn't exist here.
 *
 * Android's backup agent runs in a restricted mode, without PixelBuddy's application or its settings store, so it only
 * leaves [marker] ([mark]); the next normal start adopts the settings and removes it ([adopt]). An install that was
 * only updated has no marker: its setup, widget and running focus stay as they are.
 */
class RestoredBackup(
    private val marker: File,
) {
    /** Whether settings were restored and not adopted yet. */
    val isMarked: Boolean get() = marker.isFile

    /** Notes a finished restore. Plain file calls only: called from the backup agent. */
    fun mark() {
        try {
            marker.parentFile?.mkdirs()
            marker.createNewFile()
        } catch (_: IOException) {
            // Nothing to adopt then: the apps that aren't installed yet are forgotten, as before #224.
        }
    }

    /**
     * Adopts restored settings in one update, if [mark] was called, and removes the marker once they are stored. True
     * if there was something to adopt.
     */
    suspend fun adopt(settings: SettingsRepository): Boolean {
        if (!isMarked) return false
        settings.update(SettingsArchive::fromAnotherPhone)
        if (!settings.writeFailed.value) marker.delete()
        return true
    }

    companion object {
        /** File name inside the no-backup files directory: a marker that came along would adopt again. */
        const val FILE_NAME: String = "restored-from-backup"
    }
}
