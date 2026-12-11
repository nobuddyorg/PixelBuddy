package io.github.nobuddyorg.pixelbuddy

import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.os.Process
import android.os.UserManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppGroup
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import io.github.nobuddyorg.pixelbuddy.core.data.apps.GroupIcon
import io.github.nobuddyorg.pixelbuddy.core.data.apps.GroupSettings
import io.github.nobuddyorg.pixelbuddy.core.data.cartridges.CartridgeSwitch
import io.github.nobuddyorg.pixelbuddy.core.data.settings.AppLabel
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Appearance
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Cartridge
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeContent
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.GestureAction
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Gestures
import io.github.nobuddyorg.pixelbuddy.core.data.settings.LastAppPlacement
import io.github.nobuddyorg.pixelbuddy.core.data.settings.PetSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.SetupStep
import io.github.nobuddyorg.pixelbuddy.core.data.settings.WorldSettings
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.time.ZoneId
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Not a test: stores settings with nearly everything on for the monkey test's first pass (#295, scripts/monkey.sh),
 * like `HomeFlowsTest`'s "everything on" profile on the emulator's own apps, and leaves them there. Only runs when
 * asked (`am instrument -e monkey seed`), so the emulator tests skip it and keep their own settings.
 *
 * Every gesture does something inside PixelBuddy or opens an app; swipe left opens one, as on the phone the rail
 * broke on in v1.15.0. Swipe down shows the list of all apps instead of the notification shade, and the long press the
 * settings instead of locking: the monkey would go on tapping in the shade or in Android's accessibility settings.
 * The rail shows only letters with apps and only while touched, a group, a renamed and a hidden app, the pet and a
 * cartridge in its slot, with other favorites than the usual ones.
 */
@RunWith(AndroidJUnit4::class)
class MonkeySeed {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val pkg = context.packageName

    @Test
    fun seedEverythingOn() {
        assumeTrue(
            "Only seeds for the monkey test, on request",
            InstrumentationRegistry.getArguments().getString(ARGUMENT) == SEED,
        )
        val apps =
            context
                .getSystemService(LauncherApps::class.java)
                .getActivityList(null, Process.myUserHandle())
                .filter { it.componentName.packageName != pkg }
                .sortedBy { it.label.toString() }
                .map(::keyOf)
                .distinct()
        assertTrue(apps.size >= MIN_APPS, "fewer than $MIN_APPS apps on this image: $apps")
        val settingsApp = apps.firstOrNull { it.packageName == SETTINGS_APP } ?: apps.last()

        val usual = everythingOn(apps, settingsApp)
        // The cartridge has the favorites the other way round: putting it in changes home, taking it out too.
        val cartridge =
            Cartridge(
                id = Cartridge.newId(),
                name = CARTRIDGE,
                content = CartridgeContent.of(usual.copy(favorites = usual.favorites.reversed()), CARTRIDGE_PARTS),
            )
        val seeded =
            CartridgeSwitch.insert(
                usual.copy(cartridges = CartridgeSettings(list = listOf(cartridge))),
                cartridge.id,
                Instant.now(),
                ZoneId.systemDefault(),
            )

        val store = context.appContainer.settings
        runBlocking {
            store.update { seeded }
            val stored = store.settings.first()
            assertEquals(cartridge.id, stored.cartridges.loaded, "the cartridge isn't in its slot")
            assertEquals(SetupStep.Done, stored.setup)
        }
    }

    /** The settings "everything on" in `HomeFlowProfiles.kt` has, with [apps] of this emulator. */
    private fun everythingOn(
        apps: List<AppKey>,
        settingsApp: AppKey,
    ): Settings {
        val others = apps - settingsApp
        val favorites = others.take(FAVORITES)
        val rest = others.drop(FAVORITES)
        return Settings(
            favorites = favorites,
            hidden = setOfNotNull(rest.lastOrNull()),
            groups =
                GroupSettings(
                    listOf(AppGroup(GROUP_ID, GROUP, GroupIcon.Tools, rest.dropLast(1).take(GROUP_APPS))),
                ),
            labels = listOf(AppLabel(favorites.first(), RENAMED)),
            gestures =
                Gestures(
                    swipeUp = GestureAction.Search,
                    swipeDown = GestureAction.AllApps,
                    longPress = GestureAction.Settings,
                    doubleTap = GestureAction.App,
                    tripleTap = GestureAction.Cartridges,
                    swipeLeft = GestureAction.App,
                    swipeRight = GestureAction.Settings,
                    searchButton = false,
                    doubleTapApp = favorites.last(),
                    swipeLeftApp = settingsApp,
                ),
            appearance =
                Appearance(
                    railOnlyWhileTouched = true,
                    railOnlyLettersWithApps = true,
                    lastApp = LastAppPlacement.Top,
                ),
            world = WorldSettings(enabled = true),
            pet = PetSettings(enabled = true, name = PET),
            setup = SetupStep.Done,
        )
    }

    private fun keyOf(app: LauncherActivityInfo): AppKey {
        val serial = context.getSystemService(UserManager::class.java).getSerialNumberForUser(app.user)
        return AppKey(app.componentName.packageName, app.componentName.className, serial)
    }

    private companion object {
        /** `-e monkey seed`: the instrumentation argument scripts/monkey.sh passes. */
        const val ARGUMENT = "monkey"
        const val SEED = "seed"
        const val SETTINGS_APP = "com.android.settings"

        /** Favorites, then a group and a hidden app from the apps left: the AOSP image has about ten. */
        const val MIN_APPS = 6
        const val FAVORITES = 4
        const val GROUP_APPS = 3
        const val GROUP_ID = "monkey-group"
        const val GROUP = "Tools"
        const val RENAMED = "Zebra Notes"
        const val PET = "Pixi"
        const val CARTRIDGE = "Monkey"
        val CARTRIDGE_PARTS = CartridgeSwitch.NEW_PARTS
    }
}
