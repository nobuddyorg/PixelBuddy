package io.github.nobuddyorg.pixelbuddy.feature.settings

import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.util.Xml
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.nobuddyorg.pixelbuddy.core.data.crash.CrashReportStore
import io.github.nobuddyorg.pixelbuddy.core.data.icons.CustomIconStore
import io.github.nobuddyorg.pixelbuddy.core.data.icons.IconPack
import io.github.nobuddyorg.pixelbuddy.core.data.icons.IconPackHost
import io.github.nobuddyorg.pixelbuddy.core.data.icons.IconPackSource
import io.github.nobuddyorg.pixelbuddy.core.data.settings.IconStyleSetting
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.IconPreset
import io.github.nobuddyorg.pixelbuddy.core.testing.launcherApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** Icon packs in the icon editor (#267): one for all icons, or one of a pack's icons for a single app. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-420dpi")
class IconPackEditorTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val folder = TemporaryFolder()

    /** One installed pack, or more, with an icon for Maps and one more, as plain colours; [OTHER_PACK] has its own. */
    private class FakePacks(
        var installed: List<IconPack> = listOf(IconPack(PACK, "Pixel pack")),
    ) : IconPackHost {
        override fun packs() = installed

        override fun version(pack: String): Long? = 1L.takeIf { installed.any { it.packageName == pack } }

        override fun <T> readXml(
            pack: String,
            name: String,
            read: (XmlPullParser) -> T,
        ): T? {
            if (name != "appfilter") return null
            val prefix = if (pack == OTHER_PACK) "other_" else ""
            val xml =
                """
                <resources>
                    <item component="ComponentInfo{pkg.maps/pkg.maps.Main}" drawable="${prefix}maps_icon" />
                    <item component="ComponentInfo{pkg.camera/pkg.camera.Main}" drawable="${prefix}camera_icon" />
                </resources>
                """.trimIndent()
            return read(Xml.newPullParser().apply { setInput(StringReader(xml)) })
        }

        override fun drawable(
            pack: String,
            name: String,
            densityDpi: Int,
        ): Drawable? =
            when (name) {
                "maps_icon" -> ColorDrawable(Color.GREEN)
                "camera_icon" -> ColorDrawable(Color.MAGENTA)
                else -> null
            }
    }

    private val host = FakePacks()
    private val apps = listOf("Maps", "Camera").map(::launcherApp)
    private val maps = apps.first()
    private val settings = MutableStateFlow(Settings())
    private val images by lazy { CustomIconStore(folder.newFolder("images")) }

    private fun showSettings() {
        compose.setContent {
            SettingsRoute(
                store = CrashReportStore(folder.newFolder("crashes")),
                appVersion = "1.2.3",
                settings = settings,
                onUpdate = { change -> settings.value = change(settings.value) },
                apps = flowOf(apps),
                customIcons = images,
                iconPacks = IconPackSource(host),
                ioDispatcher = Dispatchers.Unconfined,
            )
        }
    }

    /** The pack chips sit in a sideways row at the end of the editor: scroll the editor down to them first. */
    private fun packChip(text: String): SemanticsNodeInteraction {
        compose.onNodeWithText("Icons from an installed icon pack", substring = true).performScrollTo()
        return compose.onNodeWithText(text).performScrollTo()
    }

    private fun showEditor() {
        showSettings()
        compose.onNodeWithText("App icons").performScrollTo().performClick()
        compose.onNodeWithText("Style of all icons").performClick()
    }

    @Test
    fun `installed packs are listed, and the one chosen stays with another preset`() {
        showEditor()
        compose.onNodeWithText("None").performScrollTo().assertIsSelected()

        packChip("Pixel pack").performClick()
        compose.onNodeWithText("Pixel pack").assertIsSelected()
        // Back up to the presets: they sit in a sideways row near the top.
        compose.onNodeWithText(PRESETS).performScrollTo()
        compose.onNodeWithContentDescription("8-bit").performScrollTo().performClick()
        compose.onNodeWithText("► Apply").performClick()

        assertEquals(IconStyleSetting.of(IconPreset.EightBit).copy(iconPack = PACK), settings.value.iconStyle)
        compose.onNodeWithText("Pixel pack").assertIsSelected()
    }

    @Test
    fun `none stands for the apps' own icons again`() {
        settings.value = Settings(iconStyle = IconStyleSetting(iconPack = PACK))
        showEditor()

        packChip("None").performClick()
        compose.onNodeWithText("► Apply").performClick()

        assertNull(settings.value.iconStyle.iconPack)
    }

    @Test
    fun `a chosen pack that is gone stays listed as not installed`() {
        host.installed = emptyList()
        settings.value = Settings(iconStyle = IconStyleSetting(iconPack = PACK))
        showEditor()

        compose.onNodeWithText("$PACK (not installed)").performScrollTo().assertIsSelected()
    }

    @Test
    fun `without a pack the editor says how to get one`() {
        host.installed = emptyList()
        showEditor()

        compose.onNodeWithText("No icon pack installed", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("None").assertDoesNotExist()
    }

    @Test
    fun `an icon picked from a pack is kept like a picture of the app's own`() {
        showSettings()
        compose.onNodeWithText("App icons").performScrollTo().performClick()
        compose.onNodeWithText("Maps").performScrollTo().performClick()

        compose.onNodeWithText("► Pick from an icon pack").performScrollTo().performClick()
        compose.onNodeWithText("The pack's icon for this app comes first", substring = true).assertIsDisplayed()
        compose.onNodeWithContentDescription("maps icon").performClick()
        compose.onNodeWithText("► Apply").performClick()

        val image = assertNotNull(settings.value.iconOverrideFor(maps.key)?.image)
        assertNotNull(images.bytes(image), "stored like an imported picture")
    }

    @Test
    fun `another pack shows none of the icons of the one before while its own are read`() {
        val slowIo = StandardTestDispatcher()
        val packs = listOf(IconPack(PACK, "Pixel pack"), IconPack(OTHER_PACK, "Other pack"))
        host.installed = packs
        var pack by mutableStateOf(PACK)
        val picked = mutableListOf<Pair<String, String>>()
        val source = IconPackSource(host)
        compose.setContent {
            IconPackPicker(
                appLabel = "Maps",
                component = maps.component,
                packs = packs,
                pack = pack,
                source = source,
                onPack = { pack = it },
                onPick = { from, icon -> picked += from to icon },
                onBack = {},
                ioDispatcher = slowIo,
            )
        }
        compose.waitForIdle()
        slowIo.scheduler.advanceUntilIdle()
        compose.onNodeWithContentDescription("maps icon").assertIsDisplayed()

        compose.onNodeWithText("Other pack").performClick()
        compose.waitForIdle()
        compose.onNodeWithContentDescription("maps icon").assertDoesNotExist()

        slowIo.scheduler.advanceUntilIdle()
        compose.onNodeWithContentDescription("other maps icon").performClick()
        assertEquals(listOf(OTHER_PACK to "other_maps_icon"), picked)
    }

    @Test
    fun `screenshot the icons of a pack to pick from`() {
        showSettings()
        compose.onNodeWithText("App icons").performScrollTo().performClick()
        compose.onNodeWithText("Maps").performScrollTo().performClick()
        compose.onNodeWithText("► Pick from an icon pack").performScrollTo().performClick()

        compose.onRoot().captureRoboImage("IconPackPicker.png")
    }

    private companion object {
        const val PACK = "org.example.pack"
        const val OTHER_PACK = "org.example.other"
        const val PRESETS = "PRESETS"
    }
}
