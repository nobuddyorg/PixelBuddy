package io.github.nobuddyorg.pixelbuddy.feature.settings

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.core.graphics.createBitmap
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import io.github.nobuddyorg.pixelbuddy.core.data.background.BackgroundStore
import io.github.nobuddyorg.pixelbuddy.core.data.crash.CrashReportStore
import io.github.nobuddyorg.pixelbuddy.core.data.icons.CustomIconStore
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Accent
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Cartridge
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeApps
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeArchive
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeContent
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeLook
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgePlace
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeRest
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.IconOverride
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.SettingsArchive
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Sky
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Settings → Cartridges as files (#335): one exported from its page, all from the list, and an import. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-420dpi")
class CartridgeFilesTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val folder = TemporaryFolder()

    private val chat = AppKey("pkg.chat", "pkg.chat.Main", 0)

    private val work =
        Cartridge(
            "00000000000000a1",
            "Work",
            CartridgeContent(
                apps = CartridgeApps(favorites = listOf(chat)),
                look = CartridgeLook(accent = Accent.Cyan, sky = Sky.Ocean),
            ),
            nfcTag = true,
            wifi = listOf("Office"),
            place = CartridgePlace(52.5163, 13.3777),
        )
    private val night = Cartridge("00000000000000b2", "Night", CartridgeContent(look = CartridgeLook(sky = Sky.Night)))

    private val settings = MutableStateFlow(Settings(cartridges = CartridgeSettings(list = listOf(work, night))))

    private val icons by lazy { CustomIconStore(folder.newFolder()) }
    private val backgrounds by lazy { BackgroundStore(folder.newFolder()) }

    private fun showRoute(startPage: SettingsPage = SettingsPage.Cartridges) =
        compose.setContent {
            SettingsRoute(
                store = CrashReportStore(folder.root),
                appVersion = "1.2.3",
                settings = settings,
                onUpdate = { change -> settings.value = change(settings.value) },
                customIcons = icons,
                backgrounds = backgrounds,
                ioDispatcher = Dispatchers.Unconfined,
                startPage = startPage,
            )
        }

    private fun tap(text: String) = compose.onNodeWithText(text).performScrollTo().performClick()

    /** Answers the document picker the last tap opened with [file]; the picker's intent. */
    private fun answerPicker(file: File): Intent {
        val activity = shadowOf(compose.activity)
        val request = checkNotNull(activity.nextStartedActivityForResult) { "no file picker opened" }
        activity.receiveResult(request.intent, Activity.RESULT_OK, Intent().setData(Uri.fromFile(file)))
        compose.waitForIdle()
        return request.intent
    }

    private fun read(file: File) =
        runBlocking { file.inputStream().use { CartridgeArchive.read(it) } }.let {
            assertIs<CartridgeArchive.ReadResult.Read>(it).archive
        }

    private fun fileOf(vararg entries: Pair<String, ByteArray>): File =
        folder.newFile().also { file ->
            ZipOutputStream(file.outputStream()).use { zip ->
                entries.forEach { (name, bytes) ->
                    zip.putNextEntry(ZipEntry(name))
                    zip.write(bytes)
                    zip.closeEntry()
                }
            }
        }

    /** A file of [cartridges], as another phone exports them. */
    private fun exported(vararg cartridges: Cartridge): File =
        folder.newFile().also { file ->
            file.outputStream().use {
                CartridgeArchive.write(
                    Settings(cartridges = CartridgeSettings(list = cartridges.toList())),
                    null,
                    null,
                    null,
                    it,
                )
            }
        }

    @Test
    fun `a cartridge exports from its page as a file of its own, without its triggers`() {
        showRoute()
        tap("Work")

        tap("► Export cartridge")
        val file = folder.newFile("work.zip")
        val intent = answerPicker(file)

        assertEquals(Intent.ACTION_CREATE_DOCUMENT, intent.action)
        assertEquals("PixelBuddy-cartridge-Work.zip", intent.getStringExtra(Intent.EXTRA_TITLE))
        compose.onNodeWithText("Cartridge exported").performScrollTo().assertIsDisplayed()
        val shared = read(file).cartridges.single()
        assertEquals(CartridgeArchive.SharedCartridge("Work", work.content), shared)
        assertTrue("Office" !in file.readBytes().decodeToString())
        // Back on the list, what the export said belongs to the page it was done on.
        Espresso.pressBack()
        compose.onNodeWithText("Cartridge exported").assertDoesNotExist()
    }

    @Test
    fun `all cartridges export from the list in one file, with their pictures`() {
        val icon =
            ByteArrayOutputStream().also {
                createBitmap(80, 80).apply { eraseColor(Color.MAGENTA) }.compress(Bitmap.CompressFormat.PNG, 100, it)
            }
        val picture = (icons.import(icon.toByteArray().inputStream()) as CustomIconStore.ImportResult.Imported).name
        val withIcon =
            night.copy(
                content =
                    night.content.copy(
                        rest = CartridgeRest(iconOverrides = listOf(IconOverride(chat, image = picture))),
                    ),
            )
        settings.value = Settings(cartridges = CartridgeSettings(list = listOf(work, withIcon)))
        showRoute()

        tap("► Export all cartridges")
        val file = folder.newFile("all.zip")
        val intent = answerPicker(file)

        assertEquals("PixelBuddy-cartridges-${LocalDate.now()}.zip", intent.getStringExtra(Intent.EXTRA_TITLE))
        compose.onNodeWithText("2 cartridges exported").performScrollTo().assertIsDisplayed()
        val archive = read(file)
        assertEquals(listOf("Work", "Night"), archive.cartridges.map { it.name })
        assertEquals(setOf(picture), archive.icons.keys)
    }

    @Test
    fun `an import adds the file's cartridges next to yours, with names of their own and no triggers`() {
        val file = exported(work.copy(id = "00000000000000c3"), Cartridge("00000000000000d4", "Gaming"))
        val before = settings.value
        showRoute()

        tap("► Import cartridges")
        val intent = answerPicker(file)
        // First what they bring (#336), then added.
        assertEquals(before, settings.value)
        tap("► Add 2 cartridges")

        assertEquals(Intent.ACTION_OPEN_DOCUMENT, intent.action)
        assertTrue(CartridgeArchive.MIME_TYPE in intent.getStringArrayExtra(Intent.EXTRA_MIME_TYPES).orEmpty())
        compose
            .onNodeWithText(
                "2 cartridges added. Set up their NFC tags, Wi-Fi and places again: they stayed on the phone they " +
                    "came from.",
            ).performScrollTo()
            .assertIsDisplayed()
        val list = settings.value.cartridges.list
        assertEquals(before.cartridges.list, list.take(2))
        assertEquals(listOf("Work", "Night", "Work (2)", "Gaming"), list.map { it.name })
        val imported = list[2]
        assertEquals(work.content, imported.content)
        assertTrue(Cartridge.isValidId(imported.id) && imported.id != work.id && imported.id != "00000000000000c3")
        assertTrue(list.drop(2).all { !it.nfcTag && it.wifi.isEmpty() && it.place == null })
        compose.onNodeWithText("Work (2)").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `one imported cartridge says so in the singular`() {
        showRoute()

        tap("► Import cartridges")
        answerPicker(exported(Cartridge("00000000000000d4", "Gaming")))
        tap("► Add cartridge")

        compose
            .onNodeWithText(
                "1 cartridge added. Set up its NFC tag, Wi-Fi and place again: they stayed on the phone it came from.",
            ).performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun `files that aren't cartridges, or from a newer version, are explained and change nothing`() {
        val before = settings.value
        showRoute()
        val files =
            listOf(
                fileOf("photo.png" to ByteArray(3)) to "That isn't a PixelBuddy cartridge file.",
                fileOf(SettingsArchive.SETTINGS_ENTRY to "{}".encodeToByteArray()) to
                    "That's a settings file: import it in Back up & move.",
                fileOf(
                    CartridgeArchive.ENTRY to
                        """{"type":"pixelbuddy-cartridges","version":2,"cartridges":[]}""".encodeToByteArray(),
                ) to "That file is from a newer PixelBuddy. Update this one first.",
                fileOf(CartridgeArchive.ENTRY to "{".encodeToByteArray()) to
                    "The cartridges in that file can't be read.",
                fileOf(CartridgeArchive.ENTRY to ByteArray(CartridgeArchive.MAX_JSON_BYTES + 1)) to
                    "That file is too large to be PixelBuddy cartridges.",
                fileOf("../evil" to ByteArray(1)) to "That file has suspicious contents and wasn't used.",
            )

        for ((file, message) in files) {
            tap("► Import cartridges")
            answerPicker(file)
            compose.onNodeWithText(message).performScrollTo().assertIsDisplayed()
            assertEquals(before, settings.value)
        }
    }

    @Test
    fun `cartridges that don't fit are refused, and at eight an import isn't offered`() {
        val seven = List(7) { Cartridge("00000000000000e$it", "Cartridge $it") }
        settings.value = Settings(cartridges = CartridgeSettings(list = seven))
        val before = settings.value
        showRoute()

        tap("► Import cartridges")
        answerPicker(exported(work, night))

        // The preview says so, and adds none.
        compose
            .onNodeWithText(
                "Not all cartridges in that file fit: PixelBuddy keeps 8. Delete some first.",
            ).performScrollTo()
            .assertIsDisplayed()
        compose.onNodeWithText("► Add 2 cartridges").performScrollTo().assertIsNotEnabled()
        assertEquals(before, settings.value)
        tap("► Cancel")

        settings.value = Settings(cartridges = CartridgeSettings(list = seven + work))
        compose.onNodeWithText("► Import cartridges").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText("► Export all cartridges").assertIsEnabled()
    }

    @Test
    fun `without cartridges there is nothing to export, but an import is offered`() {
        settings.value = Settings()
        showRoute()

        compose.onNodeWithText("► Export all cartridges").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText("► Import cartridges").assertIsEnabled()
    }

    @Test
    @Config(qualifiers = "de-w411dp-h891dp-420dpi")
    fun `the files are offered in German too`() {
        showRoute()

        compose.onNodeWithText("► Alle Kassetten exportieren").performScrollTo().assertIsDisplayed()
        tap("► Kassetten importieren")
        answerPicker(exported(Cartridge("00000000000000d4", "Gaming")))
        tap("► Kassette hinzufügen")
        compose.onNodeWithText("1 Kassette hinzugefügt", substring = true).performScrollTo().assertIsDisplayed()
        tap("Work")
        compose.onNodeWithText("► Kassette exportieren").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `a file name keeps the cartridge's name where it can`() {
        val day = LocalDate.of(2026, 12, 19)

        assertEquals("PixelBuddy-cartridge-Work.zip", cartridgeFileName("Work", day))
        assertEquals("PixelBuddy-cartridge-Büro_2.zip", cartridgeFileName("Büro/2", day))
        assertEquals("PixelBuddy-cartridge-2026-12-19.zip", cartridgeFileName("🎮", day))
        assertEquals("PixelBuddy-cartridges-2026-12-19.zip", cartridgeFileName(null, day))
    }

    @Test
    fun `the message survives a rotation`() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            SettingsRoute(
                store = CrashReportStore(folder.root),
                appVersion = "1.2.3",
                settings = settings,
                onUpdate = { change -> settings.value = change(settings.value) },
                ioDispatcher = Dispatchers.Unconfined,
                startPage = SettingsPage.Cartridges,
            )
        }
        tap("► Import cartridges")
        answerPicker(exported(Cartridge("00000000000000d4", "Gaming")))
        tap("► Add cartridge")

        restoration.emulateSavedInstanceStateRestore()

        compose.onNodeWithText("1 cartridge added", substring = true).performScrollTo().assertIsDisplayed()
    }

    // Screenshots

    private var page by mutableStateOf(SettingsPage.Cartridges)

    private fun showPage(
        target: SettingsPage,
        message: CartridgeFileMessage,
    ) {
        page = target
        val state =
            SettingsState(
                appVersion = "1.2.3",
                settings = settings.value,
                openCartridge = work,
                cartridgeFileMessage = message,
            )
        compose.setContent { SettingsScreen(page, state, onAction = {}, zone = ZoneOffset.UTC) }
    }

    @Test
    fun `screenshot cartridges as files`() {
        showPage(SettingsPage.Cartridges, CartridgeFileMessage(R.plurals.cartridges_imported, plural = true, count = 2))
        compose.onNodeWithText("2 cartridges added", substring = true).performScrollTo()
        compose.onRoot().captureRoboImage("SettingsScreen_cartridge_files.png")
    }

    @Test
    fun `screenshot a cartridge's export`() {
        showPage(
            SettingsPage.CartridgeEditor,
            CartridgeFileMessage(R.plurals.cartridges_exported, plural = true, count = 1),
        )
        compose.onNodeWithText("► Delete cartridge").performScrollTo()
        compose.onRoot().captureRoboImage("SettingsScreen_cartridge_export.png")
    }
}
