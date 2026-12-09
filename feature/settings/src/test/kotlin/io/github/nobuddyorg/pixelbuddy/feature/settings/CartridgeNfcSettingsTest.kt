package io.github.nobuddyorg.pixelbuddy.feature.settings

import android.app.Activity
import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.provider.Settings.ACTION_NFC_SETTINGS
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.AnnotatedString
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import io.github.nobuddyorg.pixelbuddy.core.data.cartridges.CartridgeTags
import io.github.nobuddyorg.pixelbuddy.core.data.cartridges.NfcState
import io.github.nobuddyorg.pixelbuddy.core.data.cartridges.TagWriteResult
import io.github.nobuddyorg.pixelbuddy.core.data.crash.CrashReportStore
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Accent
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Cartridge
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeApps
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeContent
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeLook
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Sky
import io.github.nobuddyorg.pixelbuddy.core.testing.assertAccessible
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.ZoneOffset
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A cartridge's NFC tag in the settings (#102): its part of the editor, and the page that writes one. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-420dpi")
class CartridgeNfcSettingsTest {
    // An activity of its own, to move it to the background and back.
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val folder = TemporaryFolder()

    private val app: Application = ApplicationProvider.getApplicationContext()

    private val chat = AppKey("pkg.chat", "pkg.chat.Main", 0)

    private val work =
        Cartridge(
            "00000000000000a1",
            "Work",
            CartridgeContent(
                apps = CartridgeApps(favorites = listOf(chat)),
                look = CartridgeLook(accent = Accent.Cyan, sky = Sky.Ocean),
            ),
        )
    private val night = Cartridge("00000000000000b2", "Night", CartridgeContent(look = CartridgeLook(sky = Sky.Night)))

    private val settings = MutableStateFlow(Settings(cartridges = CartridgeSettings(list = listOf(work, night))))

    private val cartridges get() = settings.value.cartridges

    /** NFC as the settings see it: a tag "held" to the phone goes to whoever writes. */
    private class FakeTags(
        state: NfcState = NfcState.On,
    ) : CartridgeTags {
        val nfc = MutableStateFlow(state)
        var writing: String? = null
        var starts = 0
        var stops = 0
        private var onResult: ((TagWriteResult) -> Unit)? = null

        override fun state() = nfc.value

        override val states = nfc

        override fun startWriting(
            activity: Activity,
            id: String,
            onResult: (TagWriteResult) -> Unit,
        ) {
            starts++
            writing = id
            this.onResult = onResult
        }

        override fun stopWriting(activity: Activity) {
            stops++
            writing = null
            onResult = null
        }

        override fun settingsIntent() = Intent(ACTION_NFC_SETTINGS)

        override fun allowIntent() = Intent(ALLOW)

        /** A tag held to the phone that went as [result]. */
        fun hold(result: TagWriteResult) = onResult?.invoke(result)
    }

    private fun showRoute(tags: CartridgeTags?) =
        compose.setContent {
            SettingsRoute(
                store = CrashReportStore(folder.root),
                appVersion = "1.2.3",
                settings = settings,
                onUpdate = { change -> settings.value = change(settings.value) },
                ioDispatcher = Dispatchers.Unconfined,
                startPage = SettingsPage.Cartridges,
                cartridgeTags = tags,
            )
        }

    private fun open(text: String) = compose.onNodeWithText(text).performScrollTo().performClick()

    private fun shows(text: String) = compose.onNodeWithText(text).performScrollTo().assertIsDisplayed()

    private fun hold(
        tags: FakeTags,
        result: TagWriteResult,
    ) {
        compose.runOnIdle { tags.hold(result) }
        compose.waitForIdle()
    }

    private fun nextStartedActivity(): Intent? = shadowOf(app).nextStartedActivity

    private val hold = "Hold a writable NFC tag, such as a sticker, to the back of the phone."

    @Test
    fun `a phone without NFC offers no tags`() {
        showRoute(tags = null)
        open("Work")

        compose.onNodeWithText("PUT IT IN BY ITSELF").assertDoesNotExist()
        compose.onNodeWithText("► Write an NFC tag").assertDoesNotExist()
    }

