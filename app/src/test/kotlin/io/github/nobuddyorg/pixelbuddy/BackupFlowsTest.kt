package io.github.nobuddyorg.pixelbuddy

import android.text.format.DateFormat
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Cartridge
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeApps
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeContent
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeLook
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.ClockFormat
import io.github.nobuddyorg.pixelbuddy.core.data.settings.GestureAction
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Gestures
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.SettingsArchive
import io.github.nobuddyorg.pixelbuddy.core.data.settings.SetupStep
import io.github.nobuddyorg.pixelbuddy.core.testing.S24
import io.github.nobuddyorg.pixelbuddy.core.testing.flowApp
import io.github.nobuddyorg.pixelbuddy.core.testing.flowKey
import io.github.nobuddyorg.pixelbuddy.core.testing.flowLabel
import io.github.nobuddyorg.pixelbuddy.core.testing.releasedText
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.assertEquals

/**
 * Settings → Back up & move (#21, #295): exported and imported through the settings, as the file pickers hand the
 * files over, and home afterwards. The other phone is this one with its settings as on a fresh install.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = FlowApp::class, qualifiers = S24)
class BackupFlowsTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    @get:Rule
    val folder = TemporaryFolder()

    private val flow = AppFlow(compose)

    // Work brings three favorites and a 12-hour clock; the usual setup has five, a 24-hour clock and swipe left.
    private val work =
        Cartridge(
            "00000000000000a1",
            "Work",
            CartridgeContent(
                apps = CartridgeApps(favorites = (6..8).map(::flowKey)),
                look = CartridgeLook.of(Settings().appearance.copy(clockFormat = ClockFormat.TwelveHour)),
            ),
        )
    private val night =
        Cartridge("00000000000000b2", "Night", CartridgeContent(apps = CartridgeApps(favorites = listOf(flowKey(9)))))

    private val usual =
        Settings(
            setup = SetupStep.Done,
            favorites = (1..5).map(::flowKey),
            gestures = Gestures(swipeLeft = GestureAction.App, swipeLeftApp = flowKey(11)),
            cartridges = CartridgeSettings(list = listOf(work, night)),
        ).let { it.copy(appearance = it.appearance.copy(clockFormat = ClockFormat.TwentyFourHour)) }

    /** A fresh install whose setup was skipped: the settings as they start. */
    private fun freshInstall() = flow.store { Settings(setup = SetupStep.Done) }

    private fun favorites() = (1..45).map(::flowLabel).filter { flow.shows(it) }

    private fun clock12h() = flow.showsText("AM") || flow.showsText("PM")

    /** Settings → Back up & move → Export, saved as [file]. */
    private fun export(file: File) {
        flow.openSettings()
        flow.tap("Back up & move")
        flow.tap("► Export settings")
        flow.pick(file)
        flow.waitFor("the export") { flow.showsText("Settings exported") }
        flow.closeSettings()
    }

    /** Settings → Back up & move → Import of [file]; [replace] says "Replace" to the question, if it comes. */
    private fun import(
        file: File,
        replace: Boolean = true,
    ) {
        flow.openSettings()
        flow.tap("Back up & move")
        flow.tap("► Import settings")
        flow.pick(file)
        if (replace) {
            flow.waitFor("the question") { flow.showsText("Replace your settings?") }
            compose.onNodeWithText("► Replace").performClick()
            flow.waitFor("the import") { flow.showsText("Settings imported") }
        }
    }

    /** The settings file [json] in an archive, as an export writes it. */
    private fun archive(json: String) =
        folder.newFile("settings.zip").also { file ->
            ZipOutputStream(file.outputStream()).use { zip ->
                zip.putNextEntry(ZipEntry(SettingsArchive.SETTINGS_ENTRY))
                zip.write(json.encodeToByteArray())
                zip.closeEntry()
            }
        }

    /** The cartridge [name] ejected on home, and stored so. */
    private fun eject(name: String) {
        compose.onNodeWithContentDescription("Cartridge: $name").performClick()
        compose.onNodeWithText("► Eject").performClick()
        flow.waitFor("$name out") { flow.stored.cartridges.loaded == null }
    }

    /** Home shows [settings], and they are stored so. */
    private fun assertLike(settings: Settings) {
        val loaded = settings.cartridges.current
        // The slot shows only where the settings put it on home.
        val slot = loaded?.let { "Cartridge: ${it.name}" } ?: "No cartridge"
        flow.waitFor("home with ${loaded?.name ?: "no cartridge"}") {
            flow.shows(slot) == settings.cartridges.showsSlot &&
                favorites() == settings.favorites.map { flowApp(it).label }
        }
        assertEquals(!settings.appearance.clockFormat.is24Hour(DateFormat.is24HourFormat(flow.app)), clock12h())
        val stored = flow.stored
        assertEquals(settings.favorites, stored.favorites)
        assertEquals(settings.gestures, stored.gestures)
        assertEquals(settings.appearance, stored.appearance)
        assertEquals(settings.cartridges.copy(seenWifi = null, seenPlace = null), stored.cartridges)
    }

    @Test
    fun `exported with a cartridge in and imported on a fresh install, home is the same, also once it is out`() {
        flow.store { usual }
        flow.openHome()
        compose.onNodeWithContentDescription("No cartridge").performClick()
        compose.onNodeWithText("► Work").performClick()
        flow.waitFor("Work in") { flow.shows("Cartridge: Work") }
        val before = flow.stored
        val file = folder.newFile("pixelbuddy.zip")
        export(file)

        freshInstall()
        flow.waitFor("a home without favorites") { favorites().isEmpty() }
        import(file)
        flow.closeSettings()

        assertLike(before)
        eject("Work")
        assertLike(usual.copy(cartridges = flow.stored.cartridges))
        assertEquals(usual.favorites, flow.stored.favorites)
    }

    @Test
    fun `the file of v1_15_0 imported on a fresh install is home as the phone read it`() {
        // As the phone itself read its file: home and the stored settings after the import must match, the
        // background's choices too. Only its picture is this phone's own, as a fresh install has it (none): no
        // picture of the other phone's comes along.
        flow.storeFile(releasedText())
        val read = flow.stored
        freshInstall()
        val picture = flow.stored.appearance.background.image
        val phone =
            read.copy(appearance = read.appearance.copy(background = read.appearance.background.copy(image = picture)))
        flow.openHome()

        import(archive(releasedText()))
        flow.closeSettings()

        assertLike(phone)
        assertEquals(phone.copy(waitingApps = emptySet()), flow.stored.copy(waitingApps = emptySet()))
    }

    @Test
    fun `a file from a newer version is refused and says so, nothing changes`() {
        flow.store { usual }
        flow.openHome()
        val before = flow.stored

        import(archive("""{"version": 999, "favorites": []}"""), replace = false)

        flow.waitFor("the refusal") { flow.showsText("That file is from a newer PixelBuddy. Update this one first.") }
        assertEquals(false, flow.showsText("Replace your settings?"))
        flow.closeSettings()
        assertEquals(before, flow.stored)
        assertEquals((1..5).map(::flowLabel), favorites())
    }

    @Test
    fun `imported while a cartridge is in, home is the file's, and out brings the file's usual setup`() {
        // The file: Work's phone with nothing in.
        flow.store { usual }
        val file = folder.newFile("pixelbuddy.zip")
        flow.openHome()
        export(file)
        // This phone: other favorites, and Night in.
        flow.store {
            Settings(
                setup = SetupStep.Done,
                favorites = (20..22).map(::flowKey),
                cartridges = CartridgeSettings(list = listOf(night)),
            )
        }
        compose.onNodeWithContentDescription("No cartridge").performClick()
        compose.onNodeWithText("► Night").performClick()
        flow.waitFor("Night in") { flow.shows("Cartridge: Night") }

        import(file)
        flow.closeSettings()

        assertLike(usual)
        // Night of the file, not of this phone: the file's usual setup stays when Night goes in and out.
        compose.onNodeWithContentDescription("No cartridge").performClick()
        compose.onNodeWithText("► Night").performClick()
        flow.waitFor("Night in") { flow.shows("Cartridge: Night") && favorites() == listOf(flowLabel(9)) }
        eject("Night")
        assertLike(usual.copy(cartridges = flow.stored.cartridges))
    }

    @Test
    fun `a cartridge exported on one phone goes in on another as it was, next to the cartridges there (#335)`() {
        // This phone's Work has its NFC tag, a Wi-Fi and a place too: they stay here.
        flow.store {
            usual.withCartridges { slot ->
                slot.withWifi(work.id, "Office").withNfcTag(work.id)
            }
        }
        flow.openHome()
        val file = folder.newFile("work.zip")
        flow.openSettings()
        flow.tap("Cartridges")
        flow.tap("Work")
        flow.tap("► Export cartridge")
        flow.pick(file)
        flow.waitFor("the export") { flow.showsText("Cartridge exported") }
        flow.closeSettings()

        // The other phone has a Work of its own, with Night's favorite.
        val theirs = night.copy(id = "00000000000000c3", name = "Work")
        flow.store {
            Settings(
                setup = SetupStep.Done,
                favorites = (1..5).map(::flowKey),
                cartridges = CartridgeSettings(list = listOf(theirs)),
            )
        }
        flow.openSettings()
        flow.tap("Cartridges")
        flow.tap("► Import cartridges")
        flow.pick(file)
        // What it brings is shown first, and goes in only once added (#336).
        flow.waitFor("the preview") { flow.showsText("► Add cartridge") }
        flow.tap("► Add cartridge")
        flow.waitFor("the import") { flow.showsText("1 cartridge added", substring = true) }
        flow.closeSettings()

        val cartridges = flow.stored.cartridges
        assertEquals(listOf(theirs), cartridges.list.take(1))
        val imported = cartridges.list.last()
        assertEquals("Work (2)", imported.name)
        assertEquals(work.content, imported.content)
        assertEquals(false, imported.nfcTag || imported.wifi.isNotEmpty() || imported.place != null)
        // In the slot on home it changes home as on the first phone, and out brings this phone's home back.
        compose.onNodeWithContentDescription("No cartridge").performClick()
        compose.onNodeWithText("► Work (2)").performClick()
        flow.waitFor("Work (2) in") { flow.shows("Cartridge: Work (2)") && favorites() == (6..8).map(::flowLabel) }
        assertEquals(true, clock12h())
        eject("Work (2)")
        flow.waitFor("this phone's favorites") { favorites() == (1..5).map(::flowLabel) }
    }
}
