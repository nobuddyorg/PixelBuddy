package io.github.nobuddyorg.pixelbuddy.core.data.settings

import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import io.github.nobuddyorg.pixelbuddy.core.data.apps.FavoriteRef
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PolymorphicKind
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.SerialKind
import kotlinx.serialization.descriptors.StructureKind
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import org.junit.Test
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * The settings file's format on the phones (#175): property and enum constant names are its keys and values, so a
 * rename or a changed type would silently reset users' settings, as the file ignores unknown keys and coerces unknown
 * values. The fixtures in `src/test/resources/settings/` hold the format as released:
 * - `schema-v1.txt` lists every property with its type and every enum constant. Append-only: a new one is added at
 *   the end, an existing line is never changed. Renaming or removing one needs a [SettingsSchema] step instead.
 * - `v1.json` is a file today's serializer wrote. Never edit it; add `v2.json` when the version goes up.
 * - `released/` holds files written by released builds (#249), one per release whose format grew, every property set:
 *   each must still read to the same settings and write every key back. Never edit them; add one, exported from the
 *   release on a phone with its apps and place replaced (`scripts/anonymize-settings.py`), as RELEASING.md says:
 *   every `.json` there is read. `v1.15.0.json` is such an export; `v1.14.0.json` was written by that tag's serializer
 *   in a test. When the version goes up is [SettingsSchema]'s rule. Home's flows run with the newest phone export too
 *   (`HomeFlowsTest` in `:feature:home`, #295): a new export goes in as its profile there.
 */
class SettingsFormatTest {
    private fun resource(name: String): String =
        checkNotNull(javaClass.classLoader?.getResource("settings/$name")) { "no $name" }.readText()

    /** Every property of every class in the settings, `Class.property: Type`, and every enum's constants. */
    @OptIn(ExperimentalSerializationApi::class)
    private fun schema(): Set<String> {
        val lines = sortedSetOf<String>()
        val seen = mutableSetOf<String>()

        fun type(descriptor: SerialDescriptor): String {
            val nullable = if (descriptor.isNullable) "?" else ""
            return when (descriptor.kind) {
                StructureKind.LIST -> {
                    "List<${type(descriptor.getElementDescriptor(0))}>$nullable"
                }

                StructureKind.MAP -> {
                    "Map<${type(descriptor.getElementDescriptor(0))}, ${type(descriptor.getElementDescriptor(1))}>" +
                        nullable
                }

                else -> {
                    descriptor.serialName.removeSuffix("?").substringAfterLast('.') + nullable
                }
            }
        }

        fun walk(descriptor: SerialDescriptor) {
            // A list or a map by what it holds: all of them have one serial name (e.g. kotlin.collections.ArrayList),
            // so only the first one's elements were walked before #265.
            val collection = descriptor.kind == StructureKind.LIST || descriptor.kind == StructureKind.MAP
            if (!seen.add(if (collection) type(descriptor) else descriptor.serialName.removeSuffix("?"))) return
            val name = type(descriptor).removeSuffix("?")
            when (descriptor.kind) {
                SerialKind.ENUM -> {
                    for (i in 0 until descriptor.elementsCount) lines += "$name.${descriptor.getElementName(i)}"
                }

                StructureKind.CLASS, StructureKind.OBJECT -> {
                    for (i in 0 until descriptor.elementsCount) {
                        val element = descriptor.getElementDescriptor(i)
                        lines += "$name.${descriptor.getElementName(i)}: ${type(element)}"
                        walk(element)
                    }
                }

                StructureKind.LIST, StructureKind.MAP, is PolymorphicKind -> {
                    for (i in 0 until descriptor.elementsCount) walk(descriptor.getElementDescriptor(i))
                }

                else -> {}
            }
        }
        walk(Settings.serializer().descriptor)
        return lines
    }

    @Test
    fun `no property or enum constant of a released format is renamed, removed or retyped`() {
        val released = resource("schema-v1.txt").lines().filter(String::isNotBlank)
        val gone = released - schema()
        assertTrue(
            gone.isEmpty(),
            "The settings file of released versions has these, which are gone or changed now, so users' settings " +
                "would silently reset. Keep them, or add a SettingsSchema step:\n" + gone.joinToString("\n"),
        )
    }

    @Test
    fun `every property and enum constant is recorded in the format`() {
        val released = resource("schema-v1.txt").lines().filter(String::isNotBlank).toSet()
        val new = schema() - released
        assertTrue(
            new.isEmpty(),
            "New in the settings file: append these to src/test/resources/settings/schema-v1.txt, so a later rename " +
                "of them fails too:\n" + new.joinToString("\n"),
        )
    }

    @Test
    fun `a file written by version 1 reads to the same settings and writes every key back the same`() =
        assertReadsBack(resource("v1.json"))

    @Test
    fun `files written by released builds read to the same settings and write every key back the same`() {
        val folder = File(checkNotNull(javaClass.classLoader?.getResource("settings/released")).toURI())
        val files = folder.listFiles { file -> file.extension == "json" }.orEmpty().sortedBy { it.name }
        assertTrue(files.isNotEmpty(), "no file in settings/released")
        files.forEach { assertReadsBack(it.readText(), it.name) }
    }

    @Test
    fun `a file with a shortcut among the favorites reads today, and as the apps alone where it is unknown (#265)`() {
        val file =
            """
            {"version": 1,
             "favorites": [{"packageName": "org.maps", "activityName": "org.maps.Main", "userSerial": 0}],
             "favoriteShortcuts": [
               {"app": {"packageName": "org.chat", "activityName": "org.chat.Main", "userSerial": 0},
                "id": "anna", "label": "Anna", "position": 0}
             ]}
            """.trimIndent()
        val maps = AppKey("org.maps", "org.maps.Main", 0)
        val chat = AppKey("org.chat", "org.chat.Main", 0)

        val settings = runBlocking { SettingsSerializer().readFrom(file.byteInputStream()) }

        assertEquals(listOf(FavoriteRef.Shortcut(chat, "anna"), FavoriteRef.App(maps)), settings.favoriteOrder)
        assertEquals("Anna", settings.favoriteShortcuts.single().label)
        // A version without shortcuts reads the same file like this: an unknown key, the apps as they were.
        val older = SettingsSerializer.json.decodeFromString(WithoutShortcuts.serializer(), file)
        assertEquals(listOf(maps), older.favorites)
    }

    /** The favorites as versions before #265 stored them. */
    @Serializable
    private data class WithoutShortcuts(
        val version: Int = 1,
        val favorites: List<AppKey> = emptyList(),
    )

    private fun assertReadsBack(
        file: String,
        name: String = "",
    ) {
        val json = SettingsSerializer.json
        val settings = json.decodeFromString(Settings.serializer(), file)
        val again = json.encodeToJsonElement(Settings.serializer(), settings)

        assertSame(json.parseToJsonElement(file), again, name)
        assertEquals(
            settings,
            json.decodeFromString(Settings.serializer(), json.encodeToString(Settings.serializer(), settings)),
        )
    }

    /** Every key and value of [expected] is in [actual]: a renamed key or enum value would be missing. */
    private fun assertSame(
        expected: JsonElement,
        actual: JsonElement?,
        path: String,
    ) {
        when (expected) {
            is JsonObject -> {
                if (actual !is JsonObject) fail("$path is no object any more: $actual")
                expected.forEach { (key, value) -> assertSame(value, actual[key], "$path.$key") }
            }

            is JsonArray -> {
                if (actual !is JsonArray || actual.size != expected.size) fail("$path changed: $actual")
                expected.forEachIndexed { i, value -> assertSame(value, actual[i], "$path[$i]") }
            }

            else -> {
                assertEquals(expected, actual, "$path changed")
            }
        }
    }
}
