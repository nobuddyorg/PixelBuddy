package io.github.nobuddyorg.pixelbuddy.core.data.settings

import androidx.datastore.core.CorruptionException
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppGroup
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import io.github.nobuddyorg.pixelbuddy.core.data.apps.FavoriteGroup
import io.github.nobuddyorg.pixelbuddy.core.data.apps.GroupIcon
import io.github.nobuddyorg.pixelbuddy.core.data.apps.GroupOpening
import io.github.nobuddyorg.pixelbuddy.core.data.apps.GroupOrder
import io.github.nobuddyorg.pixelbuddy.core.data.apps.GroupPlacement
import io.github.nobuddyorg.pixelbuddy.core.data.apps.GroupSettings
import io.github.nobuddyorg.pixelbuddy.core.data.focus.FocusMode
import io.github.nobuddyorg.pixelbuddy.core.data.icons.IconLayer
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.IconPreset
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.IconShape
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.NeonStyle
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.Palette
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.outline.OutlineColours
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.time.Duration
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SettingsSerializerTest {
    private val maps = AppKey("com.google.android.apps.maps", "com.google.Maps", 0)
    private val teams = AppKey("com.microsoft.teams", "com.microsoft.Teams", 10)

    private suspend fun SettingsSerializer.read(json: String): Settings = readFrom(json.byteInputStream())

    private suspend fun SettingsSerializer.write(settings: Settings): String =
        ByteArrayOutputStream().also { writeTo(settings, it) }.toByteArray().decodeToString()

    @Test
    fun `settings survive a round trip`() =
        runTest {
            val settings =
                Settings(
                    favorites = listOf(teams, maps),
                    hidden = setOf(AppKey("com.example.bloat", "com.example.Main", 0)),
                    appearance = Appearance(ClockFormat.TwentyFourHour),
                    iconStyle = IconStyleSetting.of(IconPreset.Pocket),
                    iconOverrides = listOf(IconOverride(maps, IconStyleSetting.of(IconPreset.Mono))),
                    labels = listOf(AppLabel(teams, "Work chat")),
                    launchPause = LaunchPauseSettings(setOf(maps, teams), PauseLength.Ten),
                    timeLimits = TimeLimitSettings(true, LimitAction.Mark, listOf(AppLimit(maps, 45))),
                    focus =
                        FocusSettings(
                            apps = setOf(teams),
                            behavior = FocusBehavior.Ask,
                            schedules = listOf(FocusSchedule(days = setOf(6, 7), start = 22 * 60, end = 7 * 60)),
                            minutes = 25,
                            session = FocusSession(1_000, 2_500_000),
                            scheduleOffUntil = 3_000_000,
                        ),
                    world =
                        WorldSettings(
                            enabled = false,
                            habits = true,
                            goalMinutes = 90,
                            notifications = true,
                            details = true,
                        ),
                    pet = PetSettings(enabled = true, skin = PetSkin.Plum, name = "Pixel"),
                    weather =
                        WeatherSettings(
                            enabled = true,
                            unit = TemperatureUnit.Fahrenheit,
                            place = WeatherPlace("Berlin", "Land Berlin", "Deutschland", 52.52437, 13.41053),
                            approximateLocation = true,
                            tapApp = teams,
                        ),
                )
            val serializer = SettingsSerializer()

            assertEquals(settings, serializer.read(serializer.write(settings)))
        }

    @Test
    fun `a hand-edited file is read with each app once and a focus no longer than the longest (#226)`() =
        runTest {
            val focusMillis = FocusMode.MAX_MINUTES * 60_000L
            val file =
                Settings(
                    favorites = listOf(maps, teams, maps),
                    iconOverrides =
                        listOf(
                            IconOverride(maps, IconStyleSetting.of(IconPreset.Mono)),
                            IconOverride(maps, IconStyleSetting.of(IconPreset.Pocket)),
                        ),
                    labels = listOf(AppLabel(teams, "Chat"), AppLabel(teams, "Other")),
                    timeLimits = TimeLimitSettings(limits = listOf(AppLimit(maps, 10), AppLimit(maps, 20))),
                    focus = FocusSettings(apps = setOf(teams), session = FocusSession(1_000, 1_000 + 3 * focusMillis)),
                    cartridges =
                        CartridgeSettings(
                            usual = CartridgeContent(apps = CartridgeApps(favorites = listOf(teams, teams))),
                        ),
                )
            val serializer = SettingsSerializer()

            val read = serializer.read(serializer.write(file))

            assertEquals(listOf(maps, teams), read.favorites)
            assertEquals(listOf(IconOverride(maps, IconStyleSetting.of(IconPreset.Mono))), read.iconOverrides)
            assertEquals(listOf(AppLabel(teams, "Chat")), read.labels)
            assertEquals(listOf(AppLimit(maps, 10)), read.timeLimits.limits)
            assertEquals(FocusSession(1_000, 1_000 + focusMillis), read.focus.session)
            assertEquals(
                listOf(teams),
                read.cartridges.usual.apps
                    ?.favorites,
            )
            // A file PixelBuddy wrote is read as it is.
            val clean = read.copy(version = SettingsSchema.CURRENT_VERSION)
            assertEquals(clean, serializer.read(serializer.write(clean)))
        }

    @Test
    fun `the file is versioned JSON`() =
        runTest {
            val json = SettingsSerializer().write(Settings(favorites = listOf(maps)))

            assertTrue(
                json.startsWith("""{"version":1,"favorites":[{"packageName":"com.google.android.apps.maps""""),
                json,
            )
        }

    @Test
    fun `weather is off by default`() {
        assertEquals(false, Settings().weather.enabled)
    }

    @Test
    fun `a fixed weather place saved where the phone was keeps no name, and comes back as such`() =
        runTest {
            val serializer = SettingsSerializer()
            val here = WeatherPlace.here(52.5, 13.4)
            val settings = Settings(weather = WeatherSettings(enabled = true, place = here))

            val read = serializer.read(serializer.write(settings))

            assertEquals(settings, read)
            assertTrue(read.weather.place!!.fromLocation)
            assertFalse(WeatherPlace("Berlin", latitude = 52.52, longitude = 13.41).fromLocation)
        }

    @Test
    fun `the search button shows and the last started app's outline is red by default`() =
        runTest {
            // Files from before #90 and #93 don't have these yet.
            val settings = SettingsSerializer().read("""{"version":1,"appearance":{"lastApp":"Top"},"gestures":{}}""")

            assertTrue(settings.gestures.searchButton)
            assertEquals(LastAppOutline.Red, settings.appearance.lastAppOutline)
            assertEquals(LastAppOutline.Red, Appearance().lastAppOutline)
            // Nor names for apps (#99), nor a pause before opening any (#98).
            assertEquals(emptyList(), settings.labels)
            assertEquals(LaunchPauseSettings(), settings.launchPause)
        }

    @Test
    fun `the pause before opening is off and 5 seconds long by default, its length stored by name`() =
        runTest {
            val serializer = SettingsSerializer()
            assertEquals(emptySet(), Settings().launchPause.apps)
            assertEquals(5, Settings().launchPause.length.seconds)

            val json = serializer.write(Settings(launchPause = LaunchPauseSettings(length = PauseLength.Fifteen)))

            assertTrue(""""length":"Fifteen"""" in json, json)
            // A length from a newer version is the default one.
            val newer = serializer.read("""{"version":1,"launchPause":{"length":"Minute"}}""")
            assertEquals(LaunchPauseSettings(), newer.launchPause)
        }

    @Test
    fun `time limits are off by default, also in files from before #97, the reaction stored by name`() =
        runTest {
            val serializer = SettingsSerializer()
            val old = serializer.read("""{"version":1,"launchPause":{"length":"Ten"}}""")
            assertEquals(TimeLimitSettings(), old.timeLimits)
            assertEquals(false, Settings().timeLimits.enabled)

            val settings = Settings(timeLimits = TimeLimitSettings(enabled = true, atLimit = LimitAction.Mark))
            val json = serializer.write(settings)

            assertTrue(""""atLimit":"Mark"""" in json, json)
            assertEquals(settings, serializer.read(json))
            // A reaction from a newer version, like a hard block, asks instead.
            val newer = serializer.read("""{"version":1,"timeLimits":{"enabled":true,"atLimit":"Block"}}""")
            assertEquals(TimeLimitSettings(enabled = true, atLimit = LimitAction.Ask), newer.timeLimits)
        }

    @Test
    fun `the pixel world is on but reacts to nothing by default, also in files from before #101`() =
        runTest {
            val serializer = SettingsSerializer()
            val old = serializer.read("""{"version":1,"appearance":{"movingSky":{"mode":"Calm"}}}""")

            // A moving sky chosen before #101 keeps showing: the world only gates it.
            assertEquals(WorldSettings(), old.world)
            assertTrue(old.world.enabled)
            assertFalse(old.world.habits)
            assertFalse(old.world.notifications)
            // No numbers unless chosen (#101).
            assertFalse(old.world.details)
            assertEquals(120, old.world.goalMinutes)
            assertEquals(MovingSkyMode.Calm, old.appearance.movingSky.mode)
            // What a newer version adds to it is ignored.
            val newer = serializer.read("""{"version":1,"world":{"habits":true,"sounds":"chime"}}""")
            assertEquals(WorldSettings(habits = true), newer.world)
        }

    @Test
    fun `the pixel pet is off by default, also in files from before #94, its colour stored by name`() =
        runTest {
            val serializer = SettingsSerializer()
            assertEquals(PetSettings(enabled = false, skin = PetSkin.Ember, name = ""), Settings().pet)
            assertEquals(PetSettings(), serializer.read("""{"version":1,"world":{"habits":true}}""").pet)

            val json = serializer.write(Settings(pet = PetSettings(enabled = true, skin = PetSkin.Mint)))

            assertTrue(""""skin":"Mint"""" in json, json)
            // A colour from a newer version is the first one; the pet stays on.
            val newer = serializer.read("""{"version":1,"pet":{"enabled":true,"skin":"Dragon","hat":true}}""")
            assertEquals(PetSettings(enabled = true), newer.pet)
        }

    @Test
    fun `the pet is the critter, also in files from before #323, its kind stored by name`() =
        runTest {
            val serializer = SettingsSerializer()
            assertEquals(PetKind.Critter, Settings().pet.kind)
            // A pet stored before there were kinds is the critter it always was.
            val old = serializer.read("""{"version":1,"pet":{"enabled":true,"skin":"Mint","name":"Pixel"}}""")
            assertEquals(PetSettings(enabled = true, skin = PetSkin.Mint, name = "Pixel"), old.pet)
            assertEquals(PetKind.Critter, old.pet.kind)

            PetKind.entries.forEach { kind ->
                val json = serializer.write(Settings(pet = PetSettings(enabled = true, kind = kind)))
                assertTrue(""""kind":"${kind.name}"""" in json, json)
                assertEquals(kind, serializer.read(json).pet.kind)
            }
            // A kind from a newer version is the critter; the rest of the pet stays.
            val newer = serializer.read("""{"version":1,"pet":{"enabled":true,"kind":"Dragon","skin":"Plum"}}""")
            assertEquals(PetSettings(enabled = true, skin = PetSkin.Plum), newer.pet)
        }

    @Test
    fun `the daily goal is kept between half an hour and eight hours, the sky reacts only with the world on`() {
        assertEquals(Duration.ofHours(2), WorldSettings().goal)
        assertEquals(Duration.ofMinutes(30), WorldSettings(goalMinutes = 0).goal)
        assertEquals(Duration.ofHours(8), WorldSettings(goalMinutes = 10_000).goal)
        assertEquals(Duration.ofMinutes(90), WorldSettings(goalMinutes = 90).goal)

        assertFalse(WorldSettings().reacts)
        assertTrue(WorldSettings(habits = true).reacts)
        assertFalse(WorldSettings(enabled = false, habits = true).reacts)
    }

    @Test
    fun `the details on tap show only while the sky reacts to the day`() {
        assertFalse(WorldSettings().showsDetails)
        assertFalse(WorldSettings(details = true).showsDetails)
        assertFalse(WorldSettings(habits = true).showsDetails)
        assertTrue(WorldSettings(habits = true, details = true).showsDetails)
        assertFalse(WorldSettings(enabled = false, habits = true, details = true).showsDetails)
    }

    @Test
    fun `focus mode is off by default, also in files from before #95, its behaviour stored by name`() =
        runTest {
            val serializer = SettingsSerializer()
            val old = serializer.read("""{"version":1,"favorites":[]}""")

            assertEquals(FocusSettings(), old.focus)
            assertEquals(emptySet(), FocusSettings().apps)
            assertEquals(emptyList(), FocusSettings().schedules)
            assertEquals(FocusBehavior.GreyOut, FocusSettings().behavior)
            assertEquals(60, FocusSettings().minutes)
            assertEquals(null, FocusSettings().session)
            val json = serializer.write(Settings(focus = FocusSettings(behavior = FocusBehavior.Hide)))
            assertTrue(""""behavior":"Hide"""" in json, json)
            // A behaviour from a newer version is the default one; a schedule without values gets its defaults.
            val newer =
                serializer.read("""{"version":1,"focus":{"behavior":"Lock","schedules":[{}],"groups":["Games"]}}""")
            assertEquals(FocusSettings(schedules = listOf(FocusSchedule())), newer.focus)
        }

    @Test
    fun `groups survive a round trip, stored by name, and files from before #91 have none`() =
        runTest {
            val serializer = SettingsSerializer()
            assertEquals(GroupSettings(), serializer.read("""{"version":1,"favorites":[]}""").groups)
            val groups =
                GroupSettings(
                    listOf(
                        AppGroup("g1", "Spiele", GroupIcon.Games, listOf(maps, teams), GroupOrder.Custom),
                        AppGroup("g2", "Leer"),
                    ),
                    placement = GroupPlacement.Bottom,
                    appsInList = true,
                    opening = GroupOpening.PopUp,
                    order = GroupOrder.Custom,
                    appOrder = GroupOrder.Custom,
                )

            val json = serializer.write(Settings(groups = groups))

            assertEquals(groups, serializer.read(json).groups)
            assertTrue(""""icon":"Games"""" in json, json)
            assertTrue(""""placement":"Bottom"""" in json, json)
            assertTrue(""""opening":"PopUp"""" in json, json)
            // Nothing worked out is stored.
            assertTrue("shownName" !in json && "groupOf" !in json, json)
        }

    @Test
    fun `a group from a newer version or a damaged file still reads`() =
        runTest {
            val settings =
                SettingsSerializer().read(
                    """{"version":1,"groups":{"placement":"Spiral","opening":"Warp","order":"Size",""" +
                        """"groups":[{"icon":"Rocket","color":"red"},{"id":"g","name":"Chats","appOrder":"Size",""" +
                        """"apps":[{"packageName":"a","activityName":"a.Main","userSerial":0}]}]}}""",
                )

            assertEquals(GroupPlacement.Top, settings.groups.placement)
            assertEquals(GroupOpening.InList, settings.groups.opening)
            assertEquals(GroupOrder.Name, settings.groups.order)
            assertEquals(null, settings.groups.group("g")?.appOrder)
            assertEquals(AppGroup(), settings.groups.groups[0])
            assertEquals(listOf(AppKey("a", "a.Main", 0)), settings.groups.group("g")?.apps)
            // The one without an id is left out.
            assertEquals(
                setOf("g"),
                settings.groups.groupOf.values
                    .map { it.id }
                    .toSet(),
            )
        }

    @Test
    fun `files from before #96 have no sideways swipes and no gesture apps`() =
        runTest {
            val settings = SettingsSerializer().read("""{"version":1,"gestures":{"doubleTap":"Lock"}}""")

            assertEquals(Gestures(doubleTap = GestureAction.Lock), settings.gestures)
            assertEquals(GestureAction.Nothing, settings.gestures.swipeLeft)
            assertEquals(GestureAction.Nothing, settings.gestures.swipeRight)
            assertEquals(emptySet(), settings.gestures.appKeys)
        }

    @Test
    fun `the most used apps and the click as the search opens are on by default, also in older files`() =
        runTest {
            val serializer = SettingsSerializer()
            val older = serializer.read("""{"version":1,"gestures":{"webSearch":false}}""")

            assertTrue(Gestures().searchMostUsed && Gestures().searchVibration)
            assertTrue(older.gestures.searchMostUsed && older.gestures.searchVibration)
            val off = Settings(gestures = Gestures(searchMostUsed = false, searchVibration = false))
            val json = serializer.write(off)
            assertTrue(""""searchMostUsed":false""" in json && """"searchVibration":false""" in json, json)
            assertEquals(off, serializer.read(json))
        }

    @Test
    fun `notification settings from before #92 don't ignore silent notifications`() =
        runTest {
            val serializer = SettingsSerializer()
            val settings = serializer.read("""{"version":1,"notifications":{"dots":true}}""")

            assertEquals(NotificationSettings(dots = true, ignoreSilent = false), settings.notifications)
            val chosen = Settings(notifications = NotificationSettings(dots = true, ignoreSilent = true))
            val json = serializer.write(chosen)
            assertTrue(""""ignoreSilent":true""" in json, json)
            assertEquals(chosen, serializer.read(json))
        }

    @Test
    fun `a gesture that opens an app is stored by name, with its app`() =
        runTest {
            val serializer = SettingsSerializer()
            val clock = AppKey("pkg.clock", "pkg.clock.Main", 0)
            val settings = Settings(gestures = Gestures().with(Gesture.SwipeRight, GestureAction.App, clock))

            val json = serializer.write(settings)

            assertTrue(""""swipeRight":"App"""" in json, json)
            assertTrue(""""swipeRightApp":{"packageName":"pkg.clock"""" in json, json)
            assertEquals(settings, serializer.read(json))
        }

    @Test
    fun `the moving sky is off by default, also in files from before #81`() =
        runTest {
            val settings = SettingsSerializer().read("""{"version":1,"appearance":{"scanlines":true}}""")

            assertEquals(MovingSkySettings(), settings.appearance.movingSky)
            assertEquals(MovingSkyMode.Off, Appearance().movingSky.mode)
            assertEquals(MovingSkySpeed.Normal, Appearance().movingSky.speed)
            // Every group is on: the mode alone decides what shows.
            val sky = settings.appearance.movingSky
            assertTrue(sky.clouds && sky.nightSky && sky.birds && sky.ufo && sky.weatherEffects && sky.seasons)
        }

    @Test
    fun `moving sky settings survive a round trip, stored by name`() =
        runTest {
            val serializer = SettingsSerializer()
            val sky =
                MovingSkySettings(
                    MovingSkyMode.Lively,
                    MovingSkySpeed.Slow,
                    clouds = false,
                    ufo = false,
                    seasons = false,
                )
            val settings = Settings(appearance = Appearance(movingSky = sky))

            val json = serializer.write(settings)

            assertTrue(""""mode":"Lively"""" in json, json)
            assertTrue(""""speed":"Slow"""" in json, json)
            assertTrue(""""ufo":false""" in json && """"weatherEffects":true""" in json, json)
            assertEquals(settings, serializer.read(json))
        }

    @Test
    fun `the outline colour is stored by name`() =
        runTest {
            val serializer = SettingsSerializer()
            val settings = Settings(appearance = Appearance(lastAppOutline = LastAppOutline.Cyan))

            val json = serializer.write(settings)

            assertTrue(""""lastAppOutline":"Cyan"""" in json, json)
            assertEquals(settings, serializer.read(json))
        }

    @Test
    fun `the outline is rounded by default, its shape stored by name`() =
        runTest {
            val serializer = SettingsSerializer()
            // Files from before #112 don't have it yet.
            val old = serializer.read("""{"version":1,"appearance":{"lastAppOutline":"Cyan"}}""")
            assertEquals(LastAppOutlineShape.Rounded, old.appearance.lastAppOutlineShape)
            assertEquals(LastAppOutlineShape.Rounded, Appearance().lastAppOutlineShape)

            val settings = Settings(appearance = Appearance(lastAppOutlineShape = LastAppOutlineShape.Square))
            val json = serializer.write(settings)

            assertTrue(""""lastAppOutlineShape":"Square"""" in json, json)
            assertEquals(settings, serializer.read(json))
            // A shape from a newer version is the default one.
            val newer = serializer.read("""{"version":1,"appearance":{"lastAppOutlineShape":"Hexagon"}}""")
            assertEquals(LastAppOutlineShape.Rounded, newer.appearance.lastAppOutlineShape)
        }

    @Test
    fun `the rail shows every letter by default, also in files from before it could leave some out`() =
        runTest {
            val serializer = SettingsSerializer()
            val old = serializer.read("""{"version":1,"appearance":{"railOnlyWhileTouched":true}}""")
            assertFalse(old.appearance.railOnlyLettersWithApps)
            assertFalse(Appearance().railOnlyLettersWithApps)

            val settings = Settings(appearance = Appearance(railOnlyLettersWithApps = true))
            val json = serializer.write(settings)

            assertTrue(""""railOnlyLettersWithApps":true""" in json, json)
            assertEquals(settings, serializer.read(json))
        }

    @Test
    fun `the rail bends as before until told otherwise, and its distance stays in range (#386)`() =
        runTest {
            val serializer = SettingsSerializer()
            val old = serializer.read("""{"version":1,"appearance":{"railSize":"Medium"}}""").appearance
            assertEquals(RailCurve.Medium, old.railCurve)
            assertEquals(12, old.look.railDistanceDp)

            val settings = Settings(appearance = Appearance(railCurve = RailCurve.Strong, railDistanceDp = 48))
            assertEquals(settings, serializer.read(serializer.write(settings)))

            // Damaged or edited by hand: still on the screen.
            fun distance(dp: Int) = Appearance(railDistanceDp = dp).look.railDistanceDp
            assertEquals(0, distance(-20))
            assertEquals(72, distance(5000))
        }

    @Test
    fun `rail sizes are stored by name, so a new size per step reaches old files`() =
        runTest {
            val serializer = SettingsSerializer()
            val settings = Settings(appearance = Appearance(railSize = RailSize.Small))

            assertTrue(""""railSize":"Small"""" in serializer.write(settings))
            // The step a file names has today's size: Medium grew to Niagara's size, Small is the old Medium.
            val old = serializer.read("""{"version":1,"appearance":{"railSize":"Medium"}}""")
            assertEquals(20f, old.appearance.look.railSp)
            assertEquals(
                12f,
                serializer
                    .read(serializer.write(settings))
                    .appearance.look.railSp,
            )
        }

    @Test
    fun `a gesture to the list of all apps is stored by name`() =
        runTest {
            val serializer = SettingsSerializer()
            val settings = Settings(gestures = Gestures(swipeUp = GestureAction.AllApps))

            val json = serializer.write(settings)

            assertTrue(""""swipeUp":"AllApps"""" in json, json)
            assertEquals(settings, serializer.read(json))
        }

    @Test
    fun `a gesture that shows a surprise is stored by name, and files from before it read as before (#332)`() =
        runTest {
            val serializer = SettingsSerializer()
            val settings = Settings(gestures = Gestures(tripleTap = GestureAction.Surprise))

            val json = serializer.write(settings)

            assertTrue(""""tripleTap":"Surprise"""" in json, json)
            assertEquals(settings, serializer.read(json))
            // Older files never had it: their gestures read as they were written.
            val older = """{"version":1,"gestures":{"doubleTap":"Lock","tripleTap":"Cartridges"}}"""
            assertEquals(
                Gestures(doubleTap = GestureAction.Lock, tripleTap = GestureAction.Cartridges),
                serializer.read(older).gestures,
            )
        }

    @Test
    fun `cartridges survive a round trip, the parts put in stored by name`() =
        runTest {
            val serializer = SettingsSerializer()
            val work =
                Cartridge(
                    "00000000000000a1",
                    "Work",
                    CartridgeContent(
                        apps = CartridgeApps(listOf(teams), setOf(maps)),
                        look = CartridgeLook(accent = Accent.Cyan, sky = Sky.Ocean, textColour = TextColour.Cream),
                        iconStyle = IconStyleSetting.of(IconPreset.Mono),
                        gestures = Gestures(doubleTap = GestureAction.Lock),
                        focus = FocusSettings(apps = setOf(maps)),
                        limits = CartridgeLimits(TimeLimitSettings(enabled = true), LaunchPauseSettings(setOf(maps))),
                    ),
                    wifi = listOf("Office"),
                    place = CartridgePlace(52.52, 13.405, 500),
                )
            val settings =
                Settings(
                    cartridges =
                        CartridgeSettings(
                            // One with an NFC tag written (#102).
                            list = listOf(work, Cartridge("00000000000000b2", "Night", nfcTag = true)),
                            loaded = work.id,
                            applied = setOf("Apps", "Look"),
                            usual = CartridgeContent(apps = CartridgeApps(listOf(maps))),
                            showOnHome = false,
                            cause = CartridgeCause.Place,
                            seenWifi = work.id,
                            seenPlace = work.id,
                        ),
                )

            val json = serializer.write(settings)

            assertTrue(""""applied":["Apps","Look"]""" in json, json)
            assertTrue(""""wifi":["Office"]""" in json, json)
            assertTrue(""""cause":"Place"""" in json, json)
            assertTrue(""""place":{"latitude":52.52,"longitude":13.405,"radiusMeters":500}""" in json, json)
            assertEquals(settings, serializer.read(json))
        }

    @Test
    fun `files from before #102 have no cartridges, and the slot shows once there is one`() =
        runTest {
            val settings = SettingsSerializer().read("""{"version":1,"favorites":[]}""")

            assertEquals(CartridgeSettings(), settings.cartridges)
            assertTrue(settings.cartridges.showOnHome)
            assertEquals(CartridgeCause.Manual, settings.cartridges.cause)
            assertEquals(null, settings.cartridges.seenWifi)
            assertEquals(null, settings.cartridges.seenPlace)
        }

    @Test
    fun `parts and values from a newer version fall back instead of breaking the file`() =
        runTest {
            val settings =
                SettingsSerializer().read(
                    """{"version":1,"cartridges":{"list":[{"id":"00000000000000a1","name":"Work",""" +
                        """"content":{"look":{"accent":"Ultraviolet","sky":"Mars"},"widget":{"id":4}},""" +
                        """"triggers":{"bluetooth":"Car"}}],""" +
                        """"loaded":"00000000000000a1","applied":["Look","Widget"],"cause":"Bluetooth"}}""",
                )

            val work = settings.cartridges.current!!
            assertFalse(work.nfcTag)
            assertEquals(CartridgeLook(), work.content.look)
            assertEquals(setOf(CartridgePart.Look), work.parts)
            assertEquals(setOf(CartridgePart.Look), settings.cartridges.appliedParts)
            // Put in by something this version doesn't know: as if by hand, so no Wi-Fi takes it out.
            assertEquals(CartridgeCause.Manual, settings.cartridges.cause)
        }

    @Test
    fun `missing properties get their defaults`() =
        runTest {
            val settings =
                SettingsSerializer().read(
                    """{"version":1,"favorites":[{"packageName":"a","activityName":"a.Main","userSerial":0}]}""",
                )

            assertEquals(Settings(favorites = listOf(AppKey("a", "a.Main", 0))), settings)
        }

    @Test
    fun `values from a newer version don't break reading`() =
        runTest {
            val settings =
                SettingsSerializer().read(
                    """{"version":7,"widgets":[1,2],"appearance":{"clockFormat":"Binary"},"iconStyle":{"preset":"Hologram"}}""",
                )

            assertEquals(ClockFormat.System, settings.appearance.clockFormat)
            assertEquals(IconPreset.Default.style, settings.iconStyle.style)
            assertEquals(SettingsSchema.CURRENT_VERSION, settings.version)
        }

    @Test
    fun `unknown appearance and gesture values fall back to the defaults`() =
        runTest {
            val settings =
                SettingsSerializer().read(
                    """{"version":1,"appearance":{"accent":"Ultraviolet","sky":"Mars","clockSize":"Huge",""" +
                        """"lastAppOutline":"Magenta","scanlines":true,""" +
                        """"movingSky":{"mode":"Hyper","speed":"Warp","comets":false}},""" +
                        """"gestures":{"swipeUp":"Teleport","longPress":"Search"}}""",
                )

            assertEquals(Appearance(scanlines = true), settings.appearance)
            assertEquals(Gestures(longPress = GestureAction.Search), settings.gestures)
        }

    @Test
    fun `every preset survives the editor unchanged`() {
        IconPreset.entries.forEach { preset ->
            assertEquals(preset.style, CustomIconStyle.from(preset.style).toStyle(), preset.name)
        }
    }

    @Test
    fun `neon options survive a round trip, unknown colours fall back`() {
        val choice =
            IconChoice(
                IconStyleSetting.of(IconPreset.NeonLines).edited {
                    it.copy(neon = NeonSetting(NeonColours.Sweep, glow = false, pixelated = true))
                },
            )
        val decoded = SettingsSerializer.decodeIconChoice(SettingsSerializer.encode(choice))!!
        assertEquals(choice, decoded)
        assertEquals(NeonStyle(OutlineColours.Sweep, glow = false, pixelated = true), decoded.style.style.neon)

        val newer = SettingsSerializer.encode(choice).replace("\"Sweep\"", "\"Rainbow\"")
        assertEquals(
            NeonColours.Sampled,
            SettingsSerializer
                .decodeIconChoice(newer)!!
                .style.custom!!
                .neon!!
                .colours,
        )
    }

    @Test
    fun `editing a preset makes a custom style based on it`() {
        val edited = IconStyleSetting.of(IconPreset.Neon).edited { it.copy(grid = 32) }

        assertEquals(IconPreset.Neon, edited.basePreset)
        assertEquals(IconPreset.Neon.style.copy(grid = 32), edited.style)
        assertEquals(edited.style.copy(dithering = true), edited.edited { it.copy(dithering = true) }.style)
    }

    @Test
    fun `damaged custom values are brought into range`() =
        runTest {
            val settings =
                SettingsSerializer().read(
                    """{"version":1,"iconStyle":{"preset":"Pocket","custom":{"grid":7,"palette":"Adaptive",""" +
                        """"colors":900,"intensity":4.5,"outlineColor":0,"masked":false}}}""",
                )

            val style = settings.iconStyle.style
            assertEquals(24, style.grid)
            assertEquals(Palette.Adaptive(32), style.palette)
            assertEquals(1f, style.intensity)
            assertEquals(0xFF000000.toInt(), style.outlineColor)
            assertEquals(IconShape.FreeStanding, style.shape)
            assertEquals(Palette.MonochromeTint(0xFFF2EEFF.toInt(), 2), PaletteChoice.Mono.toPalette(1))
            assertEquals(Palette.Original, PaletteChoice.Original.toPalette(5))
        }

    @Test
    fun `icon choices survive a JSON round trip, other text gives null`() {
        val choice =
            IconChoice(
                IconStyleSetting.of(IconPreset.Mono).edited { it.copy(colors = 6) },
                IconLayer.Foreground,
                "f".repeat(64),
            )

        assertEquals(choice, SettingsSerializer.decodeIconChoice(SettingsSerializer.encode(choice)))
        assertEquals(null, SettingsSerializer.decodeIconChoice("not json"))
    }

    @Test
    fun `older files are upgraded step by step`() =
        runTest {
            // A made-up history: v1 called the favorites "pinned", v2 added a flag that v3 dropped again.
            val steps =
                mapOf(
                    1 to SchemaStep { json -> JsonObject(json - "pinned" + ("favorites" to json.getValue("pinned"))) },
                    2 to SchemaStep { json -> JsonObject(json + ("legacy" to JsonPrimitive(true))) },
                )
            val serializer = SettingsSerializer(steps, currentVersion = 3)

            val settings =
                serializer.read(
                    """{"version":1,"pinned":[{"packageName":"a","activityName":"a.Main","userSerial":0}]}""",
                )

            assertEquals(listOf(AppKey("a", "a.Main", 0)), settings.favorites)
            assertEquals(3, settings.version)
            assertTrue(serializer.write(settings).startsWith("""{"version":3,"""))
        }

    @Test
    fun `a file without a version counts as the first version`() =
        runTest {
            val steps = mapOf(1 to SchemaStep { JsonObject(it + ("hidden" to JsonPrimitive("bad"))) })

            assertFailsWith<CorruptionException> { SettingsSerializer(steps, currentVersion = 2).read("{}") }
        }

    @Test
    fun `a missing upgrade step is corruption`() =
        runTest {
            assertFailsWith<CorruptionException> {
                SettingsSerializer(
                    emptyMap(),
                    currentVersion = 2,
                ).read("""{"version":1}""")
            }
        }

    @Test
    fun `unreadable files are corruption`() =
        runTest {
            listOf("", "{", "[]", "null", """{"version":"one"}""", """{"favorites":"Maps"}""").forEach { broken ->
                assertFailsWith<CorruptionException>(broken) { SettingsSerializer().read(broken) }
            }
        }

    @Test
    fun `groups among the favorites survive a round trip, also in a cartridge, each once (#91)`() =
        runTest {
            val serializer = SettingsSerializer()
            val all = FavoriteGroup(null, 0)
            val games = FavoriteGroup("g1", 1)
            val content = CartridgeContent(apps = CartridgeApps(listOf(maps), groups = listOf(all, games, games)))
            val settings =
                Settings(
                    favorites = listOf(maps),
                    favoriteGroups = listOf(all, games, all.copy(position = 7)),
                    cartridges = CartridgeSettings(list = listOf(Cartridge("c1", "Work", content))),
                )

            val read = serializer.read(serializer.write(settings))

            assertEquals(listOf(all, games), read.favoriteGroups)
            assertEquals(
                listOf(all, games),
                read.cartridges.list
                    .single()
                    .content.apps
                    ?.groups,
            )
            assertEquals(emptyList(), serializer.read("""{"version":1,"favorites":[]}""").favoriteGroups)
        }
}
