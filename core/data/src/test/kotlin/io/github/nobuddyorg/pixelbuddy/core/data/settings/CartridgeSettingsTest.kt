package io.github.nobuddyorg.pixelbuddy.core.data.settings

import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.IconPreset
import org.junit.Test
import java.util.Random
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Cartridges (#102): what they hold and how they are kept. */
class CartridgeSettingsTest {
    /** A look with every value of [Appearance] and [MediaLook] away from its default. */
    private val ownLook =
        Appearance(
            clockFormat = ClockFormat.TwentyFourHour,
            clockShadow = false,
            nextAlarm = true,
            clockPosition = ClockPosition.Center,
            clockSize = SizeStep.Large,
            textSize = SizeStep.Small,
            iconSize = IconSize.Large,
            infoSize = SizeStep.Large,
            favoriteLabels = false,
            lastApp = LastAppPlacement.Top,
            lastAppOutline = LastAppOutline.Cyan,
            lastAppOutlineShape = LastAppOutlineShape.Square,
            railSize = RailSize.Large,
            railOnlyWhileTouched = true,
            railOnlyLettersWithApps = true,
            railCurve = RailCurve.Strong,
            railDistanceDp = 48,
            accent = Accent.Cyan,
            scanlines = true,
            sky = Sky.Forest,
            skyFollowsSun = true,
            skySteps = SkySteps.Four,
            darkNights = true,
            dithering = false,
            movingSky = MovingSkySettings(mode = MovingSkyMode.Lively),
            backdrop = Backdrop.PirateIsland,
            backdropOfTheDay = true,
            backdropsLeftOut = listOf("Space"),
            backgroundStrength = 50,
            font = AppFont.Phone,
            clockStyle = ClockStyle.Analog,
            symbols = SymbolStyle.Smooth,
            corners = Corners.Round,
            advanced =
                AdvancedLook(
                    clockHeightDp = 100,
                    textSp = 24,
                    infoSp = 16,
                    iconDp = 64,
                    railSp = 20,
                    sideMarginDp = 12,
                    rowGapDp = 4,
                    iconGapDp = 8,
                    headerTopDp = 40,
                    headerBottomDp = 0,
                    textColour = TextColour.Cream,
                    secondaryColour = TextColour.Lavender,
                    clockColour = TextColour.Peach,
                    clockGapDp = 0,
                    cartridgeGapTopDp = 2,
                    cartridgeGapBottomDp = 6,
                ),
        )

    private fun valueOf(
        appearance: Appearance,
        name: String,
    ): Any? =
        Appearance::class.java
            .getDeclaredField(name)
            .apply { isAccessible = true }
            .get(appearance)

    private val ownMedia = MediaLook(artDp = 64, buttonDp = 24, textSp = 12, gapTopDp = 0, gapBottomDp = 8)

    @Test
    fun `a cartridge's look is the complete look, only the phone's wallpaper and picture stay`() {
        val phone =
            Appearance(
                wallpaperSync = WallpaperSync.Both,
                background = BackgroundPicture(image = "mine.png", dimPercent = 50),
            )
        // Everything really is away from its default: a setting added later is part of the look by itself.
        val descriptor = Appearance.serializer().descriptor
        val unset =
            (0 until descriptor.elementsCount)
                .map(descriptor::getElementName)
                .filter { it !in setOf("wallpaperSync", "background", "advanced") }
                .filter { name -> valueOf(ownLook, name) == valueOf(Appearance(), name) }
        assertEquals(emptyList(), unset, "give them a value in ownLook")
        assertEquals(AdvancedLook.serializer().descriptor.elementsCount, ownLook.advanced.count)

        val look = CartridgeLook.of(Settings(appearance = ownLook.copy(wallpaperSync = WallpaperSync.Lock)))
        val applied = look.applyTo(Settings(appearance = phone))

        assertEquals(
            ownLook.copy(wallpaperSync = phone.wallpaperSync, background = phone.background),
            applied.appearance,
        )
        // Without the media controls' look: the settings had the default one.
        assertEquals(MediaLook(), applied.notifications.mediaLook)
        val media =
            CartridgeLook
                .of(Settings(notifications = NotificationSettings(mediaLook = ownMedia)))
                .applyTo(Settings(notifications = NotificationSettings(media = true)))
                .notifications
        assertEquals(NotificationSettings(media = true, mediaLook = ownMedia), media)
    }

    @Test
    fun `a look an older version saved brings only the sky, its effects and the colours`() {
        val old = CartridgeLook(accent = Accent.Green, sky = Sky.Night, textColour = TextColour.Cream)

        val applied =
            old.applyTo(
                Settings(appearance = ownLook, notifications = NotificationSettings(mediaLook = ownMedia)),
            )

        assertEquals(
            ownLook.copy(
                accent = Accent.Green,
                sky = Sky.Night,
                scanlines = false,
                skyFollowsSun = false,
                skySteps = SkySteps.Eight,
                darkNights = false,
                dithering = true,
                movingSky = MovingSkySettings(),
                advanced =
                    ownLook.advanced.copy(
                        textColour = TextColour.Cream,
                        secondaryColour = null,
                        clockColour = null,
                    ),
            ),
            applied.appearance,
        )
        assertEquals(ownMedia, applied.notifications.mediaLook)
        assertEquals(Settings(), CartridgeLook.of(Settings()).applyTo(Settings()))
    }

    private fun key(name: String) = AppKey("pkg.$name", "pkg.$name.Main", 0)

    private val maps = key("maps")
    private val chat = key("chat")
    private val game = key("game")

    private fun cartridge(
        n: Int,
        name: String = "C$n",
        content: CartridgeContent = CartridgeContent(),
    ) = Cartridge(n.toString().padStart(Cartridge.ID_LENGTH, '0'), name, content)

    @Test
    fun `none and nothing in by default, the slot shows on home only with a cartridge`() {
        val none = CartridgeSettings()

        assertEquals(emptyList(), none.cartridges)
        assertNull(none.current)
        assertTrue(none.showOnHome)
        assertFalse(none.showsSlot)
        assertTrue(none.copy(list = listOf(cartridge(1))).showsSlot)
        assertFalse(none.copy(list = listOf(cartridge(1)), showOnHome = false).showsSlot)
        // A cartridge without an id (a damaged file) is ignored everywhere.
        val damaged = none.copy(list = listOf(Cartridge(name = "Broken")), loaded = "")
        assertFalse(damaged.showsSlot)
        assertNull(damaged.current)
        assertNull(damaged.cartridge(""))
    }

    @Test
    fun `ids are 16 random hex characters and only those are valid`() {
        val id = Cartridge.newId()
        assertTrue(Cartridge.isValidId(id), id)
        assertEquals(Cartridge.ID_LENGTH, id.length)
        assertEquals("0001020304fe80ff", Cartridge.newId(FixedBytes(0, 1, 2, 3, 4, -2, -128, -1)))
        assertTrue(Cartridge.newId() != Cartridge.newId())

        listOf("", "0001020304fe80f", "0001020304fe80ff0", "0001020304FE80FF", "0001020304fe80fg").forEach {
            assertFalse(Cartridge.isValidId(it), it)
        }
    }

    @Test
    fun `names are cleaned, cut to 24 characters, a blank one is ignored`() {
        val settings = CartridgeSettings(list = listOf(cartridge(1, "Work")))
        val id = settings.list.single().id

        assertEquals("Night", settings.renamed(id, "  Night \n").current(id).name)
        assertEquals("A".repeat(Cartridge.MAX_NAME), settings.renamed(id, "A".repeat(40)).current(id).name)
        // Not between the two halves of an emoji.
        val emoji = "x".repeat(Cartridge.MAX_NAME - 1) + "🎮"
        assertEquals("x".repeat(Cartridge.MAX_NAME - 1), settings.renamed(id, emoji).current(id).name)
        assertEquals("Work", settings.renamed(id, "   ").current(id).name)
        assertEquals("Work", settings.renamed(id, "\n").current(id).name)
        // A blank name from a damaged file still shows as something.
        assertEquals("?", Cartridge(name = " ").label)
        assertEquals("Work", cartridge(1, " Work ").label)
    }

    private fun CartridgeSettings.current(id: String) = cartridge(id)!!

    @Test
    fun `a written NFC tag marks just its cartridge`() {
        val settings = CartridgeSettings(list = listOf(cartridge(1), cartridge(2)))
        val tagged = settings.withNfcTag(cartridge(2).id)

        assertEquals(listOf(false, true), tagged.list.map { it.nfcTag })
        assertEquals(tagged, tagged.withNfcTag(cartridge(2).id))
        assertEquals(settings, settings.withNfcTag("0000000000000009"))
        // A cartridge without an id (a damaged file) gets none.
        val damaged = CartridgeSettings(list = listOf(Cartridge(name = "Broken")))
        assertEquals(damaged, damaged.withNfcTag(""))
    }

    @Test
    fun `the apps of every cartridge and of the usual setup count as stored apps, and are forgotten with them`() {
        val work =
            cartridge(
                1,
                content =
                    CartridgeContent(
                        apps = CartridgeApps(favorites = listOf(maps), hidden = setOf(game)),
                        gestures = Gestures().with(Gesture.SwipeLeft, GestureAction.App, chat),
                        focus = FocusSettings(apps = setOf(game)),
                        limits =
                            CartridgeLimits(
                                TimeLimitSettings(limits = listOf(AppLimit(chat, 30))),
                                LaunchPauseSettings(apps = setOf(game)),
                            ),
                    ),
            )
        val usual = CartridgeContent(apps = CartridgeApps(favorites = listOf(chat, key("old"))))
        val settings = Settings(cartridges = CartridgeSettings(list = listOf(work), usual = usual))

        assertEquals(setOf(maps, chat, game, key("old")), settings.appKeys)

        val left = settings.cartridges.withoutApps(setOf(game, chat))
        val content = left.list.single().content
        assertEquals(CartridgeApps(favorites = listOf(maps)), content.apps)
        assertEquals(null, content.gestures?.app(Gesture.SwipeLeft))
        assertEquals(emptySet(), content.focus?.apps)
        assertEquals(CartridgeLimits(), content.limits)
        assertEquals(CartridgeApps(favorites = listOf(key("old"))), left.usual.apps)
        // Nothing to forget: the very same settings.
        assertTrue(left === left.withoutApps(setOf(key("other"))))
    }

    @Test
    fun `the settings a cartridge can bring back are the usual ones and those with each cartridge`() {
        assertEquals(listOf(Settings()), Settings().switchable())

        val mono = IconStyleSetting.of(IconPreset.Mono)
        val neon = IconStyleSetting.of(IconPreset.Neon)
        val pocket = IconStyleSetting.of(IconPreset.Pocket)
        val work = cartridge(1, content = CartridgeContent(iconStyle = mono))
        val night = cartridge(2, content = CartridgeContent(look = CartridgeLook.of(busy)))
        val play =
            cartridge(
                3,
                content = CartridgeContent(rest = CartridgeRest(iconOverrides = listOf(IconOverride(chat, pocket)))),
            )
        // Work is in: its style shows, the usual one is put aside.
        val settings =
            Settings(
                iconStyle = mono,
                cartridges =
                    CartridgeSettings(
                        list = listOf(work, night, play),
                        loaded = work.id,
                        applied = setOf(CartridgePart.Icons.name),
                        usual = CartridgeContent(iconStyle = neon),
                    ),
            )

        val switchable = settings.switchable()

        assertEquals(listOf(neon, mono, neon, neon), switchable.map { it.iconStyle })
        assertEquals(busy.appearance.look.iconDp, switchable[2].appearance.look.iconDp)
        assertEquals(IconPreset.Pocket.style, switchable[3].iconStyles.styleFor(chat))
        assertEquals(IconPreset.Neon.style, switchable[3].iconStyles.styleFor(maps))
    }

    @Test
    fun `a gesture that locks in any cartridge or the usual setup keeps the lock service`() {
        val locks = CartridgeContent(gestures = Gestures(doubleTap = GestureAction.Lock))

        assertFalse(Settings().needsLockService)
        assertTrue(Settings(gestures = Gestures(swipeDown = GestureAction.Lock)).needsLockService)
        assertTrue(
            Settings(cartridges = CartridgeSettings(list = listOf(cartridge(1, content = locks)))).needsLockService,
        )
        assertTrue(Settings(cartridges = CartridgeSettings(usual = locks)).needsLockService)
        assertFalse(
            Settings(
                cartridges = CartridgeSettings(list = listOf(cartridge(1, content = CartridgeContent()))),
            ).needsLockService,
        )
    }

    private val busy =
        Settings(
            favorites = listOf(maps, chat),
            hidden = setOf(game),
            appearance =
                Appearance(
                    accent = Accent.Cyan,
                    sky = Sky.Forest,
                    scanlines = true,
                    clockSize = SizeStep.Large,
                    movingSky = MovingSkySettings(mode = MovingSkyMode.Lively),
                    advanced = AdvancedLook(textColour = TextColour.Cream, iconDp = 60),
                ),
            iconStyle = IconStyleSetting.of(IconPreset.Mono),
            gestures = Gestures(doubleTap = GestureAction.Lock, searchMostUsed = false),
            focus =
                FocusSettings(
                    apps = setOf(game),
                    schedules = listOf(FocusSchedule()),
                    session = FocusSession(1, 2),
                    scheduleOffUntil = 3,
                ),
            timeLimits = TimeLimitSettings(enabled = true, limits = listOf(AppLimit(chat, 20))),
            launchPause = LaunchPauseSettings(apps = setOf(game), length = PauseLength.Ten),
        )

    @Test
    fun `a part copies just that part, a focus without what is on`() {
        val all = CartridgeContent.of(busy, CartridgePart.entries.toSet())

        assertEquals(CartridgePart.entries.toSet(), all.parts)
        assertEquals(CartridgeApps(listOf(maps, chat), setOf(game)), all.apps)
        assertEquals(Accent.Cyan, all.look?.accent)
        assertEquals(TextColour.Cream, all.look?.textColour)
        assertEquals(MovingSkyMode.Lively, all.look?.movingSky?.mode)
        assertEquals(busy.iconStyle, all.iconStyle)
        assertEquals(busy.gestures, all.gestures)
        assertEquals(busy.focus.copy(session = null, scheduleOffUntil = null), all.focus)
        assertEquals(CartridgeLimits(busy.timeLimits, busy.launchPause), all.limits)

        val look = CartridgeContent.of(busy, setOf(CartridgePart.Look))
        assertEquals(setOf(CartridgePart.Look), look.parts)
        assertEquals(look, all.only(setOf(CartridgePart.Look)))
        assertEquals(CartridgeContent(), all.only(emptySet()))
        assertEquals(all, look.with(all))
        assertEquals(all, all.with(CartridgeContent()))
    }

    @Test
    fun `applying a content writes only its parts, keeps what is on and whether most used apps are counted`() {
        val content = CartridgeContent.of(busy, CartridgePart.entries.toSet())

        val applied = content.applyTo(Settings())

        assertEquals(busy.favorites, applied.favorites)
        assertEquals(busy.hidden, applied.hidden)
        assertEquals(Accent.Cyan, applied.appearance.accent)
        assertEquals(TextColour.Cream, applied.appearance.advanced.textColour)
        // The complete look: the sizes and exact values too.
        assertEquals(SizeStep.Large, applied.appearance.clockSize)
        assertEquals(60, applied.appearance.advanced.iconDp)
        assertEquals(busy.iconStyle, applied.iconStyle)
        assertEquals(GestureAction.Lock, applied.gestures.doubleTap)
        assertTrue(applied.gestures.searchMostUsed)
        assertEquals(busy.focus.copy(session = null, scheduleOffUntil = null), applied.focus)
        assertEquals(busy.timeLimits, applied.timeLimits)
        assertEquals(busy.launchPause, applied.launchPause)

        // A focus that is on stays on.
        val running = Settings(focus = FocusSettings(session = FocusSession(5, 6), scheduleOffUntil = 7))
        val focus = content.applyTo(running).focus
        assertEquals(FocusSession(5, 6), focus.session)
        assertEquals(7L, focus.scheduleOffUntil)
        assertEquals(setOf(game), focus.apps)

        // Only the parts asked for.
        val onlyIcons = content.applyTo(Settings(), setOf(CartridgePart.Icons))
        assertEquals(Settings(iconStyle = busy.iconStyle), onlyIcons)
        assertEquals(Settings(), CartridgeContent().applyTo(Settings()))
    }

    @Test
    fun `a Wi-Fi puts in one cartridge, each keeps at most four, home follows them only while there are any`() {
        val home = cartridge(1, "Home")
        val work = cartridge(2, "Work")
        val none = CartridgeSettings(list = listOf(home, work))
        assertFalse(none.watchesWifi)

        val office = none.withWifi(work.id, "Office").withWifi(work.id, "Office 5G")
        assertEquals(listOf("Office", "Office 5G"), office.cartridge(work.id)?.wifi)
        assertTrue(office.watchesWifi)
        // Twice is once; an empty name and an unknown cartridge change nothing.
        assertEquals(office, office.withWifi(work.id, "Office"))
        assertEquals(office, office.withWifi(work.id, ""))
        assertEquals(office, office.withWifi("ffffffffffffffff", "Lab"))

        // Added to Home, it moves there.
        val moved = office.withWifi(home.id, "Office")
        assertEquals(listOf("Office"), moved.cartridge(home.id)?.wifi)
        assertEquals(listOf("Office 5G"), moved.cartridge(work.id)?.wifi)

        val full = (1..6).fold(none) { settings, n -> settings.withWifi(home.id, "Net $n") }
        assertEquals((1..Cartridge.MAX_WIFI).map { "Net $it" }, full.cartridge(home.id)?.wifi)

        val removed = moved.withoutWifi(home.id, "Office").withoutWifi(work.id, "Office 5G")
        assertEquals(none, removed)
        assertFalse(removed.watchesWifi)
        // A cartridge without an id (a damaged file) puts nothing in.
        assertFalse(CartridgeSettings(list = listOf(Cartridge(wifi = listOf("Office")))).watchesWifi)
    }

    @Test
    fun `that the phone was on a cartridge's Wi-Fi is forgotten once it has none left`() {
        val home = cartridge(1, "Home")
        val work = cartridge(2, "Work")
        val onWifi =
            CartridgeSettings(list = listOf(home, work), seenWifi = work.id)
                .withWifi(work.id, "Office")
                .withWifi(work.id, "Office 5G")
                .withWifi(home.id, "Home")

        // One of two removed: the other may still be the one the phone is on.
        val one = onWifi.withoutWifi(work.id, "Office")
        assertEquals(work.id, one.seenWifi)
        assertEquals(work.id, one.withoutWifi(home.id, "Home").seenWifi)
        assertNull(one.withoutWifi(work.id, "Office 5G").seenWifi)
    }

    @Test
    fun `a place is kept to about 11 m with one of the radii, home looks for places only while there are any`() {
        val home = cartridge(1, "Home")
        val work = cartridge(2, "Work")
        val none = CartridgeSettings(list = listOf(home, work))
        assertFalse(none.watchesPlace)

        val office = none.withPlace(work.id, CartridgePlace(52.520_073_9, 13.404_954_2, 300))
        assertEquals(CartridgePlace(52.5201, 13.405, 250), office.cartridge(work.id)?.place)
        assertTrue(office.watchesPlace)
        assertNull(office.cartridge(home.id)?.place)

        assertEquals(
            1000,
            office
                .withPlaceRadius(work.id, 900)
                .cartridge(work.id)
                ?.place
                ?.radiusMeters,
        )
        assertEquals(
            100,
            office
                .withPlaceRadius(work.id, 20)
                .cartridge(work.id)
                ?.place
                ?.radiusMeters,
        )
        // No place, no radius; an unknown cartridge changes nothing.
        assertEquals(office, office.withPlaceRadius(home.id, 500))
        assertEquals(office, office.withPlace("ffffffffffffffff", CartridgePlace(1.0, 2.0)))

        val removed = office.withPlace(work.id, null)
        assertEquals(none, removed)
        assertFalse(removed.watchesPlace)
        // That the phone was at it is forgotten with it; at another's, it stays.
        assertNull(office.copy(seenPlace = work.id).withPlace(work.id, null).seenPlace)
        assertEquals(home.id, office.copy(seenPlace = home.id).withPlace(work.id, null).seenPlace)
        assertEquals(work.id, office.copy(seenPlace = work.id).withPlaceRadius(work.id, 500).seenPlace)
        // A cartridge without an id (a damaged file) goes in nowhere.
        assertFalse(CartridgeSettings(list = listOf(Cartridge(place = CartridgePlace()))).watchesPlace)
        assertEquals(CartridgePlace(-33.8568, 151.2153, 500), CartridgePlace(-33.856_849, 151.215_27, 500).clean())
    }

    /** A [Random] whose bytes are [bytes]. */
    private class FixedBytes(
        vararg val bytes: Byte,
    ) : Random() {
        override fun nextBytes(into: ByteArray) {
            bytes.copyInto(into)
        }
    }
}
