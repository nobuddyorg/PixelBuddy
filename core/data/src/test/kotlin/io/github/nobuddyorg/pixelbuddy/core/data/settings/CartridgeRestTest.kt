package io.github.nobuddyorg.pixelbuddy.core.data.settings

import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppGroup
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import io.github.nobuddyorg.pixelbuddy.core.data.apps.FavoriteGroup
import io.github.nobuddyorg.pixelbuddy.core.data.apps.GroupSettings
import io.github.nobuddyorg.pixelbuddy.core.data.cartridges.CartridgeSwitch
import io.github.nobuddyorg.pixelbuddy.core.data.icons.IconLayer
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.IconPreset
import org.junit.Test
import java.lang.reflect.Modifier
import java.time.Instant
import java.time.ZoneOffset
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** A cartridge with every part holds the complete state (#102); [CartridgePart.Rest] is what the others leave. */
class CartridgeRestTest {
    private fun key(name: String) = AppKey("pkg.$name", "pkg.$name.Main", 0)

    private val maps = key("maps")
    private val chat = key("chat")
    private val game = key("game")

    private val now = Instant.parse("2026-11-30T10:00:00Z")
    private val zone = ZoneOffset.UTC

    private val all = CartridgePart.entries.toSet()

    /** Every setting a cartridge can hold away from its default; the widget that was added is this phone's. */
    private val mine =
        Settings(
            favorites = listOf(maps, chat),
            hidden = setOf(game),
            groups = GroupSettings(listOf(AppGroup("g1", "Games", apps = listOf(game))), appsInList = true),
            appearance =
                Appearance(
                    accent = Accent.Cyan,
                    sky = Sky.Forest,
                    font = AppFont.Phone,
                    wallpaperSync = WallpaperSync.Home,
                    background = BackgroundPicture(image = "a".repeat(64), dimPercent = 50, retro = true),
                    advanced = AdvancedLook(cartridgeGapTopDp = 4),
                ),
            iconStyle = IconStyleSetting(IconPreset.entries.last().name),
            iconOverrides = listOf(IconOverride(maps, layer = IconLayer.Foreground, image = "b".repeat(64))),
            labels = listOf(AppLabel(chat, "Talk")),
            weather =
                WeatherSettings(
                    enabled = true,
                    unit = TemperatureUnit.Celsius,
                    place = WeatherPlace("Berlin", latitude = 52.5, longitude = 13.4),
                    tapApp = maps,
                ),
            gestures = Gestures(doubleTap = GestureAction.Lock, tripleTap = GestureAction.Cartridges),
            notifications =
                NotificationSettings(dots = true, media = true, ignoreSilent = true, mediaLook = MediaLook(artDp = 64)),
            calendar = CalendarSettings(enabled = true, allDay = true),
            widget = WidgetSettings(id = 7, below = true, heightDp = 120),
            launchPause = LaunchPauseSettings(apps = setOf(game)),
            timeLimits = TimeLimitSettings(enabled = true, limits = listOf(AppLimit(game, 15))),
            focus = FocusSettings(apps = setOf(chat), behavior = FocusBehavior.Hide),
            world = WorldSettings(enabled = false, details = true),
            pet = PetSettings(enabled = true, skin = PetSkin.Plum, name = "Pip"),
            favoriteGroups = listOf(FavoriteGroup(null, 0)),
        )

    @Test
    fun `with every part a cartridge brings the complete state, the widget that was added stays`() {
        val phone = Settings(widget = WidgetSettings(id = 3))

        val applied = CartridgeContent.of(mine, all).applyTo(phone)

        assertEquals(mine.copy(widget = mine.widget.copy(id = 3)), applied)
    }

    @Test
    fun `every setting belongs to a part, or to the phone`() {
        // A new setting has to go in a part (most likely the rest) or here, with the reason it stays.
        val byParts =
            setOf(
                "favorites",
                // With the favorites, in the apps part (#265).
                "favoriteShortcuts",
                // Likewise the groups among them (#91).
                "favoriteGroups",
                "hidden",
                "groups",
                "appearance",
                "iconStyle",
                "iconOverrides",
                "labels",
                "weather",
                "gestures",
                "notifications",
                "calendar",
                "widget",
                "launchPause",
                "timeLimits",
                "focus",
                "world",
                "pet",
            )
        // The file's version, the cartridges themselves, where the first start is and apps waiting for an import.
        val phone = setOf("version", "cartridges", "setup", "waitingApps")
        val fields =
            Settings::class.java.declaredFields
                .filterNot { Modifier.isStatic(it.modifiers) }
                .mapTo(HashSet()) { it.name }

        assertEquals(byParts + phone, fields)
    }

    @Test
    fun `the rest switches in and out like the other parts`() {
        val id = "00000000000000c3"
        val made = CartridgeSwitch.create(mine, id, "All", all, now, zone)
        // Changed while it is in: kept in it.
        val changed = made.copy(pet = made.pet.copy(name = "Rex"), labels = emptyList())

        val out = CartridgeSwitch.eject(changed, now, zone)

        assertEquals(mine, out.copy(cartridges = CartridgeSettings()))
        val rest =
            out.cartridges
                .cartridge(id)
                ?.content
                ?.rest
        assertEquals("Rex", rest?.pet?.name)
        assertEquals(emptyList(), rest?.labels)
    }

    @Test
    fun `pictures a cartridge uses are kept, renamed on import and never exported`() {
        val content = CartridgeContent.of(mine, all)
        val cartridges = CartridgeSettings(list = listOf(Cartridge("00000000000000c3", "All", content)))

        assertEquals(setOf("a".repeat(64)), cartridges.backgroundImages)
        assertEquals(setOf("b".repeat(64)), cartridges.iconImages)
        assertEquals(setOf("b".repeat(64)), Settings(cartridges = cartridges).iconImages)

        val renamed = cartridges.withIconImages { if (it == "b".repeat(64)) "c".repeat(64) else null }
        assertEquals(setOf("c".repeat(64)), renamed.iconImages)

        val exported = cartridges.withoutBackgroundPictures()
        assertEquals(emptySet(), exported.backgroundImages)
        assertEquals(
            50,
            exported.list
                .single()
                .content.rest
                ?.background
                ?.dimPercent,
        )
    }

    @Test
    fun `apps uninstalled leave the rest too`() {
        val rest = CartridgeRest.of(mine)

        val left = rest.withoutApps(setOf(maps, game))

        assertEquals(setOf(maps, chat, game), rest.appKeys)
        assertEquals(setOf(chat), left.appKeys)
        assertNull(left.weather.tapApp)
    }

    @Test
    fun `the media controls' look stays with the look`() {
        val rest = CartridgeRest.of(mine)

        assertEquals(MediaLook(), rest.notifications.mediaLook)
        assertEquals(MediaLook(artDp = 64), rest.applyTo(mine).notifications.mediaLook)
    }
}
