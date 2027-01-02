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
| Alphabet rail | Niagara-style (★, A–Z, #) with stepped wave/magnification; a compact block low by the edge, in thumb reach, letters as big as Niagara's; optionally only the letters with apps; also beside the settings' long lists of apps |
| Default icon preset | 16-bit, pixel-rounded mask, 1 px outline (outline icons from #29 are presets too; the default is revisited after testing them on the S24) |
| Lock screen | Wallpaper only (no clock/lock-screen replacement) |
| Weather | Open-Meteo, no key, no account; city search or approximate location; no background work |
| Updates | GitHub Releases (direct APK download) and Google Play (App Bundle uploaded by hand, Play App Signing, #75); no in-app updater |
| Diagnostics | Local crash log only, shared manually; no telemetry |
| Priority | Good looking over the concept screenshot |
| Calm world (#101) | One local state (`CalmWorld`) for the sky and the pet (#94), from the usage access, focus, limits, the wait before opening and (opt-in) the count of notifications with a dot; read only while home is visible, nothing stored but the opt-in week in skies (#199: a small sky per day, seven days, in a no-backup file of its own, out of exports and cartridges, deleted while off) and the pet's opt-in finds (#200: the kinds found, in a no-backup file of their own, out of exports and cartridges, only hidden while off: they only ever gain); one switch for the whole world, which only gates parts that are off by default; no numbers unless chosen (a tap on the sky shows "Your day") |

## Visual direction

Niagara's layout and whitespace, styled like a retro game: pixel clock with 1 px drop shadow, info line
`Fri 06 Nov  ▮▮▮▯ 58%  ☾ 4°` (battery as HP bar with charging state), navy→purple→orange dithered gradient,
optional faint CRT scanlines (off by default), `►` press cursor (`◄` on back buttons), pixel speech-bubble on the rail. Configurable
accent color (orange default). Icons: pixel presets (#6) and automatic neon outline icons (#29).

## Architecture

```
:app                  HOME, app-list entry and settings activities, manual wiring (AppContainer), the two opt-in
                      services (LockService, NotificationService), the backup agent
:feature:home         clock header, favorites/app list, search, long-press menu, the pixel world on home
:feature:settings     settings screens (each page's row and search ids next to the page, listed in order in
                      SettingsMenu), icon style editor, first-start setup
:core:data            LauncherApps discovery/launch, package events, the DataStore files, icon loading + cache,
                      export/import, usage access (time limits, calm world), cartridges (NFC, Wi-Fi, place), focus
                      mode, sky math (sun, moon, sky cycle), location, widgets, calendar, contacts, media and
                      notifications, crash reports, the screen lock, donations
:core:weather         Open-Meteo client, location, refresh policy (only module that uses the network)
:core:design-system   theme, colors, font, pixel clock glyphs, dithered gradient, moving sky and pixel pet sprites,
                      shared modifiers and intents
:core:rail            the alphabet rail beside home's lists and the settings' long lists of apps
:core:pixel-engine    pure Kotlin/JVM: downscale, alpha threshold, outline, palettes, quantization, dithering, outline-icon geometry
:core:search          pure Kotlin/JVM: app search matching and ranking (accents, prefix, word starts, initials)
:baseline-profile     startup macrobenchmark and baseline profile generator for :app (runs on a device or emulator)
```

The rules the code follows:

- **Wiring by hand.** `AppContainer` builds every repository and store once per process; activities and services
  take what they need from it. `appScope` is for work that must outlive the screen that started it.
- **Route and Screen.** Each screen has a Route that reads repositories, holds what must survive a rotation in
  `rememberSaveable`, and handles actions, and a Screen that gets state and emits actions
  (`SettingsScreen(page, state, onAction)`, `HomeScreen`). No ViewModel, no navigation library: pages are an enum
  (`SettingsPage`) and Back goes to a page's parent. Where a Route's state and actions for one area grow, they move
  into a plain class the Route remembers (`HomeLauncher` for opening apps through the launch gate; in the settings
  `GroupEditing`, `CartridgeEditing`, `CartridgeTagWriting`, `AccessQuestion`, `CrashReports`, `WeatherEditing`,
  `CalendarAndContacts`, `BackgroundChoice`, `CoffeeSupport` and `AdvancedReset`): Compose state and one method per
  action, changes of the settings handed out as `(Settings) -> Settings`, tested without Compose.
- **Settings change in one place.** `SettingsRepository` reads and writes the whole settings file
  (read-modify-write of one typed `Settings`, versioned JSON with kotlinx.serialization, `schema-v1.txt` guarded by
  `SettingsFormatTest`). Every other stored thing has a DataStore file of its own: the most used apps
  (`MostUsedApps`), the week in skies (`SkyWeek`) and the pet's finds (`PetFinds`), outside backups and exports. No
  Room, no database.
- **Pure logic in pure modules.** Pixel processing and search ranking are plain Kotlin/JVM with explicit API
  (`:core:pixel-engine`, `:core:search`); time, sky and mood rules in `:core:data` are pure functions of their inputs,
  tested without Android where possible.
- **Network in one module.** Only `:core:weather` talks to the internet, and only while the weather is on.
- **Only while visible.** Home reads usage, notifications' counts, the calendar, the Wi-Fi and the place only while it
  is on screen; nothing is scheduled but one inexact alarm at the next change of a wallpaper kept in sync with the sky
  (midnight, the sun's next phase). Otherwise background work happens only in the two services, each opt-in through
  Android's own settings: the lock service (locks the screen, opens the power menu or the recent apps, takes a
  screenshot; reads nothing) and the notification listener (dots and media controls). The backup agent only notes that Android finished a restore.

Shared build configuration lives in `build-logic` as convention plugins:

| Plugin | Used by |
|---|---|
| `pixelbuddy.android.application` | `:app` |
| `pixelbuddy.android.library` | all Android library modules |
| `pixelbuddy.android.compose` | modules with Compose UI (applied next to one of the above) |
| `pixelbuddy.jvm.library` | `:core:pixel-engine`, `:core:search` |

## Permissions

`INTERNET` (weather only), `ACCESS_COARSE_LOCATION` (if chosen for weather, or with `ACCESS_FINE_LOCATION` for a
cartridge's Wi-Fi or place), `REQUEST_DELETE_PACKAGES`, `SET_WALLPAPER`, `SET_WALLPAPER_HINTS`, `EXPAND_STATUS_BAR`,
`SET_ALARM` (only to open the clock app's alarms and timers); `READ_CALENDAR` only for the next event under the date,
`READ_CONTACTS` only for contacts in the search, each asked when turned on; `PACKAGE_USAGE_STATS` only for time limits
and the pixel world's sky that reacts to the day, allowed by the user as usage access in Android's settings; `NFC` for
cartridge tags, with `android.hardware.nfc` not required; `ACCESS_FINE_LOCATION` only for a cartridge's Wi-Fi or place,
asked when one is added, with `ACCESS_NETWORK_STATE` and, on Android 10 and 11, `ACCESS_WIFI_STATE` to read the Wi-Fi's
name while home is on screen. Never `ACCESS_BACKGROUND_LOCATION`. The lock service and the notification listener are
bound by Android only after the user allows them in its settings. [PRIVACY.md](../PRIVACY.md) has the details.

## Quality

- Tests: JUnit + coroutines-test + Turbine, Robolectric, Compose UI tests, Roborazzi screenshot tests, emulator
  smoke tests (API 29/33/37), a nightly monkey test with random input on an emulator (#295).
- Coverage: Kover, at least 80 % of lines over all modules together, and 90 % each for the pixel engine and the search;
  Pitest nightly on the engine and the search.
- Static checks: Android Lint (warnings as errors), ktlint via Spotless, Compose lint rules, CodeQL.
- Supply chain: Dependabot, Gradle dependency verification, Actions pinned by SHA.
- Budgets: startup time and APK size checked in CI.

What each feature does is in its issue and in the KDoc of the classes it names; this plan keeps only the decisions,
the architecture and the constraints.

## Known constraints

- A launcher cannot replace or draw over the secure lock screen.
- Swipe-down-for-notifications uses a non-public API; verified on the S24 with fallback to search.
- Samsung Auto Blocker blocks sideloading by default; install docs cover turning it off or using ADB.
- Google developer verification for sideloaded apps rolls out globally in 2027 (ADB exempt), see #18.
- Notification access (dots, media controls) is a restricted setting for APK installs on Android 13+: the user allows
  restricted settings in App info first; the settings explain how (#100).
- Time limits (#97) are soft: a launcher can only ask before an app opens from home, not stop one opened elsewhere.
  Usage access covers the main profile only, so work apps get no limit.
- Work profile (#268): work and clone apps get a pixel mark on their icon besides the text badge; "Turn work apps
  off/on" calls `UserManager.requestQuietModeEnabled` (only the default home app may), behind the `WorkApps` seam, and
  its state comes from `isQuietModeEnabled` at each app load. Private space isn't supported (no
  `ACCESS_HIDDEN_PROFILES`).
- Shortcuts among favorites (#265): a second, additive list `Settings.favoriteShortcuts` (app, shortcut id, label,
  position among all favorites) next to `favorites`, so older versions still read the apps; no sealed type is stored.
  A pinned shortcut is valid only on the phone it was pinned on (like the widget id): an import or backup restore
  drops them and keeps this phone's own, and they are dropped once Android no longer has them pinned.
- Google Play (#75): an access Android gives only in its own settings (lock service, notification access, usage
  access) is explained in the app and agreed to before those settings open, one question each (`Disclosure`), and so
  is precise location for a cartridge's Wi-Fi or place before Android's question. The lock service
  also needs Play's accessibility declaration and a video ([docs/PLAY.md](PLAY.md)).
- The floating button (#382) is three more gestures (`Gesture.onButton`) with the same actions as home's own; its
  settings are `Gestures.button`, so they travel in a cartridge's gestures. It is off at first. `ButtonSpot` keeps it
  off ▲ Search and the pet, and gives the last favorite room to scroll clear of it.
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
  Play services. Still no background work. Groups, the widget, the pixel world and the pet travel in a cartridge's
  `Rest` part, and a gesture can open the cartridge picker (`GestureAction.Cartridges`). Not done: a Bluetooth device
  or the time of day as triggers, cartridges shared as a file or a QR code, and a Wi-Fi added by its typed name.

## Definition of done (MVP)

Installs from a GitHub Release on the S24, can be set as home app, finds and launches all apps,
favorites/rail/search feel smooth at 120 Hz, icons pixelized consistently, outline icons available, icon editor
works, weather shows, UI available in German and English, settings survive restarts and can be exported/imported,
CI green.
