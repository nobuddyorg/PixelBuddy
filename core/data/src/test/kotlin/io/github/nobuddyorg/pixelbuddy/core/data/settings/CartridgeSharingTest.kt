package io.github.nobuddyorg.pixelbuddy.core.data.settings

import android.content.ComponentName
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Process
import androidx.core.graphics.createBitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppGroup
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import io.github.nobuddyorg.pixelbuddy.core.data.apps.FavoriteGroup
import io.github.nobuddyorg.pixelbuddy.core.data.apps.FavoriteShortcut
import io.github.nobuddyorg.pixelbuddy.core.data.apps.GroupSettings
import io.github.nobuddyorg.pixelbuddy.core.data.apps.LauncherApp
import io.github.nobuddyorg.pixelbuddy.core.data.background.BackgroundStore
import io.github.nobuddyorg.pixelbuddy.core.data.icons.CustomIconStore
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.IconPreset
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A cartridge given to someone else (#336): what goes in the file, and how it arrives on the other phone. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CartridgeSharingTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val maps = AppKey("org.maps", "org.maps.Main", 0)
    private val chat = AppKey("org.chat", "org.chat.Main", 0)
    private val game = AppKey("org.game", "org.game.Main", 0)
    private val diary = AppKey("org.diary", "org.diary.Main", 0)

    private fun app(
        key: AppKey,
        mainProfile: Boolean = true,
    ) = LauncherApp(
        key = key,
        label = key.packageName,
        component = ComponentName(key.packageName, key.activityName),
        user = Process.myUserHandle(),
        isMainProfile = mainProfile,
    )

    private fun png(color: Int): ByteArray =
        ByteArrayOutputStream()
            .also { createBitmap(80, 80).apply { eraseColor(color) }.compress(Bitmap.CompressFormat.PNG, 100, it) }
            .toByteArray()

    private val icons by lazy { CustomIconStore(folder.newFolder()) }
    private val backgrounds by lazy { BackgroundStore(folder.newFolder()) }

    private fun icon(color: Int) =
        (icons.import(ByteArrayInputStream(png(color))) as CustomIconStore.ImportResult.Imported).name

    private fun background(color: Int) =
        (backgrounds.import(ByteArrayInputStream(png(color))) as BackgroundStore.ImportResult.Imported).name

    private val berlin = WeatherPlace("Berlin", latitude = 52.52, longitude = 13.41)

    /** A cartridge with something of every part, personal ones included, and triggers. */
    private fun everything(
        iconImage: String? = null,
        backgroundImage: String? = null,
    ) = Cartridge(
        id = "00000000000000a1",
        name = "Cozy",
        content =
            CartridgeContent(
                apps = CartridgeApps(favorites = listOf(chat, game), hidden = setOf(diary)),
                look = CartridgeLook.of(Appearance(accent = Accent.Cyan, sky = Sky.Night)),
                iconStyle = IconStyleSetting.of(IconPreset.SixteenBit),
                gestures = Gestures(swipeUp = GestureAction.Nothing, searchContacts = true),
                focus = FocusSettings(apps = setOf(game), schedules = listOf(FocusSchedule(start = 1234))),
                limits = CartridgeLimits(TimeLimitSettings(limits = listOf(AppLimit(game, minutes = 47)))),
                rest =
                    CartridgeRest(
                        groups = GroupSettings(listOf(AppGroup("g1", "Family", apps = listOf(chat)))),
                        labels = listOf(AppLabel(chat, "Mum and Dad")),
                        iconOverrides = listOf(IconOverride(chat, image = iconImage)),
                        background = BackgroundPicture(image = backgroundImage, retro = true),
                        weather = WeatherSettings(enabled = true, place = berlin, tapApp = maps),
                        calendar = CalendarSettings(enabled = true, calendars = setOf(424242L)),
                        world = WorldSettings(habits = true),
                        pet = PetSettings(enabled = true, kind = PetKind.Bunny, name = "Pixel"),
                    ),
            ),
        nfcTag = true,
        wifi = listOf("Office 5G"),
        place = CartridgePlace(48.1374, 11.5755, 250),
    )

    private fun settingsWith(cartridge: Cartridge) = Settings(cartridges = CartridgeSettings(list = listOf(cartridge)))

    private fun share(
        settings: Settings,
        items: Set<ShareItem>,
    ): ByteArray =
        ByteArrayOutputStream()
            .also {
                assertTrue(CartridgeArchive.writeShared(settings, "00000000000000a1", items, icons, backgrounds, it))
            }.toByteArray()

    private fun entries(bytes: ByteArray): Map<String, ByteArray> {
        val zip = ZipInputStream(ByteArrayInputStream(bytes))
        return generateSequence { zip.nextEntry }.associate { it.name to zip.readBytes() }
    }

    private suspend fun archive(bytes: ByteArray) =
        assertIs<CartridgeArchive.ReadResult.Read>(CartridgeArchive.read(ByteArrayInputStream(bytes))).archive

    @Test
    fun `the list offers what a cartridge has, the personal parts unticked`() {
        val content = everything(iconImage = "x").content

        assertEquals(ShareItem.entries, CartridgeSharing.available(content))
        assertEquals(
            setOf(ShareItem.Look, ShareItem.Icons, ShareItem.Gestures, ShareItem.World, ShareItem.Pet, ShareItem.Home),
            CartridgeSharing.defaults(content),
        )
        // Only the look: nothing else to offer, nor empty favorites, groups or pictures.
        val look =
            CartridgeContent(look = CartridgeLook(sky = Sky.Night), apps = CartridgeApps(), rest = CartridgeRest())
        assertEquals(
            listOf(ShareItem.Look, ShareItem.World, ShareItem.Pet, ShareItem.Home),
            CartridgeSharing.available(look),
        )
    }

    @Test
    fun `by default the shared file holds the look and nothing personal, nor any trigger`() =
        runTest {
            val cozy = everything(iconImage = icon(Color.MAGENTA), backgroundImage = background(Color.BLUE))
            val settings = settingsWith(cozy)

            val bytes = share(settings, CartridgeSharing.defaults(cozy.content))

            val files = entries(bytes)
            assertEquals(setOf(CartridgeArchive.ENTRY), files.keys, "no pictures of your own")
            val text = files.getValue(CartridgeArchive.ENTRY).decodeToString()
            val personal =
                listOf("org.chat", "org.game", "org.diary", "Family", "Mum and Dad", "Berlin", "\"calendars\":[") +
                    listOf("Office 5G", "48.1374", "11.5755", cozy.id, "nfcTag", "\"searchContacts\":true") +
                    listOf("\"schedules\"", "\"minutes\"")
            for (secret in personal) assertFalse(secret in text, "the file holds $secret")
            // The weather's tap app goes with what home shows, but no app is in the file without its favorites.
            assertTrue("org.maps" in text)
            val read = archive(bytes)
            assertEquals(
                setOf(
                    ShareItem.Favorites,
                    ShareItem.Hidden,
                    ShareItem.Groups,
                    ShareItem.Focus,
                    ShareItem.Limits,
                    ShareItem.Pictures,
                ),
                read.leftOut,
            )
            val content = read.cartridges.single().content
            assertEquals(cozy.content.look, content.look)
            assertEquals(cozy.content.rest?.pet, content.rest?.pet)
            assertNull(content.apps)
            assertNull(content.focus)
            assertNull(content.limits)
            assertTrue(
                content.rest
                    ?.groups
                    ?.groups
                    .isNullOrEmpty(),
            )
            assertEquals("Cozy", read.cartridges.single().name)
        }

    @Test
    fun `what is ticked goes along, its pictures too, and still no trigger or place`() =
        runTest {
            val cozy = everything(iconImage = icon(Color.MAGENTA), backgroundImage = background(Color.BLUE))

            val bytes = share(settingsWith(cozy), ShareItem.entries.toSet())

            val files = entries(bytes)
            assertEquals(3, files.size, "the JSON, the icon and the background: ${files.keys}")
            val text = files.getValue(CartridgeArchive.ENTRY).decodeToString()
            for (shared in listOf("org.chat", "org.diary", "Family", "Mum and Dad", "\"schedules\"", "\"minutes\"")) {
                assertTrue(shared in text, "the file lacks $shared")
            }
            for (secret in listOf("Berlin", "\"calendars\":[", "Office 5G", "48.1374", "\"searchContacts\":true")) {
                assertFalse(secret in text, "the file holds $secret")
            }
            assertEquals(emptySet(), archive(bytes).leftOut)
        }

    @Test
    fun `nothing ticked of a part leaves it out, so it changes nothing on the other phone`() =
        runTest {
            val cozy = everything()

            val bytes = share(settingsWith(cozy), setOf(ShareItem.Icons))

            val content = archive(bytes).cartridges.single().content
            assertEquals(setOf(CartridgePart.Icons), content.parts)
        }

    @Test
    fun `added on another phone, what was left out is that phone's own, and its apps are its own`() =
        runTest {
            val cozy = everything()
            val bytes = share(settingsWith(cozy), CartridgeSharing.defaults(cozy.content) + ShareItem.Hidden)
            val shortcut = FavoriteShortcut(maps, "home", "Home", position = 1)
            val friendGroups = GroupSettings(listOf(AppGroup("f1", "Friends", apps = listOf(maps))))
            val friend =
                Settings(
                    favorites = listOf(maps),
                    favoriteShortcuts = listOf(shortcut),
                    groups = friendGroups,
                    weather =
                        WeatherSettings(
                            enabled = false,
                            place = WeatherPlace("Lima", latitude = -12.05, longitude = -77.04),
                        ),
                    calendar = CalendarSettings(calendars = setOf(7L)),
                    gestures = Gestures(searchContacts = false),
                    waitingApps = setOf(game),
                )
            val archive = archive(bytes)
            val installed = listOf(app(maps), app(diary))

            val shared = archive.cartridges.single()
            val whole =
                CartridgeSharing.complete(
                    shared.content,
                    assertNotNull(archive.leftOut),
                    CartridgeSharing.own(friend),
                    installed,
                )
            val after = CartridgeArchive.added(friend, listOf(shared.copy(content = whole)), fromSomeoneElse = true)

            val added = after.cartridges.list.single()
            assertEquals("Cozy", added.name)
            assertTrue(!added.nfcTag && added.wifi.isEmpty() && added.place == null)
            val content = added.content
            assertEquals(cozy.content.look, content.look)
            assertEquals(cozy.content.iconStyle, content.iconStyle)
            // Their hidden app, which this phone has; this phone's favorites and their shortcut.
            assertEquals(CartridgeApps(listOf(maps), setOf(diary), listOf(shortcut)), content.apps)
            val rest = assertNotNull(content.rest)
            assertEquals(friendGroups, rest.groups)
            assertEquals(cozy.content.rest?.pet, rest.pet)
            assertEquals(cozy.content.rest?.world, rest.world)
            // What their home shows, where this phone's weather and calendars are.
            assertEquals(true, rest.weather.enabled)
            assertEquals("Lima", rest.weather.place?.name)
            assertEquals(maps, rest.weather.tapApp)
            assertEquals(setOf(7L), rest.calendar.calendars)
            assertEquals(false, content.gestures?.searchContacts)
            assertNull(content.focus)
            assertNull(content.limits)
            // Nothing waits for an install: this phone's own wait as they did.
            assertEquals(setOf(game), after.waitingApps)
            assertEquals(friend.copy(cartridges = after.cartridges), after)
        }

    @Test
    fun `apps match by package name, and the ones the other phone doesn't have are skipped quietly`() {
        val chatHere = AppKey("org.chat", "org.chat.ui.Launcher", 10)
        val chatClone = AppKey("org.chat", "org.chat.ui.Launcher", 11)
        val chatOther = AppKey("org.chat", "org.chat.Other", 0)
        val content =
            CartridgeContent(
                apps = CartridgeApps(favorites = listOf(chat, game, chatOther, maps)),
                focus = FocusSettings(apps = setOf(game, chat)),
                rest = CartridgeRest(labels = listOf(AppLabel(chat, "Talk"), AppLabel(chatOther, "Talk 2"))),
            )
        val installed = listOf(app(chatClone, mainProfile = false), app(chatHere), app(maps))

        val matched = CartridgeSharing.matched(content, CartridgeContent(), installed)

        // Both of the chat's activities are this phone's chat, once; the game isn't here and is gone.
        assertEquals(CartridgeApps(favorites = listOf(chatHere, maps)), matched.apps)
        assertEquals(setOf(chatHere), matched.focus?.apps)
        assertEquals(listOf(AppLabel(chatHere, "Talk")), matched.rest?.labels)
    }

    @Test
    fun `this phone's own apps stay as they are, also two shortcuts of one app`() {
        val first = FavoriteShortcut(maps, "home", "Home", position = 0)
        val second = FavoriteShortcut(maps, "work", "Work", position = 1)
        val own = CartridgeContent(apps = CartridgeApps(listOf(maps), shortcuts = listOf(first, second)))
        val content = CartridgeContent(apps = CartridgeApps(hidden = setOf(chat)))

        val whole = CartridgeSharing.complete(content, setOf(ShareItem.Favorites), own, listOf(app(chat)))

        assertEquals(CartridgeApps(listOf(maps), setOf(chat), listOf(first, second)), whole.apps)
    }

    @Test
    fun `what a file brings, for its preview`() {
        val content = everything().content

        assertEquals(ShareItem.entries, CartridgeSharing.brings(content, emptySet()))
        assertEquals(
            listOf(ShareItem.Look, ShareItem.Icons, ShareItem.Gestures, ShareItem.Pet),
            CartridgeSharing.brings(
                content,
                setOf(ShareItem.World, ShareItem.Home) + ShareItem.entries.filter { it.personal },
            ),
        )
    }

    @Test
    fun `a file's leftOut that isn't a list of names reads as a file of your own, unknown names are skipped`() =
        runTest {
            fun zip(json: String) =
                ByteArrayOutputStream()
                    .also { out ->
                        ZipOutputStream(out).use { zip ->
                            zip.putNextEntry(ZipEntry(CartridgeArchive.ENTRY))
                            zip.write(json.encodeToByteArray())
                            zip.closeEntry()
                        }
                    }.toByteArray()
            val cartridge = """"cartridges":[{"name":"A","content":{"look":{"sky":"Night"}}}]"""

            assertNull(archive(zip("""{"type":"pixelbuddy-cartridges",$cartridge,"leftOut":"Favorites"}""")).leftOut)
            assertNull(archive(zip("""{"type":"pixelbuddy-cartridges",$cartridge}""")).leftOut)
            assertEquals(
                setOf(ShareItem.Groups),
                archive(
                    zip("""{"type":"pixelbuddy-cartridges",$cartridge,"leftOut":["Groups","Rockets",3]}"""),
                ).leftOut,
            )
        }

    @Test
    fun `the cartridge in the slot is shared as home has it now`() =
        runTest {
            val cozy = everything()
            val settings =
                settingsWith(cozy).copy(
                    appearance = Appearance(accent = Accent.Pink),
                    cartridges =
                        CartridgeSettings(
                            list = listOf(cozy),
                            loaded = cozy.id,
                            applied = setOf(CartridgePart.Look.name),
                        ),
                )

            val content = archive(share(settings, setOf(ShareItem.Look))).cartridges.single().content

            assertEquals(Accent.Pink, content.look?.appearance?.accent)
        }

    @Test
    fun `groups among the favorites go along only with the favorites and the groups (#91)`() {
        val cartridge = everything().content
        val favorites = listOf(FavoriteGroup("g1", 0), FavoriteGroup(null, 3))
        val content = cartridge.copy(apps = cartridge.apps?.copy(groups = favorites))

        fun shared(vararg items: ShareItem) = CartridgeSharing.only(content, items.toSet()).apps?.groups

        assertEquals(favorites, shared(ShareItem.Favorites, ShareItem.Groups))
        assertEquals(emptyList(), shared(ShareItem.Favorites))
        assertEquals(emptyList(), shared(ShareItem.Groups, ShareItem.Hidden))
    }
}
