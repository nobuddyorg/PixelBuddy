package io.github.nobuddyorg.pixelbuddy.core.data.settings

import android.graphics.Bitmap
import android.graphics.Color
import androidx.core.graphics.createBitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import io.github.nobuddyorg.pixelbuddy.core.data.apps.FavoriteShortcut
import io.github.nobuddyorg.pixelbuddy.core.data.background.BackgroundStore
import io.github.nobuddyorg.pixelbuddy.core.data.cartridges.CartridgeSwitch
import io.github.nobuddyorg.pixelbuddy.core.data.icons.CustomIconStore
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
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
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** Cartridges in a file of their own (#335): export, import, and the files that are refused. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CartridgeArchiveTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val maps = AppKey("org.maps", "org.maps.Main", 0)
    private val chat = AppKey("org.chat", "org.chat.Main", 0)
    private val game = AppKey("org.game", "org.game.Main", 0)

    private val now = Instant.parse("2026-12-19T10:00:00Z")

    private fun icons() = CustomIconStore(folder.newFolder())

    private fun backgrounds() = BackgroundStore(folder.newFolder())

    private fun png(
        color: Int,
        width: Int = 80,
        height: Int = 80,
    ): ByteArray {
        val bitmap = createBitmap(width, height).apply { eraseColor(color) }
        return ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
    }

    private fun CustomIconStore.add(color: Int) =
        (import(ByteArrayInputStream(png(color))) as CustomIconStore.ImportResult.Imported).name

    private fun BackgroundStore.add(color: Int) =
        (import(ByteArrayInputStream(png(color))) as BackgroundStore.ImportResult.Imported).name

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

    /** Every entry of the `.zip` [bytes], unpacked. */
    private fun entries(bytes: ByteArray): Map<String, ByteArray> {
        val zip = ZipInputStream(ByteArrayInputStream(bytes))
        return generateSequence { zip.nextEntry }.associate { it.name to zip.readBytes() }
    }

    private fun json(text: String) = zip(CartridgeArchive.ENTRY to text.encodeToByteArray())

    private suspend fun read(bytes: ByteArray) = CartridgeArchive.read(ByteArrayInputStream(bytes))

    private suspend fun archive(bytes: ByteArray) = assertIs<CartridgeArchive.ReadResult.Read>(read(bytes)).archive

    private suspend fun refusal(bytes: ByteArray) = assertIs<CartridgeArchive.ReadResult.Refused>(read(bytes)).problem

    private fun write(
        settings: Settings,
        ids: Set<String>? = null,
        icons: CustomIconStore? = null,
        backgrounds: BackgroundStore? = null,
    ): ByteArray =
        ByteArrayOutputStream()
            .also { CartridgeArchive.write(settings, ids, icons, backgrounds, it) }
            .toByteArray()

    /** Fresh ids, in order: "00000000000000f1", "…f2" and so on. */
    private fun ids(): () -> String {
        var next = 0
        return { "00000000000000f${++next}" }
    }

    private val berlin = WeatherPlace("Berlin", latitude = 52.52, longitude = 13.41)

    private fun gaming(
        icon: String? = null,
        background: String? = null,
    ) = Cartridge(
        id = "00000000000000a1",
        name = "Gaming",
        content =
            CartridgeContent(
                apps = CartridgeApps(favorites = listOf(game, chat), hidden = setOf(maps)),
                look = CartridgeLook.of(Appearance(accent = Accent.Cyan, sky = Sky.Night)),
                iconStyle = IconStyleSetting(),
                gestures = Gestures(swipeUp = GestureAction.Nothing),
                rest =
                    CartridgeRest(
                        iconOverrides = listOf(IconOverride(game, image = icon)),
                        background = BackgroundPicture(image = background, retro = true),
                        weather = WeatherSettings(enabled = true, place = berlin),
                    ),
            ),
        nfcTag = true,
        wifi = listOf("Living room 5G"),
        place = CartridgePlace(48.1374, 11.5755, 250),
    )

    private val night =
        Cartridge("00000000000000b2", "Night", CartridgeContent(look = CartridgeLook(sky = Sky.Night)))

    @Test
    fun `cartridges and their pictures survive a round trip to another phone`() =
        runTest {
            val icons = icons()
            val backgrounds = backgrounds()
            val gaming = gaming(icon = icons.add(Color.MAGENTA), background = backgrounds.add(Color.BLUE))
            val settings = Settings(cartridges = CartridgeSettings(list = listOf(gaming, night)))
            val file = write(settings, icons = icons, backgrounds = backgrounds)

            val newIcons = icons()
            val newBackgrounds = backgrounds()
            val read = archive(file)
            val shared = CartridgeArchive.withPictures(read, newIcons, newBackgrounds)
            val imported = CartridgeArchive.added(Settings(), shared, ids()).cartridges.list

            assertEquals(listOf("Gaming", "Night"), imported.map { it.name })
            assertEquals(listOf("00000000000000f1", "00000000000000f2"), imported.map { it.id })
            val content = imported[0].content
            val icon =
                assertNotNull(
                    content.rest
                        ?.iconOverrides
                        ?.single()
                        ?.choice
                        ?.image,
                )
            val background = assertNotNull(content.rest.background.image)
            assertNotNull(newIcons.bytes(icon))
            assertTrue(newBackgrounds.has(background))
            // Everything else as it was saved, the pictures under this phone's names.
            assertEquals(gaming.content.withIconImages { icon }.withBackground(background), content)
            assertEquals(night.content, imported[1].content)
        }

    private fun CartridgeContent.withBackground(image: String) =
        copy(rest = rest?.copy(background = rest.background.copy(image = image)))

    @Test
    fun `one cartridge exports alone, and the one in the slot as home has it now`() =
        runTest {
            val settings =
                CartridgeSwitch
                    .insert(
                        Settings(cartridges = CartridgeSettings(list = listOf(gaming(), night))),
                        night.id,
                        now,
                        ZoneOffset.UTC,
                    )
                    // Changed while Night is in: saved into it only as it comes out, but in its file already.
                    .let { it.copy(appearance = it.appearance.copy(accent = Accent.Pink)) }

            val shared = archive(write(settings, setOf(night.id))).cartridges

            assertEquals(listOf("Night"), shared.map { it.name })
            assertEquals(
                Accent.Pink,
                shared
                    .single()
                    .content.look
                    ?.appearance
                    ?.accent,
            )
            val alone = CartridgeArchive.shared(settings, setOf(night.id)).single()
            assertEquals(
                Accent.Pink,
                alone.content.look
                    ?.appearance
                    ?.accent,
            )
        }

    @Test
    fun `an import adds the cartridges and never replaces one, nor anything else`() =
        runTest {
            val mine = gaming().copy(name = "Mine")
            val before =
                CartridgeSwitch.insert(
                    Settings(favorites = listOf(maps), cartridges = CartridgeSettings(list = listOf(mine, night))),
                    mine.id,
                    now,
                    ZoneOffset.UTC,
                )
            // A file from a phone that has cartridges with the same ids.
            val file = write(Settings(cartridges = CartridgeSettings(list = listOf(gaming(), night))))

            val after = CartridgeArchive.added(before, archive(file).cartridges, ids())

            assertEquals(before.cartridges.list, after.cartridges.list.take(2))
            assertEquals(listOf("Mine", "Night", "Gaming", "Night (2)"), after.cartridges.list.map { it.name })
            assertEquals(4, after.cartridges.cartridges.size)
            assertEquals(before.copy(cartridges = after.cartridges, waitingApps = after.waitingApps), after)
            assertEquals(before.cartridges.copy(list = after.cartridges.list), after.cartridges)
        }

    @Test
    fun `the apps imported cartridges bring that nothing here knows yet wait for their install`() {
        val shared =
            listOf(
                CartridgeArchive.SharedCartridge("Gaming", CartridgeContent(apps = CartridgeApps(listOf(maps, game)))),
            )

        val after = CartridgeArchive.added(Settings(favorites = listOf(maps)), shared, ids())

        assertEquals(setOf(game), after.waitingApps)
    }

    @Test
    fun `names are made unique, whatever their case, with the next free number`() {
        val taken = listOf("Gaming", "gaming (2)", "Night")

        assertEquals("Gaming (3)", CartridgeArchive.uniqueName("Gaming", taken))
        assertEquals("GAMING (3)", CartridgeArchive.uniqueName("GAMING (2)", taken))
        assertEquals("Night (2)", CartridgeArchive.uniqueName("Night", taken))
        assertEquals("Work", CartridgeArchive.uniqueName("  Work ", taken))
        assertEquals("?", CartridgeArchive.uniqueName(" ", taken))
        // Cut to fit with its number.
        val long = "A".repeat(Cartridge.MAX_NAME)
        val unique = CartridgeArchive.uniqueName(long, listOf(long))
        assertEquals("A".repeat(Cartridge.MAX_NAME - 4) + " (2)", unique)
        assertEquals(Cartridge.MAX_NAME, unique.length)
    }

    @Test
    fun `cartridges of the same name in one file get numbers too`() {
        val shared = List(3) { CartridgeArchive.SharedCartridge("Gaming") }

        val before = Settings(cartridges = CartridgeSettings(list = listOf(night)))

        val after = CartridgeArchive.added(before, shared, ids())

        assertEquals(listOf("Night", "Gaming", "Gaming (2)", "Gaming (3)"), after.cartridges.list.map { it.name })
    }

    @Test
    fun `the triggers stay on the phone, never in the file, and an import has none`() =
        runTest {
            val here = WeatherPlace.here(47.3769, 8.5417)
            val gaming =
                gaming().let { cartridge ->
                    val rest = cartridge.content.rest?.copy(weather = WeatherSettings(place = here))
                    cartridge.copy(content = cartridge.content.copy(rest = rest))
                }
            val settings =
                Settings(
                    cartridges =
                        CartridgeSettings(
                            list = listOf(gaming, night.copy(wifi = listOf("Office-Guest"))),
                            seenWifi = gaming.id,
                            seenPlace = gaming.id,
                        ),
                )

            val file = write(settings)

            val unpacked = entries(file).values.joinToString("\n") { it.decodeToString() }
            val secrets =
                listOf("Living room 5G", "Office-Guest", gaming.id, night.id) +
                    listOf("48.1374", "11.5755", "47.3769", "8.5417", "nfcTag", "seenWifi")
            for (secret in secrets) {
                assertFalse(secret in unpacked, "the file holds $secret")
            }
            val imported = CartridgeArchive.added(Settings(), archive(file).cartridges, ids()).cartridges
            assertTrue(imported.list.all { !it.nfcTag && it.wifi.isEmpty() && it.place == null })
            assertFalse(imported.watchesWifi || imported.watchesPlace)
            assertNull(imported.seenWifi)
            assertNull(imported.seenPlace)
            // A weather place found by name is no phone's place: it comes along.
            val named = CartridgeArchive.shared(Settings(cartridges = CartridgeSettings(list = listOf(gaming()))))
            assertEquals(
                berlin,
                named[0]
                    .content.rest
                    ?.weather
                    ?.place,
            )
            assertNull(
                imported.list[0]
                    .content.rest
                    ?.weather
                    ?.place,
            )
        }

    @Test
    fun `triggers a hand-made file holds are left out all the same`() =
        runTest {
            val file =
                json(
                    """{"type":"pixelbuddy-cartridges","version":1,"cartridges":[
                    {"id":"00000000000000a1","name":"Work","nfcTag":true,"wifi":["Home"],
                     "place":{"latitude":1.0,"longitude":2.0},"content":{"look":{"sky":"Night"}}}]}""",
                )

            val imported =
                CartridgeArchive
                    .added(Settings(), archive(file).cartridges, ids())
                    .cartridges.list
                    .single()

            val expected =
                Cartridge("00000000000000f1", "Work", CartridgeContent(look = CartridgeLook(sky = Sky.Night)))
            assertEquals(expected, imported)
        }

    @Test
    fun `the shortcuts among the favorites stay on the phone they were pinned on`() =
        runTest {
            val shortcut = FavoriteShortcut(maps, "home", "Home", position = 1)
            val withShortcut =
                night.copy(
                    content = CartridgeContent(apps = CartridgeApps(listOf(maps, chat), shortcuts = listOf(shortcut))),
                )

            val file = write(Settings(cartridges = CartridgeSettings(list = listOf(withShortcut))))

            val shared = archive(file).cartridges

            assertEquals(CartridgeApps(listOf(maps, chat)), shared.single().content.apps)
        }

    @Test
    fun `cartridges that don't all fit change nothing`() {
        val full = Settings(cartridges = CartridgeSettings(list = List(7) { night.copy(id = "00000000000000c$it") }))
        val two = List(2) { CartridgeArchive.SharedCartridge("Gaming") }

        assertTrue(CartridgeArchive.fits(full, 1))
        assertFalse(CartridgeArchive.fits(full, 2))
        assertSame(full, CartridgeArchive.added(full, two, ids()))
        assertEquals(
            8,
            CartridgeArchive
                .added(full, two.take(1), ids())
                .cartridges.cartridges.size,
        )
    }

    @Test
    fun `a picture that is missing or broken leaves the app's icon and the sky`() =
        runTest {
            val gaming = gaming(icon = "a".repeat(64), background = "b".repeat(64))
            val settings = Settings(cartridges = CartridgeSettings(list = listOf(gaming)))
            val file = write(settings, icons = icons(), backgrounds = backgrounds())
            val broken = entries(file) + ("icon-images/${"c".repeat(64)}.png" to "no picture".encodeToByteArray())

            val read = archive(zip(*broken.toList().toTypedArray()))
            val rest =
                CartridgeArchive
                    .withPictures(read, icons(), backgrounds())
                    .single()
                    .content.rest

            assertNull(
                rest
                    ?.iconOverrides
                    ?.single()
                    ?.choice
                    ?.image,
            )
            assertNull(rest?.background?.image)
            assertTrue(read.icons.isEmpty(), "a picture no cartridge uses is left out")
        }

    @Test
    fun `pictures far larger than stored ones aren't decoded, as if they were missing`() =
        runTest {
            val icon = "a".repeat(64)
            val background = "b".repeat(64)
            val cartridge = gaming(icon = icon, background = background)
            val file = entries(write(Settings(cartridges = CartridgeSettings(list = listOf(cartridge)))))

            suspend fun imported(
                iconSide: Int,
                backgroundSide: Int,
            ): CartridgeRest? {
                val pictures =
                    mapOf(
                        "icon-images/$icon.png" to png(Color.RED, width = iconSide, height = 8),
                        "background-images/$background.jpg" to png(Color.BLUE, width = 8, height = backgroundSide),
                    )
                val read = archive(zip(*(file + pictures).toList().toTypedArray()))
                val shared = CartridgeArchive.withPictures(read, icons(), backgrounds())
                return shared.single().content.rest
            }

            val most = imported(CartridgeArchive.MAX_ICON_SIDE, CartridgeArchive.MAX_BACKGROUND_SIDE)
            assertEquals(1, most?.iconImages?.size)
            assertNotNull(most?.background?.image)
            val more = imported(CartridgeArchive.MAX_ICON_SIDE + 1, CartridgeArchive.MAX_BACKGROUND_SIDE + 1)
            assertEquals(emptySet(), more?.iconImages?.toSet())
            assertNull(more?.background?.image)
        }

    @Test
    fun `files that aren't cartridges are refused`() =
        runTest {
            assertEquals(CartridgeArchive.Problem.NotAnArchive, refusal("not a zip".encodeToByteArray()))
            assertEquals(CartridgeArchive.Problem.NotAnArchive, refusal(ByteArray(0)))
            // An entry name that isn't UTF-8, as old Windows tools write them.
            val legacy =
                ByteArrayOutputStream().also { out ->
                    ZipOutputStream(out, Charsets.ISO_8859_1).use { it.putNextEntry(ZipEntry("Grüße.txt")) }
                }
            assertEquals(CartridgeArchive.Problem.NotAnArchive, refusal(legacy.toByteArray()))
            assertEquals(CartridgeArchive.Problem.NotCartridges, refusal(zip("photo.png" to png(Color.RED))))
            assertEquals(
                CartridgeArchive.Problem.SettingsFile,
                refusal(zip(SettingsArchive.SETTINGS_ENTRY to "{}".encodeToByteArray())),
            )
            assertEquals(CartridgeArchive.Problem.NotCartridges, refusal(json("""{"cartridges":[]}""")))
            assertEquals(
                CartridgeArchive.Problem.NotCartridges,
                refusal(json("""{"type":"something else","cartridges":[{"name":"A"}]}""")),
            )
            assertEquals(
                CartridgeArchive.Problem.NotCartridges,
                refusal(json("""{"type":"pixelbuddy-cartridges","cartridges":[]}""")),
            )
            assertEquals(CartridgeArchive.Problem.Unreadable, refusal(json("""{"type":""")))
            assertEquals(CartridgeArchive.Problem.Unreadable, refusal(json("""[1, 2]""")))
            assertEquals(CartridgeArchive.Problem.Unreadable, refusal(json("""{"type":"pixelbuddy-cartridges"}""")))
            assertEquals(
                CartridgeArchive.Problem.Unreadable,
                refusal(json("""{"type":"pixelbuddy-cartridges","version":"one","cartridges":[{}]}""")),
            )
            assertEquals(
                CartridgeArchive.Problem.Unreadable,
                refusal(json("""{"type":"pixelbuddy-cartridges","cartridges":[{"content":{"apps":7}}]}""")),
            )
        }

    @Test
    fun `a file from a newer version is refused`() =
        runTest {
            assertEquals(
                CartridgeArchive.Problem.NewerVersion,
                refusal(json("""{"type":"pixelbuddy-cartridges","version":2,"cartridges":[{"name":"A"}]}""")),
            )
            assertEquals(
                CartridgeArchive.Problem.NewerVersion,
                refusal(json("""{"type":"pixelbuddy-cartridges","version":1,"settingsVersion":2,"cartridges":[]}""")),
            )
        }

    @Test
    fun `entries that try to leave the archive or are too large refuse the file`() =
        runTest {
            val ok = """{"type":"pixelbuddy-cartridges","cartridges":[{"name":"A"}]}""".encodeToByteArray()
            assertEquals(
                CartridgeArchive.Problem.UnsafeEntry,
                refusal(zip(CartridgeArchive.ENTRY to ok, "../evil.png" to ByteArray(1))),
            )
            assertEquals(
                CartridgeArchive.Problem.TooLarge,
                refusal(zip(CartridgeArchive.ENTRY to ByteArray(CartridgeArchive.MAX_JSON_BYTES + 1))),
            )
            assertEquals(
                CartridgeArchive.Problem.TooLarge,
                refusal(
                    zip(
                        CartridgeArchive.ENTRY to ok,
                        "background-images/x.jpg" to ByteArray(CartridgeArchive.MAX_BACKGROUND_BYTES + 1),
                    ),
                ),
            )
            val many = (0..CartridgeArchive.MAX_ENTRIES).map { "junk/$it" to ByteArray(0) }
            assertEquals(
                CartridgeArchive.Problem.TooLarge,
                refusal(zip(CartridgeArchive.ENTRY to ok, *many.toTypedArray())),
            )
        }

    @Test
    fun `a file without versions reads as the first`() =
        runTest {
            val file = json("""{"type":"pixelbuddy-cartridges","cartridges":[{"name":" Work\n","content":{}}]}""")

            val shared = archive(file)

            assertEquals(listOf(CartridgeArchive.SharedCartridge("Work")), shared.cartridges)
            assertNotEquals(0, shared.cartridges.size)
        }

    /** Every key path in [element], e.g. `cartridges[].content.look.sky`. */
    private fun keys(
        element: JsonElement,
        path: String = "",
    ): Set<String> =
        when (element) {
            is JsonObject -> element.flatMapTo(HashSet()) { (key, value) -> keys(value, "$path.$key") + "$path.$key" }
            is JsonArray -> element.flatMapTo(HashSet()) { keys(it, "$path[]") }
            else -> emptySet()
        }

    @Test
    fun `the file of version 1 still imports, with its pictures, and its keys are written the same`() =
        runTest {
            val fixture = checkNotNull(javaClass.classLoader?.getResource("settings/cartridges-v1.zip")).readBytes()

            val read = archive(fixture)
            val icons = icons()
            val backgrounds = backgrounds()
            val shared = CartridgeArchive.withPictures(read, icons, backgrounds)
            val imported = CartridgeArchive.added(Settings(), shared, ids()).cartridges.list

            assertEquals(listOf("Retro", "Modern", "Original"), imported.map { it.name })
            assertTrue(imported.all { it.parts.isNotEmpty() })
            val rest = assertNotNull(imported[0].content.rest)
            assertNotNull(
                icons.bytes(
                    assertNotNull(
                        rest.iconOverrides
                            .first()
                            .choice.image,
                    ),
                ),
            )
            assertTrue(backgrounds.has(assertNotNull(rest.background.image)))
            // Written again, today's file has every key the first one had: none was renamed or dropped.
            val again =
                write(
                    Settings(cartridges = CartridgeSettings(list = imported)),
                    icons = icons,
                    backgrounds = backgrounds,
                )
            val parse = { bytes: ByteArray ->
                val text = entries(bytes).getValue(CartridgeArchive.ENTRY).decodeToString()
                SettingsSerializer.json.parseToJsonElement(text)
            }
            val missing = keys(parse(fixture)) - keys(parse(again))
            assertTrue(missing.isEmpty(), "no longer written: $missing")
            assertEquals("pixelbuddy-cartridges", parse(again).jsonObject["type"]?.toString()?.trim('"'))
        }
}
