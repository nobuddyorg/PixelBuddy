package io.github.nobuddyorg.pixelbuddy

import android.app.backup.BackupAgent
import android.app.backup.BackupDataInput
import android.app.backup.BackupDataOutput
import android.os.ParcelFileDescriptor
import io.github.nobuddyorg.pixelbuddy.core.data.settings.RestoredBackup
import java.io.File

/**
 * Android's backup and phone transfer (#8), only to learn that a restore finished (#224). Full backup only
 * (`android:fullBackupOnly`): what is backed up is still what res/xml/backup_rules.xml and data_extraction_rules.xml
 * say, and Android writes and restores the files itself.
 *
 * Android may run it in a restricted mode, with the base Application instead of PixelBuddyApp: nothing here may touch
 * the app container or the settings store. It only leaves a marker for the next start ([RestoredBackup]).
 */
class SettingsBackupAgent : BackupAgent() {
    // Key-value backup isn't used: full backup only.
    override fun onBackup(
        oldState: ParcelFileDescriptor?,
        data: BackupDataOutput?,
        newState: ParcelFileDescriptor?,
    ) = Unit

    override fun onRestore(
        data: BackupDataInput?,
        appVersionCode: Int,
        newState: ParcelFileDescriptor?,
    ) = Unit

    override fun onRestoreFinished() {
        super.onRestoreFinished()
        RestoredBackup(File(noBackupFilesDir, RestoredBackup.FILE_NAME)).mark()
    }
}