    @Test
    fun `a written tag says so, marks the cartridge, and the list says it has one`() {
        val tags = FakeTags()
        showRoute(tags)
        open("Work")
        shows("PUT IT IN BY ITSELF")
        assertEquals(0, tags.starts)

        open("► Write an NFC tag")

        compose.onNodeWithText("Write NFC tag").assertIsDisplayed()
        shows("For Work")
        shows(hold)
        assertEquals(work.id, tags.writing)
        hold(tags, TagWriteResult.Written)
        shows("Done: this tag puts Work in. You can write another one.")
        assertTrue(cartridges.cartridge(work.id)!!.nfcTag)
        assertFalse(cartridges.cartridge(night.id)!!.nfcTag)
        // Writing a tag puts nothing in by itself.
        assertNull(cartridges.loaded)

        Espresso.pressBack()
        shows("► Write another tag")
        Espresso.pressBack()
        shows("Favorites, Look · NFC tag")
    }

    @Test
    fun `a new cartridge's name takes the keyboard only once, not again back from writing its tag`() {
        showRoute(FakeTags())
        open("► New cartridge")
        val name = { compose.onNode(hasSetTextAction()) }
        name().assertIsFocused()

        open("► Write an NFC tag")
        compose.onNodeWithText("◄ Back").performClick()

        // Else the next key typed would replace the name.
        name().assertIsNotFocused()
        name().assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("Cartridge 1")))
        assertEquals("Cartridge 1", cartridges.current?.name)
    }

    @Test
    fun `a locked tag, one too small, one of another kind and a failed write say why, then the next one works`() {
        val tags = FakeTags()
        showRoute(tags)
        open("Work")
        open("► Write an NFC tag")

        mapOf(
            TagWriteResult.ReadOnly to "This tag is locked and can't be written. Try another one.",
            TagWriteResult.TooSmall to "This tag is too small. Try another one.",
            TagWriteResult.Unsupported to "This kind of tag can't be written. Try an NTAG sticker.",
            TagWriteResult.Failed to "That didn't work. Hold the tag still and try again.",
        ).forEach { (result, text) ->
            hold(tags, result)
            shows(text)
            assertFalse(cartridges.cartridge(work.id)!!.nfcTag)
        }
        hold(tags, TagWriteResult.Written)
        shows("Done: this tag puts Work in. You can write another one.")
        // Each visit waits for a tag again.
        Espresso.pressBack()
        open("► Write another tag")
        shows(hold)
    }

    @Test
    fun `with NFC off it offers Android's NFC settings, and writes once NFC is on`() {
        val tags = FakeTags(NfcState.Off)
        showRoute(tags)
        open("Work")
        // A cartridge without a tag doesn't use NFC yet: nothing to warn about.
        shows("► Write an NFC tag")
        compose.onNodeWithText("NFC is off: tags do nothing until it's on.").assertDoesNotExist()

        open("► Write an NFC tag")
        shows("NFC is off: tags do nothing until it's on.")
        compose.onNodeWithText(hold).assertDoesNotExist()
        assertEquals(0, tags.starts)
        open("► Turn on NFC")
        assertEquals(ACTION_NFC_SETTINGS, nextStartedActivity()?.action)

        // Turned on, e.g. in the quick settings.
        tags.nfc.value = NfcState.On
        shows(hold)
        compose.onNodeWithText("► Turn on NFC").assertDoesNotExist()
        assertEquals(work.id, tags.writing)
        // And off again: nothing listens.
        tags.nfc.value = NfcState.Off
        compose.waitForIdle()
        assertNull(tags.writing)
    }

    @Test
    fun `a cartridge with a tag says in its editor why the tag does nothing now`() {
        settings.value = settings.value.withCartridges { it.withNfcTag(work.id) }
        showRoute(FakeTags(NfcState.Off))
        open("Work")

        shows("NFC is off: tags do nothing until it's on.")
        open("► Turn on NFC")
        assertEquals(ACTION_NFC_SETTINGS, nextStartedActivity()?.action)
        Espresso.pressBack()
        // The others don't use NFC.
        open("Night")
        shows("► Write an NFC tag")
        compose.onNodeWithText("NFC is off: tags do nothing until it's on.").assertDoesNotExist()
    }

    @Test
    fun `blocked by Android, it offers to allow tags, and a tag can still be written`() {
        val tags = FakeTags(NfcState.Blocked)
        showRoute(tags)
        open("Work")
        compose.onNodeWithText("Android doesn't let PixelBuddy react to NFC tags.").assertDoesNotExist()

        open("► Write an NFC tag")
        shows("Android doesn't let PixelBuddy react to NFC tags.")
        shows(hold)
        assertEquals(work.id, tags.writing)
        open("► Allow NFC tags")
        assertEquals(ALLOW, nextStartedActivity()?.action)
    }

    @Test
    fun `a phone without a page to allow tags opens NFC's own settings instead`() {
        // Only NFC's page is there: the one to allow tags isn't.
        val nfc = ComponentName("com.android.settings", "com.android.settings.Nfc")
        shadowOf(app.packageManager).apply {
            addActivityIfNotPresent(nfc)
            addIntentFilterForActivity(
                nfc,
                IntentFilter(ACTION_NFC_SETTINGS).apply { addCategory(Intent.CATEGORY_DEFAULT) },
            )
        }
        shadowOf(app).checkActivities(true)
        showRoute(FakeTags(NfcState.Blocked))
        open("Work")
        open("► Write an NFC tag")

        open("► Allow NFC tags")

        assertEquals(ACTION_NFC_SETTINGS, nextStartedActivity()?.action)
    }

    @Test
    fun `nothing listens for tags once the write page is left or the settings go out of sight`() {
        val tags = FakeTags()
        showRoute(tags)
        open("Work")
        open("► Write an NFC tag")
        compose.waitForIdle()
        assertEquals(1 to 0, tags.starts to tags.stops)

        Espresso.pressBack()
        compose.waitForIdle()
        assertEquals(1 to 1, tags.starts to tags.stops)
        assertNull(tags.writing)

        open("► Write an NFC tag")
        compose.waitForIdle()
        compose.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        assertNull(tags.writing)
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.waitForIdle()
        assertEquals(work.id, tags.writing)
        assertEquals(3 to 2, tags.starts to tags.stops)
    }

    @Test
    fun `a cartridge deleted meanwhile, say by an import, leaves the write page`() {
        val tags = FakeTags()
        showRoute(tags)
        open("Work")
        open("► Write an NFC tag")

        settings.value = settings.value.withCartridges { it.copy(list = listOf(night)) }

        shows("YOUR CARTRIDGES")
        assertNull(tags.writing)
    }

    @Test
    fun `the tag's pages are accessible`() {
        val tags = FakeTags(NfcState.Blocked)
        showRoute(tags)
        open("Work")
        compose.onNodeWithText("► Write an NFC tag").performScrollTo()
        compose.assertAccessible(48 * compose.density.density)
        open("► Write an NFC tag")
        hold(tags, TagWriteResult.Written)
        compose.assertAccessible(48 * compose.density.density)
    }

    // Screenshots

    private var page by mutableStateOf(SettingsPage.CartridgeEditor)

    private fun showPage(
        target: SettingsPage,
        nfc: CartridgeNfcUi,
        cartridge: Cartridge = work,
    ) {
        page = target
        val state =
            SettingsState(
                appVersion = "1.2.3",
                settings = settings.value,
                openCartridge = cartridge,
                cartridgeNfc = nfc,
            )
        compose.setContent { SettingsScreen(page, state, onAction = {}, zone = ZoneOffset.UTC) }
    }

    @Test
    fun `screenshot the editor's NFC tag`() {
        showPage(SettingsPage.CartridgeEditor, CartridgeNfcUi(NfcState.On))
        compose.onNodeWithText("► Delete cartridge").performScrollTo()
        compose.onRoot().captureRoboImage("SettingsScreen_cartridge_nfc.png")
    }

    @Test
    fun `screenshot writing a tag`() {
        showPage(SettingsPage.CartridgeTag, CartridgeNfcUi(NfcState.On))
        compose.onRoot().captureRoboImage("SettingsScreen_cartridge_tag.png")
    }

    @Test
    fun `screenshot a written tag while Android blocks tags`() {
        showPage(SettingsPage.CartridgeTag, CartridgeNfcUi(NfcState.Blocked, TagWriteResult.Written))
        compose.onRoot().captureRoboImage("SettingsScreen_cartridge_tag_blocked.png")
    }

    @Test
    @Config(qualifiers = "+de")
    fun `screenshot the editor's NFC tag in German, off, with a tag`() {
        showPage(SettingsPage.CartridgeEditor, CartridgeNfcUi(NfcState.Off), work.copy(nfcTag = true))
        compose.onNodeWithText("► Kassette löschen").performScrollTo()
        compose.onRoot().captureRoboImage("Settings_de_cartridge_nfc.png")
    }

    @Test
    @Config(qualifiers = "+de")
    fun `screenshot a tag that couldn't be written, in German`() {
        showPage(SettingsPage.CartridgeTag, CartridgeNfcUi(NfcState.On, TagWriteResult.Unsupported))
        compose.onRoot().captureRoboImage("Settings_de_cartridge_tag_unsupported.png")
    }

    private companion object {
        const val ALLOW = "android.nfc.action.CHANGE_TAG_INTENT_PREFERENCE"
    }
}
