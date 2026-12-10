package io.github.nobuddyorg.pixelbuddy.core.data.settings

import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.io.ByteArrayOutputStream
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The phone's wallpaper as home's background (#266), and the sync it allows. */
class PhoneWallpaperTest {
    private val wallpaper = BackgroundPicture(phoneWallpaper = true)

    @Test
    fun `off by default, so existing settings keep the sky or their picture`() {
        assertEquals(BackgroundSource.Sky, Appearance().background.source)
        assertEquals(BackgroundSource.Picture, BackgroundPicture(image = "a".repeat(64)).source)
        assertFalse(Settings().appearance.background.phoneWallpaper)
    }

    @Test
    fun `while home shows the phone's wallpaper the sync never writes the home screen, the lock screen can stay`() {
        assertEquals(WallpaperSync.Off, WallpaperSync.Home.allowedWith(wallpaper))
        assertEquals(WallpaperSync.Lock, WallpaperSync.Both.allowedWith(wallpaper))
        assertEquals(WallpaperSync.Lock, WallpaperSync.Lock.allowedWith(wallpaper))
        assertEquals(WallpaperSync.Off, WallpaperSync.Off.allowedWith(wallpaper))
        // With the sky or a picture, every sync stays as chosen.
        WallpaperSync.entries.forEach { sync ->
            assertEquals(sync, sync.allowedWith(BackgroundPicture()))
            assertEquals(sync, sync.allowedWith(BackgroundPicture(image = "a".repeat(64))))
        }
    }

    @Test
    fun `choosing the phone's wallpaper drops the picture and the sync onto the home screen`() {
        val appearance =
            Appearance(wallpaperSync = WallpaperSync.Both, background = BackgroundPicture(image = "a".repeat(64)))

        val chosen = appearance.withBackgroundSource(BackgroundSource.PhoneWallpaper)

        assertEquals(BackgroundSource.PhoneWallpaper, chosen.background.source)
        assertNull(chosen.background.image)
        assertEquals(WallpaperSync.Lock, chosen.wallpaperSync)
        // Back to the sky: the wallpaper is off again, the sync stays where it was put.
        val sky = chosen.withBackgroundSource(BackgroundSource.Sky)
        assertEquals(BackgroundSource.Sky, sky.background.source)
        assertEquals(WallpaperSync.Lock, sky.wallpaperSync)
    }

    @Test
    fun `a picture picked later replaces the phone's wallpaper`() {
        val appearance = Appearance(background = wallpaper).withBackground("b".repeat(64))

        assertEquals(BackgroundSource.Picture, appearance.background.source)
    }

    @Test
    fun `the phone's wallpaper is always a little darker, whatever the file says`() {
        assertEquals(BackgroundPicture.WALLPAPER_DIM.first, wallpaper.copy(dimPercent = 0).dim)
        assertTrue(BackgroundPicture.WALLPAPER_DIM.first > 0)
        assertEquals(BackgroundPicture.DIM.last, wallpaper.copy(dimPercent = 100).dim)
        assertEquals(BackgroundPicture.DEFAULT_DIM, wallpaper.dim)
        // A picture can still be shown as it is.
        assertEquals(0, BackgroundPicture(image = "a".repeat(64), dimPercent = 0).dim)
    }

    @Test
    fun `a file with the phone's wallpaper and a sync onto the home screen is read with the lock screen only`() =
        runTest {
            val rest = CartridgeRest(background = wallpaper, wallpaperSync = WallpaperSync.Home)
            val written =
                Settings(
                    appearance = Appearance(wallpaperSync = WallpaperSync.Both, background = wallpaper),
                    cartridges = CartridgeSettings(usual = CartridgeContent(rest = rest)),
                )
            val serializer = SettingsSerializer()
            val file = ByteArrayOutputStream().also { serializer.writeTo(written, it) }.toByteArray()

            val read = serializer.readFrom(file.inputStream())

            assertEquals(WallpaperSync.Lock, read.appearance.wallpaperSync)
            assertEquals(
                WallpaperSync.Off,
                read.cartridges.usual.rest
                    ?.wallpaperSync,
            )
            assertTrue(read.appearance.background.phoneWallpaper)
        }

    @Test
    fun `a file PixelBuddy wrote with the sync it allows comes out unchanged`() =
        runTest {
            val settings =
                Settings(appearance = Appearance(wallpaperSync = WallpaperSync.Lock, background = wallpaper))
            val serializer = SettingsSerializer()
            val file = ByteArrayOutputStream().also { serializer.writeTo(settings, it) }.toByteArray()

            assertEquals(settings, serializer.readFrom(file.inputStream()))
        }

    @Test
    fun `how retro leaves the phone's wallpaper as it is`() {
        val settings = Settings(appearance = Appearance(background = wallpaper))

        RetroLevel.entries.forEach { level ->
            assertEquals(wallpaper, level.applyTo(settings).appearance.background, "$level")
        }
    }
}
