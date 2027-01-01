package io.github.nobuddyorg.pixelbuddy.core.data.settings

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.cash.turbine.test
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppGroup
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import io.github.nobuddyorg.pixelbuddy.core.data.apps.FavoriteGroup
import io.github.nobuddyorg.pixelbuddy.core.data.apps.FavoriteRef
import io.github.nobuddyorg.pixelbuddy.core.data.apps.FavoriteShortcut
import io.github.nobuddyorg.pixelbuddy.core.data.apps.GroupSettings
import io.github.nobuddyorg.pixelbuddy.core.data.background.BackgroundStore
import io.github.nobuddyorg.pixelbuddy.core.data.icons.CustomIconStore
import io.github.nobuddyorg.pixelbuddy.core.data.icons.IconLayer
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.IconPreset
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
@OptIn(ExperimentalCoroutinesApi::class) // Virtual time (advanceUntilIdle) is still experimental.
class SettingsRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val file: File by lazy { File(folder.root, SettingsRepository.FILE_PATH) }

    private val maps = key("maps")
    private val bahn = key("bahn")
    private val zug = key("zug")

    private fun key(name: String) = AppKey("pkg.$name", "pkg.$name.Main", 0)

    /** A store that lives until [job] is cancelled, like one per app process. */
    private fun TestScope.open(job: Job = Job()): SettingsRepository =
        SettingsRepository.create(file, StandardTestDispatcher(testScheduler) + job)

    @Test
    fun `a new install starts with defaults`() =
        runTest {
            val job = Job()

            assertEquals(Settings(), open(job).settings.first())
            job.cancel()
        }

    @Test
    fun `favorites are added at the end, once`() =
        runTest {
            val job = Job()
            val settings = open(job)

            settings.favorites.test {
                assertEquals(emptyList(), awaitItem())
                settings.addFavorite(maps)
                assertEquals(listOf(maps), awaitItem())
                settings.addFavorite(bahn)
                assertEquals(listOf(maps, bahn), awaitItem())
                settings.addFavorite(maps)
                settings.removeFavorite(maps)
                assertEquals(listOf(bahn), awaitItem())
            }
            job.cancel()
        }

    @Test
    fun `favorites can be reordered`() =
        runTest {
            val job = Job()
            val settings = open(job)
            listOf(maps, bahn, zug).forEach { settings.addFavorite(it) }

            settings.moveFavorite(zug, -1)
            assertEquals(listOf(maps, zug, bahn), settings.favorites.first())
            settings.moveFavorite(maps, 5)
            assertEquals(listOf(zug, bahn, maps), settings.favorites.first())
            settings.moveFavorite(zug, -1)
            settings.moveFavorite(key("unknown"), 1)
            assertEquals(listOf(zug, bahn, maps), settings.favorites.first())
            job.cancel()
        }

    @Test
    fun `moves count in the favorites home shows, not in the stored ones (#148)`() =
        runTest {
            val job = Job()
            val settings = open(job)
            val waiting = key("waiting")
            // Stored [maps, waiting, bahn]; home shows [maps, bahn] while "waiting" isn't installed.
            listOf(maps, waiting, bahn).forEach { settings.addFavorite(it) }
            val shown = listOf(maps, bahn)

            settings.moveFavorite(bahn, -1, shown)
            assertEquals(listOf(bahn, maps), settings.favorites.first().filter { it in shown })
            settings.moveFavorite(bahn, 1, listOf(bahn, maps))
            assertEquals(listOf(maps, bahn), settings.favorites.first().filter { it in shown })
            assertEquals(3, settings.favorites.first().size)
            job.cancel()
        }

    @Test
    fun `dragging past hidden favorites lands next to the shown one it passed (#148)`() =
        runTest {
            val job = Job()
            val settings = open(job)
            val hidden1 = key("hidden1")
            val hidden2 = key("hidden2")
            listOf(maps, hidden1, bahn, hidden2, zug).forEach { settings.addFavorite(it) }

            // A drag of zug from the third shown place to the first.
            settings.moveFavorite(zug, -2, listOf(maps, bahn, zug))
            assertEquals(listOf(zug, maps, hidden1, bahn, hidden2), settings.favorites.first())
            // And of zug back to the end.
            settings.moveFavorite(zug, 2, listOf(zug, maps, bahn))
            assertEquals(listOf(maps, hidden1, bahn, zug, hidden2), settings.favorites.first())
            // An app home doesn't show stays where it is.
            settings.moveFavorite(hidden1, 1, listOf(maps, bahn, zug))
            assertEquals(listOf(maps, hidden1, bahn, zug, hidden2), settings.favorites.first())
            job.cancel()
        }

    @Test
    fun `a shortcut pinned to home is a favorite that is moved and removed like an app (#265)`() =
        runTest {
            val job = Job()
            val settings = open(job)
            val chat = FavoriteShortcut(key("chat"), "anna", "Anna")
            val anna = chat.ref
            listOf(maps, bahn).forEach { settings.addFavorite(it) }

            settings.addFavoriteShortcut(chat)
            settings.addFavorite(zug)
            assertEquals(
                listOf(FavoriteRef.App(maps), FavoriteRef.App(bahn), anna, FavoriteRef.App(zug)),
                settings.settings.first().favoriteOrder,
            )
            // The apps alone are as an older version reads them.
            assertEquals(listOf(maps, bahn, zug), settings.favorites.first())
            assertEquals(listOf(chat.copy(position = 2)), settings.favoriteShortcuts.first())

            val shown = settings.settings.first().favoriteOrder
            settings.moveFavorite(anna, -2, shown)
            assertEquals(
                anna,
                settings.settings
                    .first()
                    .favoriteOrder
                    .first(),
            )
            settings.moveFavorite(FavoriteRef.App(zug), -1, settings.settings.first().favoriteOrder)
            assertEquals(
                listOf(anna, FavoriteRef.App(maps), FavoriteRef.App(zug), FavoriteRef.App(bahn)),
                settings.settings.first().favoriteOrder,
            )
            // Added again, it keeps its place and gets the new name.
            settings.addFavoriteShortcut(chat.copy(label = "Anna B."))
            assertEquals(listOf(chat.copy(label = "Anna B.", position = 0)), settings.favoriteShortcuts.first())

            // An app taken off the favorites leaves the shortcut where it was.
            settings.removeFavorite(maps)
            assertEquals(
                anna,
                settings.settings
                    .first()
                    .favoriteOrder
                    .first(),
            )
            settings.removeFavorite(anna)
            assertEquals(listOf(zug, bahn), settings.favorites.first())
            assertEquals(emptyList(), settings.favoriteShortcuts.first())
            job.cancel()
        }

    @Test
    fun `favorite shortcuts go with their app, or once they are no longer pinned, in cartridges too (#265)`() =
        runTest {
            val job = Job()
            val settings = open(job)
            val chat = FavoriteShortcut(key("chat"), "anna", "Anna")
            val inbox = FavoriteShortcut(maps, "inbox", "Inbox")
            settings.addFavorite(bahn)
            settings.addFavoriteShortcut(chat)
            settings.addFavoriteShortcut(inbox)
            settings.update { s ->
                s.withCartridges {
                    it.copy(usual = CartridgeContent.of(s, setOf(CartridgePart.Apps)))
                }
            }
            assertTrue(key("chat") in settings.storedApps())

            settings.forget(setOf(maps))
            assertEquals(listOf(chat.copy(position = 1)), settings.favoriteShortcuts.first())
            assertEquals(
                listOf(chat.copy(position = 1)),
                settings.settings
                    .first()
                    .cartridges.usual.apps
                    ?.shortcuts,
            )

            settings.forgetShortcuts(setOf(chat.ref))
            assertEquals(emptyList(), settings.favoriteShortcuts.first())
            assertEquals(
                emptyList(),
                settings.settings
                    .first()
                    .cartridges.usual.apps
                    ?.shortcuts,
            )
            assertEquals(listOf(bahn), settings.favorites.first())
            job.cancel()
        }

    @Test
    fun `hiding removes the favorite and unhiding brings the app back`() =
        runTest {
            val job = Job()
            val settings = open(job)
            settings.addFavorite(maps)

            settings.hidden.test {
                assertEquals(emptySet(), awaitItem())
                settings.hide(maps)
                assertEquals(setOf(maps), awaitItem())
                assertEquals(emptyList(), settings.favorites.first())
                settings.unhide(maps)
                assertEquals(emptySet(), awaitItem())
            }
            job.cancel()
        }

    @Test
    fun `forgotten apps disappear everywhere`() =
        runTest {
            val job = Job()
            val settings = open(job)
            settings.addFavorite(maps)
            settings.addFavorite(zug)
            settings.hide(bahn)
            settings.update {
                it.copy(
                    iconOverrides = listOf(IconOverride(maps, IconStyleSetting.of(IconPreset.Mono))),
                    gestures =
                        Gestures()
                            .with(Gesture.SwipeLeft, GestureAction.App, bahn)
                            .with(Gesture.DoubleTap, GestureAction.App, zug),
                )
            }
            val renamed = key("renamed")
            settings.rename(renamed, "Trains")
            settings.rename(zug, "Train")
            val paused = key("paused")
            settings.setLaunchPause(paused, on = true)
            settings.setLaunchPause(zug, on = true)
            val limited = key("limited")
            settings.update { it.withTimeLimit(limited, 30).withTimeLimit(zug, 60) }
            val focusing = key("focusing")
            settings.updateFocus { it.withApp(focusing, on = true).withApp(zug, on = true) }
            val grouped = key("grouped")
            val travel = AppGroup("travel", "Travel", apps = listOf(grouped, zug))
            settings.update { it.withGroups { g -> g.withGroup(travel) } }
            assertEquals(setOf(maps, zug, bahn, renamed, paused, limited, focusing, grouped), settings.storedApps())

            settings.forget(setOf(maps, bahn, renamed, paused, limited, focusing, grouped))
            settings.forget(emptySet())

            val after = settings.settings.first()
            assertEquals(listOf(zug), after.favorites)
            assertEquals(emptySet(), after.hidden)
            assertEquals(emptyList(), after.iconOverrides)
            assertEquals(listOf(AppLabel(zug, "Train")), after.labels)
            assertEquals(setOf(zug), after.launchPause.apps)
            assertEquals(listOf(AppLimit(zug, 60)), after.timeLimits.limits)
            assertEquals(setOf(zug), after.focus.apps)
            // The group stays, with the apps still there (#91).
            assertEquals(listOf(zug), after.groups.group("travel")?.apps)
            assertEquals(null, after.weather.tapApp)
            // The swipe still opens an app, but none: home says so (#96). The double tap's app is still there.
            assertEquals(GestureAction.App, after.gestures.swipeLeft)
            assertEquals(null, after.gestures.app(Gesture.SwipeLeft))
            assertEquals(zug, after.gestures.app(Gesture.DoubleTap))
            job.cancel()
        }

    @Test
    fun `apps are renamed and get their own names back`() =
        runTest {
            val job = Job()
            val settings = open(job)

            settings.labels.test {
                assertEquals(emptyMap(), awaitItem())
                settings.rename(maps, "  Karten ")
                assertEquals(mapOf(maps to "Karten"), awaitItem())
                settings.rename(bahn, "Zug")
                assertEquals(mapOf(maps to "Karten", bahn to "Zug"), awaitItem())
                settings.rename(maps, "Navi")
                assertEquals(mapOf(maps to "Navi", bahn to "Zug"), awaitItem())
                settings.rename(bahn, null)
                assertEquals(mapOf(maps to "Navi"), awaitItem())
                settings.rename(maps, " ")
                assertEquals(emptyMap(), awaitItem())
                // Unchanged settings elsewhere don't emit again.
                settings.addFavorite(zug)
                expectNoEvents()
            }
            job.cancel()
        }

    @Test
    fun `apps get a pause before opening and lose it again`() =
        runTest {
            val job = Job()
            val settings = open(job)

            settings.launchPause.test {
                assertEquals(LaunchPauseSettings(), awaitItem())
                settings.setLaunchPause(maps, on = true)
                assertEquals(setOf(maps), awaitItem().apps)
                settings.setLaunchPause(bahn, on = true)
                assertEquals(setOf(maps, bahn), awaitItem().apps)
                // Once is enough.
                settings.setLaunchPause(maps, on = true)
                settings.setLaunchPause(maps, on = false)
                assertEquals(setOf(bahn), awaitItem().apps)
                settings.update { it.copy(launchPause = it.launchPause.copy(length = PauseLength.Fifteen)) }
                assertEquals(LaunchPauseSettings(setOf(bahn), PauseLength.Fifteen), awaitItem())
                // Unchanged settings elsewhere don't emit again.
                settings.addFavorite(zug)
                expectNoEvents()
            }
            job.cancel()
        }

    @Test
    fun `names from a file are cleaned up before home shows them`() =
        runTest {
            val job = Job()
            val settings = open(job)
            settings.update {
                it.copy(
                    labels =
                        listOf(
                            AppLabel(maps, "Two\nlines"),
                            AppLabel(bahn, " \t "),
                            AppLabel(zug, "x".repeat(99)),
                        ),
                )
            }

            assertEquals(
                mapOf(maps to "Two lines", zug to "x".repeat(AppLabel.MAX_LENGTH)),
                settings.labels.first(),
            )
            job.cancel()
        }

    @Test
    fun `appearance and gestures are observed on their own`() =
        runTest {
            val job = Job()
            val settings = open(job)

            settings.appearance.test {
                assertEquals(Appearance(), awaitItem())
                settings.addFavorite(maps)
                settings.update { it.copy(appearance = it.appearance.copy(accent = Accent.Cyan, sky = Sky.Ocean)) }
                assertEquals(Appearance(accent = Accent.Cyan, sky = Sky.Ocean), awaitItem())
            }
            settings.gestures.test {
                assertEquals(Gestures(), awaitItem())
                settings.update { it.copy(gestures = Gestures(swipeUp = GestureAction.Nothing)) }
                assertEquals(GestureAction.Nothing, awaitItem().swipeUp)
            }
            job.cancel()
        }

    @Test
    fun `apps go into a group and out again, and the groups are observed on their own (#91)`() =
        runTest {
            val job = Job()
            val settings = open(job)

            settings.groups.test {
                assertEquals(GroupSettings(), awaitItem())
                settings.update { it.withGroups { g -> g.withGroup(AppGroup("travel", "Travel")) } }
                assertEquals(listOf("travel"), awaitItem().groups.map { it.id })
                settings.setGroup(maps, "travel")
                assertEquals(listOf(maps), awaitItem().group("travel")?.apps)
                // Hidden, it keeps its group, for when it shows again.
                settings.hide(maps)
                expectNoEvents()
                settings.setGroup(maps, null)
                assertEquals(emptyList(), awaitItem().group("travel")?.apps)
            }
            job.cancel()
        }

    @Test
    fun `time limits are observed on their own`() =
        runTest {
            val job = Job()
            val settings = open(job)

            settings.timeLimits.test {
                assertEquals(TimeLimitSettings(), awaitItem())
                settings.update { it.withTimeLimit(maps, 30) }
                assertEquals(listOf(AppLimit(maps, 30)), awaitItem().limits)
                settings.update { it.copy(timeLimits = it.timeLimits.copy(enabled = true)) }
                assertTrue(awaitItem().enabled)
                // Unchanged time limits don't emit again.
                settings.addFavorite(bahn)
                expectNoEvents()
            }
            job.cancel()
        }

    @Test
    fun `the pixel world is observed on its own`() =
        runTest {
            val job = Job()
            val settings = open(job)

            settings.world.test {
                assertEquals(WorldSettings(), awaitItem())
                settings.update { it.copy(world = it.world.copy(habits = true)) }
                assertTrue(awaitItem().habits)
                // An unchanged world doesn't emit again (#101).
                settings.addFavorite(bahn)
                expectNoEvents()
            }
            job.cancel()
        }

    @Test
    fun `the pixel pet is observed on its own`() =
        runTest {
            val job = Job()
            val settings = open(job)

            settings.pet.test {
                assertEquals(PetSettings(), awaitItem())
                settings.update { it.copy(pet = it.pet.copy(enabled = true, name = "Pixel")) }
                assertEquals(PetSettings(enabled = true, name = "Pixel"), awaitItem())
                // Neither the pixel world nor anything else makes it emit again (#94).
                settings.update { it.copy(world = it.world.copy(enabled = false)) }
                settings.addFavorite(bahn)
                expectNoEvents()
            }
            job.cancel()
        }

    @Test
    fun `the setup starts at the home app and its steps go both ways`() =
        runTest {
            val job = Job()
            val settings = open(job)

            settings.setupStep.test {
                assertEquals(SetupStep.HomeApp, awaitItem())
                settings.update { it.copy(setup = it.setup.next) }
                assertEquals(SetupStep.Favorites, awaitItem())
            }
            job.cancel()
            assertEquals(SetupStep.Done, SetupStep.Done.next)
            assertEquals(SetupStep.HomeApp, SetupStep.HomeApp.previous)
            assertEquals(SetupStep.Look, SetupStep.Weather.previous)
            assertEquals(SetupStep.Favorites, SetupStep.Look.previous)
        }

    @Test
    fun `the long press opens the settings while no swipe does`() {
        assertEquals(GestureAction.Settings, Gestures(longPress = GestureAction.Search).effectiveLongPress)
        assertEquals(
            GestureAction.Search,
            Gestures(swipeDown = GestureAction.Settings, longPress = GestureAction.Search).effectiveLongPress,
        )
        assertEquals(
            GestureAction.Nothing,
            Gestures(swipeUp = GestureAction.Settings, longPress = GestureAction.Nothing).effectiveLongPress,
        )
    }

    @Test
    fun `every sky stays readable and has four stops`() {
        Sky.entries.forEach { sky ->
            assertEquals(4, sky.stops.size, sky.name)
            // The bottom is no brighter than the default orange, so light text stays readable.
            assertTrue(luminance(sky.stops.last()) <= luminance(Sky.Dusk.stops.last()) + 1e-6, sky.name)
        }
    }

    private fun luminance(argb: Int): Double {
        fun linear(channel: Int): Double {
            val c = channel / 255.0
            return if (c <= 0.03928) c / 12.92 else Math.pow((c + 0.055) / 1.055, 2.4)
        }
        return 0.2126 * linear(argb shr 16 and 0xFF) + 0.7152 * linear(argb shr 8 and 0xFF) +
            0.0722 * linear(argb and 0xFF)
    }

    @Test
    fun `imported apps wait for their install instead of being forgotten`() =
        runTest {
            val job = Job()
            val settings = open(job)
            settings.update { it.copy(favorites = listOf(maps, bahn), waitingApps = setOf(maps, bahn)) }

            assertEquals(emptySet(), settings.storedApps())
            settings.installed(setOf(maps))
            assertEquals(setOf(maps), settings.storedApps())
            assertEquals(setOf(bahn), settings.settings.first().waitingApps)
            // Nothing waiting: no write needed.
            settings.installed(setOf(zug))

            settings.forget(setOf(maps))
            assertEquals(listOf(bahn), settings.favorites.first())
            job.cancel()
        }

    @Test
    fun `weather settings are updated on their own`() =
        runTest {
            val job = Job()
            val settings = open(job)

            settings.weather.test {
                assertEquals(WeatherSettings(), awaitItem())
                settings.updateWeather { it.copy(enabled = true, approximateLocation = true) }
                val on = awaitItem()
                assertTrue(on.enabled && on.hasLocation)
            }
            job.cancel()
        }

    @Test
    fun `focus settings are observed and updated on their own`() =
        runTest {
            val job = Job()
            val settings = open(job)

            settings.focus.test {
                assertEquals(FocusSettings(), awaitItem())
                settings.updateFocus { it.withApp(maps, on = true).copy(behavior = FocusBehavior.Hide) }
                assertEquals(FocusSettings(apps = setOf(maps), behavior = FocusBehavior.Hide), awaitItem())
                // Other settings don't touch it.
                settings.addFavorite(bahn)
                settings.updateFocus { it.withApp(maps, on = false) }
                assertEquals(FocusSettings(behavior = FocusBehavior.Hide), awaitItem())
            }
            job.cancel()
        }

    @Test
    fun `the apps of cartridges count as stored and are forgotten in them too (#102)`() =
        runTest {
            val job = Job()
            val settings = open(job)
            val work =
                Cartridge(
                    "00000000000000a1",
                    "Work",
                    CartridgeContent(apps = CartridgeApps(favorites = listOf(maps, zug), hidden = setOf(bahn))),
                )
            val usual = CartridgeContent(apps = CartridgeApps(favorites = listOf(bahn)))
            settings.update { it.copy(cartridges = CartridgeSettings(list = listOf(work), usual = usual)) }

            settings.cartridges.test {
                assertEquals(listOf(work), awaitItem().list)
                assertEquals(setOf(maps, zug, bahn), settings.storedApps())

                settings.forget(setOf(maps, bahn))

                val after = awaitItem()
                assertEquals(
                    CartridgeApps(favorites = listOf(zug)),
                    after.list
                        .single()
                        .content.apps,
                )
                assertEquals(CartridgeApps(), after.usual.apps)
                assertEquals(setOf(zug), settings.storedApps())
            }
            job.cancel()
        }

    @Test
    fun `icon styles combine the global style and overrides`() =
        runTest {
            val job = Job()
            val settings = open(job)

            settings.update {
                it.copy(
                    iconStyle = IconStyleSetting.of(IconPreset.Neon),
                    iconOverrides = listOf(IconOverride(maps, IconStyleSetting.of(IconPreset.Mono))),
                )
            }

            val styles = settings.iconStyles.first()
            assertEquals(IconPreset.Mono.style, styles.styleFor(maps))
            assertEquals(IconPreset.Neon.style, styles.styleFor(bahn))
            job.cancel()
        }

    @Test
    fun `an app's own icon wins over the global style and only for that app`() {
        val picture = "0".repeat(64)
        val settings =
            Settings(iconStyle = IconStyleSetting.of(IconPreset.Neon))
                .withIconOverride(maps, IconChoice(IconStyleSetting.of(IconPreset.Mono), IconLayer.Foreground))
                .withIconOverride(maps, IconChoice(IconStyleSetting.of(IconPreset.Pocket), image = picture))
        val styles = IconStyles(settings.iconStyle.style, settings.iconOverrides.associate { it.app to it.look })

        // Setting it again replaced the first override.
        assertEquals(1, settings.iconOverrides.size)
        assertEquals(IconLook(IconPreset.Pocket.style, image = picture), styles.lookFor(maps))
        assertEquals(IconLook(IconPreset.Neon.style), styles.lookFor(bahn))
        assertEquals(setOf(picture), settings.iconImages)
        assertEquals(settings.iconOverrideFor(maps)?.choice?.image, picture)

        val reset = settings.withoutIconOverride(maps)
        assertEquals(null, reset.iconOverrideFor(maps))
        assertEquals(emptySet(), reset.iconImages)
    }

    @Test
    fun `a picture name that isn't one of ours is ignored`() {
        val override = IconOverride(maps, image = "../../shared_prefs/x")

        assertEquals(null, override.look.image)
    }

    @Test
    fun `settings survive a restart`() =
        runTest {
            val first = Job()
            open(first).apply {
                addFavorite(zug)
                addFavorite(maps)
                hide(bahn)
            }
            first.cancel()
            first.join()

            val second = Job()
            val settings = open(second).settings.first()

            assertEquals(listOf(zug, maps), settings.favorites)
            assertEquals(setOf(bahn), settings.hidden)
            second.cancel()
        }

    @Test
    fun `a corrupt file is replaced with defaults, its copy kept until the next start (#278)`() =
        runTest {
            file.parentFile!!.mkdirs()
            file.writeText("{\"favorites\": [garbage")
            val copy = File(file.path + ".corrupt")
            val job = Job()
            val settings = open(job)

            assertEquals(Settings(), settings.settings.first())
            settings.addFavorite(maps)
            assertEquals(listOf(maps), settings.favorites.first())
            assertEquals("{\"favorites\": [garbage", copy.readText())
            assertTrue(file.readText().contains("pkg.maps"))
            job.cancel()
            job.join()

            val next = Job()
            assertEquals(listOf(maps), open(next).favorites.first())
            assertFalse(copy.exists())
            next.cancel()
        }

    @Test
    fun `after an unreadable file the pictures it named are kept, with the copy, until the next start (#228)`() =
        runTest {
            file.parentFile!!.mkdirs()
            file.writeText("{\"favorites\": [garbage")
            val icon = folder.newFolder("icons").resolve("a1.png").apply { writeText("icon") }
            val background = folder.newFolder("backgrounds").resolve("b2.jpg").apply { writeText("sky") }
            val job = Job()
            val settings = open(job)
            val cleanup =
                PictureCleanup(
                    settings,
                    CustomIconStore(icon.parentFile!!),
                    BackgroundStore(background.parentFile!!),
                )
            val backgrounds = launch { cleanup.backgroundsWhileRunning() }

            cleanup.icons()
            advanceUntilIdle()

            assertTrue(settings.replacedUnreadable)
            assertTrue(icon.isFile && background.isFile)
            assertTrue(File(file.path + ".corrupt").isFile)
            backgrounds.cancel()
            job.cancel()
        }

    @Test
    fun `with a readable file, pictures nothing names are deleted`() =
        runTest {
            val icon = folder.newFolder("icons").resolve("a1.png").apply { writeText("icon") }
            val background = folder.newFolder("backgrounds").resolve("b2.jpg").apply { writeText("sky") }
            val job = Job()
            val settings = open(job)
            val cleanup =
                PictureCleanup(
                    settings,
                    CustomIconStore(icon.parentFile!!),
                    BackgroundStore(background.parentFile!!),
                )
            val backgrounds = launch { cleanup.backgroundsWhileRunning() }

            cleanup.icons()
            advanceUntilIdle()

            assertFalse(settings.replacedUnreadable)
            assertFalse(icon.exists() || background.exists())
            backgrounds.cancel()
            job.cancel()
        }

    @Test
    fun `a group is a favorite until it is taken off or deleted, and so is the one with all groups (#91)`() =
        runTest {
            val job = Job()
            val settings = open(job)
            val games = AppGroup("games", "Spiele", apps = listOf(zug))
            settings.addFavorite(maps)
            settings.update { s ->
                s
                    .withGroups { it.withGroup(games).withGroup(AppGroup("chats", "Chats")) }
                    .withFavoriteGroup("games")
                    .withFavoriteGroup("chats")
                    .withFavoriteGroup(null)
                    // Already one: it keeps its place.
                    .withFavoriteGroup("games")
            }
            val (game, chat, all) = listOf("games", "chats", null).map(FavoriteRef::Group)
            assertEquals(
                listOf(FavoriteRef.App(maps), game, chat, all),
                settings.settings.first().favoriteOrder,
            )

            settings.moveFavorite(all, -3, settings.settings.first().favoriteOrder)
            settings.removeFavorite(chat)
            assertEquals(listOf(all, FavoriteRef.App(maps), game), settings.settings.first().favoriteOrder)
            assertEquals(
                listOf(FavoriteGroup(null, 0), FavoriteGroup("games", 2)),
                settings.favoriteGroups.first(),
            )

            // Its apps uninstalled it stays, deleted it goes; the one with all groups doesn't.
            settings.forget(setOf(zug))
            assertEquals(true, settings.settings.first().isFavoriteGroup("games"))
            settings.update { s -> s.withGroups { it.without("games") } }
            assertEquals(listOf(all, FavoriteRef.App(maps)), settings.settings.first().favoriteOrder)
            settings.update { it.withFavoriteGroup(null, on = false) }
            assertEquals(listOf<FavoriteRef>(FavoriteRef.App(maps)), settings.settings.first().favoriteOrder)
            job.cancel()
        }
}
