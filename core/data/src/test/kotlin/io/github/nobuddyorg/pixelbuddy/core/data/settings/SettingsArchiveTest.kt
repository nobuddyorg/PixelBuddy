package io.github.nobuddyorg.pixelbuddy.core.data.settings

import android.graphics.Bitmap
import android.graphics.Color
import androidx.core.graphics.createBitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppGroup
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import io.github.nobuddyorg.pixelbuddy.core.data.apps.FavoriteShortcut
import io.github.nobuddyorg.pixelbuddy.core.data.apps.GroupIcon
import io.github.nobuddyorg.pixelbuddy.core.data.apps.GroupPlacement
import io.github.nobuddyorg.pixelbuddy.core.data.cartridges.CartridgeSwitch
import io.github.nobuddyorg.pixelbuddy.core.data.icons.CustomIconStore
import io.github.nobuddyorg.pixelbuddy.core.data.icons.IconLayer
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.IconPreset
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.jsonObject
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.time.Instant
import java.time.ZoneOffset
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SettingsArchiveTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val maps = AppKey("org.maps", "org.maps.Main", 0)
    private val bahn = AppKey("org.bahn", "org.bahn.Main", 0)
    private val clock = AppKey("org.clock", "org.clock.Main", 0)

    private fun pictureStore(): Pair<CustomIconStore, String> {
        val store = CustomIconStore(folder.newFolder())
        val png = ByteArrayInputStream(png(80, 80))
        val name = (store.import(png) as CustomIconStore.ImportResult.Imported).name
        return store to name
    }

    private fun png(
        width: Int,
        height: Int,
    ): ByteArray {
        val bitmap = createBitmap(width, height).apply { eraseColor(Color.MAGENTA) }
        return ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
    }

    private fun zip(vararg entries: Pair<String, ByteArray>): ByteArray =
        ByteArrayOutputStream()
            .also { out ->
                ZipOutputStream(out).use { zip ->
                    entries.forEach { (name, bytes) ->
                        zip.putNextEntry(ZipEntry(name))
                        zip.write(bytes)
                        zip.closeEntry()
                    }
                }
            }.toByteArray()

    private suspend fun read(bytes: ByteArray) = SettingsArchive.read(ByteArrayInputStream(bytes))

    private suspend fun refusal(bytes: ByteArray) = assertIs<SettingsArchive.ReadResult.Refused>(read(bytes)).problem

    @Test
    fun `settings and their pictures survive a round trip to another phone`() =
        runTest {
            val (store, picture) = pictureStore()
            val settings =
                Settings(
                    favorites = listOf(maps, bahn),
                    hidden = setOf(AppKey("org.bloat", "org.bloat.Main", 0)),
                    appearance =
                        Appearance(
                            accent = Accent.Green,
                            sky = Sky.Night,
                            clockFormat = ClockFormat.TwelveHour,
                            movingSky =
                                MovingSkySettings(
                                    MovingSkyMode.Lively,
                                    MovingSkySpeed.Slow,
                                    clouds = false,
                                    ufo = false,
                                ),
                        ),
                    iconStyle = IconStyleSetting.of(IconPreset.Pocket).edited { it.copy(grid = 32) },
                    gestures =
                        Gestures(swipeUp = GestureAction.Nothing).with(Gesture.SwipeLeft, GestureAction.App, clock),
                    weather =
                        WeatherSettings(
                            enabled = true,
                            place = WeatherPlace("Berlin", latitude = 52.5, longitude = 13.4),
                        ),
                    setup = SetupStep.Done,
                ).withIconOverride(maps, IconChoice(IconStyleSetting.of(IconPreset.Neon), image = picture))
                    .withIconOverride(bahn, IconChoice(layer = IconLayer.Monochrome))
                    .withLabel(AppKey("org.renamed", "org.renamed.Main", 0), "Trains")
                    .withLaunchPause(AppKey("org.feed", "org.feed.Main", 0), on = true)
                    .withTimeLimit(AppKey("org.game", "org.game.Main", 0), 45)
                    .let { it.copy(timeLimits = it.timeLimits.copy(enabled = true, atLimit = LimitAction.Mark)) }
                    .copy(focus = FocusSettings(apps = setOf(AppKey("org.chat", "org.chat.Main", 0))))
                    .withGroups { groups ->
                        val chess = AppKey("org.chess", "org.chess.Main", 0)
                        val games = AppGroup("games", "Spiele", GroupIcon.Games, listOf(chess))
                        groups.withGroup(games).copy(placement = GroupPlacement.Sorted, appsInList = true)
                    }
                    // The pixel world's choices travel like any other (#101); what it read of the day never does.
                    .copy(world = WorldSettings(habits = true, goalMinutes = 60, details = true))
                    // So does the pixel pet, with its colour and name (#94).
                    .copy(pet = PetSettings(enabled = true, skin = PetSkin.Snow, name = "Pixel"))
            val file = ByteArrayOutputStream().also { SettingsArchive.write(settings, store, it) }.toByteArray()

            val archive = assertIs<SettingsArchive.ReadResult.Read>(read(file)).archive
            val newPhone = CustomIconStore(folder.newFolder())
            val restored = SettingsArchive.restore(archive, Settings(setup = SetupStep.Favorites), newPhone)

            assertEquals(settings.copy(setup = SetupStep.Favorites, waitingApps = settings.appKeys), restored)
            // A renamed app that isn't installed yet keeps its name until it is (#99).
            assertTrue(AppKey("org.renamed", "org.renamed.Main", 0) in restored.waitingApps)
            // The app a gesture opens (#96) waits for its install like the favorites.
            assertTrue(clock in restored.waitingApps)
            // So does an app with a pause before it opens (#98).
            assertTrue(AppKey("org.feed", "org.feed.Main", 0) in restored.waitingApps)
            // And one with a daily limit (#97).
            assertTrue(AppKey("org.game", "org.game.Main", 0) in restored.waitingApps)
            // And one that pauses during a focus (#95).
            assertTrue(AppKey("org.chat", "org.chat.Main", 0) in restored.waitingApps)
            // And one in a group (#91), which comes along with its symbol and where the groups show.
            assertTrue(AppKey("org.chess", "org.chess.Main", 0) in restored.waitingApps)
            assertEquals(settings.groups, restored.groups)
            assertEquals(80 / 80 * 32, newPhone.load(restored.iconOverrideFor(maps)!!.image!!, 32)!!.width)
        }

    @Test
    fun `a file from before versions were written still reads`() =
        runTest {
            val old = """{"favorites":[{"packageName":"org.maps","activityName":"org.maps.Main","userSerial":0}]}"""

            val archive =
                assertIs<SettingsArchive.ReadResult.Read>(
                    read(
                        zip(SettingsArchive.SETTINGS_ENTRY to old.encodeToByteArray()),
                    ),
                ).archive

            assertEquals(listOf(maps), archive.settings.favorites)
        }

    @Test
    fun `the world of the day and its worlds survive an export and an import (#329)`() =
        runTest {
            val store = CustomIconStore(folder.newFolder())
            val appearance =
                Appearance(
                    backdrop = Backdrop.Desert,
                    backdropOfTheDay = true,
                    backdropsLeftOut = listOf("Space", "NoirCity"),
                )
            val file =
                ByteArrayOutputStream()
                    .also { SettingsArchive.write(Settings(appearance = appearance), store, it) }
                    .toByteArray()

            val archive = assertIs<SettingsArchive.ReadResult.Read>(read(file)).archive
            val restored = SettingsArchive.restore(archive, Settings(), CustomIconStore(folder.newFolder()))

            assertEquals(appearance, restored.appearance)
        }

    @Test
    fun `the background's strength survives an export and an import (#346)`() =
        runTest {
            val store = CustomIconStore(folder.newFolder())
            val appearance = Appearance(backgroundStrength = 35, backdrop = Backdrop.Forest)
            val file =
                ByteArrayOutputStream()
                    .also { SettingsArchive.write(Settings(appearance = appearance), store, it) }
                    .toByteArray()

            val archive = assertIs<SettingsArchive.ReadResult.Read>(read(file)).archive
            val restored = SettingsArchive.restore(archive, Settings(), CustomIconStore(folder.newFolder()))

            assertEquals(appearance, restored.appearance)
            assertEquals(0.35f, restored.appearance.backgroundShare, 0.001f)
        }

    @Test
    fun `a gesture that shows a surprise survives an export and an import (#332)`() =
        runTest {
            val store = CustomIconStore(folder.newFolder())
            val gestures = Gestures(doubleTap = GestureAction.Surprise, swipeLeft = GestureAction.Surprise)
            val file =
                ByteArrayOutputStream()
                    .also { SettingsArchive.write(Settings(gestures = gestures), store, it) }
                    .toByteArray()

            val archive = assertIs<SettingsArchive.ReadResult.Read>(read(file)).archive
            val restored = SettingsArchive.restore(archive, Settings(), CustomIconStore(folder.newFolder()))

            assertEquals(gestures, restored.gestures)
        }

    @Test
    fun `a favorite twice in a file and in its cartridge is once on home, also with the cartridge in (#226)`() =
        runTest {
            val (images, _) = pictureStore()
            val app = { key: AppKey ->
                """{"packageName":"${key.packageName}","activityName":"${key.activityName}","userSerial":0}"""
            }
            val twice = "[${app(maps)},${app(bahn)},${app(maps)}]"
            val file =
                """{"favorites":$twice,"cartridges":{"list":[{"id":"00000000000000a1","name":"Work",""" +
                    """"content":{"apps":{"favorites":[${app(clock)},${app(clock)}]}}}]}}"""

            val archive =
                assertIs<SettingsArchive.ReadResult.Read>(
                    read(zip(SettingsArchive.SETTINGS_ENTRY to file.encodeToByteArray())),
                ).archive
            val restored = SettingsArchive.restore(archive, Settings(), images)

            assertEquals(listOf(maps, bahn), restored.favorites)
            val withCartridge = CartridgeSwitch.insert(restored, "00000000000000a1", Instant.EPOCH, ZoneOffset.UTC)
            assertEquals("00000000000000a1", withCartridge.cartridges.loaded)
            assertEquals(listOf(clock), withCartridge.favorites)
        }

    @Test
    fun `a file from a newer PixelBuddy is refused`() =
        runTest {
            val newer = """{"version":${SettingsSchema.CURRENT_VERSION + 1},"favorites":[]}"""

            assertEquals(
                SettingsArchive.Problem.NewerVersion,
                refusal(
                    zip(SettingsArchive.SETTINGS_ENTRY to newer.encodeToByteArray()),
                ),
            )
        }

    @Test
    fun `corrupt archives and settings are refused`() =
        runTest {
            assertEquals(SettingsArchive.Problem.NotAnArchive, refusal("not a zip at all".encodeToByteArray()))
            assertEquals(SettingsArchive.Problem.NotAnArchive, refusal(ByteArray(0)))
            val truncated = zip(SettingsArchive.SETTINGS_ENTRY to ByteArray(5000) { 'x'.code.toByte() }).copyOf(60)
            assertEquals(SettingsArchive.Problem.NotAnArchive, refusal(truncated))
            // An entry name that isn't UTF-8, as old Windows tools write them.
            val legacy =
                ByteArrayOutputStream().also { out ->
                    ZipOutputStream(out, Charsets.ISO_8859_1).use { it.putNextEntry(ZipEntry("Grüße.txt")) }
                }
            assertEquals(SettingsArchive.Problem.NotAnArchive, refusal(legacy.toByteArray()))
            assertEquals(SettingsArchive.Problem.NoSettings, refusal(zip("other.txt" to byteArrayOf(1))))
            assertEquals(
                SettingsArchive.Problem.Unreadable,
                refusal(zip(SettingsArchive.SETTINGS_ENTRY to "{not json".encodeToByteArray())),
            )
            assertEquals(
                SettingsArchive.Problem.Unreadable,
                refusal(zip(SettingsArchive.SETTINGS_ENTRY to "[1,2]".encodeToByteArray())),
            )
        }

    @Test
    fun `oversized entries are refused`() =
        runTest {
            val huge = ByteArray(SettingsArchive.MAX_SETTINGS_BYTES + 1) { ' '.code.toByte() }
            assertEquals(SettingsArchive.Problem.TooLarge, refusal(zip(SettingsArchive.SETTINGS_ENTRY to huge)))

            val bigImage = ByteArray(SettingsArchive.MAX_IMAGE_BYTES + 1)
            assertEquals(
                SettingsArchive.Problem.TooLarge,
                refusal(zip("icon-images/${"a".repeat(64)}.png" to bigImage)),
            )

            val many = (0..SettingsArchive.MAX_ENTRIES).map { "junk/$it" to byteArrayOf() }.toTypedArray()
            assertEquals(SettingsArchive.Problem.TooLarge, refusal(zip(*many)))
        }

    @Test
    fun `entry names that try to leave the archive refuse it`() =
        runTest {
            val settings = SettingsArchive.SETTINGS_ENTRY to "{}".encodeToByteArray()
            listOf("../evil.png", "icon-images/../../x", "/etc/passwd", "a\\..\\b", "C:/x", "./x").forEach { name ->
                assertEquals(SettingsArchive.Problem.UnsafeEntry, refusal(zip(settings, name to byteArrayOf(1))), name)
            }
        }

    @Test
    fun `unknown entries are skipped and pictures are checked again`() =
        runTest {
            val (store, picture) = pictureStore()
            val broken = "b".repeat(64)
            val settings =
                Settings()
                    .withIconOverride(maps, IconChoice(image = picture))
                    .withIconOverride(bahn, IconChoice(image = broken))
            val file =
                zip(
                    SettingsArchive.SETTINGS_ENTRY to
                        SettingsSerializer.json.encodeToString(Settings.serializer(), settings).encodeToByteArray(),
                    "icon-images/$picture.png" to store.bytes(picture)!!,
                    "icon-images/$broken.png" to "not a png".encodeToByteArray(),
                    "icon-images/not-a-hash.png" to byteArrayOf(1),
                    "from-the-future.bin" to byteArrayOf(1, 2, 3),
                )

            val archive = assertIs<SettingsArchive.ReadResult.Read>(read(file)).archive
            assertEquals(setOf(picture, broken), archive.images.keys)
            val restored = SettingsArchive.restore(archive, Settings(), CustomIconStore(folder.newFolder()))

            assertEquals(picture, restored.iconOverrideFor(maps)!!.image)
            // A picture that doesn't decode falls back to the app's icon.
            assertNull(restored.iconOverrideFor(bahn)!!.image)
        }

    /** The settings an import of a file with [png] as the maps app's icon gives, with the pictures kept in [store]. */
    private suspend fun restoredWithIcon(
        png: ByteArray,
        store: CustomIconStore,
    ): Settings {
        val name = "a".repeat(64)
        val settings = Settings().withIconOverride(maps, IconChoice(image = name))
        val file =
            zip(
                SettingsArchive.SETTINGS_ENTRY to
                    SettingsSerializer.json.encodeToString(Settings.serializer(), settings).encodeToByteArray(),
                "icon-images/$name.png" to png,
            )
        val archive = assertIs<SettingsArchive.ReadResult.Read>(read(file)).archive
        assertEquals(setOf(name), archive.images.keys)
        return SettingsArchive.restore(archive, Settings(), store)
    }

    @Test
    fun `a picture far larger than a stored icon isn't decoded, the app's icon shows`() =
        runTest {
            val store = CustomIconStore(folder.newFolder())
            val side = SettingsArchive.MAX_IMAGE_SIDE

            assertNotNull(restoredWithIcon(png(side, 8), store).iconOverrideFor(maps)!!.image)
            assertNull(restoredWithIcon(png(side + 1, 8), store).iconOverrideFor(maps)!!.image)
        }

    @Test
    fun `an import on full storage goes through without the pictures (#227)`() =
        runTest {
            // A file where the directory should be: every write in it fails.
            val blocked = CustomIconStore(folder.newFile())

            assertNull(restoredWithIcon(png(80, 80), blocked).iconOverrideFor(maps)!!.image)
        }

    @Test
    fun `the background picture never goes in a file, its choices do, and an import keeps this phone's picture`() =
        runTest {
            val mine = BackgroundPicture(image = "a".repeat(64), dimPercent = 50, retro = true)
            val exported = Settings(appearance = Appearance(font = AppFont.Phone, background = mine))
            val out = ByteArrayOutputStream()
            SettingsArchive.write(exported, CustomIconStore(folder.newFolder()), out)
            val archive = assertIs<SettingsArchive.ReadResult.Read>(read(out.toByteArray())).archive

            // The font travels, the picture doesn't: its choices do, without naming the picture.
            assertEquals(AppFont.Phone, archive.settings.appearance.font)
            assertEquals(mine.copy(image = null), archive.settings.appearance.background)

            val here = BackgroundPicture(image = "b".repeat(64), dimPercent = 20)
            val restored =
                SettingsArchive.restore(
                    archive,
                    Settings(appearance = Appearance(background = here)),
                    CustomIconStore(folder.newFolder()),
                )
            // The same home screen: the file's choices, on this phone's picture.
            assertEquals(mine.copy(image = here.image), restored.appearance.background)
            assertEquals(AppFont.Phone, restored.appearance.font)
        }

    @Test
    fun `an import shows the phone's wallpaper when the file does, and the picture waits behind it`() {
        val here = BackgroundPicture(image = "b".repeat(64), dimPercent = 20)
        val archive =
            SettingsArchive.Archive(
                Settings(
                    appearance = Appearance(background = BackgroundPicture(phoneWallpaper = true, dimPercent = 40)),
                ),
                emptyMap(),
            )

        val restored =
            SettingsArchive.restore(
                archive,
                Settings(appearance = Appearance(background = here)),
                CustomIconStore(folder.newFolder()),
            )

        assertEquals(BackgroundSource.PhoneWallpaper, restored.appearance.background.source)
        assertEquals(40, restored.appearance.background.dimPercent)
        assertEquals(here.image, restored.appearance.background.image)
    }

    @Test
    fun `an import with a cartridge that brought the rest keeps this phone's picture in the usual setup`() {
        val mine = "b".repeat(64)
        val cartridgesPicture = "c".repeat(64)

        fun restIn(usual: BackgroundPicture): CartridgeSettings {
            val trip =
                Cartridge(
                    "00000000000000b2",
                    "Trip",
                    CartridgeContent(rest = CartridgeRest(background = BackgroundPicture(image = cartridgesPicture))),
                )
            return CartridgeSettings(
                list = listOf(trip),
                loaded = trip.id,
                applied = setOf(CartridgePart.Rest.name),
                usual = CartridgeContent(rest = CartridgeRest(background = usual)),
            )
        }
        // This phone has a cartridge in that shows its own picture; the usual setup's picture is the phone's own.
        val here =
            Settings(
                appearance = Appearance(background = BackgroundPicture(image = cartridgesPicture)),
                cartridges = restIn(BackgroundPicture(image = mine)),
            )

        // A file without a cartridge in: home gets this phone's usual picture, not the cartridge's.
        val plain =
            SettingsArchive.restore(
                SettingsArchive.Archive(
                    Settings(appearance = Appearance(background = BackgroundPicture(dimPercent = 30))),
                    emptyMap(),
                ),
                here,
                CustomIconStore(folder.newFolder()),
            )
        assertEquals(BackgroundPicture(image = mine, dimPercent = 30), plain.appearance.background)

        // A file with such a cartridge in: its picture stayed on the other phone, this phone's waits in the usual setup.
        val withCartridge =
            SettingsArchive.restore(
                SettingsArchive.Archive(
                    restIn(BackgroundPicture(dimPercent = 30)).let { Settings(cartridges = it) },
                    emptyMap(),
                ),
                here,
                CustomIconStore(folder.newFolder()),
            )
        assertNull(withCartridge.appearance.background.image)
        assertEquals(
            BackgroundPicture(image = mine, dimPercent = 30),
            withCartridge.cartridges.usual.rest
                ?.background,
        )
        assertNull(
            withCartridge.cartridges.list
                .single()
                .content.rest
                ?.background
                ?.image,
        )
    }

    @Test
    fun `a widget stays on its phone, only its place moves along`() {
        val archive =
            SettingsArchive.Archive(
                Settings(widget = WidgetSettings(id = 7, below = true, heightDp = 200)),
                emptyMap(),
            )
        val current = Settings(widget = WidgetSettings(id = 3, heightDp = 120))

        val restored = SettingsArchive.restore(archive, current, CustomIconStore(folder.newFolder()))

        assertEquals(WidgetSettings(id = 3, below = true, heightDp = 120), restored.widget)
    }

    @Test
    fun `shortcuts pinned on another phone stay there, this phone keeps its own (#265)`() {
        val theirs = FavoriteShortcut(maps, "theirs", "Theirs", position = 0)
        val ours = FavoriteShortcut(bahn, "ours", "Ours", position = 1)
        val imported =
            Settings(
                favorites = listOf(bahn),
                favoriteShortcuts = listOf(theirs),
                cartridges =
                    CartridgeSettings(
                        usual = CartridgeContent(apps = CartridgeApps(listOf(bahn), shortcuts = listOf(theirs))),
                    ),
            )
        val archive = SettingsArchive.Archive(imported, emptyMap())
        val here = Settings(favoriteShortcuts = listOf(ours))

        val restored = SettingsArchive.restore(archive, here, CustomIconStore(folder.newFolder()))

        assertEquals(listOf(ours), restored.favoriteShortcuts)
        assertEquals(
            emptyList(),
            restored.cartridges.usual.apps
                ?.shortcuts,
        )
        assertEquals(
            listOf(bahn),
            restored.cartridges.usual.apps
                ?.favorites,
        )
        // Nothing waits for an app only a shortcut that stayed behind named.
        assertEquals(setOf(bahn), restored.waitingApps)
    }

    @Test
    fun `without a picture store an import keeps this phone's widget, overrides use the app's icon (#176)`() =
        runTest {
            val (images, name) = pictureStore()
            val maps = AppKey("pkg.maps", "pkg.maps.Main", 0)
            val exported =
                Settings(
                    widget = WidgetSettings(id = 7, below = true),
                    iconOverrides = listOf(IconOverride(maps, IconStyleSetting(), image = name)),
                )
            val out = ByteArrayOutputStream()
            SettingsArchive.write(exported, images, out)
            val archive = assertIs<SettingsArchive.ReadResult.Read>(read(out.toByteArray())).archive
            val here = Settings(widget = WidgetSettings(id = 3))

            val restored = SettingsArchive.restore(archive, here, images = null)

            assertEquals(WidgetSettings(id = 3, below = true), restored.widget)
            assertNull(restored.iconOverrides.single().image)
        }

    @Test
    fun `an import brings the focus apps and schedules but keeps this phone's focus that is on`() {
        val imported =
            FocusSettings(
                apps = setOf(maps),
                behavior = FocusBehavior.Hide,
                schedules = listOf(FocusSchedule()),
                session = FocusSession(1, 2),
                scheduleOffUntil = 5,
            )
        val running = FocusSettings(apps = setOf(bahn), session = FocusSession(10, 20), scheduleOffUntil = 30)
        val archive = SettingsArchive.Archive(Settings(focus = imported), emptyMap())

        val restored =
            SettingsArchive.restore(archive, Settings(focus = running), CustomIconStore(folder.newFolder())).focus

        assertEquals(imported.copy(session = FocusSession(10, 20), scheduleOffUntil = 30), restored)
        // Also with nothing on here: the file's focus doesn't start one.
        val calm = SettingsArchive.restore(archive, Settings(), CustomIconStore(folder.newFolder())).focus
        assertEquals(imported.copy(session = null, scheduleOffUntil = null), calm)
    }

    /** A cartridge in the slot that brought its apps: home shows [shortcuts], the usual setup's are put aside. */
    private fun appsCartridgeIn(
        shortcuts: List<FavoriteShortcut>,
        usualShortcuts: List<FavoriteShortcut>,
    ): CartridgeSettings {
        val work =
            Cartridge(
                "00000000000000a1",
                "Work",
                CartridgeContent(apps = CartridgeApps(favorites = listOf(clock), shortcuts = shortcuts)),
            )
        return CartridgeSettings(
            list = listOf(work),
            loaded = work.id,
            applied = setOf(CartridgePart.Apps.name),
            usual = CartridgeContent(apps = CartridgeApps(favorites = listOf(maps), shortcuts = usualShortcuts)),
        )
    }

    @Test
    fun `an import while a cartridge brought its apps keeps the usual setup's shortcuts, not the cartridge's (#265)`() {
        val ours = FavoriteShortcut(bahn, "ours", "Ours", position = 1)
        val cartridges = FavoriteShortcut(clock, "work", "Work chat", position = 0)
        val here =
            Settings(
                favorites = listOf(clock),
                favoriteShortcuts = listOf(cartridges),
                cartridges = appsCartridgeIn(shortcuts = listOf(cartridges), usualShortcuts = listOf(ours)),
            )
        val archive = SettingsArchive.Archive(Settings(favorites = listOf(bahn)), emptyMap())

        val restored = SettingsArchive.restore(archive, here, CustomIconStore(folder.newFolder()))

        // The file has no cartridge in: home shows the usual setup, with this phone's usual shortcuts.
        assertEquals(listOf(ours), restored.favoriteShortcuts)
        assertEquals(null, restored.cartridges.loaded)
    }

    @Test
    fun `an import with a cartridge in puts this phone's shortcuts into the usual setup, back when it comes out`() {
        val ours = FavoriteShortcut(bahn, "ours", "Ours", position = 1)
        val theirs = FavoriteShortcut(maps, "theirs", "Theirs", position = 0)
        val imported =
            Settings(
                favorites = listOf(clock),
                favoriteShortcuts = listOf(theirs),
                cartridges = appsCartridgeIn(shortcuts = listOf(theirs), usualShortcuts = listOf(theirs)),
            )
        val archive = SettingsArchive.Archive(imported, emptyMap())

        val fromUsual =
            SettingsArchive.restore(
                archive,
                Settings(favoriteShortcuts = listOf(ours)),
                CustomIconStore(folder.newFolder()),
            )
        // The cartridge's shortcuts stayed on the other phone; this phone's usual ones wait in the usual setup.
        assertEquals(emptyList(), fromUsual.favoriteShortcuts)
        assertEquals(
            listOf(ours),
            fromUsual.cartridges.usual.apps
                ?.shortcuts,
        )
        assertEquals(
            listOf(maps),
            fromUsual.cartridges.usual.apps
                ?.favorites,
        )
        assertEquals(
            emptyList(),
            fromUsual.cartridges.list
                .single()
                .content.apps
                ?.shortcuts,
        )

        // Also when this phone had a cartridge in itself: its usual shortcuts, not that cartridge's.
        val work = FavoriteShortcut(clock, "work", "Work chat", position = 0)
        val withCartridge =
            Settings(
                favoriteShortcuts = listOf(work),
                cartridges = appsCartridgeIn(shortcuts = listOf(work), usualShortcuts = listOf(ours)),
            )
        val fromCartridge = SettingsArchive.restore(archive, withCartridge, CustomIconStore(folder.newFolder()))
        assertEquals(emptyList(), fromCartridge.favoriteShortcuts)
        assertEquals(
            listOf(ours),
            fromCartridge.cartridges.usual.apps
                ?.shortcuts,
        )
    }

    @Test
    fun `cartridges move with the settings, what is in stays in, and their apps wait for their install (#102)`() =
        runTest {
            val (images, _) = pictureStore()
            val work =
                Cartridge("00000000000000a1", "Work", CartridgeContent(apps = CartridgeApps(favorites = listOf(clock))))
            val cartridges =
                CartridgeSettings(
                    list = listOf(work),
                    loaded = work.id,
                    applied = setOf(CartridgePart.Apps.name),
                    usual = CartridgeContent(apps = CartridgeApps(favorites = listOf(maps))),
                )
            val out = ByteArrayOutputStream()
            SettingsArchive.write(Settings(favorites = listOf(clock), cartridges = cartridges), images, out)
            val archive = assertIs<SettingsArchive.ReadResult.Read>(read(out.toByteArray())).archive

            val restored = SettingsArchive.restore(archive, Settings(favorites = listOf(bahn)), images)

            assertEquals(cartridges, restored.cartridges)
            assertEquals(listOf(clock), restored.favorites)
            assertTrue(clock in restored.waitingApps && maps in restored.waitingApps)
        }

    @Test
    fun `the cartridges' Wi-Fi and places move with them, what this phone saw stays (#102)`() =
        runTest {
            val (images, _) = pictureStore()
            val work =
                Cartridge("00000000000000a1", "Work", wifi = listOf("Office"), place = CartridgePlace(52.52, 13.4))
            val home = Cartridge("00000000000000b2", "Home", wifi = listOf("Home"))
            val out = ByteArrayOutputStream()
            val exported = CartridgeSettings(list = listOf(work, home), seenWifi = work.id, seenPlace = work.id)
            SettingsArchive.write(Settings(cartridges = exported), images, out)
            val archive = assertIs<SettingsArchive.ReadResult.Read>(read(out.toByteArray())).archive

            val here = Settings(cartridges = CartridgeSettings(seenWifi = home.id))
            val restored = SettingsArchive.restore(archive, here, images)

            assertEquals(exported.copy(seenWifi = home.id, seenPlace = null), restored.cartridges)
            val elsewhere = SettingsArchive.restore(archive, Settings(), images).cartridges
            assertNull(elsewhere.seenWifi)
            assertNull(elsewhere.seenPlace)
        }

    @Test
    fun `an export never says which Wi-Fi or place the phone was at (#162)`() =
        runTest {
            val (images, _) = pictureStore()
            val work =
                Cartridge("00000000000000a1", "Work", wifi = listOf("Office"), place = CartridgePlace(52.52, 13.4))
            val out = ByteArrayOutputStream()
            val cartridges = CartridgeSettings(list = listOf(work), seenWifi = work.id, seenPlace = work.id)

            SettingsArchive.write(Settings(cartridges = cartridges), images, out)

            val json =
                ZipInputStream(ByteArrayInputStream(out.toByteArray())).use { zip ->
                    generateSequence { zip.nextEntry }.first { it.name == SettingsArchive.SETTINGS_ENTRY }
                    zip.readBytes().decodeToString()
                }
            val stored =
                Json
                    .parseToJsonElement(json)
                    .jsonObject
                    .getValue("cartridges")
                    .jsonObject
            assertEquals(JsonNull, stored["seenWifi"] ?: JsonNull)
            assertEquals(JsonNull, stored["seenPlace"] ?: JsonNull)
            val archive = assertIs<SettingsArchive.ReadResult.Read>(read(out.toByteArray())).archive
            assertEquals(cartridges.copy(seenWifi = null, seenPlace = null), archive.settings.cartridges)
        }
}
