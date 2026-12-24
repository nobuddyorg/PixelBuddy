package io.github.nobuddyorg.pixelbuddy.feature.settings

import android.app.Activity
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Intent
import android.content.pm.ProviderInfo
import android.database.Cursor
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.core.content.IntentCompat
import androidx.core.graphics.createBitmap
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppGroup
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import io.github.nobuddyorg.pixelbuddy.core.data.apps.GroupIcon
import io.github.nobuddyorg.pixelbuddy.core.data.crash.CrashReportStore
import io.github.nobuddyorg.pixelbuddy.core.data.icons.CustomIconStore
import io.github.nobuddyorg.pixelbuddy.core.data.icons.IconLayer
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Accent
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Appearance
import io.github.nobuddyorg.pixelbuddy.core.data.settings.FocusBehavior
import io.github.nobuddyorg.pixelbuddy.core.data.settings.FocusSession
import io.github.nobuddyorg.pixelbuddy.core.data.settings.FocusSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.IconChoice
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.SettingsArchive
import io.github.nobuddyorg.pixelbuddy.core.data.settings.SetupStep
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-420dpi")
class BackupTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val folder = TemporaryFolder()

    private val maps = AppKey("org.maps", "org.maps.Main", 0)
    private val bahn = AppKey("org.bahn", "org.bahn.Main", 0)

    private val oldPhone =
        Settings(
            favorites = listOf(maps, bahn),
            hidden = setOf(AppKey("org.bloat", "org.bloat.Main", 0)),
            appearance = Appearance(accent = Accent.Cyan),
            setup = SetupStep.Done,
        ).withIconOverride(bahn, IconChoice(layer = IconLayer.Foreground))
            // A group (#91) comes along like the favorites.
            .withGroups { it.withGroup(AppGroup("travel", "Unterwegs", GroupIcon.Travel, listOf(bahn))) }

    /** The phone the settings route runs on; changing [phone] shows another one. */
    private var phone by mutableIntStateOf(0)
    private val phones = listOf(MutableStateFlow(oldPhone), MutableStateFlow(Settings(setup = SetupStep.Done)))
    private var iconChanges = 0

    /** Where the route reads and writes files; read as the phone is shown. */
    private var io: CoroutineDispatcher = Dispatchers.Unconfined

    private fun show(setContent: (@Composable () -> Unit) -> Unit = compose::setContent) {
        setContent { Route() }
        openBackup()
    }

    @Composable
    private fun Route() {
        key(phone) {
            val settings = phones[phone]
            SettingsRoute(
                store = remember { CrashReportStore(folder.newFolder()) },
                appVersion = "1.2.3",
                settings = settings,
                onUpdate = { change -> settings.value = change(settings.value) },
                customIcons = remember { CustomIconStore(folder.newFolder()) },
                onIconsChanged = { iconChanges++ },
                ioDispatcher = io,
            )
        }
    }

    private fun openBackup() {
        compose.onNodeWithText("Back up & move").performScrollTo().performClick()
    }

    /** Answers the document picker the last tap opened with [file]. */
    private fun answerPicker(file: File) = answerPicker(Uri.fromFile(file))

    private fun answerPicker(document: Uri) {
        val activity = shadowOf(compose.activity)
        val request = activity.nextStartedActivityForResult
        activity.receiveResult(request.intent, Activity.RESULT_OK, Intent().setData(document))
        compose.waitForIdle()
    }

    private fun export(): File {
        val file = File(folder.root, "pixelbuddy-settings.zip")
        compose.onNodeWithText("► Export settings").performClick()
        val request = shadowOf(compose.activity).nextStartedActivityForResult
        assertEquals(Intent.ACTION_CREATE_DOCUMENT, request.intent.action)
        shadowOf(
            compose.activity,
        ).receiveResult(request.intent, Activity.RESULT_OK, Intent().setData(Uri.fromFile(file)))
        compose.waitForIdle()
        return file
    }

    @Test
    fun `export on one phone and import on another restores the same home`() {
        show()
        val file = export()
        compose.onNodeWithText("Settings exported").assertIsDisplayed()
        assertTrue(file.length() > 0)

        phone = 1
        compose.waitForIdle()
        openBackup()
        compose.onNodeWithText("► Import settings").performClick()
        answerPicker(file)

        compose.onNodeWithText("Replace your settings?").assertIsDisplayed()
        compose
            .onNodeWithText(
                "favorites: 2 · groups: 1 · hidden: 1 · own icons: 1",
                substring = true,
            ).assertIsDisplayed()
        // Nothing changes before the answer.
        assertEquals(Settings(setup = SetupStep.Done), phones[1].value)
        compose.onNodeWithText("► Replace").performClick()

        compose.onNodeWithText("Settings imported").assertIsDisplayed()
        assertEquals(oldPhone.copy(waitingApps = oldPhone.appKeys), phones[1].value)
        assertEquals(1, iconChanges)
    }

    /** [oldPhone] with a picture of its own as the icon of [maps], exported. */
    private fun exportWithPicture(): File {
        val pictures = CustomIconStore(folder.newFolder())
        val png =
            ByteArrayOutputStream().also {
                createBitmap(80, 80).apply { eraseColor(Color.MAGENTA) }.compress(Bitmap.CompressFormat.PNG, 100, it)
            }
        val picture = (pictures.import(png.toByteArray().inputStream()) as CustomIconStore.ImportResult.Imported).name
        val file = File(folder.root, "with-pictures.zip")
        val withPicture = oldPhone.withIconOverride(maps, IconChoice(image = picture))
        file.outputStream().use { SettingsArchive.write(withPicture, pictures, it) }
        return file
    }

    @Test
    fun `an import with icon pictures that takes longer than a frame still replaces the settings (#223)`() {
        val file = exportWithPicture()
        val slowIo = StandardTestDispatcher()
        io = slowIo
        phone = 1
        show()

        compose.onNodeWithText("► Import settings").performClick()
        answerPicker(file)
        slowIo.scheduler.advanceUntilIdle()
        compose.waitForIdle()
        compose.onNodeWithText("► Replace").performClick()
        // The question is gone before the pictures are read.
        compose.waitForIdle()
        compose.onNodeWithText("Replace your settings?").assertDoesNotExist()
        slowIo.scheduler.advanceUntilIdle()
        compose.waitForIdle()

        compose.onNodeWithText("Settings imported").assertIsDisplayed()
        assertEquals(oldPhone.favorites, phones[1].value.favorites)
        assertTrue(phones[1].value.iconOverrideFor(maps)?.image != null)
        assertEquals(1, iconChanges)
    }

    @Test
    fun `an import goes on when the screen is gone before its pictures are stored`() {
        val file = exportWithPicture()
        val slowIo = StandardTestDispatcher()
        io = slowIo
        phone = 1
        show()
        compose.onNodeWithText("► Import settings").performClick()
        answerPicker(file)
        slowIo.scheduler.advanceUntilIdle()
        compose.onNodeWithText("► Replace").performClick()
        compose.waitForIdle()

        // Like a rotation or Back: what was shown, and its scope, are gone.
        phone = 0
        compose.waitForIdle()
        slowIo.scheduler.advanceUntilIdle()
        compose.waitForIdle()

        assertEquals(oldPhone.favorites, phones[1].value.favorites)
        assertTrue(phones[1].value.iconOverrideFor(maps)?.image != null)
        assertEquals(1, iconChanges)
    }

    @Test
    fun `an import brings the apps a focus pauses but keeps a focus that is on here (#95)`() {
        phones[0].value = oldPhone.copy(focus = FocusSettings(apps = setOf(maps), behavior = FocusBehavior.Ask))
        phones[1].value = Settings(setup = SetupStep.Done, focus = FocusSettings(session = FocusSession(1, 2)))
        show()
        val file = export()

        phone = 1
        compose.waitForIdle()
        openBackup()
        compose.onNodeWithText("► Import settings").performClick()
        answerPicker(file)
        compose.onNodeWithText("► Replace").performClick()

        compose.onNodeWithText("Settings imported").assertIsDisplayed()
        assertEquals(
            FocusSettings(apps = setOf(maps), behavior = FocusBehavior.Ask, session = FocusSession(1, 2)),
            phones[1].value.focus,
        )
    }

    @Test
    fun `cancelling an import keeps the settings`() {
        show()
        val file = export()
        phones[0].value = Settings(setup = SetupStep.Done)

        compose.onNodeWithText("► Import settings").performClick()
        answerPicker(file)
        compose.onNodeWithText("► Cancel").performClick()

        assertEquals(Settings(setup = SetupStep.Done), phones[0].value)
        compose.onNodeWithText("Replace your settings?").assertDoesNotExist()
    }

    @Test
    fun `Back closes the import question, the Backup page and the settings stay (#256)`() {
        show()
        val file = export()
        phones[0].value = Settings(setup = SetupStep.Done)

        compose.onNodeWithText("► Import settings").performClick()
        answerPicker(file)
        compose.onNodeWithText("Replace your settings?").assertIsDisplayed()
        Espresso.pressBack()

        compose.onNodeWithText("Replace your settings?").assertDoesNotExist()
        compose.onNodeWithText("► Import settings").assertIsDisplayed()
        assertEquals(Settings(setup = SetupStep.Done), phones[0].value)
    }

    @Test
    fun `a file that isn't PixelBuddy settings is explained`() {
        show()
        val notSettings = folder.newFile("holiday.zip").apply { writeText("just text") }

        compose.onNodeWithText("► Import settings").performClick()
        answerPicker(notSettings)

        compose.onNodeWithText("That isn't a PixelBuddy settings file.").assertIsDisplayed()
        assertEquals(oldPhone, phones[0].value)
    }

    @Test
    fun `an export answered after the activity was recreated still writes the settings (#234)`() {
        val restoration = StateRestorationTester(compose)
        show(restoration::setContent)
        compose.onNodeWithText("► Export settings").performClick()
        val request = shadowOf(compose.activity).nextStartedActivityForResult
        // The picker has made the file by the time its answer comes back.
        val file = folder.newFile("after-rotation.zip")

        compose.recreate(restoration, WaitingResult(request.requestCode, Intent().setData(Uri.fromFile(file))))

        compose.onNodeWithText("Settings exported").assertIsDisplayed()
        val written = runBlocking { SettingsArchive.read(file.inputStream()) }
        assertEquals(oldPhone.favorites, (written as SettingsArchive.ReadResult.Read).archive.settings.favorites)
    }

    @Test
    fun `what an import said is still there after the activity was recreated (#234)`() {
        val restoration = StateRestorationTester(compose)
        show(restoration::setContent)
        compose.onNodeWithText("► Import settings").performClick()
        answerPicker(folder.newFile("holiday.zip").apply { writeText("just text") })

        compose.recreate(restoration)

        compose.onNodeWithText("That isn't a PixelBuddy settings file.").assertIsDisplayed()
    }

    /** A documents provider in another app that passes back what a Parcel carries, not an IOException (#242). */
    class FailingProvider : ContentProvider() {
        override fun onCreate() = true

        override fun openFile(
            uri: Uri,
            mode: String,
        ): ParcelFileDescriptor = throw IllegalArgumentException("Unknown document $uri")

        override fun query(
            uri: Uri,
            projection: Array<out String>?,
            selection: String?,
            selectionArgs: Array<out String>?,
            sortOrder: String?,
        ): Cursor? = null

        override fun getType(uri: Uri): String? = null

        override fun insert(
            uri: Uri,
            values: ContentValues?,
        ): Uri? = null

        override fun delete(
            uri: Uri,
            selection: String?,
            selectionArgs: Array<out String>?,
        ) = 0

        override fun update(
            uri: Uri,
            values: ContentValues?,
            selection: String?,
            selectionArgs: Array<out String>?,
        ) = 0
    }

    @Test
    fun `a documents provider that fails oddly is a failed export and an unreadable import (#242)`() {
        Robolectric.setupContentProvider(FailingProvider::class.java, "org.example.failing")
        val document = Uri.parse("content://org.example.failing/document/1")
        show()

        compose.onNodeWithText("► Export settings").performClick()
        answerPicker(document)
        compose.onNodeWithText("Couldn't write the file").assertIsDisplayed()

        compose.onNodeWithText("► Import settings").performClick()
        answerPicker(document)
        compose.onNodeWithText("That isn't a PixelBuddy settings file.").assertIsDisplayed()
        assertEquals(oldPhone, phones[0].value)
    }

    // Google Drive (#80)

    /** Google Drive's documents provider without Google Drive: its documents are files in [folder]. */
    class FakeDrive : ContentProvider() {
        override fun onCreate() = true

        override fun openFile(
            uri: Uri,
            mode: String,
        ): ParcelFileDescriptor = ParcelFileDescriptor.open(file(uri), ParcelFileDescriptor.parseMode(mode))

        override fun getType(uri: Uri) = "application/zip"

        override fun query(
            uri: Uri,
            projection: Array<out String>?,
            selection: String?,
            selectionArgs: Array<out String>?,
            sortOrder: String?,
        ): Cursor? = null

        override fun insert(
            uri: Uri,
            values: ContentValues?,
        ): Uri? = null

        override fun delete(
            uri: Uri,
            selection: String?,
            selectionArgs: Array<out String>?,
        ) = 0

        override fun update(
            uri: Uri,
            values: ContentValues?,
            selection: String?,
            selectionArgs: Array<out String>?,
        ) = 0

        companion object {
            lateinit var folder: File

            fun file(uri: Uri) = File(folder, DocumentsContract.getDocumentId(uri).replace(Regex("[^A-Za-z0-9]"), "_"))
        }
    }

    /** Installs the fake Google Drive, as the Drive app would. */
    private fun installDrive() {
        FakeDrive.folder = folder.newFolder("drive")
        Robolectric.setupContentProvider(FakeDrive::class.java, GoogleDrive.AUTHORITY)
        shadowOf(compose.activity.packageManager).addOrUpdateProvider(
            ProviderInfo().apply {
                authority = GoogleDrive.AUTHORITY
                packageName = "com.google.android.apps.docs"
                name = FakeDrive::class.java.name
            },
        )
    }

    private val Intent.initialUri: Uri?
        get() = IntentCompat.getParcelableExtra(this, DocumentsContract.EXTRA_INITIAL_URI, Uri::class.java)

    private fun driveDocument(name: String): Uri =
        DocumentsContract.buildDocumentUri(GoogleDrive.AUTHORITY, "acc=1;doc=$name")

    @Test
    fun `without Google Drive there are no Drive buttons`() {
        show()

        compose.onNodeWithText("► Export to Google Drive").assertDoesNotExist()
        compose.onNodeWithText("► Import from Google Drive").assertDoesNotExist()
        compose
            .onNodeWithText(
                "Switching between the GitHub and the Google Play version",
                substring = true,
            ).assertExists()
    }

    @Test
    fun `export to Google Drive and import from there, with the picker opening where the file went`() {
        installDrive()
        show()
        compose.onNodeWithText("The first time, choose Google Drive", substring = true).assertExists()

        compose.onNodeWithText("► Export to Google Drive").performScrollTo().performClick()
        val save = shadowOf(compose.activity).nextStartedActivityForResult.intent
        assertEquals(Intent.ACTION_CREATE_DOCUMENT, save.action)
        assertEquals("application/zip", save.type)
        assertEquals("PixelBuddy-settings-${LocalDate.now()}.zip", save.getStringExtra(Intent.EXTRA_TITLE))
        // Android can't be told where "My Drive" is: the first time, the user picks Drive in the picker.
        assertNull(save.initialUri)
        val inDrive = driveDocument("settings")
        shadowOf(compose.activity).receiveResult(save, Activity.RESULT_OK, Intent().setData(inDrive))
        compose.waitForIdle()
        compose.onNodeWithText("Settings exported").assertIsDisplayed()
        assertTrue(FakeDrive.file(inDrive).length() > 0)

        compose.onNodeWithText("► Export to Google Drive").performScrollTo().performClick()
        val again = shadowOf(compose.activity).nextStartedActivityForResult.intent
        assertEquals(inDrive, again.initialUri)

        phone = 1
        compose.waitForIdle()
        openBackup()
        compose.onNodeWithText("► Import from Google Drive").performScrollTo().performClick()
        val open = shadowOf(compose.activity).nextStartedActivityForResult.intent
        assertEquals(Intent.ACTION_OPEN_DOCUMENT, open.action)
        assertEquals(inDrive, open.initialUri)
        shadowOf(compose.activity).receiveResult(open, Activity.RESULT_OK, Intent().setData(inDrive))
        compose.waitForIdle()

        compose.onNodeWithText("Replace your settings?").assertIsDisplayed()
        compose.onNodeWithText("► Replace").performClick()
        compose.onNodeWithText("Settings imported").assertIsDisplayed()
        assertEquals(oldPhone.copy(waitingApps = oldPhone.appKeys), phones[1].value)
    }

    @Test
    fun `a file saved elsewhere doesn't change where Google Drive opens`() {
        installDrive()
        show()
        export()

        compose.onNodeWithText("► Export to Google Drive").performScrollTo().performClick()

        val save = shadowOf(compose.activity).nextStartedActivityForResult.intent
        assertNull(save.initialUri)
    }

    @Test
    fun `a wrong file from Google Drive is explained like any other`() {
        installDrive()
        show()
        val notSettings = driveDocument("holiday")
        FakeDrive.file(notSettings).writeText("just text")

        compose.onNodeWithText("► Import from Google Drive").performScrollTo().performClick()
        val open = shadowOf(compose.activity).nextStartedActivityForResult.intent
        shadowOf(compose.activity).receiveResult(open, Activity.RESULT_OK, Intent().setData(notSettings))
        compose.waitForIdle()

        compose.onNodeWithText("That isn't a PixelBuddy settings file.").assertIsDisplayed()
        assertEquals(oldPhone, phones[0].value)
    }

    @Test
    fun `screenshot import question`() {
        show()
        val file = export()
        compose.onNodeWithText("► Import settings").performClick()
        answerPicker(file)
        compose.onRoot().captureRoboImage("Backup_import.png")
    }
}
