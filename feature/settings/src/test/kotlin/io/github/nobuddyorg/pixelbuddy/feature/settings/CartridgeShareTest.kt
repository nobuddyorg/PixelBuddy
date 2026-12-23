package io.github.nobuddyorg.pixelbuddy.feature.settings

import android.app.Activity
import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppGroup
import io.github.nobuddyorg.pixelbuddy.core.data.apps.GroupSettings
import io.github.nobuddyorg.pixelbuddy.core.data.background.BackgroundStore
import io.github.nobuddyorg.pixelbuddy.core.data.crash.CrashReportStore
import io.github.nobuddyorg.pixelbuddy.core.data.icons.CustomIconStore
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Accent
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Appearance
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Backdrop
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Cartridge
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeApps
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeArchive
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeContent
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeLook
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeRest
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeSharing
import io.github.nobuddyorg.pixelbuddy.core.data.settings.ClockStyle
import io.github.nobuddyorg.pixelbuddy.core.data.settings.IconStyleSetting
import io.github.nobuddyorg.pixelbuddy.core.data.settings.PetKind
import io.github.nobuddyorg.pixelbuddy.core.data.settings.PetSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.SettingsArchive
import io.github.nobuddyorg.pixelbuddy.core.data.settings.ShareItem
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Sky
import io.github.nobuddyorg.pixelbuddy.core.designsystem.BackdropBuilds
import io.github.nobuddyorg.pixelbuddy.core.designsystem.LocalBackdropBuilds
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.IconPreset
import io.github.nobuddyorg.pixelbuddy.core.testing.launcherApp
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.ZoneOffset
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Sharing a cartridge with someone else (#336): the list of what goes along, the share sheet, and on the other phone
 * the preview of the file before it is added.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-420dpi")
class CartridgeShareTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val folder = TemporaryFolder()

    private val app: Application get() = ApplicationProvider.getApplicationContext()

    private val maps = launcherApp("Maps")
    private val chat = launcherApp("Chat")
    private val game = launcherApp("Game")

    private val cozy =
        Cartridge(
            "00000000000000a1",
            "Cozy",
            CartridgeContent(
                apps = CartridgeApps(favorites = listOf(chat.key, game.key)),
                look =
                    CartridgeLook.of(
                        Appearance(accent = Accent.Pink, sky = Sky.Night, backdrop = Backdrop.Forest),
                    ),
                iconStyle = IconStyleSetting.of(IconPreset.SixteenBit),
                rest =
                    CartridgeRest(
                        groups = GroupSettings(listOf(AppGroup("g1", "Family", apps = listOf(chat.key)))),
                        pet = PetSettings(enabled = true, kind = PetKind.Bunny, name = "Pixel"),
                    ),
            ),
            wifi = listOf("Office 5G"),
        )

    private val settings = MutableStateFlow(Settings(cartridges = CartridgeSettings(list = listOf(cozy))))

    private val icons by lazy { CustomIconStore(folder.newFolder()) }
    private val backgrounds by lazy { BackgroundStore(folder.newFolder()) }

    /** Where the route reads and writes files; read as it is shown. */
    private var io: CoroutineDispatcher = Dispatchers.Unconfined

    /** Whether the settings are open; false takes them away, like a rotation or Back. */
    private var open by mutableStateOf(true)

    /** [content] with the worlds over the sky built in their first frame, so the mock-up's pictures show them. */
    private fun setWorldsContent(content: @Composable () -> Unit) =
        compose.setContent {
            CompositionLocalProvider(
                LocalBackdropBuilds provides BackdropBuilds.Now,
                content = content,
            )
        }

    private fun showRoute(
        startPage: SettingsPage = SettingsPage.Cartridges,
        cartridgeFile: Uri? = null,
    ) = setWorldsContent {
        if (open) {
            SettingsRoute(
                store = CrashReportStore(folder.root),
                appVersion = "1.2.3",
                settings = settings,
                onUpdate = { change -> settings.value = change(settings.value) },
                apps = flowOf(listOf(maps, chat)),
                customIcons = icons,
                backgrounds = backgrounds,
                ioDispatcher = io,
                startPage = startPage,
                cartridgeFile = cartridgeFile,
            )
        }
    }

    private fun tap(text: String) = compose.onNodeWithText(text).performScrollTo().performClick()

    private fun shown(text: String) = compose.onNodeWithText(text).performScrollTo().assertIsDisplayed()

    /** The share sheet the last tap opened: what it sends. */
    private fun sent(): Intent {
        compose.waitUntil { shadowOf(app).peekNextStartedActivity() != null }
        val chooser = shadowOf(app).nextStartedActivity
        assertEquals(Intent.ACTION_CHOOSER, chooser.action)
        @Suppress("DEPRECATION") // getParcelableExtra(String, Class) is API 33+.
        return assertNotNull(chooser.getParcelableExtra(Intent.EXTRA_INTENT))
    }

    private val sharedFile get() = File(app.cacheDir, "shared/cartridges/PixelBuddy-cartridge-Cozy.zip")

    private fun read(file: File) =
        runBlocking { file.inputStream().use { CartridgeArchive.read(it) } }.let {
            assertIs<CartridgeArchive.ReadResult.Read>(it).archive
        }

    /** The file a friend gets from [settings] sharing the cartridge [id] with [items]. */
    private fun sharedBy(
        settings: Settings,
        items: Set<ShareItem>,
        id: String = cozy.id,
    ): File =
        folder.newFile().also { file ->
            file.outputStream().use { CartridgeArchive.writeShared(settings, id, items, null, null, it) }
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

    /** Answers the document picker the last tap opened with [file]. */
    private fun answerPicker(file: File) {
        val activity = shadowOf(compose.activity)
        val request = checkNotNull(activity.nextStartedActivityForResult) { "no file picker opened" }
        activity.receiveResult(request.intent, Activity.RESULT_OK, Intent().setData(Uri.fromFile(file)))
        compose.waitForIdle()
    }

    @Test
    fun `sharing lists what goes along, the personal parts unticked, then hands the file to the share sheet`() {
        showRoute()
        tap("Cozy")

        tap("► Share cartridge")

        shown(
            "Cozy goes as a file through the app you pick: a chat, mail or Nearby Share. " +
                "Only what's ticked goes along. Its NFC tags, Wi-Fi and places never do.",
        )
        shown("Look")
        shown("Favorites")
        shown("Groups")
        compose.onNodeWithText("Focus mode").assertDoesNotExist()
        tap("► Share")

        val send = sent()
        assertEquals(Intent.ACTION_SEND, send.action)
        assertEquals(CartridgeArchive.MIME_TYPE, send.type)
        assertTrue(send.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        @Suppress("DEPRECATION")
        val uri = assertNotNull(send.getParcelableExtra<Uri>(Intent.EXTRA_STREAM))
        assertEquals("content", uri.scheme)
        assertEquals("${app.packageName}.share", uri.authority)
        assertEquals(uri, send.clipData?.getItemAt(0)?.uri)
        assertEquals("PixelBuddy cartridge: Cozy", send.getStringExtra(Intent.EXTRA_SUBJECT))
        // The file says what it is to the app that reads it, so the other phone opens it with PixelBuddy.
        assertEquals(CartridgeArchive.MIME_TYPE, app.contentResolver.getType(uri))
        val text = sharedFile.readBytes().decodeToString()
        for (secret in listOf(chat.key.packageName, game.key.packageName, "Family", "Office 5G")) {
            assertFalse(secret in text, "the shared file holds $secret")
        }
        val shared = read(sharedFile).cartridges.single()
        assertEquals(cozy.content.look, shared.content.look)
        assertEquals(cozy.content.rest?.pet, shared.content.rest?.pet)
    }

    @Test
    fun `a personal part ticked goes along, and a new share replaces the file before`() {
        showRoute()
        tap("Cozy")
        tap("► Share cartridge")

        tap("Favorites")
        tap("► Share")
        sent()
        tap("► Share")

        sent()
        val shared = read(sharedFile)
        assertEquals(
            listOf(chat.key, game.key),
            shared.cartridges
                .single()
                .content.apps
                ?.favorites,
        )
        assertFalse(ShareItem.Favorites in shared.leftOut.orEmpty())
        assertEquals(listOf(sharedFile.name), sharedFile.parentFile?.list()?.toList())
    }

    @Test
    fun `nothing ticked, nothing to share`() {
        showRoute()
        tap("Cozy")
        tap("► Share cartridge")

        listOf("Look", "Icon style", "Pixel world", "Pet", "What home shows").forEach(::tap)

        compose.onNodeWithText("► Share").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun `a shared file shows its preview first, and adds only on Add, never in place of one`() {
        val friend = Settings(cartridges = CartridgeSettings(list = listOf(cozy.copy(id = "00000000000000b2"))))
        settings.value = friend
        val file = sharedBy(Settings(cartridges = CartridgeSettings(list = listOf(cozy))), setOf(ShareItem.Look))
        showRoute()

        tap("► Import cartridges")
        answerPicker(file)

        shown(
            "Nothing changes until you add it, and it never replaces one of yours. Once added, put it in like any " +
                "cartridge.",
        )
        shown("You have one of that name: it's added as Cozy (2).")
        shown("- Look")
        compose.onNodeWithText("- Favorites").assertDoesNotExist()
        assertEquals(friend, settings.value)
        tap("► Add cartridge")

        shown("Cartridge added. Put it in to try it.")
        val list = settings.value.cartridges.list
        assertEquals(listOf("Cozy", "Cozy (2)"), list.map { it.name })
        assertEquals(friend.cartridges.list.first(), list.first())
        val added = list.last()
        assertEquals(cozy.content.look, added.content.look)
        assertEquals(null, added.content.apps)
        assertTrue(added.wifi.isEmpty())
        assertEquals(friend.copy(cartridges = settings.value.cartridges), settings.value)
    }

    @Test
    fun `a cartridge added is there when the settings close before its pictures are stored`() {
        settings.value = Settings()
        val file = sharedBy(Settings(cartridges = CartridgeSettings(list = listOf(cozy))), setOf(ShareItem.Look))
        val slowIo = StandardTestDispatcher()
        io = slowIo
        showRoute()
        tap("► Import cartridges")
        answerPicker(file)
        slowIo.scheduler.advanceUntilIdle()
        tap("► Add cartridge")
        compose.waitForIdle()
        assertEquals(Settings(), settings.value)

        open = false
        compose.waitForIdle()
        slowIo.scheduler.advanceUntilIdle()
        compose.waitForIdle()

        val added = settings.value.cartridges.list
        assertEquals(listOf("Cozy"), added.map { it.name })
    }

    @Test
    fun `apps the friend doesn't have are skipped, and the ones they have are theirs`() {
        settings.value = Settings()
        val file =
            sharedBy(
                Settings(cartridges = CartridgeSettings(list = listOf(cozy))),
                setOf(ShareItem.Favorites, ShareItem.Look),
            )
        showRoute()

        tap("► Import cartridges")
        answerPicker(file)
        tap("► Add cartridge")

        val added =
            settings.value.cartridges.list
                .single()
        assertEquals(listOf(chat.key), added.content.apps?.favorites)
        assertEquals(emptySet(), settings.value.waitingApps)
    }

    @Test
    fun `Cancel and Back in the preview add nothing`() {
        val before = settings.value
        showRoute()

        tap("► Import cartridges")
        answerPicker(sharedBy(before, setOf(ShareItem.Look)))
        tap("► Cancel")

        shown("► Import cartridges")
        assertEquals(before, settings.value)

        tap("► Import cartridges")
        answerPicker(sharedBy(before, setOf(ShareItem.Look)))
        shown("► Add cartridge")
        Espresso.pressBack()

        shown("► Import cartridges")
        compose.onNodeWithText("► Add cartridge").assertDoesNotExist()
        assertEquals(before, settings.value)
    }

    @Test
    fun `a file opened with PixelBuddy shows its preview`() {
        settings.value = Settings()
        val file = sharedBy(Settings(cartridges = CartridgeSettings(list = listOf(cozy))), setOf(ShareItem.Look))

        showRoute(cartridgeFile = Uri.fromFile(file))

        shown("Cozy")
        shown("► Add cartridge")
        assertEquals(Settings(), settings.value)
        tap("► Add cartridge")
        assertEquals(
            listOf("Cozy"),
            settings.value.cartridges.list
                .map { it.name },
        )
    }

    @Test
    fun `files opened with PixelBuddy that aren't cartridges are refused safely`() {
        val before = settings.value
        val files =
            listOf(
                fileOf("photo.png" to ByteArray(3)) to "That isn't a PixelBuddy cartridge file.",
                folder.newFile().apply { writeText("not a zip") } to "That isn't a PixelBuddy cartridge file.",
                fileOf(SettingsArchive.SETTINGS_ENTRY to "{}".encodeToByteArray()) to
                    "That's a settings file: import it in Back up & move.",
                fileOf("../evil" to ByteArray(1)) to "That file has suspicious contents and wasn't used.",
            )
        // And a file that can't be opened at all.
        val all = files + (File(folder.root, "gone.zip") to "That isn't a PixelBuddy cartridge file.")
        var opened by mutableStateOf<Uri?>(null)
        setWorldsContent {
            // A new settings screen for each file, as each opens one.
            key(opened) {
                SettingsRoute(
                    store = CrashReportStore(folder.root),
                    appVersion = "1.2.3",
                    settings = settings,
                    onUpdate = { change -> settings.value = change(settings.value) },
                    ioDispatcher = Dispatchers.Unconfined,
                    startPage = SettingsPage.Cartridges,
                    cartridgeFile = opened,
                )
            }
        }
        for ((file, message) in all) {
            opened = Uri.fromFile(file)
            compose.waitForIdle()

            shown(message)
            compose.onNodeWithText("► Add cartridge").assertDoesNotExist()
            assertEquals(before, settings.value)
        }
    }

    @Test
    fun `a full set of cartridges takes no more`() {
        val eight = List(8) { Cartridge("00000000000000e$it", "Cartridge $it") }
        settings.value = Settings(cartridges = CartridgeSettings(list = eight))
        val before = settings.value
        val file = sharedBy(Settings(cartridges = CartridgeSettings(list = listOf(cozy))), setOf(ShareItem.Look))

        showRoute(cartridgeFile = Uri.fromFile(file))

        shown("Not all cartridges in that file fit: PixelBuddy keeps 8. Delete some first.")
        compose.onNodeWithText("► Add cartridge").assertIsNotEnabled()
        assertEquals(before, settings.value)
    }

    @Test
    @Config(qualifiers = "de-w411dp-h891dp-420dpi")
    fun `sharing and the preview are in German too`() {
        settings.value = Settings(cartridges = CartridgeSettings(list = listOf(cozy)))
        showRoute()
        tap("Cozy")
        tap("► Kassette teilen")
        shown("PERSÖNLICH")
        shown("Favoriten")
        compose.onRoot().captureRoboImage("Settings_de_cartridge_share.png")
        Espresso.pressBack()
        shown("► Kassette teilen")
        Espresso.pressBack()
        shown("Cozy")

        tap("► Kassetten importieren")
        answerPicker(sharedBy(settings.value, setOf(ShareItem.Look, ShareItem.Pet)))
        shown("- Aussehen")
        shown("- Haustier")
        compose.onRoot().captureRoboImage("Settings_de_cartridge_preview.png")
        tap("► Abbrechen")
    }

    // Screenshots

    private fun showPage(
        page: SettingsPage,
        state: SettingsState,
    ) = setWorldsContent { SettingsScreen(page, state, onAction = {}, zone = ZoneOffset.UTC) }

    @Test
    fun `screenshot the list before sharing`() {
        val state =
            SettingsState(
                appVersion = "1.2.3",
                settings = settings.value,
                openCartridge = cozy,
                cartridgeShare = CartridgeShareUi(CartridgeSharing.defaults(cozy.content)),
            )
        showPage(SettingsPage.CartridgeShare, state)
        compose.onRoot().captureRoboImage("SettingsScreen_cartridge_share.png")
        compose.onNodeWithText("► Share").performScrollTo()
        compose.onRoot().captureRoboImage("SettingsScreen_cartridge_share_end.png")
    }

    @Test
    fun `screenshot the preview of a shared cartridge`() {
        val appearance = Appearance(accent = Accent.Pink, sky = Sky.Night, backdrop = Backdrop.Forest)
        val preview =
            CartridgePreviewUi(
                listOf(
                    PreviewedCartridge(
                        name = "Cozy",
                        addedAs = "Cozy (2)",
                        brings = listOf(ShareItem.Look, ShareItem.Icons, ShareItem.Pet),
                        appearance = appearance.copy(clockStyle = ClockStyle.Analog),
                        iconStyle = IconStyleSetting.of(IconPreset.SixteenBit),
                        apps = listOf(maps, chat, game),
                    ),
                ),
            )
        val state = SettingsState(appVersion = "1.2.3", settings = settings.value, cartridgePreview = preview)
        showPage(SettingsPage.CartridgePreview, state)
        compose.onRoot().captureRoboImage("SettingsScreen_cartridge_preview.png")
    }
}
