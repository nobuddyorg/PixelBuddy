# PixelBuddy plan

PixelBuddy is a minimalist, Niagara-inspired Android launcher with a retro-game / pixel-art look.
This document records the agreed plan. The [MVP tracking issue](https://github.com/nobuddyorg/PixelBuddy/issues/1)
is the source of truth for progress; each sub-issue is one small, independently tested PR with green CI.

## Decisions

| Topic | Decision |
|---|---|
| Name / applicationId | PixelBuddy / `io.github.nobuddyorg.pixelbuddy` |
| License | MIT (bundled fonts ship with their OFL text) |
| Primary device | Galaxy S24, One UI 9.0 (Android 17, API 37) |
| SDK levels | minSdk 29, targetSdk 37, compileSdk 37.2 (Compose 1.13 needs 37.1 or newer) |
| Toolchain | AGP 9.5 with built-in Kotlin, Gradle 9.9, Kotlin 2.4, Compose BOM 2026.11, Java/Kotlin target 17 (exact versions in `gradle/libs.versions.toml`) |
| Languages | English (default) and German |
| Font | Departure Mono (OFL), mixed case; big clock drawn from custom pixel digit glyphs |
| Alphabet rail | Niagara-style (★, A–Z, #) with stepped wave/magnification; a compact block low by the edge, in thumb reach, letters as big as Niagara's; optionally only the letters with apps |
| Default icon preset | 16-bit, pixel-rounded mask, 1 px outline (outline icons from #29 are presets too; the default is revisited after testing them on the S24) |
| Lock screen | Wallpaper only (no clock/lock-screen replacement) |
| Weather | Open-Meteo, no key, no account; city search or approximate location; no background work |
| Updates | GitHub Releases (direct APK download) and Google Play (App Bundle uploaded by hand, Play App Signing, #75); no in-app updater |
| Diagnostics | Local crash log only, shared manually; no telemetry |
| Priority | Good looking over the concept screenshot |
| Calm world (#101) | One local state (`CalmWorld`) for the sky and the pet (#94), from the usage access, focus, limits, the pause before opening and (opt-in) the count of notifications with a dot; read only while home is visible, nothing stored but the opt-in week in skies (#199: a small sky per day, seven days, in a no-backup file of its own, out of exports and cartridges, deleted while off) and the pet's opt-in finds (#200: the kinds found, in a no-backup file of their own, out of exports and cartridges, only hidden while off: they only ever gain); one switch for the whole world, which only gates parts that are off by default; no numbers unless chosen (a tap on the sky shows "Your day") |

## Visual direction

Niagara's layout and whitespace, styled like a retro game: pixel clock with 1 px drop shadow, info line
`Fri 06 Nov  ▮▮▮▯ 58%  ☾ 4°` (battery as HP bar with charging state), navy→purple→orange dithered gradient,
optional faint CRT scanlines (off by default), `►` press cursor (`◄` on back buttons), pixel speech-bubble on the rail. Configurable
accent colour (orange default). Icons: pixel presets (#6) and automatic neon outline icons (#29).

## Architecture

```
:app                  HOME, app-list entry and settings activities, manual wiring (AppContainer)
:feature:home         clock header, favorites/app list, alphabet rail, search, long-press menu
:feature:settings     settings screens (sections and search in SettingsMenu), icon style editor, first-start setup
:core:data            LauncherApps discovery/launch, package events, DataStore settings, icon loading + cache,
                      export/import, usage access (time limits, calm world), cartridges (NFC, Wi-Fi, place), focus
                      mode, sky math (sun, moon, sky cycle), location, widgets, calendar, contacts, media and
                      notifications, crash reports, the screen lock, donations
:core:weather         Open-Meteo client, location, refresh policy (only module that uses the network)
:core:design-system   colors, font, pixel clock glyphs, dithered gradient, moving sky and pixel pet sprites, components
:core:pixel-engine    pure Kotlin/JVM: downscale, alpha threshold, outline, palettes, quantization, dithering, outline-icon geometry
:core:search          pure Kotlin/JVM: app search matching and ranking (accents, prefix, word starts, initials)
:baseline-profile     startup macrobenchmark and baseline profile generator for :app (runs on a device or emulator)
```

No DI framework, no navigation library, no Room. One typed DataStore with versioned JSON (kotlinx.serialization).

Shared build configuration lives in `build-logic` as convention plugins:

| Plugin | Used by |
|---|---|
| `pixelbuddy.android.application` | `:app` |
| `pixelbuddy.android.library` | all Android library modules |
| `pixelbuddy.android.compose` | modules with Compose UI (applied next to one of the above) |
| `pixelbuddy.jvm.library` | `:core:pixel-engine`, `:core:search` |

## Permissions

`INTERNET` (weather only), `ACCESS_COARSE_LOCATION` (if chosen for weather, or with `ACCESS_FINE_LOCATION` for a
cartridge's Wi-Fi or place), `REQUEST_DELETE_PACKAGES`, `SET_WALLPAPER`, `SET_WALLPAPER_HINTS`, `EXPAND_STATUS_BAR`;
`PACKAGE_USAGE_STATS` only for time limits (#97) and the pixel world's sky that reacts to the day (#101), allowed by the
user as usage access in Android's settings; `NFC` for cartridge tags (#102), with `android.hardware.nfc` not required;
`ACCESS_FINE_LOCATION` only for a cartridge's Wi-Fi or place (#102), asked when one is added, with
`ACCESS_NETWORK_STATE` and, on Android 10 and 11, `ACCESS_WIFI_STATE` to read the Wi-Fi's name while home is on screen.
Never `ACCESS_BACKGROUND_LOCATION`. No services, no background work.

## Quality

- Tests: JUnit + coroutines-test + Turbine, Robolectric, Compose UI tests, Roborazzi screenshot tests, emulator
  smoke tests (API 29/33/37).
- Coverage: Kover (pixel engine ≥ 90 %, others ≥ 80 %), Pitest nightly on the engine and sort/search logic.
- Static checks: Android Lint (warnings as errors), ktlint via Spotless, Compose lint rules, CodeQL.
- Supply chain: Dependabot, Gradle dependency verification, Actions pinned by SHA.
- Budgets: startup time and APK size checked in CI.

## Order

1. #2 Project foundations, together with #19 (localization setup), #22 (crash log) and #23 (open-source basics)
2. #3 Release pipeline
3. #4 App discovery, sorting and launching
4. #5 Design system and home header
5. #6 Pixel engine and icon presets
6. #7 Icon pipeline
7. #29 Automatic outline icons
8. #8 Favorites, settings storage and long-press menu
9. #9 Alphabet rail
10. #10 Search and gestures
11. #11 Weather
12. #12 Settings screens and wallpaper
13. #20 First-start setup
14. #13 Icon style editor
15. #14 Per-app icon overrides
16. #21 Settings export and import
17. #15 Polish: performance, accessibility, emulator tests

## Known constraints

- A launcher cannot replace or draw over the secure lock screen.
- Swipe-down-for-notifications uses a non-public API; verified on the S24 with fallback to search.
- Samsung Auto Blocker blocks sideloading by default; install docs cover turning it off or using ADB.
- Google developer verification for sideloaded apps rolls out globally in 2027 (ADB exempt), see #18.
- Notification access (dots, media controls) is a restricted setting for APK installs on Android 13+: the user allows
  restricted settings in App info first; the settings explain how (#100).
- Time limits (#97) are soft: a launcher can only ask before an app opens from home, not stop one opened elsewhere.
  Usage access covers the main profile only, so work apps get no limit.
- Google Play (#75): an access Android gives only in its own settings (lock service, notification access, usage
  access) is explained in the app and agreed to before those settings open, one question each (`Disclosure`), and so
  is precise location for a cartridge's Wi-Fi or place before Android's question; the lock service also needs Play's
  accessibility declaration and video ([docs/PLAY.md](PLAY.md)).
- Cartridges (#102) are copies of parts of the settings (favorites and hidden apps, look, icon style, gestures, focus
  mode, time limits and pauses), like a game save: putting one in writes them into the settings, so everything else
  reads the settings as before (`CartridgeSwitch`); what they replaced comes back on eject, and what changed while one
  was in is kept in it. A focus that is on is never changed by one: its part waits until the focus has ended (#95).
  Switched by hand (the slot under the date, Settings → Cartridges), by an NFC tag, by a cartridge's Wi-Fi or by its
  place. A tag holds a MIME record of PixelBuddy's own type with the cartridge's random id, then the app record
  (`CartridgeTag`). Android starts the invisible `CartridgeTagActivity` for it, which only its NFC service may
  (`DISPATCH_NFC_MESSAGE`, required from Android 17); a tag is written in reader mode, only while the write page is in
  front. A tap on a tag counts as picking by hand. Home follows the Wi-Fi only while it is on screen, and checks the
  place as it comes on screen (`CartridgeTriggers`): only a change acts, so a cartridge picked by hand stays until the
  next one, a Wi-Fi that drops for under 5 seconds changes nothing, and a place counts 100 m (or the fix's accuracy)
  beyond its radius once the phone is there. The Wi-Fi goes first: on a cartridge's Wi-Fi, arriving at a place puts
  nothing in, and leaving either one puts in the cartridge the other still sees. Android tells the Wi-Fi's name only
  with precise location and location on; a place is one location on the platform `LocationManager` (`DeviceLocation`,
  shared with the weather), one Android remembers or at most one new fix every 10 minutes, never geofencing or Google
  Play services. Still no background work. Not in #102, still to do: its optional step 5 (a Bluetooth device or the
  time of day as triggers, cartridges shared as a file or a QR code), groups, the widget and the pixel pet as parts of a
  cartridge, a Wi-Fi added by its typed name, and a gesture that opens the cartridge picker.

## Definition of done (MVP)

Installs from a GitHub Release on the S24, can be set as home app, finds and launches all apps,
favorites/rail/search feel smooth at 120 Hz, icons pixelized consistently, outline icons available, icon editor
works, weather shows, UI available in German and English, settings survive restarts and can be exported/imported,
CI green.

## After the MVP

- #75 Google Play (listing in `fastlane/metadata/android`, [docs/PLAY.md](PLAY.md))
- #76 no premium: the app stays free; the coffee (#77) is the only purchase
- #16 double-tap to lock
- #17 app shortcuts
- #18 developer verification
- #24 notification dots/preview
- #25 media controls
- #26 widget slot
- #27 next calendar event
- #28 time-of-day sky gradient
- #81 moving sky (clouds, stars, the moon; lively: birds, UFO, weather, seasons)
- #105 settings in sections (look, home screen, behaviour, more) with a search; new pages get their row and search words
  in `SettingsMenu`
- #110 advanced settings: exact sizes, spacing and text colours, each automatic (null) until set and kept in range where
  home reads them (`Appearance.look`)
- #97 daily time limits per app (usage access; an icon losing its colour as the time goes, "Open anyway?")
- #95 focus mode: chosen apps hidden, greyed out or asking first, started by hand or by weekday schedules, worked out
  from the settings and the time while home is visible (no alarms, services or permissions); the launch gate in
  `HomeRoute` asks it first, then the time limits (#97), then the pause before opening (#98)
- the search: most used apps before typing (on by default), counted at the end of that launch gate with a 7-day
  half-life, in their own file outside backups and exports (`MostUsedApps`), deleted when turned off; a swipe up changes
  nothing until the swipe distance, then one key-press click as letting go opens it (on by default)
- in the phone's app list (`EntryActivity`, no screen of its own): home while PixelBuddy isn't the home app, which then
  offers to become it (also at the top of the settings, "Not now" until next time, in memory only), its settings while
  it is; `MainActivity` stays the HOME activity as it was, and Back leaves it only when it was opened like an app while
  another app is the home app. Opened like an app, it is a second home next to the Home button's (Android keeps them
  apart): it stays out of Recents like home, the widget host listens while either is visible, and it goes once out of
  sight after PixelBuddy became the home app; focus mode and time limits leave PixelBuddy's own row out
- #91 app groups, step 1: one group per app in `Settings.groups` (pixel symbols, placement and whether grouped apps stay
  in the list, the same for all groups); `HomeList` arranges the list of all apps with them, groups open in place there
  and in the search's list of every app; the long-press menu adds an app to a group or starts a new one in Settings →
  App groups; step 2: ■ on the rail while the groups sit above or below the letters (`GroupsOnRail`), group hits in the
  typed search (`HitKind.Group`, first, so Enter opens one while no app matches), the group's name after a result,
  suggested groups from `ApplicationInfo.category` on the groups' page (`GroupSuggestions`, never made without a tap)
  and, while the dots are on, a closed group's notification dot; not in #91, still to do: a group among the favorites or
  opened by a gesture (#96), an order of its own inside a group (by hand or most used) and suggested groups in the
  first-start setup
- #101 calm pixel world, part 1: Settings → Pixel world holds the one switch and the moving sky; opt-in, the sky reacts
  to the day (`WorldSettings.habits`, usage access) with clouds from the last half hour, stars after a calm evening and
  a storm cloud while a limit is near, as a still picture when the moving sky is off; `PhoneUse` is read only while home
  is visible, every 5 minutes, and `CalmWorld.state` is the one state the sky and the pet read; part 2: opt-in *Details
  on tap* (`WorldSettings.details`), a tap on empty sky on the favorites (after the saucer's, not while reordering,
  never instead of a double tap or a long press) or TalkBack's action opens "Your day" (`YourDay`): the sky's sentence
  and the numbers of the last read, nothing new read or kept; the pitch in the README (with the habit skies of the
  screenshot tests) and the store listing, and a `home-world` snap for the README screenshots workflow, linked in the
  README once the workflow has committed it
- #94 pixel pet, part of the pixel world (off by default, hidden by its switch): a small cat-like critter next to ▲
  Search, under the favorites' icons, in four colours and with an optional name; its mood comes from one pure function
  (`PetMoods`): asleep 22:00–07:00 by the clock, also under the sky (whose night follows the sun, so the world's mood
  still shows on winter evenings), tired on a low battery like the HP bar, snacking while charging, then the world's
  mood (asleep when calm, resting, lively); short scripts that end play when home is resumed, the mood changes or it is
  tapped (a hello in a speech bubble), awake with a little walk (resting a short stroll) along the bottom row in whole
  pixels (before ▲ Search's label, off the rail, mirrored right to left, facing its way, its spot kept in memory only);
  while home stays resumed, a rest of 2–5 s (a delay, nothing drawn) then a little idle script per mood, again and again
  (awake a blink, a look around, a hop or about every third time a walk; asleep a breath, turning over or a peek, never
  walking), so it never stands still for long; nothing behind an app, and it stays still without animations or in
  battery saver; a long press opens its menu (`PetMenu`, also TalkBack actions of their own): a treat, petting or a ball
  (`PetCare`, `PetAnimation.care`) plays at once like a hello and ends on a heart, calmer while it rests or is tired;
  asleep it wakes for a moment (peeks, opens its eyes, is cared for calmly, grows drowsy and sleeps on); each care a
  scene of 5–9 s with props of their own (`PetProp`, placed a step at a time by `PetStep.props`, drawn by `PixelPet`
  over the pet and outside its picture, turning around with it; `PetStep.face` turns it standing): a drumstick drops
  onto its tail, it takes it to its mouth, bites (mouth wide, then head down on it: `Munch`, `MunchDown`) and chews
  with the rest by its cheek, twice, down to the bone, which it throws away turning (`fed`); a brush sweeps over its
  ears three times, then twinkles (`brushed`); a ball with a turning band drops in, bounces away lower each time, flat
  as it lands, and it dashes up to 12 px after it, carries it back in its mouth, drops it and kicks it away
  (`chased`, the ball inside its lane until the kick), or without room, resting or tired keeps it up on its head and
  heads it away (`juggled`); what is thrown, kicked or headed away flies off the screen (`flight`, the row's edges
  from `PetRoom.beyond`/`before`, 24 px further to be sure); with the pet, no switch of its own,
  nothing counted or kept, no hunger;
  opt-in dizzy (`PetSettings.dizzy`, offered with the usage stats, working while the sky reacts, `dizzyIn`): after a
  busy half hour its mood is `Dizzy` (after the night, before the battery), as much as `WorldState.dizziness` says
  (1 from `PetSettings.dizzyAfterMinutes` in apps, a slider from 10 to 60 in fives, 20 unless set, within half as
  long again and at least the last 30; 2 and 3 a third and two thirds of the way from there to the whole of it, so
  23:20 and 26:40 of 30, or from an hour 70 and 80 of 90; none in a focus, a level less after an app let go):
  spiral eyes turning a quarter a frame, circling stars, an unsteady wobble from side to side (`PetAnimation.wobble`,
  `PetStep.shift`, on the spot), further and faster the more dizzy, no walk, calm hellos and cares;
  better bit by bit by itself as the half hour moves on, nothing read for it, kept or needed, never ill; where it
  stands ("Pet position and size", `PetSettings.side`/`size`/`liftDp`/`startEdgeDp`/`endEdgeDp`, all usual until set):
  the row's start or end, small/normal/large in whole pixels, raised or lowered a few dp, and the edges of its lane
  (`PetLane.span`, `PetPlace`), automatic until set
- #199 week in skies, part of the pixel world (`WorldSettings.week`, off by default, offered while the sky reacts):
  each read home makes (`PhoneUse`, every 5 minutes while visible) counts once for today in `SkyWeek`, a DataStore file
  in `noBackupFilesDir` (`sky-week.json`, not exported, backed up or in a cartridge): reads per cloud level and whether
  the evening's last read (from 18:00) was starry, at most seven days, cleared whenever `keepsWeek` is off; a day's
  sky is the level most of its reads found (the calmer one of a tie). Settings → Pixel world shows the seven days as
  still `MovingSky` pictures (`WeekInSkies`), an empty frame for a day without reads, the weekdays' letters under them
  and no numbers; "Share as picture" records the strip with a `GraphicsLayer` and hands a PNG to the share sheet through
  the settings module's `FileProvider` (the cache's `shared/` folder only)
- #200 the pixel pet's small finds (`PetSettings.finds`, off by default, offered with the usage stats, working while
  the sky reacts, `findsIn`): from 06:00, the first time home shows the pet each morning, `PetFinds.lookAtNight` reads
  the night before (22:00–06:00) once through `AppUsage.phoneUse`; calm is less than 20 minutes in apps and a read that
  reaches back to 22:00. On about two calm mornings of three (`Finds.findsOn`, the same on every phone) a find waits at
  the end of the pet's lane (`PetFind`, under the pet, before ▲ Search) until it is tapped: a Moonstone after a night of
  the full moon or a Snow crystal while the weather shows snow, once each, else a common kind not found yet, then any.
  `Finds` keeps the kinds by name (a newer version's kinds are kept), the waiting one and the last morning looked at, in
  `noBackupFilesDir` (`pet-finds.json`, not exported, backed up or in a cartridge); turned off it only hides. The shelf
  (`PetShelf`) under the pet's settings shows each kind once with its name: no count, no empty places, nothing to lose;
  10×10 sprites drawn at the pet's pixel size (`FindSprites`, `PixelFind`)
